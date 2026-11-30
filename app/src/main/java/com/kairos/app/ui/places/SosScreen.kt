package com.kairos.app.ui.places

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kairos.app.data.share.Sos
import com.kairos.app.data.share.phoneLocked
import com.kairos.app.data.share.whenUnlocked
import com.kairos.app.ui.common.AnimatedDialog
import com.kairos.app.ui.theme.KairosTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Red = Color(0xFFB91C1C)

/**
 * Get help (v0.601), from the SOS in the Family map title bar or the Quick
 * Settings tile. Hold the button 3 seconds (letting go early sends nothing);
 * then a 5-second countdown with Cancel, then it's sent. Silent skips the
 * countdown, sound and screens: the phone looks like nothing happened, and
 * the family are told to text, not call. While it's on: I'm safe ends it.
 */
@Composable
fun SosFlow(onClose: () -> Unit) {
    val context = LocalContext.current
    val state by Sos.state.collectAsState()
    val active = state ?: Sos.active(context)
    var silent by remember { mutableStateOf(false) }
    var counting by remember { mutableStateOf(false) }

    when {
        // A silent SOS shows nothing over the lock screen.
        active != null && (!active.silent || !phoneLocked(context)) ->
            ActiveSos(until = active.until, startedAt = active.startedAt, onClose = onClose)
        active != null -> LaunchedEffect(Unit) { onClose() }
        counting -> Countdown(
            onDone = {
                Sos.start(context, silent = false)
                counting = false
            },
            onCancel = {
                counting = false
                onClose()
            },
        )
        else -> HoldToSend(
            silent = silent,
            onSilent = { silent = it },
            onHeld = {
                if (silent) {
                    Sos.start(context, silent = true)
                    onClose()
                } else {
                    counting = true
                }
            },
            onCancel = onClose,
        )
    }
}

@Composable
private fun HoldToSend(silent: Boolean, onSilent: (Boolean) -> Unit, onHeld: () -> Unit, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Text("Get help", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Hold for 3 seconds. Your family gets an alert and your exact location for the next hour.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HoldButton(onHeld = onHeld)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Silent", fontWeight = FontWeight.SemiBold)
                Text(
                    "No sound or screens on this phone; they're told to text, not call",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = silent, onCheckedChange = onSilent)
        }
        TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

/** Fills a ring over 3 seconds while held; letting go resets it. */
@Composable
private fun HoldButton(onHeld: () -> Unit) {
    val progress = remember { Animatable(0f) }
    var pressing by remember { mutableStateOf(false) }
    LaunchedEffect(pressing) {
        if (pressing) {
            progress.animateTo(1f, tween(durationMillis = 3_000, easing = LinearEasing))
            if (progress.value >= 1f) onHeld()
        } else {
            progress.snapTo(0f)
        }
    }
    Box(
        Modifier
            .size(190.dp)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    pressing = true
                    tryAwaitRelease()
                    pressing = false
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 9.dp.toPx()
            drawArc(Red.copy(alpha = 0.2f), 0f, 360f, false, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w))
            drawArc(
                Red,
                -90f,
                360f * progress.value,
                false,
                topLeft = Offset(w / 2, w / 2),
                size = Size(size.width - w, size.height - w),
                style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        Box(Modifier.size(150.dp).background(Red, CircleShape), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SOS", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (pressing) "Keep holding…" else "Hold", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Countdown(onDone: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var left by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            buzz(context, 80)
            delay(1_000)
            left--
        }
        buzz(context, 400)
        onDone()
    }
    Column(
        Modifier.fillMaxSize().background(Red).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("$left", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.ExtraBold)
        Text("Sending SOS to your family", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Your exact location every few seconds.", color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onCancel, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Red)) {
            Text("Cancel", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun ActiveSos(until: Long, startedAt: Long, onClose: () -> Unit) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(10_000)
        }
    }
    val mins = ((now - startedAt) / 60_000).coerceAtLeast(0)
    Column(
        Modifier.fillMaxSize().background(Red).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text("SOS sent", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Your family can see where you are. " + if (mins == 0L) "Started just now." else "Started $mins min ago.",
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Text(
            if (until == Long.MAX_VALUE) "Sharing until you're found." else "Sharing for the next ${((until - now) / 60_000).coerceAtLeast(1)} min.",
            color = Color.White.copy(alpha = 0.9f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = { confirm = true }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Red)) {
            Text("I'm safe", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        }
        TextButton(onClick = onClose) { Text("Hide", color = Color.White) }
    }
    if (confirm) {
        AnimatedDialog(
            onDismissRequest = { confirm = false },
            title = "End the SOS?",
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    // Needs the PIN or fingerprint when locked.
                    whenUnlocked(context) {
                        Sos.safe(context)
                        onClose()
                    }
                }) { Text("I'm safe") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep it on") } },
        ) { Text("Your family will be told you're safe.") }
    }
}

private fun buzz(context: android.content.Context, ms: Long) {
    val v = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }
    runCatching { v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) }
}

/** Get help from the Quick Settings tile, over the lock screen. */
class SosActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        setContent {
            KairosTheme {
                Surface(Modifier.fillMaxSize()) { SosFlow(onClose = { finish() }) }
            }
        }
    }
}

/** Quick Settings: "SOS · Kairos" opens Get help. */
class SosTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, SosActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 41150, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
