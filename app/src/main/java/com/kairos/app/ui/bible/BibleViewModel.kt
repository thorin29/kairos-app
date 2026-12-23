package com.kairos.app.ui.bible

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.ApiException
import com.kairos.app.data.remote.PendingWrite
import com.kairos.app.data.remote.dto.MarkReadingRequest
import com.kairos.app.data.remote.dto.PersonalPlanRequest
import com.kairos.app.data.remote.dto.ReadingDto
import com.kairos.app.data.remote.dto.SaveBookRequest
import com.kairos.app.data.remote.dto.SaveBooksRequest
import com.kairos.app.data.session.SessionRepository
import com.kairos.app.data.local.PayloadCacheStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BibleTab { FAMILY, PERSONAL }

data class BibleUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val data: ReadingDto? = null,
    val tab: BibleTab = BibleTab.FAMILY,
    val busy: Boolean = false,
    val actionError: String? = null,
    /** Bumps after each successful write, so a snackbar can react. */
    val savedTick: Int = 0,
    val familyTracker: com.kairos.app.data.remote.dto.TrackerDto? = null,
    val myTracker: com.kairos.app.data.remote.dto.TrackerDto? = null,
    /** A parent can change the family plan. */
    val isAdmin: Boolean = false,
)

/**
 * Owns the Bible screen: one aggregate read (GET /reading), and the writes (day
 * mark, book chapters, bulk books, plan delete) which apply optimistically and are
 * re-applied from the offline queue on load, so marks show immediately, survive
 * navigation/restart offline, and reconcile on sync. Coverage is derived from
 * readKeys ("Book|Chapter") client-side, so those grids update at once; the
 * summary stat bars come from the server and catch up on the next sync.
 */
