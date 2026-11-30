package com.kairos.app.ui.places

import android.annotation.SuppressLint
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.MutableContextWrapper
import android.content.res.Configuration
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * The Family map page, kept loaded while the app is open (0.602): leaving
 * Family map and coming back shows it straight away instead of asking for a
 * link, loading the page, Google Maps and everyone's location again.
 *
 * One WebView for the app. While Family map isn't on screen it's paused
 * (`onPause` + `pauseTimers`), so the page reads as hidden and stops asking
 * for updates — phones aren't woken for a map nobody is looking at. Coming
 * back resumes it, and the page refreshes straight away (visibilitychange).
 * Built on a [MutableContextWrapper] so it holds the Activity only while
 * shown. Dropped when someone else signs in, after [MAX_AGE_MS], and 10
 * minutes after the app leaves the screen: Share my location keeps the app
 * running, so Android would never take that memory back by itself.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
internal class PlacesWeb private constructor(context: Context, val owner: String) {
    private val wrapper = MutableContextWrapper(context)
    private var gone = false
    val edge = MapEdge()

    /** Hooks for the screen that's showing it; reset when it goes. */
    var onOpenDrawer: () -> Unit = {}
    var onFind: (String) -> Unit = {}
    var onCanGoBack: (Boolean) -> Unit = {}
    var onBlocked: () -> Unit = {}
    var onExpired: (String) -> Unit = {}
    var onOutside: (Uri) -> Unit = {}

    /** A page was loaded (when), so coming back needs no new link. */
    var loadedAt: Long = 0L
    var renewals: Int = 0
    var origin: String? = null

