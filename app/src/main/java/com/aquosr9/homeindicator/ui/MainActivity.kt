package com.aquosr9.homeindicator.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.aquosr9.homeindicator.R
import com.aquosr9.homeindicator.data.IndicatorStateStore
import com.aquosr9.homeindicator.service.HomeIndicatorService
import kotlin.math.roundToInt

/**
 * 極簡一鍵控制介面（已關閉所有手動調整選項，內建官方公開 GPU 背景模糊效果）：
 * - 僅保留「啟動」與「關閉」按鈕
 * - 無分享螢幕權限、零第三方框架依賴
 */
class MainActivity : Activity() {

    private lateinit var tvStatus: TextView
    private lateinit var btnStart: Button
    private lateinit var btnStop: Button

    private var pendingStartAfterOverlayPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        setContentView(R.layout.activity_main)

        applySystemBarInsets(findViewById(R.id.rootContainer))

        tvStatus = findViewById(R.id.tvStatus)
        btnStart = findViewById(R.id.btnStart)
        btnStop = findViewById(R.id.btnStop)

        btnStart.setOnClickListener { handleStartClick() }
        btnStop.setOnClickListener { handleStopClick() }

        refreshState()
    }

    override fun onResume() {
        super.onResume()
        val hasOverlay = Settings.canDrawOverlays(this)

        if (pendingStartAfterOverlayPermission) {
            pendingStartAfterOverlayPermission = false
            if (hasOverlay) {
                startIndicatorNow()
            } else {
                Toast.makeText(this, R.string.msg_permission_needed, Toast.LENGTH_SHORT).show()
            }
        } else if (IndicatorStateStore.isEnabled(this)) {
            if (hasOverlay) {
                HomeIndicatorService.start(this)
            } else {
                IndicatorStateStore.setEnabled(this, false)
                HomeIndicatorService.stop(this)
            }
        }

        refreshState()
    }

    private fun handleStartClick() {
        if (!Settings.canDrawOverlays(this)) {
            pendingStartAfterOverlayPermission = true
            Toast.makeText(this, R.string.msg_grant_overlay_hint, Toast.LENGTH_SHORT).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }
        startIndicatorNow()
    }

    private fun startIndicatorNow() {
        IndicatorStateStore.setEnabled(this, true)
        requestNotificationPermissionIfNeeded()
        HomeIndicatorService.start(this)
        refreshState()
    }

    private fun handleStopClick() {
        pendingStartAfterOverlayPermission = false
        IndicatorStateStore.setEnabled(this, false)
        HomeIndicatorService.stop(this)
        refreshState()
    }

    private fun refreshState() {
        val isActive = IndicatorStateStore.isEnabled(this) && Settings.canDrawOverlays(this)
        tvStatus.text = getString(
            if (isActive) R.string.status_started else R.string.status_stopped
        )
        btnStart.isEnabled = !isActive
        btnStop.isEnabled = isActive
    }

    private fun applySystemBarInsets(view: View) {
        val pad = (24 * resources.displayMetrics.density).roundToInt()
        view.setOnApplyWindowInsetsListener { target, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            target.setPadding(
                bars.left + pad,
                bars.top + pad,
                bars.right + pad,
                bars.bottom + pad
            )
            insets
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATIONS)
        }
    }

    companion object {
        private const val REQ_NOTIFICATIONS = 1001
    }
}
