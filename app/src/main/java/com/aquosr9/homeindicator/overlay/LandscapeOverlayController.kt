package com.aquosr9.homeindicator.overlay

import android.app.Dialog
import android.content.ComponentCallbacks
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import com.aquosr9.homeindicator.R
import com.aquosr9.homeindicator.util.DisplayAdapter
import java.util.function.Consumer

/**
 * 橫向專用霧面毛玻璃控制器（Android 14–16 官方公開 Window.setBackgroundBlurRadius API 版）：
 * 1. 使用透明無邊距系統覆蓋層 Dialog（TYPE_APPLICATION_OVERLAY）承載橫條，直接呼叫官方公開的
 *    Window.setBackgroundBlurRadius(96)，100% 繞過隱藏 API 限制，讓中間的 GPU 高斯模糊清晰呈現。
 * 2. 手機直向時完全 dismiss（0 繪圖記憶體、0 耗電）；橫向即時顯示且 100% 觸控穿透。
 * 3. 自動監聽系統跨視窗模糊狀態（省電模式自動補償）。
 */
class LandscapeOverlayController(context: Context) {

    private val appContext = context.applicationContext
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val overlayContext: Context = createOverlayWindowContext()
    private val windowManager: WindowManager =
        overlayContext.getSystemService(WindowManager::class.java)

    private var overlayDialog: Dialog? = null
    private var lastGeometry: DisplayAdapter.PillGeometry? = null
    private var lastSafeAlpha: Float = -1f
    private var lastBlurEnabled: Boolean? = null

    private var isMonitoring = false
    private var isSystemBlurEnabled = true

    private val settleRecheckRunnable = Runnable {
        if (isMonitoring) {
            syncVisibilityAndLayout()
        }
    }

