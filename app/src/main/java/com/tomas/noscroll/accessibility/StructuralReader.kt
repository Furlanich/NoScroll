package com.tomas.noscroll.accessibility

import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.tomas.noscroll.detector.HidingSettings
import com.tomas.noscroll.detector.MaskRect

object StructuralReader {
    /** root remains owned by the caller. Every queried or child node is released
     * by TargetedReader before returning; observations hold metadata only. */
    fun read(root: AccessibilityNodeInfo, settings: HidingSettings,
             shouldContinue: () -> Boolean = { true }): ProtectionObservation {
        return TargetedReader(SystemClock::elapsedRealtime).read(AndroidNode(root), settings, shouldContinue)
    }

    private class AndroidNode(private val node: AccessibilityNodeInfo) : StructuralNode {
        override val packageName get() = node.packageName?.toString().orEmpty()
        override val windowId get() = node.windowId
        override val displayId: Int get() {
            if (Build.VERSION.SDK_INT < 30) return 0
            val window = node.window ?: return 0
            return try { window.displayId } finally {
                @Suppress("DEPRECATION")
                if (Build.VERSION.SDK_INT < 33) window.recycle()
            }
        }
        override val bounds: MaskRect get() {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            return MaskRect(rect.left, rect.top, rect.right, rect.bottom)
        }
        override val visible get() = node.isVisibleToUser
        override val selected get() = node.isSelected
        override val actionable get() = node.isClickable || node.isLongClickable
        override val viewId get() = node.viewIdResourceName.orEmpty()
        override val className get() = node.className?.toString().orEmpty()
        override val childCount get() = node.childCount
        override fun childAt(index: Int) = node.getChild(index)?.let(::AndroidNode)
        override fun findByViewId(fullId: String): List<StructuralNode> =
            node.findAccessibilityNodeInfosByViewId(fullId).map(::AndroidNode)
        override fun controlToken(navigation: Boolean): ControlToken? {
            // Only known navigation cells or geometrically constrained action
            // controls of an already identified player call this boundary.
            return ControlLabels.classify(node.contentDescription, navigation)
                ?: ControlLabels.classify(node.text, navigation)
        }
        override fun release() = AccessibilityTreeReader.release(node)
    }
}
