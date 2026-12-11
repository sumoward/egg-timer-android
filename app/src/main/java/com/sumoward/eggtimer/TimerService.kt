package com.sumoward.eggtimer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class TimerService : Service() {
    private val store by lazy { TimerStore.get(this) }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wakeLock: PowerManager.WakeLock
    private val alarm by lazy { AlarmPlayback(this, handler) }
    private val checkDeadline = Runnable { updateForeground() }
    private val alarmManager by lazy { getSystemService(AlarmManager::class.java) }
    private val deadlineIntent by lazy {
        PendingIntent.getForegroundService(
            this, 0, Intent(this, TimerService::class.java).setAction(CHECK_DEADLINE),
            PendingIntent.FLAG_IMMUTABLE,
        )
    }
    private val clockChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateForeground()
        }
    }

    override fun onCreate() {
        super.onCreate()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:countdown")
        val manager = getSystemService(NotificationManager::class.java)
        ContextCompat.registerReceiver(
            this, clockChanges, IntentFilter(Intent.ACTION_TIME_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(RUNNING_CHANNEL, getString(R.string.countdown_channel), NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(DONE_CHANNEL, getString(R.string.done_channel), NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null)
                    enableVibration(false)
                },
            ),
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val now = SystemClock.elapsedRealtime()
        val previous = store.timer.value?.finishIfDue(now)
        val next = when (intent?.action) {
            START_COOK -> if (previous == null) {
                val preset = Preset.valueOf(requireNotNull(intent.getStringExtra(EXTRA_PRESET)))
                Timer.cook(preset, now, TimerDurationOverride.seconds ?: preset.seconds)
            } else {
                previous
            }
            START_ICE_BATH -> previous?.startIceBath(now, TimerDurationOverride.seconds ?: Timer.ICE_BATH_SECONDS)
            PAUSE -> previous?.pause(now)
            RESUME -> previous?.resume(now)
            CANCEL -> null
            DISMISS_COMPLETION -> previous?.dismissCompletion()
            STOP_ALARM -> previous?.stopAlarm()
            else -> previous
        }
        return updateForeground(next)
    }

    private fun updateForeground(candidate: Timer? = store.timer.value): Int {
        handler.removeCallbacks(checkDeadline)
        val now = SystemClock.elapsedRealtime()
        val timer = candidate?.finishIfDue(now)
        store.save(timer)
        updateWakeupDeadline(timer?.endAtElapsedMillis)
        if (timer == null || (!timer.isActive && !timer.ringing)) {
            alarm.stop()
            releaseCountdownLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        val notificationId = if (timer.ringing) ALARM_NOTIFICATION_ID else COUNTDOWN_NOTIFICATION_ID
        ServiceCompat.startForeground(this, notificationId, notification(timer), type)

        if (timer.ringing) {
            alarm.start()
            releaseCountdownLock()
        } else {
            alarm.stop()
            if (timer.endAtElapsedMillis != null) {
                if (!wakeLock.isHeld) wakeLock.acquire((Preset.HARD.seconds + 60) * 1000L)
                handler.postDelayed(checkDeadline, timer.millisLeft(now))
            } else {
                releaseCountdownLock()
            }
        }
        return START_STICKY
    }

    private fun updateWakeupDeadline(deadline: Long?) {
        if (deadline == null) {
            alarmManager.cancel(deadlineIntent)
            return
        }
        if (Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, deadlineIntent)
                return
            } catch (_: SecurityException) {
                // Exact-alarm access can change while scheduling.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, deadlineIntent)
    }

    private fun notification(timer: Timer): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val cooling = timer.phase == Phase.ICE_BATH
        val pausedMillis = timer.pausedMillis
        val description = when {
            timer.ringing -> getString(if (cooling) R.string.cool_done_instructions else R.string.cook_done_instructions)
            pausedMillis != null -> {
                val seconds = (pausedMillis + 999L) / 1000L
                val time = getString(R.string.countdown_display, seconds / 60, seconds % 60)
                getString(R.string.paused_notification, time, getString(timer.countdownInstructions()))
            }
            else -> getString(timer.countdownInstructions())
        }
        val action = notificationAction(if (timer.ringing) STOP_ALARM else CANCEL)
        return NotificationCompat.Builder(this, if (timer.ringing) DONE_CHANNEL else RUNNING_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(timer.title()))
            .setContentText(description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(description))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setCategory(if (timer.ringing) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_PROGRESS)
            .apply {
                if (timer.ringing) {
                    setDeleteIntent(action)
                    val manager = getSystemService(NotificationManager::class.java)
                    if (Build.VERSION.SDK_INT < 34 || manager.canUseFullScreenIntent()) {
                        val wakeApp = PendingIntent.getActivity(
                            this@TimerService, ALARM_NOTIFICATION_ID,
                            Intent(this@TimerService, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                .putExtra(MainActivity.EXTRA_SHOW_ALARM, true),
                            PendingIntent.FLAG_IMMUTABLE,
                        )
                        setFullScreenIntent(wakeApp, true)
                    }
                } else {
                    addAction(
                        0,
                        getString(if (pausedMillis != null) R.string.resume_timer else R.string.pause_timer),
                        notificationAction(if (pausedMillis != null) RESUME else PAUSE),
                    )
                }
                addAction(0, getString(if (timer.ringing) R.string.stop_alarm else R.string.cancel_timer), action)
                if (timer.endAtElapsedMillis != null) {
                    setWhen(System.currentTimeMillis() + timer.millisLeft(SystemClock.elapsedRealtime()))
                    setShowWhen(true)
                    setUsesChronometer(true)
                    setChronometerCountDown(true)
                }
            }
            .build()
    }

    private fun notificationAction(action: String): PendingIntent = PendingIntent.getService(
        this, 0, Intent(this, TimerService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun releaseCountdownLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkDeadline)
        unregisterReceiver(clockChanges)
        alarm.stop()
        releaseCountdownLock()
        super.onDestroy()
    }

    companion object {
        private const val COUNTDOWN_NOTIFICATION_ID = 1
        private const val ALARM_NOTIFICATION_ID = 2
        private const val RUNNING_CHANNEL = "countdown"
        private const val DONE_CHANNEL = "timer_finished"
        private const val EXTRA_PRESET = "preset"
        private const val START_COOK = "start_cook"
        private const val START_ICE_BATH = "start_ice_bath"
        private const val CHECK_DEADLINE = "check_deadline"
        private const val PAUSE = "pause"
        private const val RESUME = "resume"
        private const val CANCEL = "cancel"
        private const val STOP_ALARM = "stop_alarm"
        private const val DISMISS_COMPLETION = "dismiss_completion"

        fun startCook(context: Context, preset: Preset) {
            context.startService(
                Intent(context, TimerService::class.java).setAction(START_COOK)
                    .putExtra(EXTRA_PRESET, preset.name),
            )
        }

        fun startIceBath(context: Context) = send(context, START_ICE_BATH)
        fun pause(context: Context) = send(context, PAUSE)
        fun resume(context: Context) = send(context, RESUME)
        fun cancel(context: Context) = send(context, CANCEL)
        fun stopAlarm(context: Context) = send(context, STOP_ALARM)
        fun dismissCompletion(context: Context) = send(context, DISMISS_COMPLETION)

        fun restore(context: Context, fromBoot: Boolean = false) {
            val timer = TimerStore.get(context).timer.value ?: return
            if (timer.isActive || timer.ringing) {
                val intent = Intent(context, TimerService::class.java)
                if (fromBoot) ContextCompat.startForegroundService(context, intent) else context.startService(intent)
            }
        }

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, TimerService::class.java).setAction(action))
        }
    }
}
