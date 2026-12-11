package com.sumoward.eggtimer

import android.content.Intent

internal object TimerDurationOverride {
    private const val EXTRA_SECONDS = "debug_timer_seconds"

    var seconds: Int? = null
        private set

    fun read(intent: Intent) {
        if (intent.hasExtra(EXTRA_SECONDS)) {
            seconds = intent.getIntExtra(EXTRA_SECONDS, 0).takeIf { it in 1..120 }
        }
    }
}
