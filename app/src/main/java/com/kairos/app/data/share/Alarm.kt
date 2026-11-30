package com.kairos.app.data.share

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kairos.app.R
import kotlin.math.PI
import kotlin.math.sin

/*
 * The alarm a parent sets off on someone's phone to find it (v0.601): any of
 * a siren at full alarm volume (even on silent), the flashlight strobing, the
 * screen flashing, and vibration. Runs up to 3 minutes, or until Stop on
 * either phone.
 */
internal object Alarm {
    fun start(context: Context, effects: Set<String>) {
        val i = Intent(context, AlarmService::class.java).putExtra(AlarmService.EXTRA_FX, effects.joinToString(","))
        runCatching { ContextCompat.startForegroundService(context, i) }
    }

    fun stop(context: Context) {
        runCatching { context.stopService(Intent(context, AlarmService::class.java)) }
    }
}

class AlarmService : Service() {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var playing = false
    private var track: AudioTrack? = null
    private var oldVolume: Int? = null
    private var torchId: String? = null
    private var torchOn = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fx = intent?.getStringExtra(EXTRA_FX)?.split(",")?.map { it.trim() }?.toSet() ?: setOf("siren")
        ensureChannel(this)
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        val ok = runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, build(flash = "flash" in fx), type) }.isSuccess
        if (!ok) {
            stopSelf()
            return START_NOT_STICKY
        }
        stopEffects()
        if ("siren" in fx) siren()
        if ("strobe" in fx) strobe()
        if ("vibrate" in fx) vibrate()
        if ("flash" in fx) {
            // Straight to the flashing screen when Android allows it; the
            // full-screen notification covers the lock screen otherwise.
            runCatching {
                startActivity(Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ stopSelf() }, MAX_MS)
        if ("strobe" in fx) main.post(strobeStep)
        return START_NOT_STICKY
    }

    private fun siren() {
        val am = getSystemService(AudioManager::class.java)
        if (am != null) {
            oldVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
            runCatching { am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0) }
        }
        val rate = 22_050
        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT) * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return
        track = t
        playing = true
        t.play()
        Thread {
            // A rising and falling wail, 650–1450 Hz, 1.2 s a cycle.
            val chunk = ShortArray(rate / 20)
            var phase = 0.0
            var n = 0L
            while (playing) {
                for (i in chunk.indices) {
                    val cycle = (n % (rate * 12 / 10)).toDouble() / (rate * 12 / 10)
                    val f = 650 + 800 * (if (cycle < 0.5) cycle * 2 else (1 - cycle) * 2)
                    phase += 2 * PI * f / rate
                    chunk[i] = (sin(phase) * Short.MAX_VALUE * 0.9).toInt().toShort()
                    n++
                }
                if (runCatching { t.write(chunk, 0, chunk.size) }.isFailure) break
            }
        }.start()
    }

    private val strobeStep = object : Runnable {
        override fun run() {
            val id = torchId ?: return
            torchOn = !torchOn
            runCatching { getSystemService(CameraManager::class.java)?.setTorchMode(id, torchOn) }
            main.postDelayed(this, 180)
        }
    }

    private fun strobe() {
        val cm = getSystemService(CameraManager::class.java) ?: return
        torchId = runCatching {
            cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)

    private fun vibrate() {
        val v = vibrator() ?: return
        runCatching { v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 300), 0)) }
    }

    private fun stopEffects() {
        playing = false
        track?.let { runCatching { it.stop() }; runCatching { it.release() } }
        track = null
        oldVolume?.let { v -> runCatching { getSystemService(AudioManager::class.java)?.setStreamVolume(AudioManager.STREAM_ALARM, v, 0) } }
        oldVolume = null
        main.removeCallbacks(strobeStep)
        torchId?.let { id -> runCatching { getSystemService(CameraManager::class.java)?.setTorchMode(id, false) } }
        torchId = null
        torchOn = false
        runCatching { vibrator()?.cancel() }
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        stopEffects()
        sendBroadcast(Intent(AlarmActivity.ACTION_CLOSE).setPackage(packageName))
        super.onDestroy()
    }

    private fun build(flash: Boolean): Notification {
        val screen = PendingIntent.getActivity(
            this,
            41141,
            Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Kairos alarm")
            .setContentText("Your family is looking for this phone")
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(screen)
            .addAction(stopAction())
        if (flash) b.setFullScreenIntent(screen, true)
        return b.build()
    }

    /**
     * The notification's Stop. Android 12+ asks to unlock before it runs;
     * older phones open the alarm screen, whose Stop asks instead.
     */
    private fun stopAction(): Notification.Action {
        val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.getBroadcast(
                this,
                41140,
                Intent(this, AlarmStopReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        } else {
            PendingIntent.getActivity(
                this,
                41142,
                Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        val b = Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Stop", pi)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) b.setAuthenticationRequired(true)
        return b.build()
    }

    companion object {
        internal const val EXTRA_FX = "fx"
        private const val CHANNEL_ID = "kairos_alarm"
        private const val NOTIFICATION_ID = 4120
        private const val MAX_MS = 3 * 60_000L

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Find my phone alarm", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "When a parent sets off the alarm to find this phone."
                        setSound(null, null)
                    },
                )
            }
        }
    }
}

/** The notification's Stop (Android asks to unlock first; see stopAction). */
class AlarmStopReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Alarm.stop(context)
}

/** The flashing screen with a big Stop, over the lock screen. */
class AlarmActivity : ComponentActivity() {
    private val close = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ContextCompat.registerReceiver(this, close, android.content.IntentFilter(ACTION_CLOSE), ContextCompat.RECEIVER_NOT_EXPORTED)
        setContent {
            val t = rememberInfiniteTransition(label = "flash")
            val bg by t.animateColor(
                initialValue = Color(0xFFB91C1C),
                targetValue = Color.White,
                animationSpec = infiniteRepeatable(tween(250), RepeatMode.Reverse),
                label = "bg",
            )
            Column(
                Modifier.fillMaxSize().background(bg).padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Your family is looking for this phone", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Button(
                    onClick = {
                        // Needs the PIN or fingerprint when locked.
                        whenUnlocked(this@AlarmActivity) {
                            Alarm.stop(this@AlarmActivity)
                            finish()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                ) { Text("Stop", fontSize = 22.sp, modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)) }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(close) }
        super.onDestroy()
    }

    companion object {
        internal const val ACTION_CLOSE = "com.kairos.app.alarm.CLOSE"
    }
}
