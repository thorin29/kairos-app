package com.kairos.app.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.ApiException
import com.kairos.app.data.remote.PendingWrite
import com.kairos.app.data.remote.dto.AddBookRequest
import com.kairos.app.data.remote.dto.ReadingGoalDto
import com.kairos.app.data.remote.dto.BookDto
import com.kairos.app.data.remote.dto.BookFinishRequest
import com.kairos.app.data.remote.dto.BookIdRequest
import com.kairos.app.data.remote.dto.BookShelfRequest
import com.kairos.app.data.remote.dto.BooksDto
import com.kairos.app.data.remote.dto.LogBookRequest
import com.kairos.app.data.remote.dto.UpdateBookRequest
import com.kairos.app.data.session.SessionRepository
import com.kairos.app.data.local.PayloadCacheStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ReadingUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val data: BooksDto? = null,
    val saving: Boolean = false,
    val saveError: String? = null,
    val busy: Boolean = false,
)

/**
 * Owns the leisure Reading surface: one self-only read (GET /books), add a book,
 * set the page you're up to, edit, finish/reopen, shelve/un-shelve, delete.
 * Every change is optimistic and re-applied from the offline queue on load, so it
 * shows immediately, survives navigation/restart offline, and reconciles on sync.
 */
class ReadingViewModel(
    private val session: SessionRepository,
    private val cache: PayloadCacheStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(ReadingUiState())
    val ui: StateFlow<ReadingUiState> = _ui.asStateFlow()

    init { load() }

    fun load() {
        if (_ui.value.data == null) com.kairos.app.ui.common.ScreenSnapshots.reading?.let { c -> _ui.update { it.copy(data = c) } }
        _ui.update { it.copy(loading = it.data == null, loadError = null) }
        viewModelScope.launch {
            val pid = session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD
            if (_ui.value.data == null) {
                runCatching { cache.readAs("reading", "main", pid, com.kairos.app.data.remote.dto.BooksDto.serializer()) }
                    .getOrNull()?.let { applyPending(it, session.pendingWrites()) }
                    ?.let { d -> _ui.update { if (it.data == null) it.copy(data = d, loading = false) else it } }
            }
            try {
                val data = freshData()
                _ui.update { it.copy(loading = false, data = data) }
                com.kairos.app.ui.common.ScreenSnapshots.reading = data
            } catch (e: ApiException) {
                _ui.update {
                    if (it.data == null) it.copy(loading = false, loadError = e.error.message)
                    else it.copy(loading = false)
                }
            }
        }
    }

    private suspend fun freshData(): BooksDto {
        // Fetch the RAW server DTO and cache it (raw, so the seed can re-apply
        // pending once). Every caller — load() and every mutation path — persists
        // through here, so a successful change keeps Room current.
        val raw = session.loadBooks()
        viewModelScope.launch {
            runCatching { cache.writeAs("reading", "main", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, com.kairos.app.data.remote.dto.BooksDto.serializer(), raw) }
        }
        return applyPending(raw, session.pendingWrites())
    }

    fun clearSaveError() = _ui.update { it.copy(saveError = null) }

    fun add(req: AddBookRequest, onDone: () -> Unit) {
        val clientId = UUID.randomUUID().toString()
        val tempId = "temp-$clientId"
        mutateCreate({ insertBook(it, req, tempId) }, tempId, ::swapBookId, onDone) { session.addBook(req, clientId) }
    }
    fun update(req: UpdateBookRequest, onDone: () -> Unit) =
        mutate({ updateBook(it, req) }, form = true, onDone) { session.updateBook(req) }

    fun log(id: String, page: Int) =
        mutate({ setRead(it, id, page) }, form = false, {}) { session.logBook(id, page) }
    fun finish(id: String, finished: Boolean, onDone: () -> Unit = {}) =
        mutate({ setFinished(it, id, finished) }, form = false, onDone) { session.finishBook(id, finished) }
    fun shelf(id: String, shelved: Boolean, onDone: () -> Unit = {}) =
        mutate({ setShelved(it, id, shelved) }, form = false, onDone) { session.shelfBook(id, shelved) }
    fun delete(id: String, onDone: () -> Unit = {}) =
        mutate({ removeBook(it, id) }, form = false, onDone) { session.deleteBook(id) }

    /** Apply the optimistic change, close the sheet/dialog, then write; reload
     *  (online) or keep the optimistic state (offline). Reverts on a real error. */
    private fun mutate(
        change: (BooksDto) -> BooksDto,
        form: Boolean,
        onDone: () -> Unit,
        write: suspend () -> Unit,
    ) {
        if (form && _ui.value.saving) return
        if (!form && _ui.value.busy) return
        val before = _ui.value.data
        val optimistic = before?.let(change)
        _ui.update {
            val d = optimistic ?: it.data
            if (form) it.copy(saving = true, saveError = null, data = d) else it.copy(busy = true, data = d)
        }
        onDone()
        viewModelScope.launch {
            try {
                write()
            } catch (e: ApiException) {
                _ui.update {
                    if (form) it.copy(saving = false, saveError = e.error.message, data = before)
                    else it.copy(busy = false, loadError = e.error.message, data = before)
                }
                return@launch
            }
            // Write accepted: saved (0.640: not "saving" through the refresh).
            // Refresh to authoritative; if the refresh GET fails, keep the
            // optimistic state and persist it (the write already synced, so a
            // later cold-start seed won't double-apply it).
            _ui.update { if (form) it.copy(saving = false) else it.copy(busy = false) }
            try {
                val data = if (session.isOnline()) freshData() else _ui.value.data
                _ui.update { if (form) it.copy(saving = false, data = data) else it.copy(busy = false, data = data) }
            } catch (e: ApiException) {
                _ui.update { if (form) it.copy(saving = false) else it.copy(busy = false) }
                optimistic?.let { o -> runCatching { cache.writeAs("reading", "main", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, com.kairos.app.data.remote.dto.BooksDto.serializer(), o.copy(books = o.books.filterNot { it.id.startsWith("temp-") })) } }
            }
        }
    }

    /** Create variant of [mutate]. On an online create the server returns the new
     *  id, so we swap temp->real immediately (before the refresh) — any follow-up
     *  action then targets the real id, never a temp one the server never had. If
     *  the refresh GET fails we keep and persist the real-id row; on an old server
     *  that returns no id we drop the still-temp row from screen and cache so it
     *  can't be acted on, and it reappears with its real id on the next refresh. */
    private fun mutateCreate(
        change: (BooksDto) -> BooksDto,
        tempId: String,
        swap: (BooksDto, String, String) -> BooksDto,
        onDone: () -> Unit,
        write: suspend () -> String?,
    ) {
        if (_ui.value.saving) return
        val before = _ui.value.data
        val optimistic = before?.let(change)
        _ui.update { it.copy(saving = true, saveError = null, data = optimistic ?: it.data) }
        onDone()
        viewModelScope.launch {
            val realId = try {
                write()
            } catch (e: ApiException) {
                _ui.update { it.copy(saving = false, saveError = e.error.message, data = before) }
                return@launch
            }
            var eff = optimistic
            if (realId != null && optimistic != null) {
                eff = swap(optimistic, tempId, realId)
                _ui.update { if (it.data == optimistic) it.copy(data = eff) else it }
            }
            try {
                val data = if (session.isOnline()) freshData() else _ui.value.data
                _ui.update { it.copy(saving = false, data = data) }
            } catch (e: ApiException) {
                _ui.update { it.copy(saving = false) }
                eff?.let { o ->
                    val cleaned = o.copy(books = o.books.filterNot { it.id.startsWith("temp-") })
                    if (realId == null) _ui.update { it.copy(data = cleaned) }
                    runCatching {
                        cache.writeAs(
                            "reading", "main",
                            session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD,
                            com.kairos.app.data.remote.dto.BooksDto.serializer(),
                            cleaned,
                        )
                    }
                }
            }
        }
    }

    private fun swapBookId(data: BooksDto, tempId: String, realId: String): BooksDto =
        data.copy(books = data.books.map { if (it.id == tempId) it.copy(id = realId) else it })

    // ---- transforms, also used to re-apply the offline queue on load ----

    private fun insertBook(data: BooksDto, req: AddBookRequest, id: String = "temp-${UUID.randomUUID()}"): BooksDto {
        if (data.books.any { it.id == id }) return data
        val unit = if (req.chapters != null) "CHAPTERS" else "PAGES"
        val length = req.pages ?: req.chapters ?: 0
        val book = BookDto(
            id = id,
            title = req.title,
            author = req.author,
            unit = unit,
            length = length,
            pages = req.pages,
            chapters = req.chapters,
            goals = req.goals.map { ReadingGoalDto(target = it.target, dueDate = it.dueDate) },
        )
        return data.copy(books = data.books + book)
    }

    private fun updateBook(data: BooksDto, req: UpdateBookRequest): BooksDto =
        data.copy(
            books = data.books.map { b ->
                if (b.id != req.id) b
                else b.copy(
                    title = req.title ?: b.title,
                    author = req.author ?: b.author,
                    pages = req.pages ?: b.pages,
                    chapters = req.chapters ?: b.chapters,
                    length = req.pages ?: req.chapters ?: b.length,
                    position = req.position ?: b.position,
                    goals = req.goals?.map { g ->
                        ReadingGoalDto(
                            id = g.id ?: "",
                            target = g.target,
                            dueDate = g.dueDate,
                            completed = (req.position ?: b.position) >= g.target,
                        )
                    } ?: b.goals,
                )
            },
        )

    private fun setRead(data: BooksDto, id: String, page: Int): BooksDto =
        data.copy(books = data.books.map { if (it.id == id) it.copy(read = page) else it })

    private fun setFinished(data: BooksDto, id: String, finished: Boolean): BooksDto =
        data.copy(books = data.books.map { if (it.id == id) it.copy(finished = finished) else it })

    private fun setShelved(data: BooksDto, id: String, shelved: Boolean): BooksDto =
        data.copy(books = data.books.map { if (it.id == id) it.copy(shelved = shelved) else it })

    private fun removeBook(data: BooksDto, id: String): BooksDto =
        data.copy(books = data.books.filterNot { it.id == id })

    private fun <T> parse(body: String?, ser: kotlinx.serialization.KSerializer<T>): T? =
        body?.let { runCatching { ApiClient.json.decodeFromString(ser, it) }.getOrNull() }

    private fun applyPending(data: BooksDto, pending: List<PendingWrite>): BooksDto {
        var d = data
        for (w in pending) {
            when (w.url.substringAfter("/api/v1/", "")) {
                "books/add" -> parse(w.body, AddBookRequest.serializer())?.let { d = insertBook(d, it, "temp-${w.clientId ?: w.id}") }
                "books/update" -> parse(w.body, UpdateBookRequest.serializer())?.let { d = updateBook(d, it) }
                "books/log" -> parse(w.body, LogBookRequest.serializer())?.let { d = setRead(d, it.id, it.page) }
                "books/finish" -> parse(w.body, BookFinishRequest.serializer())?.let { d = setFinished(d, it.id, it.finished) }
                "books/shelf" -> parse(w.body, BookShelfRequest.serializer())?.let { d = setShelved(d, it.id, it.shelved) }
                "books/delete" -> parse(w.body, BookIdRequest.serializer())?.let { d = removeBook(d, it.id) }
            }
        }
        return d
    }
}
