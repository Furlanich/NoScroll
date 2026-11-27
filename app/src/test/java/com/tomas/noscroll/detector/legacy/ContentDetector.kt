package com.tomas.noscroll.detector

// Referencia del motor anterior para pruebas sintéticas; no se incluye en el APK.

interface ContentDetector {
    val packageName: String
    fun detect(tree: TreeSnapshot): DetectionResult
}
