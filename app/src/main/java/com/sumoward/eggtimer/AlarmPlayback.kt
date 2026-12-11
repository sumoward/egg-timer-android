package com.sumoward.eggtimer

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.PowerManager
import android.util.Log

internal class AlarmPlayback(private val context: Context, private val handler: Handler) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val wakeLock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "${context.packageName}:alarm")
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setAcceptsDelayedFocusGain(true)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener(::onFocusChange, handler)
        .build()
    private val progress = PlaybackProgress()
    private val watchdog = Runnable { checkPlayback() }
    private var ringing = false
    private var focusRequested = false
    private var canPlay = false
    private var player: MediaPlayer? = null

    @SuppressLint("WakelockTimeout")
    fun start() {
        if (ringing) return
        ringing = true
        wakeLock.acquire()
        checkPlayback()
    }

    fun stop() {
        if (!ringing) return
        ringing = false
        handler.removeCallbacks(watchdog)
        releasePlayer()
        if (focusRequested) audioManager.abandonAudioFocusRequest(focus)
        focusRequested = false
        canPlay = false
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun onFocusChange(change: Int) {
        if (!ringing) return
        canPlay = change == AudioManager.AUDIOFOCUS_GAIN
        if (!canPlay) releasePlayer()
        if (change == AudioManager.AUDIOFOCUS_LOSS) focusRequested = false
        if (canPlay) checkPlayback()
    }

    private fun checkPlayback() {
        if (!ringing) return
        handler.removeCallbacks(watchdog)
        if (!focusRequested) {
            val result = audioManager.requestAudioFocus(focus)
            focusRequested = result != AudioManager.AUDIOFOCUS_REQUEST_FAILED
            // A boot-restored timer can ring even when Android denies the focus request.
            canPlay = result != AudioManager.AUDIOFOCUS_REQUEST_DELAYED
        }
        if (canPlay) {
            val activePlayer = player
            if (activePlayer != null && !runCatching {
                    activePlayer.isPlaying && !progress.hasStalled(activePlayer.currentPosition)
                }.getOrDefault(false)
            ) {
                Log.w(TAG, "Alarm playback stopped progressing; restarting")
                releasePlayer()
            }
            if (player == null) startPlayer()
        }
        handler.postDelayed(watchdog, 1_500L)
    }

    private fun startPlayer() {
        val alarm = MediaPlayer()
        try {
            alarm.setAudioAttributes(attributes)
            context.resources.openRawResourceFd(R.raw.alarm).use { source ->
                alarm.setDataSource(source.fileDescriptor, source.startOffset, source.length)
            }
            alarm.isLooping = true
            alarm.setOnCompletionListener { if (it === player) releasePlayer() }
            alarm.setOnErrorListener { failed, what, extra ->
                Log.w(TAG, "Alarm player error: $what/$extra")
                if (failed === player) releasePlayer()
                true
            }
            alarm.prepare()
            alarm.start()
            player = alarm
        } catch (error: Exception) {
            alarm.release()
            Log.e(TAG, "Could not play the timer alarm", error)
        }
    }

    private fun releasePlayer() {
        val previous = player
        player = null
        previous?.release()
        progress.reset()
    }

    private companion object {
        const val TAG = "EggTimerAudio"
    }
}

internal class PlaybackProgress {
    private var lastPosition: Int? = null
    private var unchangedChecks = 0

    fun hasStalled(position: Int): Boolean {
        unchangedChecks = if (position == lastPosition) unchangedChecks + 1 else 0
        lastPosition = position
        return unchangedChecks >= 2
    }

    fun reset() {
        lastPosition = null
        unchangedChecks = 0
    }
}
