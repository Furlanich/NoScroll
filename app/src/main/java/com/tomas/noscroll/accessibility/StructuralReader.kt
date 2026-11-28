package com.tomas.noscroll.accessibility

import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.tomas.noscroll.detector.HidingSettings
import com.tomas.noscroll.detector.MaskRect

/**
 * Frontera entre objetos de Android y el lector de estructuras conocidas.
 *
 * EN: Boundary between Android objects and the reader of known structures.
 */
object StructuralReader {
    /**
     * La raíz es prestada: el llamador la libera. TargetedReader libera sus búsquedas
     * e hijos antes de volver; la observación resultante sólo contiene metadatos.
     *
     * EN: The root is borrowed: the caller releases it. TargetedReader releases search results and
     * child nodes before returning; the resulting observation contains metadata only.
     */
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
            // Sólo celdas conocidas o controles acotados de un reproductor llegan
            // aquí. No devolver las etiquetas: convertirlas enseguida a categorías.
            // EN: Only known cells or bounded player controls reach this boundary. Do not return
            // labels: convert them to categories immediately.
            return ControlLabels.classify(node.contentDescription, navigation)
                ?: ControlLabels.classify(node.text, navigation)
        }
        override fun release() = AccessibilityNodes.release(node)
    }
}
