package com.tomas.noscroll.detector

// Referencia del motor anterior para pruebas sintéticas; no se incluye en el APK.
// EN: Reference implementation of the previous engine for synthetic tests; not included in the APK.

interface ContentDetector {
    val packageName: String
    fun detect(tree: TreeSnapshot): DetectionResult
}
