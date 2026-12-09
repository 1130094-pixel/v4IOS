package com.aquosr9.homeindicator.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 霧面玻璃外觀建構工具（無黑邊、純單層圓角 Drawable 供 Android 系統 DecorView 精準裁切 GPU 背景模糊）：
 * - 完全移除暗色外框，避免細條邊緣發黑
 * - 使用單一 GradientDrawable 提供標準膠囊圓角 Outline，讓 Window.setBackgroundBlurRadius(96)
 *   在 Android 14–16 上 100% 正常啟動並將高斯模糊精準貼合在膠囊形狀內部
 */
object HomeIndicatorAppearance {

    const val PRESET_BLUR_RADIUS_PX = 96

    // 啟動原生 GPU 霧面模糊時：低濃度冷白磨砂（18%）+ 極淡玻璃白光邊緣（22%），讓後方模糊色彩清楚透出
    private const val BLUR_FILL_VISUAL_ALPHA = 0.18f
    private const val BLUR_HIGHLIGHT_VISUAL_ALPHA = 0.22f

    // 省電模式系統關閉模糊時的柔和半透明補償
    private const val FALLBACK_FILL_VISUAL_ALPHA = 0.34f

    fun createPillBackground(
        context: Context,
        heightPx: Int,
        windowAlpha: Float,
        isSystemBlurEnabled: Boolean
    ): GradientDrawable {
        val safeWindowAlpha = windowAlpha.coerceIn(0.35f, 1.0f)
        val density = context.resources.displayMetrics.density.coerceAtLeast(1.0f)
        val strokePx = max(1, (0.45f * density).roundToInt())

        val fillVisualAlpha = if (isSystemBlurEnabled) {
            BLUR_FILL_VISUAL_ALPHA
        } else {
            FALLBACK_FILL_VISUAL_ALPHA
        }

        val fillAlphaByte = toCompensatedAlphaByte(fillVisualAlpha, safeWindowAlpha)
        val highlightAlphaByte = toCompensatedAlphaByte(BLUR_HIGHLIGHT_VISUAL_ALPHA, safeWindowAlpha)

        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = max(2f, heightPx * 0.5f)
            setColor(Color.argb(fillAlphaByte, 240, 244, 250))
            if (isSystemBlurEnabled) {
                setStroke(strokePx, Color.argb(highlightAlphaByte, 255, 255, 255))
            } else {
                setStroke(0, Color.TRANSPARENT)
            }
        }
    }

    fun createSpacerView(context: Context): View {
        return View(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    }

    private fun toCompensatedAlphaByte(desiredVisualAlpha: Float, windowAlpha: Float): Int {
        val raw = (desiredVisualAlpha / windowAlpha).coerceIn(0.06f, 1.0f)
        return (raw * 255f).roundToInt().coerceIn(16, 255)
    }
}
