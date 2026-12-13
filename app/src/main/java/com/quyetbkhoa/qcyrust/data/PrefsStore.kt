package com.quyetbkhoa.qcyrust.data

import android.content.Context
import com.quyetbkhoa.qcyrust.core.AppThemeMode
import com.quyetbkhoa.qcyrust.core.OverrideAction
import com.quyetbkhoa.qcyrust.core.SavedDevice

class PrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("qcy_rust_prefs", Context.MODE_PRIVATE)

    var themeMode: AppThemeMode
        get() = AppThemeMode.fromId(prefs.getString(KEY_THEME, AppThemeMode.SYSTEM.id))
        set(value) = prefs.edit().putString(KEY_THEME, value.id).apply()

    var autoReconnect: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECONNECT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RECONNECT, value).apply()

    var experimentalGestures: Boolean
        get() = prefs.getBoolean(KEY_EXPERIMENTAL_GESTURES, false)
        set(value) = prefs.edit().putBoolean(KEY_EXPERIMENTAL_GESTURES, value).apply()

    var overridesEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERRIDES_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_OVERRIDES_ENABLED, value).apply()

    var leftLongPressOverride: OverrideAction
        get() = OverrideAction.fromId(prefs.getString(KEY_OVERRIDE_LEFT_LP, OverrideAction.DEFAULT.id))
        set(value) = prefs.edit().putString(KEY_OVERRIDE_LEFT_LP, value.id).apply()

    var rightLongPressOverride: OverrideAction
        get() = OverrideAction.fromId(prefs.getString(KEY_OVERRIDE_RIGHT_LP, OverrideAction.DEFAULT.id))
        set(value) = prefs.edit().putString(KEY_OVERRIDE_RIGHT_LP, value.id).apply()

    fun getSavedDevice(): SavedDevice? {
        val address = prefs.getString(KEY_DEV_ADDR, null) ?: return null
        return SavedDevice(
            address = address,
            name = prefs.getString(KEY_DEV_NAME, "QCY MeloBuds Pro") ?: "QCY MeloBuds Pro",
            vendorId = prefs.getInt(KEY_DEV_VENDOR, 19786),
            controlMac = prefs.getString(KEY_DEV_MAC, "") ?: "",
            leftBattery = prefs.getInt(KEY_DEV_BAT_L, 0),
            rightBattery = prefs.getInt(KEY_DEV_BAT_R, 0),
            boxBattery = prefs.getInt(KEY_DEV_BAT_B, 0),
        )
    }

    fun saveDevice(device: SavedDevice) {
        prefs.edit()
            .putString(KEY_DEV_ADDR, device.address)
            .putString(KEY_DEV_NAME, device.name)
            .putInt(KEY_DEV_VENDOR, device.vendorId)
            .putString(KEY_DEV_MAC, device.controlMac)
            .putInt(KEY_DEV_BAT_L, device.leftBattery)
            .putInt(KEY_DEV_BAT_R, device.rightBattery)
            .putInt(KEY_DEV_BAT_B, device.boxBattery)
            .apply()
    }

    fun clearSavedDevice() {
        prefs.edit()
            .remove(KEY_DEV_ADDR)
            .remove(KEY_DEV_NAME)
            .remove(KEY_DEV_VENDOR)
            .remove(KEY_DEV_MAC)
            .remove(KEY_DEV_BAT_L)
            .remove(KEY_DEV_BAT_R)
            .remove(KEY_DEV_BAT_B)
            .apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_EXPERIMENTAL_GESTURES = "experimental_gestures"
        private const val KEY_OVERRIDES_ENABLED = "overrides_enabled"
        private const val KEY_OVERRIDE_LEFT_LP = "override_left_lp"
        private const val KEY_OVERRIDE_RIGHT_LP = "override_right_lp"
        private const val KEY_DEV_ADDR = "dev_addr"
        private const val KEY_DEV_NAME = "dev_name"
        private const val KEY_DEV_VENDOR = "dev_vendor"
        private const val KEY_DEV_MAC = "dev_mac"
        private const val KEY_DEV_BAT_L = "dev_bat_l"
        private const val KEY_DEV_BAT_R = "dev_bat_r"
        private const val KEY_DEV_BAT_B = "dev_bat_b"
    }
}
