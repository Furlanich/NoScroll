package com.tomas.noscroll.debug

import android.os.SystemClock
import android.util.Log
import com.tomas.noscroll.BuildConfig

/**
 * Diagnóstico DEBUG de estados y contadores; nunca recibe nodos ni texto de pantalla.
 *
 * EN: DEBUG diagnostics for states and counters; never receives nodes or screen text.
 */
class ServiceLogger {
    private val stageTimes = mutableMapOf<String, Long>()
    private val history = ArrayDeque<String>()
    @Synchronized fun recentStages(): List<String> = history.toList()

    @Synchronized fun stage(stage: String, details: String, always: Boolean = false) {
        if (!BuildConfig.DEBUG) return
        val now = SystemClock.elapsedRealtime()
        if (!always && stageTimes[stage]?.let { now - it < 1_000 } == true) return
        stageTimes[stage] = now
        val line = "$now stage=$stage $details"
        if (history.size >= 40) history.removeFirst()
        history.addLast(line)
        Log.d(DETECTOR_TAG, "stage=$stage $details")
    }

    companion object {
        const val DETECTOR_TAG = "NOSCROLL_DETECTOR"
    }
}
