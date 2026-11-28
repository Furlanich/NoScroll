package com.tomas.noscroll.accessibility

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * La raíz pertenece al llamador: debe liberarla incluso si descarta la lectura.
 *
 * EN: The caller owns the root and must release it even when discarding the observation.
 */
internal data class ForegroundWindow(
    val root: AccessibilityNodeInfo?,
    val focusedId: Int,
    val allowed: Boolean,
    val displayId: Int,
)

/**
 * Resuelve la ventana de aplicación que tiene el foco sin recorrer su contenido.
 * Una ventana del sistema, por ejemplo el teclado o un diálogo, suspende la actuación.
 * Nuestras cubiertas son la excepción: no deben hacer que perdamos la app de origen.
 *
 * EN: Resolves the focused application window without traversing its content. A system window, such
 * as the keyboard or a dialog, suspends intervention. Our overlays are the exception: they must not
 * make us lose the originating app.
 */
internal class ForegroundWindowReader(private val service: AccessibilityService) {
    fun read(): ForegroundWindow {
        val windows = service.windows
        try {
            val active = windows.firstOrNull { it.isActive }
            val allowed = active == null ||
                active.type == AccessibilityWindowInfo.TYPE_APPLICATION ||
                active.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
            val focused = windows.firstOrNull {
                it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused
            }
            if (!allowed) return ForegroundWindow(null, focused?.id ?: -1, false, 0)

            var root = focused?.root
            if (root == null) {
                val fallback = service.rootInActiveWindow
                if (fallback != null && (focused == null || fallback.windowId == focused.id)) {
                    root = fallback
                } else {
                    fallback?.let(AccessibilityNodes::release)
                }
            }
            return ForegroundWindow(
                root = root,
                focusedId = focused?.id ?: root?.windowId ?: -1,
                allowed = true,
                displayId = if (Build.VERSION.SDK_INT >= 30) focused?.displayId ?: 0 else 0,
            )
        } finally {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT < 33) windows.forEach { it.recycle() }
        }
    }
}
