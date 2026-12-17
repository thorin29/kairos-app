package com.kairos.app.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Non-secret device settings. Right now that's just the server base URL, which
 * the user enters at setup and can change any time. No default host ships in the
 * app — the repo points at nothing until the user configures it.
 */
class SettingsStore(private val dataStore: DataStore<Preferences>) {

    val baseUrl: Flow<String?> = dataStore.data.map { it[KEY_BASE_URL] }

    suspend fun currentBaseUrl(): String? = baseUrl.first()

    suspend fun setBaseUrl(url: String) {
        dataStore.edit { it[KEY_BASE_URL] = url.trim() }
    }

    suspend fun clearBaseUrl() {
        dataStore.edit { it.remove(KEY_BASE_URL) }
    }

    /** When set, the phone is enrolled but "logged out" — locked to this person
     *  (stored as PersonDto JSON). Getting back in needs their username +
     *  password, not a new code. Cleared on unlock, enroll, or server change. */
    suspend fun currentLockedPerson(): String? = dataStore.data.first()[KEY_LOCKED_PERSON]

    /** Last person successfully loaded, kept so a transient startup failure can
     *  resume the session instead of forcing a re-enroll. Not the lock state —
     *  this never sends the app to the lock screen on its own. */
    suspend fun currentCachedPerson(): String? = dataStore.data.first()[KEY_CACHED_PERSON]
    suspend fun setCachedPerson(json: String) {
        dataStore.edit { it[KEY_CACHED_PERSON] = json }
    }

    suspend fun setLockedPerson(json: String) {
        dataStore.edit { it[KEY_LOCKED_PERSON] = json }
    }

    suspend fun clearLockedPerson() {
        dataStore.edit { it.remove(KEY_LOCKED_PERSON) }
    }

    /** The calendar view the app opens to. A CalView value, or "last" to use the
     *  most recently used view. */
    val calendarDefaultView: Flow<String> =
        dataStore.data.map { it[KEY_CAL_DEFAULT_VIEW] ?: "last" }

    suspend fun currentCalendarDefaultView(): String = calendarDefaultView.first()

    suspend fun setCalendarDefaultView(v: String) {
        dataStore.edit { it[KEY_CAL_DEFAULT_VIEW] = v }
    }

    /** The most recently used calendar view, for the "last" default. */
    suspend fun currentCalendarLastView(): String =
        dataStore.data.map { it[KEY_CAL_LAST_VIEW] ?: "agenda" }.first()

    suspend fun setCalendarLastView(v: String) {
        dataStore.edit { it[KEY_CAL_LAST_VIEW] = v }
    }

    /** Color theme, per device (a ThemeScheme name); defaults to TEAL. */
    val themeScheme: Flow<String> = dataStore.data.map { it[KEY_THEME] ?: "TEAL" }

    suspend fun setThemeScheme(v: String) {
        dataStore.edit { it[KEY_THEME] = v }
    }

    /** Background, per device (a BackgroundScheme name; v0.509); defaults to
     *  CLASSIC, the original look. */
    val backgroundScheme: Flow<String> = dataStore.data.map { it[KEY_BACKGROUND] ?: "CLASSIC" }

    suspend fun setBackgroundScheme(v: String) {
        dataStore.edit { it[KEY_BACKGROUND] = v }
    }

    /** Nav rail expanded (labels) or collapsed (icons only), per device. Was
     *  session-only and reset to collapsed on every relaunch. */
    val navExpanded: Flow<Boolean> = dataStore.data.map { it[KEY_NAV_EXPANDED] ?: false }

    suspend fun setNavExpanded(on: Boolean) {
        dataStore.edit { it[KEY_NAV_EXPANDED] = on }
    }

    /** Light or dark, per device: "SYSTEM" follows the phone, "LIGHT", "DARK".
     *  Replaces the old on/off switch, which still decides it for anyone who
     *  set it: on reads as DARK, off as LIGHT. Never set → SYSTEM. */
    val themeMode: Flow<String> = dataStore.data.map {
        it[KEY_THEME_MODE] ?: when (it[KEY_DARK]) {
            true -> "DARK"
            false -> "LIGHT"
            null -> "SYSTEM"
        }
    }

    suspend fun currentThemeMode(): String = themeMode.first()

    suspend fun setThemeMode(v: String) {
        dataStore.edit { it[KEY_THEME_MODE] = v }
    }

    suspend fun currentThemeScheme(): String = themeScheme.first()

    /** Home-screen widget event style: "SOLID" (filled boxes) or "BAR", shown
     *  as Accent (a color bar beside the text; tasks outlined). Per device. */
    val widgetStyle: Flow<String> = dataStore.data.map { it[KEY_WIDGET_STYLE] ?: "SOLID" }

