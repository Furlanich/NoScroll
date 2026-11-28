package com.tomas.noscroll.detector

// Referencia del motor anterior para pruebas sintéticas; no se incluye en el APK.
// EN: Reference implementation of the previous engine for synthetic tests; not included in the APK.

data class DetectionResult(
    val detector: String,
    val score: Int,
    val threshold: Int,
    val signals: Map<String, Int>,
    val blocked: Boolean,
    val reason: String,
)
