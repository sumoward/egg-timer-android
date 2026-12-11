package com.sumoward.eggtimer

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Handler
import android.os.PowerManager
import android.util.Log
import java.nio.ByteBuffer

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
    private val sample by lazy { loadAlarmSample() }
    private var track: AudioTrack? = null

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
        releaseTrack()
        if (focusRequested) audioManager.abandonAudioFocusRequest(focus)
        focusRequested = false
        canPlay = false
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun onFocusChange(change: Int) {
        if (!ringing) return
        canPlay = change == AudioManager.AUDIOFOCUS_GAIN
        if (!canPlay) releaseTrack()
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
            val activeTrack = track
            if (activeTrack != null && !runCatching {
                    activeTrack.playState == AudioTrack.PLAYSTATE_PLAYING &&
                        !progress.hasStalled(activeTrack.playbackHeadPosition)
                }.getOrDefault(false)
            ) {
                Log.w(TAG, "Alarm output frames stopped advancing; restarting")
                releaseTrack()
            }
            if (track == null) startTrack()
        }
        handler.postDelayed(watchdog, 1_500L)
    }

    private fun startTrack() {
        var output: AudioTrack? = null
        try {
            val (format, pcm) = sample
            val alarm = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size)
                .build()
            output = alarm
            check(alarm.write(pcm, 0, pcm.size) == pcm.size)
            val frames = pcm.size / (2 * format.channelCount)
            check(alarm.setLoopPoints(0, frames, -1) == AudioTrack.SUCCESS)
            alarm.play()
            track = alarm
        } catch (error: Exception) {
            output?.release()
            Log.e(TAG, "Could not play the timer alarm", error)
        }
    }

    private fun loadAlarmSample(): Pair<AudioFormat, ByteArray> {
        val extractor = MediaExtractor()
        try {
            context.resources.openRawResourceFd(R.raw.alarm).use { source ->
                extractor.setDataSource(source.fileDescriptor, source.startOffset, source.length)
                val input = extractor.getTrackFormat(0)
                check(input.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_RAW)
                check(!input.containsKey(MediaFormat.KEY_PCM_ENCODING) ||
                    input.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_16BIT)
                val channelMask = when (input.getInteger(MediaFormat.KEY_CHANNEL_COUNT)) {
                    1 -> AudioFormat.CHANNEL_OUT_MONO
                    2 -> AudioFormat.CHANNEL_OUT_STEREO
                    else -> error("Unsupported alarm channel count")
                }
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(input.getInteger(MediaFormat.KEY_SAMPLE_RATE))
                    .setChannelMask(channelMask)
                    .build()
                extractor.selectTrack(0)
                val samples = ByteBuffer.allocateDirect(source.length.toInt())
                var size = 0
                while (true) {
                    val count = extractor.readSampleData(samples, size)
                    if (count < 0) break
                    size += count
                    if (!extractor.advance()) break
                }
                check(size > 0 && size % (2 * format.channelCount) == 0)
                samples.position(0)
                return format to ByteArray(size).also { samples.get(it) }
            }
        } finally {
            extractor.release()
        }
    }

    private fun releaseTrack() {
        val previous = track
        track = null
        previous?.release()
        progress.reset()
    }

    private companion object {
        const val TAG = "EggTimerAudio"
    }
}

internal class PlaybackProgress {
    private var lastFrame: Int? = null
    private var unchangedChecks = 0

    fun hasStalled(frame: Int): Boolean {
        unchangedChecks = if (frame == lastFrame) unchangedChecks + 1 else 0
        lastFrame = frame
        return unchangedChecks >= 2
    }

    fun reset() {
        lastFrame = null
        unchangedChecks = 0
    }
}
