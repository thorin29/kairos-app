package com.kairos.app.ui.places

import androidx.lifecycle.repeatOnLifecycle
import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kairos.app.data.remote.dto.SosDto
import com.kairos.app.data.remote.dto.SosRequest
import com.kairos.app.ui.common.AnimatedDialog
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Red = Color(0xFFB91C1C)

/** Feet or miles, US style. */
internal fun farText(m: Double): String = if (m < 1609.344 * 0.2) "${(m * 3.28084).toInt()} ft" else String.format(java.util.Locale.US, "%.1f mi", m / 1609.344)

/** Compass degrees (0 = north) from one point to another. */
internal fun bearingTo(fromLat: Double, fromLng: Double, toLat: Double, toLng: Double): Float {
    val r = FloatArray(2)
    Location.distanceBetween(fromLat, fromLng, toLat, toLng, r)
    return (r[1] + 360f) % 360f
}

/**
 * Find someone during an SOS (v0.601): an arrow pointing at their phone and
 * how far, from this phone's compass and location and theirs (good to about
 * 30–50 ft; closer than that GPS can't tell). Directions, the alarm on their
 * phone (choose siren, flashlight, screen flash, vibrate), more time, Found.
 * Ultra-wideband (a few Pro phones) is shown as available or not.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@SuppressLint("MissingPermission")
@Composable
fun FinderScreen(userId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val container = rememberContainer()
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<SosDto?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var me by remember { mutableStateOf<Location?>(null) }
    var heading by remember { mutableFloatStateOf(0f) }
    var hasHeading by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var fx by remember { mutableStateOf(setOf("siren", "strobe", "flash", "vibrate")) }
    var confirmFound by remember { mutableStateOf(false) }
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    // Their newest spot, every 5 seconds, only while this screen is showing
    // (0.643.8): it used to keep asking with the app in the background.
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(userId, owner) {
        owner.repeatOnLifecycle(state = androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                runCatching { container.sessionRepository.sosList() }.getOrNull()?.let { list ->
                    target = list.firstOrNull { it.userId == userId }
                }
                loaded = true
                delay(5_000)
            }
        }
    }
    // This phone's spot.
    DisposableEffect(granted) {
        val lm = context.getSystemService(LocationManager::class.java)
        val l = LocationListener { me = it }
        if (granted && lm != null) {
            runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, l, Looper.getMainLooper()) }
            runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { me = it } }
        }
        onDispose { runCatching { lm?.removeUpdates(l) } }
    }
    // Which way this phone faces.
    DisposableEffect(Unit) {
        val sm = context.getSystemService(SensorManager::class.java)
        val rot = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val m = FloatArray(9)
        val o = FloatArray(3)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(m, e.values)
                SensorManager.getOrientation(m, o)
                val deg = ((Math.toDegrees(o[0].toDouble()) + 360) % 360).toFloat()
                // Smooth the wobble, the short way round.
                val d = ((deg - heading + 540) % 360) - 180
                heading = (heading + d * 0.15f + 360) % 360
                hasHeading = true
            }

            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        if (rot != null) sm.registerListener(l, rot, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(l) }
    }

    val t = target
    val here = me
    val dist = if (t?.lat != null && t.lng != null && here != null) {
        val r = FloatArray(1)
        Location.distanceBetween(here.latitude, here.longitude, t.lat, t.lng, r)
        r[0].toDouble()
    } else {
        null
    }
    val bearing = if (t?.lat != null && t.lng != null && here != null) bearingTo(here.latitude, here.longitude, t.lat, t.lng) else null
    val hasUwb = remember { context.packageManager.hasSystemFeature("android.hardware.uwb") }

    fun act(done: String, block: suspend () -> Unit) {
        scope.launch {
            msg = runCatching { block() }.fold(onSuccess = { done }, onFailure = { "Couldn't send. Try again." })
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t?.let { "Find ${it.name}" } ?: "Find") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(KairosIcons.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { inner ->
        Column(
            Modifier.padding(inner).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                !loaded -> Text("Loading…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                t == null -> Text("No SOS is open for them now.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> {
                    Text(
                        listOfNotNull(
                            t.battery?.let { "Battery $it%" },
                            t.floors?.takeIf { kotlin.math.abs(it) >= 1 }?.let { f ->
                                val n = kotlin.math.abs(Math.round(f))
                                "$n floor${if (n == 1L) "" else "s"} ${if (f > 0) "up" else "down"}"
                            },
                            t.accuracyM?.let { "their spot ±${(it * 3.28084).toInt()} ft" },
                        ).joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (!granted) {
                        Button(onClick = { ask.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) { Text("Allow location to point the way") }
                    }
                    // The arrow: their bearing less the way this phone faces.
                    Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                        val turn = if (bearing != null) bearing - (if (hasHeading) heading else 0f) else 0f
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(Red.copy(alpha = 0.08f))
                            if (bearing != null) {
                                rotate(turn) {
                                    val c = center
                                    val r = size.minDimension / 2.4f
                                    val p = Path().apply {
                                        moveTo(c.x, c.y - r)
                                        lineTo(c.x + r * 0.42f, c.y + r * 0.55f)
                                        lineTo(c.x, c.y + r * 0.28f)
                                        lineTo(c.x - r * 0.42f, c.y + r * 0.55f)
                                        close()
                                    }
                                    drawPath(p, Red)
                                }
                            } else {
                                drawCircle(Red.copy(alpha = 0.3f), radius = 10.dp.toPx(), center = Offset(size.width / 2, size.height / 2))
                            }
                        }
                    }
                    Text(dist?.let { farText(it) } ?: "Finding where you are…", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    if (dist != null && dist < 15) {
                        Text("Very close — use the alarm to find the phone.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!hasHeading) Text("No compass on this phone: the arrow points as if you face north.", style = MaterialTheme.typography.bodySmall)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = t.lat != null,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${t.lat},${t.lng}?q=${t.lat},${t.lng}")))
                                }
                            },
                        ) { Text("Directions") }
                        OutlinedButton(onClick = { confirmFound = true }) { Text("Found") }
                    }

                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Alarm on ${t.name}'s phone", fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("siren" to "Siren", "strobe" to "Flashlight", "flash" to "Screen flash", "vibrate" to "Vibrate").forEach { (k, label) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = k in fx, onCheckedChange = { on -> fx = if (on) fx + k else fx - k })
                                        Text(label)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = fx.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White),
                                    onClick = { act("Alarm sent.") { container.sessionRepository.alarm(userId = userId, effects = fx.toList(), stop = false) } },
                                ) { Text("Start alarm") }
                                OutlinedButton(onClick = { act("Alarm stopped.") { container.sessionRepository.alarm(userId = userId, effects = emptyList(), stop = true) } }) {
                                    Text("Stop")
                                }
                            }
                        }
                    }

                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (t.until == null) "Searching until found" else "More time",
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    act("Another hour added.") { container.sessionRepository.sos(SosRequest(action = "extend", userId = userId, mode = "hour")) }
                                }) { Text("Another hour") }
                                OutlinedButton(onClick = {
                                    act("Searching until found.") { container.sessionRepository.sos(SosRequest(action = "extend", userId = userId, mode = "found")) }
                                }) { Text("Until found") }
                            }
                        }
                    }

                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Ultra-wideband", fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (hasUwb) "This phone has it. Pinpointing needs their phone to have it too." else "Not available on this phone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }

    if (confirmFound) {
        AnimatedDialog(
            onDismissRequest = { confirmFound = false },
            title = "End the SOS?",
            confirmButton = {
                TextButton(onClick = {
                    confirmFound = false
                    act("Ended.") { container.sessionRepository.sos(SosRequest(action = "found", userId = userId)) }
                }) { Text("Yes, found") }
            },
            dismissButton = { TextButton(onClick = { confirmFound = false }) { Text("Not yet") } },
        ) { Text("Everyone is told, and their phone goes back to normal.") }
    }
}
