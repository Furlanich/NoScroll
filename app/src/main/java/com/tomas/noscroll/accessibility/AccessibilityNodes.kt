package com.tomas.noscroll.accessibility

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Libera nodos en Android 8–12L. Desde API 33 el sistema administra su reciclado.
 * No es un lector de árboles: esta frontera sólo expresa propiedad de recursos.
 *
 * EN: Releases nodes on Android 8–12L. From API 33 onward, the system manages recycling. This is
 * not a tree reader: this boundary only expresses resource ownership.
 */
internal object AccessibilityNodes {
    @Suppress("DEPRECATION")
    fun release(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < 33) node.recycle()
    }
}