    val view: WebView = WebView(wrapper).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.setSupportZoom(false)
        // The page is a fixed frame (0.599): no stretch or glow when a
        // swipe at an edge reaches the end, which dragged the whole page
        // (map and all) up the screen on Android 12+.
        overScrollMode = android.view.View.OVER_SCROLL_NEVER
        isVerticalScrollBarEnabled = false
        CookieManager.getInstance().setAcceptCookie(true)
        // Every touch on the page belongs to the page (panning the map,
        // scrolling the list). Without this the menu's swipe-to-open took
        // over any sideways drift and cancelled the page's gesture. The
        // menu still opens from the logo or by swiping the top bar — and
        // (v0.572) by a rightward swipe below the map, which the page
        // reports through `KairosPlaces.mapBottom`. v0.584: anywhere off
        // the map (`mapBand`), so pages with no map swipe everywhere.
        addJavascriptInterface(edge, "KairosPlaces")
        // The SOS card's Find (0.601): open the finder for that person.
        edge.onFind = { id -> post { onFind(id) } }
        var downX = 0f
        var downY = 0f
        var offMap = false
        var fired = false
        setOnTouchListener { v, event ->
            val density = v.resources.displayMetrics.density
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    downX = event.x
                    downY = event.y
                    offMap = edge.swipeAt(event.y / density)
                    fired = false
                }
                android.view.MotionEvent.ACTION_MOVE -> if (offMap && !fired) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (dx > 56 * density && dx > 2 * kotlin.math.abs(dy)) {
                        fired = true
                        v.post { onOpenDrawer() }
                    }
                }
            }
            false
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                val o = origin
                val same = o != null && url.toString().startsWith(o) && (url.path ?: "").startsWith("/places/embed")
                if (same) return false
                if (request.isRedirect || !request.hasGesture()) {
                    // Sent somewhere else without a tap (a sign-in portal in
                    // front of the server, a wrong address): stay here and say so.
                    crumb("redirected to ${url.host}${url.path ?: ""}")
                    onBlocked()
                    return true
                }
                crumb("open outside ${url.host}")
                onOutside(url)
                return true
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
                // The page's session expired (or the server restarted): get a
                // fresh link for the page that was open, a few times at most.
                if (request.isForMainFrame) crumb("http ${errorResponse.statusCode} ${request.url.path}")
                if (request.isForMainFrame && errorResponse.statusCode == 401 && renewals < 3) {
                    renewals += 1
                    val path = request.url.path?.takeIf { it.startsWith("/places/embed") && it != "/places/embed/start" }
                    onExpired(path ?: "/places/embed")
                }
            }

            override fun onPageFinished(view: WebView, url: String?) {
                crumb("page ${Uri.parse(url ?: "").path}")
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                if (request.isForMainFrame) crumb("load error ${error.errorCode} ${request.url.host}")
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                onCanGoBack(view.canGoBack())
            }
        }
    }

    /** Fresh enough to show again without a new link. */
    fun warm(now: Long = System.currentTimeMillis()): Boolean = loadedAt > 0 && now - loadedAt < MAX_AGE_MS

    /** On screen: the Activity is its context again, and the page runs. */
    fun attach(activity: Context) {
        if (gone) return
        wrapper.baseContext = activity
        renewals = 0
        view.onResume()
        view.resumeTimers()
    }

    /** Off screen: paused, out of its old parent, holding only the app. */
    fun detach() {
        if (gone) return
        onOpenDrawer = {}
        onFind = {}
        onCanGoBack = {}
        onBlocked = {}
        onExpired = {}
        onOutside = {}
        view.onPause()
        view.pauseTimers()
        (view.parent as? ViewGroup)?.removeView(view)
        wrapper.baseContext = wrapper.baseContext.applicationContext
    }

    private fun destroy() {
        if (gone) return
        gone = true
        (view.parent as? ViewGroup)?.removeView(view)
        view.stopLoading()
        view.destroy()
    }

    companion object {
        /** The page's own session lasts 12 hours; start afresh well before. */
        private const val MAX_AGE_MS = 6 * 60 * 60_000L
        private const val BACKGROUND_KEEP_MS = 10 * 60_000L

        private var held: PlacesWeb? = null
        private var watching = false
        private val main = Handler(Looper.getMainLooper())
        private val dropLater = Runnable { drop() }

        private fun crumb(what: String) = com.kairos.app.data.diag.Breadcrumbs.drop("places $what")

        /** The kept page for [owner] (who's signed in), or a new one. Main thread. */
        fun get(context: Context, owner: String): PlacesWeb {
            val app = context.applicationContext
            main.removeCallbacks(dropLater)
            held?.let { if (it.owner == owner) return it else it.destroy() }
            if (!watching) {
                watching = true
                app.registerComponentCallbacks(object : ComponentCallbacks2 {
                    override fun onTrimMemory(level: Int) {
                        // The app left the screen: let the page go if it
                        // doesn't come back soon; it loads again next time.
                        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                            main.removeCallbacks(dropLater)
                            main.postDelayed(dropLater, BACKGROUND_KEEP_MS)
                        }
                    }

                    override fun onConfigurationChanged(newConfig: Configuration) = Unit

                    @Deprecated("Deprecated in Java")
                    override fun onLowMemory() = drop()
                })
            }
            return PlacesWeb(context, owner).also { held = it }
        }

        /** Let the kept page go (sign out, memory). Only when it isn't showing. */
        fun drop() {
            main.post {
                val h = held ?: return@post
                if (h.view.parent != null) return@post
                held = null
                h.destroy()
            }
        }
    }
}

/**
 * Where the page's map is, in CSS px from the top (v0.572; a band v0.584).
 * The page calls `KairosPlaces.mapBand(top, bottom)` (0, 0 = no map) on load,
 * resize and scroll; a touch off the band can swipe the menu open. Older pages
 * call `mapBottom(px)`, a map from the top. Nothing reported yet: no swipe.
 * Called on the WebView's JS thread, so the values are volatile.
 */
internal class MapEdge {
    /** The SOS card's Find (0.601). */
    @Volatile var onFind: (String) -> Unit = {}

    @android.webkit.JavascriptInterface
    fun find(userId: String) {
        if (userId.isNotBlank() && userId.length < 64) onFind(userId)
    }

    @Volatile private var known: Boolean = false
    @Volatile private var topCss: Float = 0f
    @Volatile private var bottomCss: Float = 0f

    fun swipeAt(yCss: Float): Boolean = known && (bottomCss <= topCss || yCss < topCss || yCss > bottomCss)

    @android.webkit.JavascriptInterface
    fun mapBottom(px: Double) {
        topCss = 0f
        bottomCss = px.toFloat()
        known = px > 0
    }

    @android.webkit.JavascriptInterface
    fun mapBand(top: Double, bottom: Double) {
        topCss = top.toFloat()
        bottomCss = bottom.toFloat()
        known = true
    }
}
