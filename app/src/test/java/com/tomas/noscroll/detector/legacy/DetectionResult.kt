package com.tomas.noscroll.detector

// Referencia del motor anterior para pruebas sintéticas; no se incluye en el APK.

data class DetectionResult(
    val detector: String,
    val score: Int,
    val threshold: Int,
    val signals: Map<String, Int>,
    val blocked: Boolean,
    val reason: String,
)
