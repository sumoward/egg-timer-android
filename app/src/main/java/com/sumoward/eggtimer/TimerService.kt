package com.sumoward.eggtimer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class TimerService : Service() {
    private val store by lazy { TimerStore.get(this) }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wakeLock: PowerManager.WakeLock
    private var player: MediaPlayer? = null
    private val checkDeadline = Runnable { updateForeground() }

    override fun onCreate() {
        super.onCreate()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:countdown")
        val manager = getSystemService(NotificationManager::class.java)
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
        val now = System.currentTimeMillis()
        val previous = store.timer.value?.finishIfDue(now)
        val next = when (intent?.action) {
            START_COOK -> if (previous == null) {
                val preset = Preset.valueOf(requireNotNull(intent.getStringExtra(EXTRA_PRESET)))
                Timer.cook(preset, now, TimerDurationOverride.seconds ?: preset.seconds)
            } else {
                previous
            }
            START_ICE_BATH -> previous?.startIceBath(now, TimerDurationOverride.seconds ?: Timer.ICE_BATH_SECONDS)
            CANCEL -> null
            DISMISS_COMPLETION -> previous?.dismissCompletion()
            STOP_ALARM -> previous?.stopAlarm()
            else -> previous
        }
        store.save(next)
        return updateForeground()
    }

    private fun updateForeground(): Int {
        handler.removeCallbacks(checkDeadline)
        val now = System.currentTimeMillis()
        val timer = store.timer.value?.finishIfDue(now)
        store.save(timer)
        if (timer == null || (timer.endAtMillis == null && !timer.ringing)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val type = when {
            timer.ringing && Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            !timer.ringing && Build.VERSION.SDK_INT >= 34 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            else -> 0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(timer), type)

        if (timer.ringing) {
            startAlarm()
            releaseCountdownLock()
        } else {
            stopAlarm()
            if (!wakeLock.isHeld) wakeLock.acquire((Preset.HARD.seconds + 60) * 1000L)
            handler.postDelayed(checkDeadline, timer.millisLeft(now))
        }
        return START_STICKY
    }

    private fun notification(timer: Timer): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val cooling = timer.phase == Phase.ICE_BATH
        val title = if (timer.ringing) {
            if (cooling) R.string.cool_done else R.string.cook_done
        } else {
            if (cooling) R.string.cooling else R.string.cooking
        }
        val description = if (timer.ringing) {
            if (cooling) R.string.cool_done_instructions else R.string.cook_done_instructions
        } else {
            if (cooling) R.string.cooling_instructions else R.string.cooking_instructions
        }
        val action = PendingIntent.getService(
            this, 0, Intent(this, TimerService::class.java).setAction(if (timer.ringing) STOP_ALARM else CANCEL),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, if (timer.ringing) DONE_CHANNEL else RUNNING_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(title))
            .setContentText(getString(description))
            .setStyle(NotificationCompat.BigTextStyle().bigText(getString(description)))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(if (timer.ringing) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_PROGRESS)
            .addAction(0, getString(if (timer.ringing) R.string.stop_alarm else R.string.cancel_timer), action)
            .apply {
                if (timer.ringing) setDeleteIntent(action)
                timer.endAtMillis?.let { end ->
                    setWhen(end)
                    setShowWhen(true)
                    setUsesChronometer(true)
                    setChronometerCountDown(true)
                }
            }
            .build()
    }

    private fun startAlarm() {
        if (player != null) return
        val alarm = MediaPlayer()
        try {
            alarm.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            alarm.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            resources.openRawResourceFd(R.raw.alarm).use { source ->
                alarm.setDataSource(source.fileDescriptor, source.startOffset, source.length)
            }
            alarm.isLooping = true
            alarm.prepare()
            alarm.start()
            player = alarm
        } catch (error: Exception) {
            Log.e(TAG, "Could not play the timer alarm", error)
            alarm.release()
        }
    }

    private fun stopAlarm() {
        player?.release()
        player = null
    }

    private fun releaseCountdownLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkDeadline)
        stopAlarm()
        releaseCountdownLock()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "EggTimer"
        private const val NOTIFICATION_ID = 1
        private const val RUNNING_CHANNEL = "countdown"
        private const val DONE_CHANNEL = "timer_finished"
        private const val EXTRA_PRESET = "preset"
        private const val START_COOK = "start_cook"
        private const val START_ICE_BATH = "start_ice_bath"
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
        fun cancel(context: Context) = send(context, CANCEL)
        fun stopAlarm(context: Context) = send(context, STOP_ALARM)
        fun dismissCompletion(context: Context) = send(context, DISMISS_COMPLETION)

        fun restore(context: Context) {
            val timer = TimerStore.get(context).timer.value ?: return
            if (timer.endAtMillis != null || timer.ringing) {
                context.startService(Intent(context, TimerService::class.java))
            }
        }

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, TimerService::class.java).setAction(action))
        }
    }
}
