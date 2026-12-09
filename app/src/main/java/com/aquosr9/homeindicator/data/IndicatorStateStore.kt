package com.aquosr9.homeindicator.data

import android.content.Context

/**
 * 極簡狀態存取：僅保存服務啟用狀態，外觀已內建最佳化校準。
 */
object IndicatorStateStore {

    private const val PREFS_NAME = "aquos_r9_home_indicator_state"
    private const val KEY_ENABLED = "service_enabled"

    fun isEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }
}