class BibleViewModel(
    private val session: SessionRepository,
    private val cache: PayloadCacheStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(BibleUiState())
    val ui: StateFlow<BibleUiState> = _ui.asStateFlow()

    init { load() }

    fun load() {
        if (_ui.value.data == null) com.kairos.app.ui.common.ScreenSnapshots.bible?.let { c -> _ui.update { it.copy(data = c) } }
        _ui.update { it.copy(loading = it.data == null, loadError = null) }
        viewModelScope.launch {
            val pid = session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD
            if (_ui.value.data == null) {
                runCatching { cache.readAs("bible", "main", pid, com.kairos.app.data.remote.dto.ReadingDto.serializer()) }
                    .getOrNull()?.let { applyPending(it, session.pendingWrites()) }
                    ?.let { d -> _ui.update { if (it.data == null) it.copy(data = d, loading = false) else it } }
            }
            try {
                val data = freshData()
                _ui.update { it.copy(loading = false, data = data, isAdmin = session.currentPersonIsAdmin()) }
                com.kairos.app.ui.common.ScreenSnapshots.bible = data
                loadTrackers(data.personal != null)
            } catch (e: ApiException) {
                _ui.update {
                    if (it.data == null) it.copy(loading = false, loadError = e.error.message)
                    else it.copy(loading = false)
                }
            }
        }
    }

    private suspend fun freshData(): ReadingDto {
        // Fetch the RAW server DTO and cache it (raw, so the seed can re-apply
        // pending once). Every caller — load() and every mutation path — persists
        // through here, so a successful change keeps Room current.
        val raw = session.loadReading()
        viewModelScope.launch {
            runCatching { cache.writeAs("bible", "main", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, com.kairos.app.data.remote.dto.ReadingDto.serializer(), raw) }
        }
        return applyPending(raw, session.pendingWrites())
    }

    fun setTab(tab: BibleTab) = _ui.update { it.copy(tab = tab) }

    // ---- Tracker, adding readings, import / export (v0.521+). Online only. ----

    private suspend fun loadTrackers(withMine: Boolean) {
        runCatching { session.loadReadingTracker("family") }.getOrNull()?.let { t -> _ui.update { it.copy(familyTracker = t) } }
        if (withMine) {
            runCatching { session.loadReadingTracker("mine") }.getOrNull()?.let { t -> _ui.update { it.copy(myTracker = t) } }
        }
    }

    /** "Start over": every bar back to 0% (the family's needs a parent). Times
     *  read and milestones are kept. */
    fun startOver(mine: Boolean, endPlan: Boolean = false) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            try {
                // "End this plan and start a new one": the plan goes first.
                if (mine && endPlan) session.deleteReadingPlan()
                val t = session.startOverReading(if (mine) "mine" else "family")
                _ui.update {
                    if (mine) it.copy(busy = false, myTracker = t, savedTick = it.savedTick + 1)
                    else it.copy(busy = false, familyTracker = t, savedTick = it.savedTick + 1)
                }
                if (endPlan) load()
            } catch (e: ApiException) {
                _ui.update { it.copy(busy = false, actionError = e.error.message) }
            }
        }
    }

    /** "Log a reading" (0.886.0): a passage read outside any plan. Counts
     *  toward times read; never moves a plan. Online only, like the tracker.
     *  Calls back with an error message, or null when it was logged. */
    fun logReading(passage: String, dateISO: String, onDone: (String?) -> Unit) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            try {
                val t = session.logReading(passage = passage, dateISO = dateISO)
                _ui.update { it.copy(busy = false, myTracker = t, savedTick = it.savedTick + 1) }
                onDone(null)
            } catch (e: ApiException) {
                _ui.update { it.copy(busy = false) }
                onDone(e.error.message)
            }
        }
    }

    /** End this person's manual reading: marks stay counted, the checklist clears. */
    fun resetManual() {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            try {
                val t = session.resetManualReading("mine")
                _ui.update { it.copy(busy = false, myTracker = t, savedTick = it.savedTick + 1) }
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(busy = false, actionError = e.error.message) }
            }
        }
    }

    /** Preview (nothing saved) or save readings added to a plan. Null on error. */
    /** A preview of added readings (0.590), quietly: its error comes back
     *  for the page to show rather than as a message over the screen. */
    suspend fun previewReadings(
        body: com.kairos.app.data.remote.dto.AddReadingsRequest,
    ): Pair<com.kairos.app.data.remote.dto.AddReadingsDto?, String?> =
        try {
            session.addReadings(body.copy(preview = true)) to null
        } catch (e: ApiException) {
            null to e.error.message
        }

    suspend fun addReadings(
        body: com.kairos.app.data.remote.dto.AddReadingsRequest,
    ): com.kairos.app.data.remote.dto.AddReadingsDto? =
        try {
            session.addReadings(body).also {
                if (!body.preview) {
                    _ui.update { u -> u.copy(savedTick = u.savedTick + 1) }
                    load()
                }
            }
        } catch (e: ApiException) {
            _ui.update { it.copy(actionError = e.error.message) }
            null
        }

    suspend fun importPlan(
        body: com.kairos.app.data.remote.dto.ImportPlanRequest,
    ): com.kairos.app.data.remote.dto.ImportPlanDto? =
        try {
            session.importReadingPlan(body).also {
                if (!body.preview) {
                    _ui.update { u -> u.copy(savedTick = u.savedTick + 1) }
                    load()
                }
            }
        } catch (e: ApiException) {
            _ui.update { it.copy(actionError = e.error.message) }
            null
        }

    /** The plan library (0.887.0). Null when it couldn't be loaded. */
    suspend fun library(): com.kairos.app.data.remote.dto.LibraryDto? =
        try {
            session.readingLibrary()
        } catch (e: ApiException) {
            _ui.update { it.copy(actionError = e.error.message) }
            null
        }

    suspend fun previewLibrary(
        body: com.kairos.app.data.remote.dto.LibraryStartRequest,
    ): com.kairos.app.data.remote.dto.LibraryPreviewDto? =
        try {
            session.previewLibraryPlan(body)
        } catch (e: ApiException) {
            null
        }

    /** Start a library plan; true when it saved. Reloads the Bible page. */
    suspend fun startLibrary(body: com.kairos.app.data.remote.dto.LibraryStartRequest): Boolean =
        try {
            session.startLibraryPlan(body)
            _ui.update { u -> u.copy(savedTick = u.savedTick + 1) }
            load()
            true
        } catch (e: ApiException) {
            _ui.update { it.copy(actionError = e.error.message) }
            false
        }

    suspend fun exportPlan(mine: Boolean): com.kairos.app.data.remote.dto.ExportPlanDto? =
        try {
            session.exportReadingPlan(if (mine) "mine" else "family")
        } catch (e: ApiException) {
            _ui.update { it.copy(actionError = e.error.message) }
            null
        }

    fun showError(message: String) = _ui.update { it.copy(actionError = message) }

    fun clearActionError() = _ui.update { it.copy(actionError = null) }

    /** Create (replacing) the personal plan. The plan's days are generated
     *  server-side, so this isn't optimistic — do it online. */
    fun createPlan(
        name: String,
        bookNames: List<String>,
        startISO: String,
        chaptersPerDay: Int,
        endISO: String?,
        onDone: () -> Unit,
    ) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            try {
                session.createReadingPlan(PersonalPlanRequest(name, bookNames, startISO, chaptersPerDay, endISO))
                _ui.update { it.copy(busy = false, savedTick = it.savedTick + 1) }
                onDone()
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(busy = false, actionError = e.error.message) }
            }
        }
    }

    suspend fun previewPlan(
        bookNames: List<String>,
        startISO: String,
        chaptersPerDay: Int,
        endISO: String?,
    ): com.kairos.app.data.remote.dto.PlanPreviewDto? =
        try {
            session.previewReadingPlan(PersonalPlanRequest("", bookNames, startISO, chaptersPerDay, endISO))
        } catch (e: ApiException) {
            _ui.update { it.copy(actionError = e.error.message) }
            null
        }

    fun deletePlan() = optimistic({ clearPlan(it) }) { session.deleteReadingPlan() }
    fun markDay(passage: String, read: Boolean, iso: String? = null) =
        optimistic({ toggleDay(it, passage, read) }) { session.markReading(passage, read, iso) }
    fun saveBook(bookName: String, chapters: List<Int>) =
        optimistic({ setBookChapters(it, bookName, chapters) }) { session.saveReadingBook(bookName, chapters) }
    fun bulkBooks(bookNames: List<String>, read: Boolean) =
        optimistic({ bulkSetBooks(it, bookNames, read) }) { session.saveReadingBooks(bookNames, read) }

    private fun optimistic(mutate: (ReadingDto) -> ReadingDto, write: suspend () -> Unit) {
        if (_ui.value.busy) return
        val before = _ui.value.data ?: return
        val optimistic = mutate(before)
        _ui.update { it.copy(busy = true, actionError = null, data = optimistic) }
        viewModelScope.launch {
            try {
                write()
            } catch (e: ApiException) {
                _ui.update { it.copy(busy = false, data = before, actionError = e.error.message) }
                return@launch
            }
            try {
                val data = if (session.isOnline()) freshData() else _ui.value.data
                _ui.update { it.copy(busy = false, savedTick = it.savedTick + 1, data = data) }
            } catch (e: ApiException) {
                _ui.update { it.copy(busy = false, savedTick = it.savedTick + 1) }
                runCatching { cache.writeAs("bible", "main", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, com.kairos.app.data.remote.dto.ReadingDto.serializer(), optimistic) }
            }
        }
    }

    // ---- transforms, also used to re-apply the offline queue on load ----

    private fun toggleDay(data: ReadingDto, passage: String, read: Boolean): ReadingDto {
        val p = data.personal ?: return data
        val plan = p.plan ?: return data
        val days = plan.days.map { if (it.passage == passage) it.copy(read = read) else it }
        return data.copy(personal = p.copy(plan = plan.copy(days = days)))
    }

    private fun setBookChapters(data: ReadingDto, bookName: String, chapters: List<Int>): ReadingDto {
        val p = data.personal ?: return data
        val kept = p.readKeys.filterNot { it.startsWith("$bookName|") }
        return data.copy(personal = p.copy(readKeys = kept + chapters.map { "$bookName|$it" }))
    }

    private fun bulkSetBooks(data: ReadingDto, bookNames: List<String>, read: Boolean): ReadingDto {
        val p = data.personal ?: return data
        val keys = p.readKeys.toMutableList()
        for (name in bookNames) {
            keys.removeAll { it.startsWith("$name|") }
            if (read) {
                val chs = BIBLE_BOOKS.firstOrNull { it.name == name }?.chapters ?: 0
                for (c in 1..chs) keys.add("$name|$c")
            }
        }
        return data.copy(personal = p.copy(readKeys = keys))
    }

    private fun clearPlan(data: ReadingDto): ReadingDto {
        val p = data.personal ?: return data
        return data.copy(personal = p.copy(plan = null, havePlan = false))
    }

    private fun <T> parse(body: String?, ser: kotlinx.serialization.KSerializer<T>): T? =
        body?.let { runCatching { ApiClient.json.decodeFromString(ser, it) }.getOrNull() }

    private fun applyPending(data: ReadingDto, pending: List<PendingWrite>): ReadingDto {
        var d = data
        for (w in pending) {
            when (w.url.substringAfter("/api/v1/", "")) {
                "reading/mark" -> parse(w.body, MarkReadingRequest.serializer())?.let { d = toggleDay(d, it.passage, it.read) }
                "reading/books" -> parse(w.body, SaveBookRequest.serializer())?.let { d = setBookChapters(d, it.bookName, it.chapters) }
                "reading/books/bulk" -> parse(w.body, SaveBooksRequest.serializer())?.let { d = bulkSetBooks(d, it.bookNames, it.read) }
                "reading/plan/delete" -> d = clearPlan(d)
            }
        }
        return d
    }
}