    suspend fun setWidgetStyle(v: String) {
        dataStore.edit { it[KEY_WIDGET_STYLE] = v }
    }

    /** The widget's light/dark: "APP" (same as the app), or its own
     *  "SYSTEM", "LIGHT" or "DARK" — so the app can stay light while the
     *  widget follows the phone, or the other way round. */
    val widgetTheme: Flow<String> = dataStore.data.map { it[KEY_WIDGET_THEME] ?: "APP" }

    suspend fun setWidgetTheme(v: String) {
        dataStore.edit { it[KEY_WIDGET_THEME] = v }
    }

    /** The workout timer's look (v0.430): DARK (default), LIGHT, or APP
     *  (follows the app's light or dark mode). */
    val timerTheme: Flow<String> = dataStore.data.map { it[KEY_TIMER_THEME] ?: "DARK" }

    suspend fun setTimerTheme(v: String) {
        dataStore.edit { it[KEY_TIMER_THEME] = v }
    }

    /** The timer's digits (v0.438): STANDARD, CONDENSED, MONO or SERIF. */
    val timerFont: Flow<String> = dataStore.data.map { it[KEY_TIMER_FONT] ?: "STANDARD" }
    suspend fun setTimerFont(v: String) {
        dataStore.edit { it[KEY_TIMER_FONT] = v }
    }

    /** The timer's digit colour (v0.438): PLAIN (the theme's text), ACCENT,
     *  AMBER, GREEN, RED or BLUE. */
    val timerColor: Flow<String> = dataStore.data.map { it[KEY_TIMER_COLOR] ?: "PLAIN" }
    suspend fun setTimerColor(v: String) {
        dataStore.edit { it[KEY_TIMER_COLOR] = v }
    }

    /** A running timer when you leave the app (v0.438): BOTH (a notification
     *  and a floating window), NOTIFY, FLOAT or OFF. */
    val timerAway: Flow<String> = dataStore.data.map { it[KEY_TIMER_AWAY] ?: "BOTH" }
    suspend fun setTimerAway(v: String) {
        dataStore.edit { it[KEY_TIMER_AWAY] = v }
    }

    /** The body map's heat view (v0.442): on or off, and its range
     *  (1w, 4w, 12w, 6m or all). Kept on this phone. */
    val heatOn: Flow<Boolean> = dataStore.data.map { it[KEY_HEAT_ON] ?: false }
    suspend fun setHeatOn(v: Boolean) {
        dataStore.edit { it[KEY_HEAT_ON] = v }
    }
    val heatRange: Flow<String> = dataStore.data.map { it[KEY_HEAT_RANGE] ?: "12w" }
    suspend fun setHeatRange(v: String) {
        dataStore.edit { it[KEY_HEAT_RANGE] = v }
    }

    /** Drawer sections the server says to hide for this person ("hockey",
     *  "money"), from /api/v1/nav. Kept so the drawer is right offline and on a
     *  cold start; empty until the first answer, so nothing hides by guesswork. */
    val navHidden: Flow<Set<String>> = dataStore.data.map {
        (it[KEY_NAV_HIDDEN] ?: "").split(',').map { s -> s.trim() }.filter { s -> s.isNotEmpty() }.toSet()
    }

    suspend fun setNavHidden(keys: List<String>) {
        dataStore.edit { it[KEY_NAV_HIDDEN] = keys.joinToString(",") }
    }

    /** Whose events the widget shows: "FAMILY" (everyone) or "MINE". */
    val widgetScope: Flow<String> = dataStore.data.map { it[KEY_WIDGET_SCOPE] ?: "FAMILY" }

    suspend fun setWidgetScope(v: String) {
        dataStore.edit { it[KEY_WIDGET_SCOPE] = v }
    }

    /** The widget's last feed (WidgetDto JSON), so it can draw before — or
     *  without — the network. */
    suspend fun widgetCache(): String? = dataStore.data.first()[KEY_WIDGET_CACHE]

    suspend fun setWidgetCache(json: String) {
        dataStore.edit { it[KEY_WIDGET_CACHE] = json }
    }

    /** Forget the widget's feed (0.643.6: the phone changed person or server). */
    suspend fun clearWidgetCache() {
        dataStore.edit { it.remove(KEY_WIDGET_CACHE) }
    }

    /** 24-hour (military) clock on the calendar, per device; off (12-hour) by default. */
    val militaryTime: Flow<Boolean> = dataStore.data.map { it[KEY_MILITARY] ?: false }

