package com.sumoward.eggtimer

enum class Preset(val seconds: Int) {
    SOFT(360), MEDIUM(480), HARD(660)
}

enum class Phase { COOK, ICE_BATH }

data class Timer(
    val preset: Preset,
    val phase: Phase,
    val endAtElapsedMillis: Long?,
    val ringing: Boolean = false,
    val totalSeconds: Int = if (phase == Phase.ICE_BATH) ICE_BATH_SECONDS else preset.seconds,
    val pausedMillis: Long? = null,
) {
    val isActive: Boolean
        get() = endAtElapsedMillis != null || pausedMillis != null

    fun millisLeft(now: Long): Long =
        pausedMillis ?: endAtElapsedMillis?.minus(now)?.coerceAtLeast(0) ?: 0

    fun finishIfDue(now: Long): Timer =
        if (endAtElapsedMillis != null && millisLeft(now) == 0L) {
            copy(endAtElapsedMillis = null, ringing = true)
        } else {
            this
        }

    fun stopAlarm(): Timer = copy(ringing = false)

    fun pause(now: Long): Timer {
        val current = finishIfDue(now)
        if (current.endAtElapsedMillis == null) return current
        return current.copy(endAtElapsedMillis = null, pausedMillis = current.millisLeft(now))
    }

    fun resume(now: Long): Timer =
        pausedMillis?.let { copy(endAtElapsedMillis = now + it, pausedMillis = null) } ?: this

    fun dismissCompletion(): Timer? =
        if (!isActive && !ringing) null else this

    fun startIceBath(now: Long, seconds: Int = ICE_BATH_SECONDS): Timer =
        if (phase == Phase.COOK && !isActive) {
            Timer(preset, Phase.ICE_BATH, now + seconds * 1000L, totalSeconds = seconds)
        } else {
            this
        }

    companion object {
        const val ICE_BATH_SECONDS = 120

        fun cook(preset: Preset, now: Long, seconds: Int = preset.seconds): Timer =
            Timer(preset, Phase.COOK, now + seconds * 1000L, totalSeconds = seconds)
    }
}

internal fun restoreElapsedDeadline(
    savedElapsedMillis: Long?,
    savedWallMillis: Long?,
    sameBoot: Boolean,
    elapsedNow: Long,
    wallNow: Long,
    totalSeconds: Int,
): Long? {
    if (sameBoot && savedElapsedMillis != null) return savedElapsedMillis
    return savedWallMillis?.let { elapsedNow + (it - wallNow).coerceIn(0L, totalSeconds * 1000L) }
}
