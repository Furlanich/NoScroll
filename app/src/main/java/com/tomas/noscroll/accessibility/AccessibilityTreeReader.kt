package com.tomas.noscroll.accessibility

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

/** Retained only as an ownership helper. Production never snapshots full trees;
 * StructuralReader queries the small set of recognized surfaces instead. */
object AccessibilityTreeReader {
    @Suppress("DEPRECATION")
    fun release(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < 33) node.recycle()
    }
}
