# AQUOS R9 – iOS Home Indicator 模擬器（Android 16 原生 GPU 霧面毛玻璃 v3）

專為 **SHARP AQUOS R9**（支援 Android 14 / 15 / 16，原生 `compileSdk = 36` / `targetSdk = 36`）設計的橫向專用純視覺 iOS 底部 Home Indicator。

## v3 核心修正

1. **改用 Android 12–16 官方公開 `Window.setBackgroundBlurRadius(96)` API**
   - 以無邊距透明系統覆蓋層 `Dialog`（`TYPE_APPLICATION_OVERLAY` + `windowIsTranslucent = true`）承載橫條，直接驅動系統 `DecorView` 與 `BackgroundBlurDrawable`，徹底解決 Android 16 隱藏 API 限制導致中間模糊失效的問題。
2. **完全移除外圍黑邊**
   - 取消暗色外框描邊，改為單層全圓角通透冷白磨砂（`18%`）搭配極細微白光邊緣（`0.5 dp`），讓後方被 `96 px` 高斯模糊的畫面色彩自然透出。
3. **免分享螢幕、免手動調整、100% 觸控穿透**
   - 無 `MediaProjection` 權限、無手動滑桿、直向完全卸載、橫向即時顯示。
