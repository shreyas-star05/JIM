package com.shreyas.jim.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shreyas.jim.JimApp
import com.shreyas.jim.MainActivity
import com.shreyas.jim.R
import com.shreyas.jim.core.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Runs while a workout is open: keeps the workout clock in the notification shade and fires the
 * rest-over alert on time, even with the screen off. The alert is an ordinary notification, so
 * Galaxy Wearable mirrors it to the watch and it buzzes your wrist.
 */
class WorkoutService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loop: Job? = null
    private var shownKey: String? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        running = true
        val n = ongoing()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ONGOING_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ONGOING_ID, n)
            }
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            running = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (loop?.isActive != true) loop = scope.launch { tick() }
        return START_STICKY
    }

    private suspend fun tick() {
        val store = (application as JimApp).store
        val controller = (application as JimApp).controller
        while (scope.isActive) {
            val w = store.value.active
            if (w == null) {
                stopNow()
                return
            }
            val rest = w.rest
            val now = System.currentTimeMillis()
            if (rest != null && now >= rest.endsAt) {
                controller.restEnded(rest.id, rest.endsAt)
                alert(rest.label)
                releaseWakeLock()
            } else if (rest != null) {
                holdWakeLock(rest.endsAt - now + 15_000)
            }
            val key = "${w.id}|${w.name}|${rest?.id}|${rest?.endsAt}|${Session.doneSets(w)}"
            if (key != shownKey) {
                shownKey = key
                NotificationManagerCompat.from(this).let { nm ->
                    if (nm.areNotificationsEnabled()) {
                        try {
                            nm.notify(ONGOING_ID, ongoing())
                        } catch (e: SecurityException) {
                            Log.w(TAG, "notify", e)
                        }
                    }
                }
            }
            delay(if (rest != null && rest.endsAt - now < 3_000) 250 else 1_000)
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(MainActivity.EXTRA_OPEN_WORKOUT, true),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun ongoing(): Notification {
        val w = (application as JimApp).store.value.active
        val rest = w?.rest
        val b = NotificationCompat.Builder(this, CHANNEL_WORKOUT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(openApp())
            .setUsesChronometer(true)
        if (w == null) {
            b.setContentTitle("JIM").setContentText("Workout")
        } else if (rest != null) {
            b.setContentTitle("Rest")
                .setContentText(rest.label)
                .setWhen(rest.endsAt)
                .setChronometerCountDown(true)
        } else {
            b.setContentTitle(w.name)
                .setContentText("${Session.doneSets(w)} sets done")
                .setWhen(w.startedAt)
                .setChronometerCountDown(false)
        }
        return b.build()
    }

    private fun alert(label: String) {
        val nm = NotificationManagerCompat.from(this)
        if (nm.areNotificationsEnabled()) {
            val n = NotificationCompat.Builder(this, CHANNEL_REST)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Rest over. Go!")
                .setContentText(label)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setTimeoutAfter(45_000)
                .setContentIntent(openApp())
                .setVibrate(longArrayOf(0, 350, 150, 350))
                .build()
            try {
                nm.notify(REST_ID, n)
                return
            } catch (e: SecurityException) {
                Log.w(TAG, "rest notify", e)
            }
        }
        // Notifications are off: at least buzz the phone.
        try {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1))
        } catch (e: Exception) {
            Log.w(TAG, "vibrate", e)
        }
    }

    private fun holdWakeLock(ms: Long) {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "JIM:rest").apply {
            setReferenceCounted(false)
            acquire(ms.coerceIn(5_000, 20 * 60_000L))
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (e: Exception) {
            Log.w(TAG, "release", e)
        }
        wakeLock = null
    }

    private fun stopNow() {
        releaseWakeLock()
        running = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "JimService"
        const val CHANNEL_WORKOUT = "workout"
        const val CHANNEL_REST = "rest"
        private const val ONGOING_ID = 1
        private const val REST_ID = 2

        @Volatile
        var running = false
            private set

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_WORKOUT, "Workout in progress", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "The workout clock and rest countdown"
                    setShowBadge(false)
                },
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_REST, "Rest over", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Buzzes your phone and Galaxy Watch when it's time for the next set"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 350, 150, 350)
                },
            )
        }

        fun ensureRunning(context: Context) {
            if (running) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "could not start", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WorkoutService::class.java))
            running = false
            NotificationManagerCompat.from(context).cancel(REST_ID)
        }
    }
}
