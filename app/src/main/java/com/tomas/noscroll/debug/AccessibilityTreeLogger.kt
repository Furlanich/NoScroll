package com.tomas.noscroll.debug

import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.tomas.noscroll.BuildConfig
import com.tomas.noscroll.detector.DetectionResult

class AccessibilityTreeLogger {
    private var lastDecisionAt: Long? = null
    private var lastDecision = ""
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

    @Synchronized fun decision(packageName: String, eventType: Int, result: DetectionResult, action: String) {
        if (!BuildConfig.DEBUG || packageName !in PACKAGES) return
        val now = SystemClock.elapsedRealtime()
        val key = "$packageName|${result.signals}|${result.reason}|$action"
        // Cambios relevantes como máximo 5/s; decisiones idénticas una vez cada 2s.
        val elapsed = lastDecisionAt?.let { now - it } ?: Long.MAX_VALUE
        if (elapsed < 200 || (key == lastDecision && elapsed < 2_000)) return
        lastDecision = key
        lastDecisionAt = now
        Log.d(DETECTOR_TAG, "package=$packageName event=${AccessibilityEvent.eventTypeToString(eventType)} " +
            "detector=${result.detector} score=${result.score} threshold=${result.threshold} " +
            "signals=${result.signals} result=${if (result.blocked) "BLOCK" else "ALLOW"} " +
            "reason=${result.reason} action=$action")
    }

    companion object {
        const val DETECTOR_TAG = "NOSCROLL_DETECTOR"
        private val PACKAGES = setOf("com.instagram.android", "com.google.android.youtube")
    }
}
