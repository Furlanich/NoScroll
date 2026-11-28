package com.tomas.noscroll.accessibility

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.tomas.noscroll.R
import com.tomas.noscroll.detector.MaskRect

/**
 * Las tres capas son independientes. Las operaciones de vistas se realizan en main;
 * la lectura de la app y la elección de sus regiones pertenecen al trabajador del servicio.
 *
 * EN: The three layers are independent. View operations run on the main thread; reading the app and
 * choosing its regions belong to the service's worker.
 */
class ContentCover(
    private val service: AccessibilityService,
    private val onBack: () -> Unit,
    private val onFailure: (String) -> Unit,
    private val onNavigationChanged: (Int) -> Unit = {},
) {
    private val regions = OverlayRegions(::createRegion, onFailure, onNavigationChanged)
    val navigationRegionCount get() = regions.count(OverlayLayer.NAVIGATION)
    val playerRegionCount get() = regions.count(OverlayLayer.PLAYER)
    val cardsRegionCount get() = regions.count(OverlayLayer.CARDS)
    val contentRegionCount get() = playerRegionCount + cardsRegionCount
    val backendName get() = "WINDOW_MANAGER_NON_FOCUSABLE"

    fun showNavigation(scope: OverlayScope, regions: Map<String, MaskRect>) =
        show(OverlayLayer.NAVIGATION, scope, regions)
    fun showPlayer(scope: OverlayScope, rect: MaskRect?) =
        show(OverlayLayer.PLAYER, scope, rect?.let { mapOf("player" to it) }.orEmpty())
    fun showCards(scope: OverlayScope, regions: Map<String, MaskRect>) =
        show(OverlayLayer.CARDS, scope, regions)

    fun hideCards() = clear(OverlayLayer.CARDS)
    fun hidePlayer() = clear(OverlayLayer.PLAYER)
    fun hideNavigation() = clear(OverlayLayer.NAVIGATION)
    fun hide() {
        requireMain()
        regions.clear()
    }

    private fun show(layer: OverlayLayer, scope: OverlayScope, requested: Map<String, MaskRect>) {
        requireMain()
        regions.show(layer, scope, requested)
    }
    private fun clear(layer: OverlayLayer) {
        requireMain()
        regions.clear(layer)
    }
    private fun requireMain() = check(Looper.myLooper() == Looper.getMainLooper())


    private fun regionView(context: Context, layer: OverlayLayer): View =
        if (layer == OverlayLayer.PLAYER) shieldView(context) else View(context).apply {
            val night = context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            setBackgroundColor(if (night) Color.rgb(11, 16, 20) else Color.rgb(245, 245, 245))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            isClickable = true
        }

    /**
     * Cada región tiene su propia ventana táctil sin tomar el foco de la app.
     * NOT_FOCUSABLE conserva el foco; NOT_TOUCH_MODAL deja pasar los toques externos.
     * No sustituir este conjunto por una ventana transparente que ocupe toda la pantalla.
     *
     * EN: Each region has its own touchable window without taking focus from the app. NOT_FOCUSABLE
     * preserves focus; NOT_TOUCH_MODAL lets outside touches pass through. Do not replace this
     * arrangement with a transparent window covering the entire screen.
     */
    private fun createRegion(scope: OverlayScope, layer: OverlayLayer, rect: MaskRect): OverlayHandle {
        val display = service.getSystemService(DisplayManager::class.java).getDisplay(scope.displayId)
            ?: throw IllegalStateException("DISPLAY_UNAVAILABLE")
        val context = when {
            Build.VERSION.SDK_INT >= 31 -> service.createWindowContext(
                display, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, null)
            display.displayId == Display.DEFAULT_DISPLAY -> service
            else -> service.createDisplayContext(display)
        }
        val manager = context.getSystemService(WindowManager::class.java)
        val view = regionView(context, layer)
        manager.addView(view, regionParams(rect))
        return object : OverlayHandle {
            private var released = false
            override fun move(rect: MaskRect) {
                manager.updateViewLayout(view, regionParams(rect))
            }

            override fun release() {
                if (!released) {
                    released = true
                    manager.removeViewImmediate(view)
                }
            }
        }
    }

    @SuppressLint("RtlHardcoded")
    private fun regionParams(rect: MaskRect) = WindowManager.LayoutParams(
        rect.width,
        rect.height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.OPAQUE,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        x = rect.left
        y = rect.top
        setTitle("NoScroll: contenido oculto")
        if (Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
        if (Build.VERSION.SDK_INT >= 28)
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    private fun shieldView(context: Context): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(48, 48, 48, 48)
        setBackgroundColor(Color.rgb(24, 25, 27))
        isClickable = true
        addView(TextView(context).apply {
            setText(R.string.cover_title)
            textSize = 22f
            setTextColor(Color.rgb(220, 220, 220))
            gravity = Gravity.CENTER
        })
        addView(TextView(context).apply {
            setText(R.string.cover_message)
            textSize = 16f
            setTextColor(Color.rgb(165, 165, 165))
            setPadding(0, 24, 0, 40)
            gravity = Gravity.CENTER
        })
        addView(Button(context).apply {
            setText(R.string.cover_back)
            setOnClickListener { onBack() }
        })
    }
}
