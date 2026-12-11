package com.sumoward.eggtimer

enum class Preset(val seconds: Int) {
    SOFT(360), MEDIUM(480), HARD(660)
}

enum class Phase { COOK, ICE_BATH }

data class Timer(
    val preset: Preset,
    val phase: Phase,
    val endAtMillis: Long?,
    val ringing: Boolean = false,
    val totalSeconds: Int = if (phase == Phase.ICE_BATH) ICE_BATH_SECONDS else preset.seconds,
) {
    fun millisLeft(now: Long): Long =
        endAtMillis?.minus(now)?.coerceAtLeast(0) ?: 0

    fun finishIfDue(now: Long): Timer =
        if (endAtMillis != null && millisLeft(now) == 0L) {
            copy(endAtMillis = null, ringing = true)
        } else {
            this
        }

    fun stopAlarm(): Timer = copy(ringing = false)

    fun dismissCompletion(): Timer? =
        if (endAtMillis == null && !ringing) null else this

    fun startIceBath(now: Long, seconds: Int = ICE_BATH_SECONDS): Timer =
        if (phase == Phase.COOK && endAtMillis == null) {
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