    /** Clock display: "SYSTEM" (follow the device), "H24" (13:00), or "H12" (1 PM). */
    val timeFormat: Flow<String> = dataStore.data.map { it[KEY_TIME_FMT] ?: "SYSTEM" }

    suspend fun setTimeFormat(v: String) {
        dataStore.edit { it[KEY_TIME_FMT] = v }
    }

    /** Whether the one-time "no due dates for recurring tasks" notice was shown. */
    val seenRecurNoDue: Flow<Boolean> = dataStore.data.map { it[KEY_SEEN_RECUR_NODUE] ?: false }

    suspend fun setSeenRecurNoDue() {
        dataStore.edit { it[KEY_SEEN_RECUR_NODUE] = true }
    }

    suspend fun setMilitaryTime(on: Boolean) {
        dataStore.edit { it[KEY_MILITARY] = on }
    }

    /** Per-event-type default reminders (minutes; -1 = none) for new events. */
    val reminderDefaults: Flow<Map<String, Int>> =
        dataStore.data.map { decodeReminderDefaults(it[KEY_REM_DEFAULTS]) }

    suspend fun setReminderDefault(kind: String, minutes: Int) {
        dataStore.edit { prefs ->
            val m = decodeReminderDefaults(prefs[KEY_REM_DEFAULTS]).toMutableMap()
            m[kind] = minutes
            prefs[KEY_REM_DEFAULTS] = m.entries.joinToString(",") { "${it.key}=${it.value}" }
        }
    }

    /** Last-known reading-goals reminder lead (days); -1 = never loaded. Persisted
     *  so an offline load shows the real value instead of defaulting to "Off". */
    val readingReminderLead: Flow<Int> =
        dataStore.data.map { it[KEY_READING_LEAD] ?: -1 }

    suspend fun setReadingReminderLead(days: Int) {
        dataStore.edit { it[KEY_READING_LEAD] = days }
    }

    private fun decodeReminderDefaults(raw: String?): Map<String, Int> =
        raw?.split(",")?.mapNotNull { part ->
            val kv = part.split("=")
            val v = kv.getOrNull(1)?.toIntOrNull()
            if (kv.size == 2 && v != null) kv[0] to v else null
        }?.toMap() ?: emptyMap()

    /** The last custom (non-palette) color picked in the profile, per device, so
     *  it can be re-offered as a swatch. */
    val lastCustomColor: Flow<String?> = dataStore.data.map { it[KEY_LAST_COLOR] }

    suspend fun setLastCustomColor(hex: String) {
        dataStore.edit { it[KEY_LAST_COLOR] = hex }
    }

    /** Per-device calendar notification preferences (JSON). All off by default. */
    val notifPrefs: Flow<com.kairos.app.data.notifications.NotifPrefs> =
        dataStore.data.map { com.kairos.app.data.notifications.NotifPrefs.decode(it[KEY_NOTIF]) }

    suspend fun currentNotifPrefs(): com.kairos.app.data.notifications.NotifPrefs =
        notifPrefs.first()

    suspend fun setNotifPrefs(p: com.kairos.app.data.notifications.NotifPrefs) {
        dataStore.edit { it[KEY_NOTIF] = com.kairos.app.data.notifications.NotifPrefs.encode(p) }
    }

    /** Request codes of the alarms currently scheduled, so stale ones can be
     *  cancelled when events change. Stored as a comma-separated list. */
    suspend fun currentScheduledCodes(): Set<Int> =
        (dataStore.data.first()[KEY_CODES] ?: "")
            .split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()

    suspend fun setScheduledCodes(codes: Set<Int>) {
        dataStore.edit { it[KEY_CODES] = codes.joinToString(",") }
    }

    /** Codes already delivered (alarm fired, or caught up after a missed one),
     *  so missed-notification catch-up never posts the same reminder twice. */
    suspend fun currentDeliveredCodes(): Set<Int> =
        (dataStore.data.first()[KEY_DELIVERED] ?: "")
            .split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()

    suspend fun setDeliveredCodes(codes: Set<Int>) {
        dataStore.edit { it[KEY_DELIVERED] = codes.joinToString(",") }
    }

    suspend fun addDeliveredCode(code: Int) {
        dataStore.edit { p ->
            val cur = (p[KEY_DELIVERED] ?: "")
                .split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
            p[KEY_DELIVERED] = (cur + code).joinToString(",")
        }
    }

    /** The app tour (v0.513): the last tour version this person has seen on this
     *  phone (0 = never), and whether they want tips for new features. */
    suspend fun tourSeen(personId: String): Int = dataStore.data.first()[intPreferencesKey("tour_seen_$personId")] ?: 0

