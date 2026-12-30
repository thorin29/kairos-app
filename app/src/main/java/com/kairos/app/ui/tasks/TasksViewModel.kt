package com.kairos.app.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.collect
import com.kairos.app.data.remote.dto.TaskDoneDto
import com.kairos.app.data.remote.dto.TaskOpenDto
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.dto.AddTaskRequest
import com.kairos.app.data.remote.dto.TasksListDto
import java.time.LocalDate
import java.util.UUID
import com.kairos.app.data.session.SessionRepository
import com.kairos.app.data.local.PayloadCacheStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TasksUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val data: TasksListDto? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val showCompleted: Boolean = false,
)

class TasksViewModel(private val session: SessionRepository, private val cache: PayloadCacheStore) : ViewModel() {
    private val _ui = MutableStateFlow(TasksUiState())
    val ui: StateFlow<TasksUiState> = _ui.asStateFlow()

    init {
        load()
        viewModelScope.launch { session.tasksChanged.collect { load() } }
    }

    fun load() {
        if (_ui.value.data == null) com.kairos.app.ui.common.ScreenSnapshots.tasks?.let { c -> _ui.update { it.copy(data = c) } }
        _ui.update { it.copy(loading = it.data == null, error = null) }
        viewModelScope.launch {
            val pid = session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD
            if (_ui.value.data == null) {
                runCatching { cache.readAs("tasks", "main", pid, com.kairos.app.data.remote.dto.TasksListDto.serializer()) }
                    .getOrNull()?.let { applyPending(it, session.pendingWrites()) }
                    ?.let { d -> _ui.update { if (it.data == null) it.copy(data = d, loading = false) else it } }
            }
            try {
                val data = freshData()
                _ui.update { it.copy(loading = false, data = data) }
                com.kairos.app.ui.common.ScreenSnapshots.tasks = data
            } catch (e: Exception) {
                _ui.update {
                    if (it.data == null) it.copy(loading = false, error = e.message ?: "Couldn't load tasks.")
                    else it.copy(loading = false)
                }
            }
        }
    }

    private suspend fun freshData(): TasksListDto {
        // Fetch the RAW server DTO and cache it (raw, so the seed can re-apply
        // pending once). Every caller — load() and every mutation path — persists
        // through here, so a successful change keeps Room current.
        val raw = session.loadTasksList()
        viewModelScope.launch {
            runCatching { cache.writeAs("tasks", "main", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, com.kairos.app.data.remote.dto.TasksListDto.serializer(), raw) }
        }
        return applyPending(raw, session.pendingWrites())
    }

    /** Re-apply the still-unsynced writes on top of a load so offline changes stay
     *  visible even after navigating away and back (the optimistic VM state alone
     *  is lost when the screen is recreated). Once a write syncs it leaves the
     *  queue, so a later load naturally shows the real server row instead. */
    private fun applyPending(data: TasksListDto, pending: List<com.kairos.app.data.remote.PendingWrite>): TasksListDto {
        var d = data
        for (w in pending) {
            val path = w.url.substringAfter("/api/v1/", "")
            when {
                path == "tasks/add" -> {
                    val body = w.body ?: continue
                    val req = runCatching {
                        ApiClient.json.decodeFromString(AddTaskRequest.serializer(), body)
                    }.getOrNull() ?: continue
                    d = insertTask(d, req.userId, req.title, req.dueDate, "temp-${w.clientId ?: w.id}")
                }
                path.startsWith("tasks/") && path.endsWith("/complete") ->
                    d = moveTask(d, path.removePrefix("tasks/").removeSuffix("/complete"), toDone = true)
                path.startsWith("tasks/") && path.endsWith("/uncomplete") ->
                    d = moveTask(d, path.removePrefix("tasks/").removeSuffix("/uncomplete"), toDone = false)
            }
        }
        return d
    }

    fun toggleCompleted() { _ui.update { it.copy(showCompleted = !it.showCompleted) } }

    fun complete(id: String) = optimisticMove(id, toDone = true) { session.completeTask(id) }
    fun uncomplete(id: String) = optimisticMove(id, toDone = false) { session.uncompleteTask(id) }
    /** "Replaced" on a check-and-replace task (0.673.0). */
    fun replaced(id: String) = optimisticMove(id, toDone = true) { session.replacedTask(id) }

