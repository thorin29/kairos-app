package com.kairos.app.ui.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The formats for dates that set when something is due or scheduled (0.605.1):
 *
 *   dueDate        "Dec 30, 2026"       tasks, reading goals, Bible plans
 *   dueDateShort   "Dec 30"             near, repeating things: school, chores,
 *                                       workout rotations, the family goal
 *
 * Date pickers say "Sat, Dec 13, 2026". Charts and month labels ("December 2026") keep their own shapes.
 */
private val DUE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val DUE_SHORT = DateTimeFormatter.ofPattern("MMM d", Locale.US)

/** "Dec 30, 2026" from an ISO date (or timestamp); the input back if unparseable. */
fun dueDate(iso: String): String =
    runCatching { LocalDate.parse(iso.take(10)).format(DUE) }.getOrDefault(iso)

/** "Dec 30". */
fun dueDateShort(iso: String): String =
    runCatching { LocalDate.parse(iso.take(10)).format(DUE_SHORT) }.getOrDefault(iso)
