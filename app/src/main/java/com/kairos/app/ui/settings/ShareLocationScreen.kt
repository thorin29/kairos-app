package com.kairos.app.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kairos.app.data.share.ShareActivity
import com.kairos.app.data.share.ShareLocation
import com.kairos.app.data.share.ShareMode
import com.kairos.app.ui.nav.KairosIcons
import kotlinx.coroutines.delay

private val Green = Color(0xFF15803D)
private val Amber = Color(0xFFB45309)

/**
 * Settings → Share my location (v0.594): the checklist Android needs (all the
 * time location, no battery limits, notifications, physical activity), the
 * switch once it's all set, and what the phone is doing right now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareLocationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val status by ShareLocation.status.collectAsState()
    var checks by remember { mutableStateOf(ShareLocation.checks(context)) }
    var dndOk by remember { mutableStateOf(dndAllowed(context)) }
    var tileAdded by remember { mutableStateOf(context.getSharedPreferences("sos_tile", Context.MODE_PRIVATE).getBoolean("tile", false)) }
    var on by remember { mutableStateOf(ShareLocation.enabled(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Back from an Android settings screen: look again.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                checks = ShareLocation.checks(context)
                dndOk = dndAllowed(context)
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(5_000)
        }
    }

    val refresh = { checks = ShareLocation.checks(context) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    val askOne = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Share my location") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(KairosIcons.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Share my location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = headline(on = on, ready = checks.ready, sentAt = status.lastSentAt, error = status.error, now = now),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (on && status.error == null) Green else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                    Switch(
                        checked = on,
                        enabled = on || checks.ready,
                        onCheckedChange = {
                            on = it
                            ShareLocation.setOn(context, it)
                        },
                    )
                }
            }

            if (!on || !checks.ready) {
                SettingsLabel("Before turning on", modifier = Modifier.padding(top = 8.dp))
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column {
                        CheckRow(
                            ok = checks.locationAllTime,
                            title = "Location: Allow all the time",
                            sub = if (checks.locationWhileUsing || checks.locationAllTime) "Needed to start after a restart" else "Allow location first",
                            onFix = {
                                if (!checks.locationWhileUsing) {
                                    askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                } else if (Build.VERSION.SDK_INT >= 29) {
                                    askOne.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                }
                            },
                        )
                        HorizontalDivider()
                        CheckRow(
                            ok = checks.battery,
                            title = "Battery: Unrestricted",
                            sub = "So Android doesn't stop it",
                            onFix = { openBattery(context) },
                        )
                        HorizontalDivider()
                        CheckRow(
                            ok = checks.notifications,
                            title = "Notifications",
                            sub = "Shows a quiet “Sharing location” note",
                            onFix = {
                                if (Build.VERSION.SDK_INT >= 33) askOne.launch(Manifest.permission.POST_NOTIFICATIONS) else openAppSettings(context)
                            },
                        )
                        HorizontalDivider()
                        CheckRow(
                            ok = checks.activity,
                            title = "Physical activity",
                            sub = "Steps tell walking from driving",
                            onFix = {
                                if (Build.VERSION.SDK_INT >= 29) askOne.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            },
                        )
                    }
                }
                Text(
                    "If a button does nothing, allow it in Android Settings → Apps → Kairos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            // SOS (0.601): alerts that ring through Do Not Disturb, and the tile.
            SettingsLabel("SOS", modifier = Modifier.padding(top = 8.dp))
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column {
                    CheckRow(
                        ok = dndOk,
                        title = "SOS alerts ring through Do Not Disturb",
                        sub = "So you hear when someone needs help",
                        onFix = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                        },
                    )
                    if (Build.VERSION.SDK_INT >= 33) {
                        HorizontalDivider()
                        CheckRow(
                            ok = tileAdded,
                            title = "SOS in Quick Settings",
                            sub = "Swipe down from the top to reach it fast",
                            onFix = { addSosTile(context) { tileAdded = it } },
                        )
                    }
                }
            }

            if (on) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column {
                        StatusRow(
                            label = "Right now",
                            value = rightNow(activity = status.activity, spm = status.stepsPerMin, mph = status.mph, mode = status.mode, quietZone = status.quietZone, live = status.live),
                        )
                        HorizontalDivider()
                        StatusRow(label = "Zone", value = status.quietZone ?: status.zone ?: "—")
                        HorizontalDivider()
                        StatusRow(label = "Last fix", value = status.lastFixAt?.let { ago(at = it, now = now) } ?: "Waiting for GPS")
                        HorizontalDivider()
                        StatusRow(
                            label = "Batching",
                            value = when (status.batching) {
                                true -> "Yes (${status.batchSize} per delivery)"
                                false -> "No"
                                null -> "Shows after a drive"
                            },
                        )
                        HorizontalDivider()
                        StatusRow(label = "Waiting to send", value = if (status.unsent == 1) "1 point" else "${status.unsent} points")
                    }
                }
                if (!status.hasStepSensor) {
                    Text(
                        "No step sensor on this phone: walking and driving are told by speed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                Text(
                    "GPS rests in zones and when you’re stopped. On foot outside it records every 10 sec, driving every 50 m. Points wait on the phone when there’s no signal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CheckRow(ok: Boolean, title: String, sub: String, onFix: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(22.dp)
                .background(if (ok) Green else Color.Transparent, CircleShape)
                .border(width = 2.dp, color = if (ok) Green else Amber, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (ok) Icon(KairosIcons.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!ok) FilledTonalButton(onClick = onFix) { Text("Open") }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun headline(on: Boolean, ready: Boolean, sentAt: Long?, error: String?, now: Long): String = when {
    on && error != null -> error
    on && sentAt != null -> "On · sent ${ago(at = sentAt, now = now)}"
    on -> "On · starting"
    ready -> "Off"
    else -> "Family map, from this phone"
}

private fun rightNow(activity: ShareActivity, spm: Int, mph: Int?, mode: ShareMode, quietZone: String?, live: Boolean): String {
    val base = rightNowBase(activity = activity, spm = spm, mph = mph, mode = mode, quietZone = quietZone)
    return if (live) "Live · $base" else base
}

private fun rightNowBase(activity: ShareActivity, spm: Int, mph: Int?, mode: ShareMode, quietZone: String?): String {
    if (mode == ShareMode.QUIET) return listOfNotNull(quietZone?.let { "At $it" } ?: "In a zone", mode.label).joinToString(" · ")
    if (mode == ShareMode.CHECK) return "Checking where you are"
    if (mode == ShareMode.STOPPED) return "Stopped · ${mode.label}"
    val why = when (activity) {
        ShareActivity.WALKING, ShareActivity.RUNNING -> "$spm steps/min"
        ShareActivity.DRIVING, ShareActivity.RIDING -> mph?.let { "$it mph" }
        ShareActivity.STILL -> null
    }
    return listOfNotNull(activity.label, why, mode.label).joinToString(" · ")
}

private fun ago(at: Long, now: Long): String {
    val s = ((now - at) / 1000).coerceAtLeast(0)
    return when {
        s < 60 -> "$s sec ago"
        s < 3600 -> "${s / 60} min ago"
        else -> "${s / 3600} h ago"
    }
}

@SuppressLint("BatteryLife")
private fun openBattery(context: Context) {
    val ask = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    runCatching { context.startActivity(ask) }.onFailure { openAppSettings(context) }
}

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
    }
}

private fun dndAllowed(context: Context): Boolean =
    context.getSystemService(android.app.NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true

/** Ask Android to add the SOS tile to Quick Settings (Android 13+). */
private fun addSosTile(context: Context, done: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < 33) return
    val sbm = context.getSystemService(android.app.StatusBarManager::class.java) ?: return
    runCatching {
        sbm.requestAddTileService(
            android.content.ComponentName(context, com.kairos.app.ui.places.SosTileService::class.java),
            "SOS",
            android.graphics.drawable.Icon.createWithResource(context, com.kairos.app.R.drawable.ic_notification),
            context.mainExecutor,
        ) { result ->
            val ok = result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
            if (ok) context.getSharedPreferences("sos_tile", Context.MODE_PRIVATE).edit().putBoolean("tile", true).apply()
            done(ok)
        }
    }
}
