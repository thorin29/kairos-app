package com.kairos.app.ui.places

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kairos.app.data.notifications.Notifications
import com.kairos.app.ui.common.LogoMenuButton
import com.kairos.app.ui.common.rememberContainer
import kotlinx.coroutines.launch

/**
 * Places (v0.550; server 0.762+): the web's Places pages — the live map and
 * each person's day — shown in a WebView, so the phone gets the same Google
 * map, tracks and History as the web. The app asks the server for a one-time
 * link (its device token never enters the page); the page's own session lasts
 * 12 hours and is renewed here whenever the server says it has expired.
 * Links away from Places (Google Maps, directions) open in the phone's apps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(onOpenDrawer: () -> Unit, onFind: (String) -> Unit = {}) {
    val container = rememberContainer()
    val context = LocalContext.current
    val findRef = remember { mutableStateOf<(String) -> Unit>({}) }
    val scope = rememberCoroutineScope()
    // Kept loaded between visits (0.602): see PlacesWeb.
    val session by container.sessionRepository.state.collectAsState()
    val owner = (session as? com.kairos.app.data.session.SessionState.Ready)?.person?.id ?: ""
    val web = remember(owner) { PlacesWeb.get(context, owner) }
    val webView = web.view
    // loading | ok | off | error | blocked; a page still loaded shows at once.
    var state by remember(web) { mutableStateOf(if (web.warm()) "ok" else "loading") }
    var canGoBack by remember { mutableStateOf(false) }
    var reopen by remember { mutableIntStateOf(0) }
    val origin = remember { container.sessionRepository.serverOrigin() }
    val openDrawer by androidx.compose.runtime.rememberUpdatedState(onOpenDrawer)
    fun crumb(what: String) = com.kairos.app.data.diag.Breadcrumbs.drop("places $what")

    // The page asks: notifications for arrive/leave need the phone's permission.
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("kairos_places", android.content.Context.MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !Notifications.hasPermission(context) &&
            !prefs.getBoolean("askedNotifications", false)
        ) {
            prefs.edit().putBoolean("askedNotifications", true).apply()
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun open(to: String = "/places/embed") {
        scope.launch {
            val url = runCatching { container.sessionRepository.placesWebUrl(to = to) }
            crumb(
                when {
                    url.isFailure -> "link failed: ${url.exceptionOrNull()?.javaClass?.simpleName}"
                    url.getOrNull() == null -> "off"
                    else -> "link ok to=$to"
                },
            )
            state = when {
                url.isFailure -> "error"
                url.getOrNull() == null -> "off"
                else -> {
                    webView.loadUrl(url.getOrThrow()!!)
                    web.loadedAt = System.currentTimeMillis()
                    "ok"
                }
            }
        }
    }

    // Back to a page that's still loaded: show it; it refreshes itself.
    LaunchedEffect(web, reopen) {
        if (reopen == 0 && web.warm()) {
            state = "ok"
            canGoBack = webView.canGoBack()
        } else {
            open()
        }
    }

    DisposableEffect(web) {
        web.origin = origin
        web.onOpenDrawer = { openDrawer() }
        web.onFind = { id -> findRef.value(id) }
        web.onCanGoBack = { canGoBack = it }
        web.onBlocked = {
            web.loadedAt = 0L
            state = "blocked"
        }
        web.onExpired = { path -> open(to = path) }
        web.onOutside = { url ->
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.toString())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        web.attach(context)
        onDispose { web.detach() }
    }

    BackHandler(enabled = canGoBack) { webView.goBack() }
    findRef.value = onFind
    var sosOpen by remember { mutableStateOf(false) }
    val sosState by com.kairos.app.data.share.Sos.state.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text("Family map") },
                navigationIcon = { LogoMenuButton(onClick = onOpenDrawer) },
                // SOS (0.601): off the map, the same place every time; tapping
                // only opens Get help, where it has to be held.
                actions = {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { sosOpen = true },
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, androidx.compose.ui.graphics.Color(0xFFB91C1C)),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.padding(end = 8.dp).height(32.dp),
                    ) {
                        Text(
                            if (sosState != null) "SOS on" else "SOS",
                            color = androidx.compose.ui.graphics.Color(0xFFB91C1C),
                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                        )
                    }
                },
            )
        },
    ) { inner ->
        if (sosOpen) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { sosOpen = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            ) {
                androidx.compose.material3.Surface(Modifier.fillMaxSize()) { SosFlow(onClose = { sosOpen = false }) }
            }
        }
        Box(Modifier.padding(inner).fillMaxSize()) {
            AndroidView(
                factory = {
                    // Still in the last screen's frame if Compose hasn't let go yet.
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView
                },
                modifier = Modifier.fillMaxSize(),
            )
            when (state) {
                "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                "off" -> Message(text = "Family map isn’t set up yet.", onRetry = { reopen += 1 })
                "error" -> Message(text = "Couldn’t open Family map.", onRetry = { reopen += 1 })
                "blocked" -> Message(
                    text = "Family map was sent to another page instead of opening here.",
                    onRetry = { reopen += 1 },
                )
            }
        }
    }
}

@Composable
private fun Message(text: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = text, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text("Try again") }
    }
}