    /** Move a task between open/done locally right away, then reload (online) or
     *  keep the optimistic state (offline). Reverts on a real failure. */
    private fun optimisticMove(id: String, toDone: Boolean, write: suspend () -> Unit) {
        if (_ui.value.busy) return
        val before = _ui.value.data ?: return
        val optimistic = moveTask(before, id, toDone)
        _ui.update { it.copy(busy = true, message = null, data = optimistic) }
        viewModelScope.launch {
            try {
                write()
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, data = before, message = e.message ?: "Something went wrong.") }
                return@launch
            }
            try {
                if (session.isOnline()) {
                    _ui.update { it.copy(busy = false, data = freshData()) }
                } else {
                    _ui.update { it.copy(busy = false) }
                }
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false) }
                runCatching { cache.writeAs("tasks", "main", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, com.kairos.app.data.remote.dto.TasksListDto.serializer(), optimistic.copy(groups = optimistic.groups.map { g -> g.copy(open = g.open.filterNot { it.id.startsWith("temp-") }) })) }
            }
        }
    }

    private fun moveTask(data: TasksListDto, id: String, toDone: Boolean): TasksListDto {
        val today = LocalDate.now()
        val groups = data.groups.map { g ->
            if (toDone) {
                val t = g.open.firstOrNull { it.id == id } ?: return@map g
                g.copy(
                    open = g.open.filterNot { it.id == id },
                    done = g.done + TaskDoneDto(t.id, t.title, t.dueISO),
                )
            } else {
                val t = g.done.firstOrNull { it.id == id } ?: return@map g
                val overdue = try { LocalDate.parse(t.dueISO).isBefore(today) } catch (_: Exception) { false }
                g.copy(
                    done = g.done.filterNot { it.id == id },
                    open = g.open + TaskOpenDto(t.id, t.title, t.dueISO, overdue),
                )
            }
        }
        return data.copy(groups = groups)
    }

    fun add(
        userId: String,
        title: String,
        dueDate: String?,
        recur: com.kairos.app.data.remote.dto.RecurRequest? = null,
        notifyMinutes: Int? = null,
        dueMinute: Int? = null,
        reminders: List<Int>? = null,
        check: com.kairos.app.data.remote.dto.CheckSpecDto? = null,
        onDone: () -> Unit,
    ) {
        if (_ui.value.busy) return
        val before = _ui.value.data
        val clientId = UUID.randomUUID().toString()
        val tempId = "temp-$clientId"
        val optimistic = before?.let { insertTask(it, userId, title, dueDate, tempId) }
        _ui.update { it.copy(busy = true, message = null, data = optimistic ?: it.data) }
        onDone() // close the wizard right away; the task already shows on the list
        viewModelScope.launch {
            val realId = try {
                session.addTask(userId, title, dueDate, recur, notifyMinutes, clientId, dueMinute = dueMinute, reminders = reminders, check = check)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, data = before, message = e.message ?: "Couldn't add the task.") }
                return@launch
            }
            // Non-recurring creates return the new id; swap temp->real before the
            // refresh so a follow-up action targets the real id. (Recurring creates
            // can fan out to several rows, so the server returns no id.)
            var eff = optimistic
            if (realId != null && optimistic != null) {
                eff = optimistic.copy(groups = optimistic.groups.map { g -> g.copy(open = g.open.map { if (it.id == tempId) it.copy(id = realId) else it }) })
                _ui.update { if (it.data == optimistic) it.copy(data = eff) else it }
            }
            try {
                val data = if (session.isOnline()) freshData() else _ui.value.data
                _ui.update { it.copy(busy = false, data = data) }
            } catch (e: Exception) {
                // Write already synced; keep the optimistic row rather than reverting.
                _ui.update { it.copy(busy = false) }
                eff?.let { o ->
                    val cleaned = o.copy(groups = o.groups.map { g -> g.copy(open = g.open.filterNot { it.id.startsWith("temp-") }) })
                    if (realId == null) _ui.update { it.copy(data = cleaned) }
                    runCatching { cache.writeAs("tasks", "main", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, com.kairos.app.data.remote.dto.TasksListDto.serializer(), cleaned) }
                }
            }
        }
    }

    private fun insertTask(data: TasksListDto, userId: String, title: String, dueDate: String?, id: String = "temp-${UUID.randomUUID()}"): TasksListDto {
        if (data.groups.any { g -> g.open.any { it.id == id } }) return data
        val due = dueDate ?: LocalDate.now().toString()
        val overdue = try { LocalDate.parse(due).isBefore(LocalDate.now()) } catch (_: Exception) { false }
        val temp = TaskOpenDto(id, title, due, overdue)
        val groups = data.groups.map { g -> if (g.userId == userId) g.copy(open = g.open + temp) else g }
        return data.copy(groups = groups)
    }

    fun clearMessage() { _ui.update { it.copy(message = null) } }
}