    suspend fun setTourSeen(personId: String, version: Int) {
        dataStore.edit { it[intPreferencesKey("tour_seen_$personId")] = version }
    }

    /** A tour in progress (v0.518): "full:<stop id>" or "new:<stop id>", so a
     *  closed app picks it up where it was. Null when none is running. */
    suspend fun tourAt(personId: String): String? = dataStore.data.first()[stringPreferencesKey("tour_at_$personId")]

    suspend fun setTourAt(personId: String, at: String?) {
        dataStore.edit {
            if (at == null) it.remove(stringPreferencesKey("tour_at_$personId"))
            else it[stringPreferencesKey("tour_at_$personId")] = at
        }
    }

    fun tourTips(personId: String): Flow<Boolean> = dataStore.data.map { it[booleanPreferencesKey("tour_tips_$personId")] ?: true }

    suspend fun setTourTips(personId: String, on: Boolean) {
        dataStore.edit { it[booleanPreferencesKey("tour_tips_$personId")] = on }
    }

    suspend fun lastUpdateNotified(): Int = dataStore.data.first()[KEY_LAST_UPDATE_NOTIFIED] ?: 0

    suspend fun setLastUpdateNotified(code: Int) {
        dataStore.edit { it[KEY_LAST_UPDATE_NOTIFIED] = code }
    }

    suspend fun enrollLossReason(): String? = dataStore.data.first()[KEY_ENROLL_LOSS]

    suspend fun setEnrollLossReason(v: String) {
        dataStore.edit { it[KEY_ENROLL_LOSS] = v }
    }

    suspend fun uiBreadcrumbs(): String? = dataStore.data.first()[KEY_UI_BREADCRUMBS]

    suspend fun setUiBreadcrumbs(v: String) {
        dataStore.edit { it[KEY_UI_BREADCRUMBS] = v }
    }

    private companion object {
        val KEY_BASE_URL = stringPreferencesKey("base_url")
        val KEY_LOCKED_PERSON = stringPreferencesKey("locked_person_json")
        val KEY_CACHED_PERSON = stringPreferencesKey("cached_person_json")
        val KEY_CAL_DEFAULT_VIEW = stringPreferencesKey("cal_default_view")
        val KEY_CAL_LAST_VIEW = stringPreferencesKey("cal_last_view")
        val KEY_THEME = stringPreferencesKey("theme_scheme")
        val KEY_BACKGROUND = stringPreferencesKey("background_scheme")
        val KEY_DARK = booleanPreferencesKey("dark_mode")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_WIDGET_STYLE = stringPreferencesKey("widget_style")
        val KEY_WIDGET_SCOPE = stringPreferencesKey("widget_scope")
        val KEY_WIDGET_THEME = stringPreferencesKey("widget_theme")
        val KEY_TIMER_THEME = stringPreferencesKey("timer_theme")
        val KEY_TIMER_FONT = stringPreferencesKey("timer_font")
        val KEY_TIMER_COLOR = stringPreferencesKey("timer_color")
        val KEY_TIMER_AWAY = stringPreferencesKey("timer_away")
        val KEY_HEAT_ON = booleanPreferencesKey("heat_on")
        val KEY_HEAT_RANGE = stringPreferencesKey("heat_range")
        val KEY_WIDGET_CACHE = stringPreferencesKey("widget_cache")
        val KEY_NAV_EXPANDED = booleanPreferencesKey("nav_expanded")
        val KEY_NAV_HIDDEN = stringPreferencesKey("nav_hidden")
        val KEY_MILITARY = booleanPreferencesKey("military_time")
        val KEY_TIME_FMT = stringPreferencesKey("time_format")
        val KEY_SEEN_RECUR_NODUE = booleanPreferencesKey("seen_recur_nodue")
        val KEY_LAST_COLOR = stringPreferencesKey("profile.lastCustomColor")
        val KEY_LAST_UPDATE_NOTIFIED = intPreferencesKey("last_update_notified_code")
        val KEY_ENROLL_LOSS = stringPreferencesKey("enroll_loss_reason")
        val KEY_UI_BREADCRUMBS = stringPreferencesKey("ui_breadcrumbs")
        val KEY_NOTIF = stringPreferencesKey("notif.prefs")
        val KEY_CODES = stringPreferencesKey("notif.scheduledCodes")
        val KEY_DELIVERED = stringPreferencesKey("notif.deliveredCodes")
        val KEY_REM_DEFAULTS = stringPreferencesKey("reminder_defaults")
        val KEY_READING_LEAD = intPreferencesKey("reading_reminder_lead")
    }
}
