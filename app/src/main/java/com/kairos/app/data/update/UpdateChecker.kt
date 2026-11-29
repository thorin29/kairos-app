package com.kairos.app.data.update

import android.content.Context
import com.kairos.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A newer release the app could update to (only set when it beats the installed build). */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
)

/**
 * Checks GitHub Releases for a newer build (0.593: no GitHub API).
 *
 * Every release carries `latest.json` — { versionCode, versionName, notes,
 * apkUrl } — and GitHub serves the newest release's copy at a fixed download
 * address. That's a plain file download: it doesn't use the API, so it isn't
 * held to the API's 60 checks an hour per address, which a whole household
 * on one connection used to run into (a refused check looked like "no
 * update"). Nothing here opens a browser, and no token is sent.
 *
 * A failed check says why ([error]) and keeps the last known answer.
 * Downloading and installing is a separate step.
 */
class UpdateChecker(context: Context) {
    private val prefs = context.getSharedPreferences("kairos_update", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    private val _available = MutableStateFlow<UpdateInfo?>(null)
    /** Non-null when a release newer than the installed build is available. */
    val available: StateFlow<UpdateInfo?> = _available

    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking

    private val _error = MutableStateFlow<String?>(null)
    /** Why the last check failed, or null when it worked (0.593). */
    val error: StateFlow<String?> = _error

    /** The installed build, for display next to the available one. */
    val installedName: String get() = BuildConfig.VERSION_NAME
    val installedCode: Int get() = BuildConfig.VERSION_CODE
    val installedDate: String get() = BuildConfig.BUILD_DATE

    /** Has it been at least [everyMs] since the last check (from anywhere)? */
    fun dueFor(everyMs: Long): Boolean =
        System.currentTimeMillis() - prefs.getLong(KEY_LAST, 0L) >= everyMs

    suspend fun check() = withContext(Dispatchers.IO) {
        _checking.value = true
        prefs.edit().putLong(KEY_LAST, System.currentTimeMillis()).apply()
        try {
            val req = Request.Builder()
                .url(LATEST_URL)
                .header("User-Agent", "Kairos-App")
                .header("Cache-Control", "no-cache")
                .build()
            val latest = client.newCall(req).execute().use { resp ->
                when {
                    resp.code == 404 -> throw CheckFailed("No release with an update file was found on GitHub.")
                    !resp.isSuccessful -> throw CheckFailed("GitHub answered HTTP ${resp.code}. Try again later.")
                }
                val body = resp.body?.string() ?: throw CheckFailed("GitHub sent an empty update file.")
                runCatching { json.decodeFromString<LatestJson>(body) }
                    .getOrElse { throw CheckFailed("The update file on GitHub couldn't be read.") }
            }
            if (latest.versionCode <= 0 || latest.versionName.isBlank()) throw CheckFailed("The update file on GitHub is missing its version.")
            _available.value = if (latest.versionCode > BuildConfig.VERSION_CODE) {
                UpdateInfo(
                    versionCode = latest.versionCode,
                    versionName = latest.versionName,
                    notes = latest.notes,
                    // Releases before 0.593 had no apkUrl: their APK sits at a
                    // name the release workflow always used.
                    apkUrl = latest.apkUrl.ifBlank {
                        "https://github.com/$REPO/releases/download/v${latest.versionName}/kairos-${latest.versionName}.apk"
                    },
                )
            } else {
                null
            }
            _error.value = null
        } catch (e: CheckFailed) {
            _error.value = e.message
        } catch (_: java.net.UnknownHostException) {
            _error.value = "Couldn't reach GitHub. Check the connection and try again."
        } catch (_: java.io.InterruptedIOException) {
            _error.value = "GitHub took too long to answer. Try again."
        } catch (e: IOException) {
            _error.value = "Couldn't check for updates (${e.message ?: "network error"})."
        } finally {
            _checking.value = false
        }
    }

    private class CheckFailed(message: String) : IOException(message)

    private companion object {
        const val REPO = "thorin29/kairos-app"
        /** The newest release's latest.json, as a plain download (not the API). */
        const val LATEST_URL = "https://github.com/$REPO/releases/latest/download/latest.json"
        const val KEY_LAST = "last_check_ms"
    }
}

@Serializable
private data class LatestJson(
    val versionCode: Int = 0,
    val versionName: String = "",
    val notes: String = "",
    val apkUrl: String = "",
)
