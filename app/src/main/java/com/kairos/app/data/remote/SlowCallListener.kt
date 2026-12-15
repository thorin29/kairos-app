package com.kairos.app.data.remote

import com.kairos.app.data.diag.Breadcrumbs
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Response
import java.io.IOException

/**
 * Slow server calls, as breadcrumbs (0.640), so a bug report shows where the
 * time went: "slow POST /api/v1/books/update 8.4 s · waited 6.1 s · server
 * 2.2 s". Waited is from the call starting to it getting a connection
 * (queued behind other calls, or connecting). 0.643.1: server is the
 * server's own time from its `Server-Timing` header (server 0.876.3+), and
 * network the rest of the wait for the answer — a weak signal used to read
 * as a slow server. Without the header it's "answer" (send to reply, both
 * together). Failures past the threshold are noted too. Nothing under
 * [SLOW_MS] is recorded.
 */
class SlowCallListener private constructor() : EventListener() {
    private var start = 0L
    private var gotConnection = 0L
    private var sent = 0L
    private var answered = 0L
    private var serverMs: Long? = null

    override fun callStart(call: Call) {
        start = System.nanoTime()
    }

    override fun connectionAcquired(call: Call, connection: Connection) {
        if (gotConnection == 0L) gotConnection = System.nanoTime()
    }

    override fun requestHeadersStart(call: Call) {
        sent = System.nanoTime()
    }

    override fun responseHeadersEnd(call: Call, response: Response) {
        answered = System.nanoTime()
        serverMs = serverTimingMs(response.header("Server-Timing"))
    }

    override fun callEnd(call: Call) = note(call, null)

    override fun callFailed(call: Call, ioe: IOException) = note(call, ioe)

    private fun note(call: Call, failure: IOException?) {
        if (start == 0L) return
        val total = ms(start, System.nanoTime())
        if (total < SLOW_MS) return
        val parts = mutableListOf("${secs(total)}")
        if (gotConnection > 0L) parts += "waited ${secs(ms(start, gotConnection))}"
        if (sent > 0L && answered > 0L) {
            val reply = ms(sent, answered)
            val own = serverMs
            if (own != null) {
                parts += "server ${secs(own)}"
                parts += "network ${secs((reply - own).coerceAtLeast(0L))}"
            } else {
                parts += "answer ${secs(reply)}"
            }
        }
        failure?.let { parts += "failed: ${it.javaClass.simpleName}" }
        val req = call.request()
        Breadcrumbs.drop("slow ${req.method} ${req.url.encodedPath} ${parts.joinToString(" · ")}")
    }

    private fun ms(from: Long, to: Long): Long = (to - from) / 1_000_000

    private fun secs(ms: Long): String = String.format(java.util.Locale.US, "%.1f s", ms / 1000.0)

    companion object {
        const val SLOW_MS = 2000L

        /** "app;dur=123" → 123 (0.643.1). */
        fun serverTimingMs(header: String?): Long? =
            header?.let { Regex("dur=([0-9.]+)").find(it)?.groupValues?.get(1)?.toDoubleOrNull()?.toLong() }

        /** One listener per call, so calls running at once don't share timings. */
        val factory = EventListener.Factory { SlowCallListener() }
    }
}
