package com.aquosr9.homeindicator.util

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * SHARP AQUOS R9 專屬自動螢幕適配工具（原生支援 Android 14 / 15 / 16）：
 * - 維持原本的橫向尺寸比例與位置（寬度 24.53%、172–240dp、粗細 5.0dp、底部間距 8.0dp）
 * - 自動偵測當前螢幕方向（精準相容遊戲、影片與全螢幕橫向 App）
 * - 動態遵守 Android 14–16 觸控穿透安全透明度規範
 */
object DisplayAdapter {

    private const val IPHONE_LANDSCAPE_WIDTH_RATIO = 0.2453f
    private const val MIN_LANDSCAPE_LENGTH_DP = 172.0f
    private const val MAX_LANDSCAPE_LENGTH_DP = 240.0f
    private const val IPHONE_THICKNESS_DP = 5.0f
    private const val IPHONE_BOTTOM_MARGIN_DP = 8.0f

    data class PillGeometry(
        val widthPx: Int,
        val heightPx: Int,
        val bottomMarginPx: Int
    )

    fun getDefaultDisplay(context: Context): Display? {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    fun isLandscapeNow(overlayContext: Context): Boolean {
        val windowManager = overlayContext.getSystemService(WindowManager::class.java)
        val bounds = windowManager.maximumWindowMetrics.bounds
        if (bounds.width() != bounds.height()) {
            return bounds.width() > bounds.height()
        }

        val rotation = getDefaultDisplay(overlayContext)?.rotation ?: Surface.ROTATION_0
        return rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
    }

    fun isRotationSettling(overlayContext: Context): Boolean {
        val windowManager = overlayContext.getSystemService(WindowManager::class.java)
        val bounds = windowManager.maximumWindowMetrics.bounds
        val rotation = getDefaultDisplay(overlayContext)?.rotation ?: return false
        val rotationSaysLandscape =
            rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
        val boundsSaysLandscape = bounds.width() > bounds.height()
        return rotationSaysLandscape != boundsSaysLandscape
    }

    fun computeLandscapeGeometry(overlayContext: Context): PillGeometry {
        val windowManager = overlayContext.getSystemService(WindowManager::class.java)
        val bounds = windowManager.maximumWindowMetrics.bounds
        val landscapeWidthPx = max(bounds.width(), bounds.height())
        val density = overlayContext.resources.displayMetrics.density.coerceAtLeast(1.0f)

        val proportionalWidthPx = (landscapeWidthPx * IPHONE_LANDSCAPE_WIDTH_RATIO).roundToInt()
        val minWidthPx = (MIN_LANDSCAPE_LENGTH_DP * density).roundToInt()
        val maxWidthPx = (MAX_LANDSCAPE_LENGTH_DP * density).roundToInt()
        val widthPx = proportionalWidthPx.coerceIn(minWidthPx, maxWidthPx)

        val heightPx = (IPHONE_THICKNESS_DP * density).roundToInt().coerceAtLeast(4)
        val bottomMarginPx = (IPHONE_BOTTOM_MARGIN_DP * density).roundToInt().coerceAtLeast(6)

        return PillGeometry(
            widthPx = widthPx,
            heightPx = heightPx,
            bottomMarginPx = bottomMarginPx
        )
    }

    fun getSafePassThroughAlpha(context: Context): Float {
        return try {
            val inputManager = context.getSystemService(InputManager::class.java)
            inputManager?.maximumObscuringOpacityForTouch?.coerceIn(0.5f, 0.85f) ?: 0.80f
        } catch (_: Exception) {
            0.80f
        }
    }
}
