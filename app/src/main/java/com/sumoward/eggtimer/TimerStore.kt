package com.sumoward.eggtimer

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class TimerStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("timer", Context.MODE_PRIVATE)

    private val current = MutableStateFlow(
        prefs.getString("preset", null)?.let { preset ->
            val doneness = Preset.valueOf(preset)
            val phase = Phase.valueOf(prefs.getString("phase", Phase.COOK.name)!!)
            Timer(
                preset = doneness,
                phase = phase,
                endAtMillis = prefs.getLong("end", 0L).takeIf { it != 0L },
                ringing = prefs.getBoolean("ringing", false),
                totalSeconds = prefs.getInt(
                    "totalSeconds",
                    if (phase == Phase.ICE_BATH) Timer.ICE_BATH_SECONDS else doneness.seconds,
                ),
            )
        },
    )

    val timer = current.asStateFlow()

    fun save(timer: Timer?) {
        if (timer == current.value) return
        val editor = prefs.edit()
        if (timer == null) {
            editor.clear()
        } else {
            editor.putString("preset", timer.preset.name)
                .putString("phase", timer.phase.name)
                .putLong("end", timer.endAtMillis ?: 0L)
                .putBoolean("ringing", timer.ringing)
                .putInt("totalSeconds", timer.totalSeconds)
        }
        editor.apply()
        current.value = timer
    }

    companion object {
        private var instance: TimerStore? = null

        fun get(context: Context): TimerStore =
            instance ?: TimerStore(context.applicationContext).also { instance = it }
    }
}
