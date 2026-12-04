package com.kairos.app.ui.home

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import com.kairos.app.ui.common.TimeFmt
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import com.kairos.app.ui.nav.sectionFor
import com.kairos.app.ui.tasks.TaskReminders
import java.time.LocalDate

/**
 * Tasks from the home tile (0.608), in Today's reading's style: Today with
 * late tasks inside it, then Upcoming (a repeating task once, at its next
 * date), each saying when it's due. The full list is "All tasks ›".
 */
@Composable
fun TasksTodayScreen(parentEntry: NavBackStackEntry?, onBack: () -> Unit, onOpenAll: () -> Unit) {
    val container = rememberContainer()
    val color = sectionFor("tasks").color
    val owner = parentEntry ?: LocalViewModelStoreOwner.current
    if (owner == null) {
        WorkDetailScaffold("Tasks", KairosIcons.Tasks, color, onBack) {
            Text("Couldn't open this screen. Go back and try again.", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    val vm: HomeViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory { initializer { HomeViewModel(container.sessionRepository, container.payloadCache) } },
    )
    val ui by vm.ui.collectAsState()
    val d = ui.dashboard

    WorkDetailScaffold("Tasks", KairosIcons.Tasks, color, onBack) {
        if (d == null) {
            Text("Loading…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@WorkDetailScaffold
        }
        val day = runCatching { LocalDate.parse(d.date) }.getOrDefault(LocalDate.now())
        val late = d.overdue.filter { it.category == "OTHER" && it.status != "COMPLETE" }.sortedBy { it.dueDate }
        val today = d.groups.firstOrNull { it.category == "OTHER" }?.items ?: emptyList()
        val open = (late + today).count { it.status != "COMPLETE" && !it.stale }
        CheckTodayLine(allDone = today.isNotEmpty() && open == 0)

        if (today.isNotEmpty() || late.isNotEmpty()) {
            CheckCard("Today", color) {
                today.forEach { t ->
                    val done = t.status == "COMPLETE"
                    CheckRow(
                        title = t.title,
                        sub = if (t.stale) "Expired" else t.dueMinute?.let { TimeFmt.clock(it) },
                        done = done,
                        enabled = !ui.busyIds.contains(t.id) && t.completable,
                        onTap = { vm.toggle(t.id, done) },
                        big = true,
                    )
                }
                if (today.isEmpty()) {
                    Text("Nothing due today.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                }
                if (late.isNotEmpty()) {
                    CatchUpBox(late.size, "task", "tasks") {
                        late.forEachIndexed { i, t ->
                            if (i > 0) CatchUpDivider()
                            CheckRow(
                                title = t.title,
                                sub = TaskReminders.whenLabel(t.dueDate, day, t.dueMinute),
                                done = false,
                                enabled = !ui.busyIds.contains(t.id) && t.completable,
                                onTap = { vm.toggle(t.id, false) },
                                late = true,
                            )
                        }
                    }
                }
            }
        } else {
            Text("Nothing due today.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (d.upcomingTasks.isNotEmpty()) {
            CheckCard("Upcoming", color) {
                d.upcomingTasks.forEach { u ->
                    CheckRow(
                        title = u.title,
                        sub = TaskReminders.whenLabel(u.dueISO, day, u.dueMinute),
                        done = false,
                        enabled = !ui.busyIds.contains(u.id),
                        onTap = { vm.toggle(u.id, false) },
                    )
                }
                if (d.upcomingTaskCount > d.upcomingTasks.size) {
                    Text(
                        "+${d.upcomingTaskCount - d.upcomingTasks.size} more in All tasks",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }
        }
        CheckMoreLink("All tasks", onOpenAll)
    }
}