    private val componentCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            if (isMonitoring) {
                syncVisibilityAndLayout()
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = Unit
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (!isMonitoring || displayId != Display.DEFAULT_DISPLAY) return
            syncVisibilityAndLayout()
            if (DisplayAdapter.isRotationSettling(overlayContext)) {
                mainHandler.removeCallbacks(settleRecheckRunnable)
                mainHandler.postDelayed(settleRecheckRunnable, 80L)
            }
        }
    }

    private val blurEnabledListener = Consumer<Boolean> { enabled ->
        isSystemBlurEnabled = enabled
        if (isMonitoring && overlayDialog?.isShowing == true) {
            syncVisibilityAndLayout()
        }
    }

    fun startMonitoring() {
        if (isMonitoring) {
            syncVisibilityAndLayout()
            return
        }
        if (!Settings.canDrawOverlays(appContext)) return

        isMonitoring = true
        isSystemBlurEnabled = querySystemBlurEnabled()

        overlayContext.registerComponentCallbacks(componentCallbacks)
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        try {
            windowManager.addCrossWindowBlurEnabledListener(
                appContext.mainExecutor,
                blurEnabledListener
            )
        } catch (_: Exception) {
        }

        syncVisibilityAndLayout()
    }

    fun stopMonitoring() {
        mainHandler.removeCallbacks(settleRecheckRunnable)
        if (isMonitoring) {
            isMonitoring = false
            try {
                overlayContext.unregisterComponentCallbacks(componentCallbacks)
            } catch (_: Exception) {
            }
            try {
                displayManager?.unregisterDisplayListener(displayListener)
            } catch (_: Exception) {
            }
            try {
                windowManager.removeCrossWindowBlurEnabledListener(blurEnabledListener)
            } catch (_: Exception) {
            }
        }
        dismissOverlay()
    }

    private fun syncVisibilityAndLayout() {
        if (!isMonitoring || !Settings.canDrawOverlays(appContext)) {
            dismissOverlay()
            return
        }

        if (DisplayAdapter.isLandscapeNow(overlayContext)) {
            showOrUpdateOverlay()
        } else {
            dismissOverlay()
        }
    }

    private fun showOrUpdateOverlay() {
        val geometry = DisplayAdapter.computeLandscapeGeometry(overlayContext)
        val safeAlpha = DisplayAdapter.getSafePassThroughAlpha(appContext)
        isSystemBlurEnabled = querySystemBlurEnabled()

        val existing = overlayDialog
        if (existing == null || !existing.isShowing) {
            dismissOverlay()
            try {
                val themedContext = ContextThemeWrapper(
                    overlayContext,
                    R.style.Theme_OverlayPillDialog
                )
                val dialog = Dialog(themedContext, R.style.Theme_OverlayPillDialog).apply {
                    setCancelable(false)
                    setCanceledOnTouchOutside(false)
                    setContentView(
                        HomeIndicatorAppearance.createSpacerView(themedContext),
                        ViewGroup.LayoutParams(geometry.widthPx, geometry.heightPx)
                    )
                }

                applyWindowConfig(dialog, geometry, safeAlpha, isSystemBlurEnabled)
                dialog.show()
                // show() 之後再確認一次尺寸與模糊半徑，確保 DecorView 已掛載完成
                applyWindowConfig(dialog, geometry, safeAlpha, isSystemBlurEnabled)

                overlayDialog = dialog
                lastGeometry = geometry
                lastSafeAlpha = safeAlpha
                lastBlurEnabled = isSystemBlurEnabled
            } catch (_: Exception) {
                dismissOverlay()
            }
        } else {
            val needsUpdate =
                lastGeometry != geometry ||
                    lastSafeAlpha != safeAlpha ||
                    lastBlurEnabled != isSystemBlurEnabled

            if (needsUpdate) {
                try {
                    applyWindowConfig(existing, geometry, safeAlpha, isSystemBlurEnabled)
                    lastGeometry = geometry
                    lastSafeAlpha = safeAlpha
                    lastBlurEnabled = isSystemBlurEnabled
                } catch (_: Exception) {
                    dismissOverlay()
                    showOrUpdateOverlay()
                }
            }
        }
    }

    private fun applyWindowConfig(
        dialog: Dialog,
        geometry: DisplayAdapter.PillGeometry,
        safeAlpha: Float,
        blurEnabled: Boolean
    ) {
        val win = dialog.window ?: return

        win.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        win.setFormat(PixelFormat.TRANSLUCENT)
        win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        win.addFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )

        win.decorView.setPadding(0, 0, 0, 0)
        win.setBackgroundDrawable(
            HomeIndicatorAppearance.createPillBackground(
                context = overlayContext,
                heightPx = geometry.heightPx,
                windowAlpha = safeAlpha,
                isSystemBlurEnabled = blurEnabled
            )
        )

        // Android 12–16 官方公開背景高斯模糊 API（僅模糊膠囊視窗內部）
        val blurRadius = if (blurEnabled) HomeIndicatorAppearance.PRESET_BLUR_RADIUS_PX else 0
        win.setBackgroundBlurRadius(blurRadius)

        val lp = win.attributes
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.width = geometry.widthPx
        lp.height = geometry.heightPx
        lp.x = 0
        lp.y = geometry.bottomMarginPx
        lp.alpha = safeAlpha
        lp.dimAmount = 0f
        lp.title = "AquosR9HomeIndicator"
        lp.screenOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        lp.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        lp.fitInsetsTypes = 0
        lp.fitInsetsSides = WindowInsets.Side.all()
        lp.isFitInsetsIgnoringVisibility = true
        win.attributes = lp
    }

    private fun querySystemBlurEnabled(): Boolean {
        return try {
            windowManager.isCrossWindowBlurEnabled
        } catch (_: Exception) {
            true
        }
    }

    private fun dismissOverlay() {
        try {
            overlayDialog?.dismiss()
        } catch (_: Exception) {
        } finally {
            overlayDialog = null
            lastGeometry = null
            lastSafeAlpha = -1f
            lastBlurEnabled = null
        }
    }

    private fun createOverlayWindowContext(): Context {
        val defaultDisplay = DisplayAdapter.getDefaultDisplay(appContext)
        return if (defaultDisplay != null) {
            appContext.createWindowContext(
                defaultDisplay,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null
            )
        } else {
            appContext
        }
    }
}
