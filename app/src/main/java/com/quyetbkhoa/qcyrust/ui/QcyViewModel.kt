package com.quyetbkhoa.qcyrust.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.quyetbkhoa.qcyrust.QcyApp
import com.quyetbkhoa.qcyrust.core.AncMode
import com.quyetbkhoa.qcyrust.core.AppThemeMode
import com.quyetbkhoa.qcyrust.core.ConnectionStatus
import com.quyetbkhoa.qcyrust.core.DeviceSession
import com.quyetbkhoa.qcyrust.core.DiscoveredQcyDevice
import com.quyetbkhoa.qcyrust.core.EqParams
import com.quyetbkhoa.qcyrust.core.OverrideAction
import com.quyetbkhoa.qcyrust.core.SavedDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppScreen {
    SCAN,
    DASHBOARD,
    EQ_STUDIO,
    TOUCH_CONTROLS,
    SETTINGS,
}

class QcyViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as QcyApp
    val prefs = app.prefs
    val ble = app.ble

    private val _themeMode = MutableStateFlow(prefs.themeMode)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _autoReconnect = MutableStateFlow(prefs.autoReconnect)
    val autoReconnect: StateFlow<Boolean> = _autoReconnect.asStateFlow()

    private val _overridesEnabled = MutableStateFlow(prefs.overridesEnabled)
    val overridesEnabled: StateFlow<Boolean> = _overridesEnabled.asStateFlow()

    private val _leftLongPressOverride = MutableStateFlow(prefs.leftLongPressOverride)
    val leftLongPressOverride: StateFlow<OverrideAction> = _leftLongPressOverride.asStateFlow()

    private val _rightLongPressOverride = MutableStateFlow(prefs.rightLongPressOverride)
    val rightLongPressOverride: StateFlow<OverrideAction> = _rightLongPressOverride.asStateFlow()

    private val _savedDevice = MutableStateFlow(prefs.getSavedDevice())
    val savedDevice: StateFlow<SavedDevice?> = _savedDevice.asStateFlow()

    private val _screen = MutableStateFlow(
        if (ble.session.value != null) AppScreen.DASHBOARD else AppScreen.SCAN
    )
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    val scanning: StateFlow<Boolean> = ble.scanning
    val devices: StateFlow<List<DiscoveredQcyDevice>> = ble.devices
    val status: StateFlow<ConnectionStatus> = ble.status
    val session: StateFlow<DeviceSession?> = ble.session
    val statusMessage: StateFlow<String?> = ble.statusMessage

    fun setThemeMode(mode: AppThemeMode) {
        prefs.themeMode = mode
        _themeMode.value = mode
    }

    fun setAutoReconnect(enabled: Boolean) {
        prefs.autoReconnect = enabled
        _autoReconnect.value = enabled
    }

    fun setOverridesEnabled(enabled: Boolean) {
        prefs.overridesEnabled = enabled
        _overridesEnabled.value = enabled
        ble.syncForegroundServiceState()
    }

    fun setLeftLongPressOverride(action: OverrideAction) {
        prefs.leftLongPressOverride = action
        _leftLongPressOverride.value = action
    }

    fun setRightLongPressOverride(action: OverrideAction) {
        prefs.rightLongPressOverride = action
        _rightLongPressOverride.value = action
    }

    fun navigate(target: AppScreen) {
        _screen.value = target
    }

    fun navigateBack(): Boolean {
        return when (_screen.value) {
            AppScreen.EQ_STUDIO, AppScreen.TOUCH_CONTROLS, AppScreen.SETTINGS -> {
                _screen.value = AppScreen.DASHBOARD
                true
            }
            AppScreen.DASHBOARD, AppScreen.SCAN -> false
        }
    }

    fun startScan() = ble.startScan()
    fun stopScan() = ble.stopScan()

    fun connect(device: DiscoveredQcyDevice) {
        ble.connect(device)
        _savedDevice.value = prefs.getSavedDevice()
        _screen.value = AppScreen.DASHBOARD
    }

    fun reconnectSaved() {
        ble.reconnectSaved()
        _screen.value = AppScreen.DASHBOARD
    }

    fun disconnect() {
        ble.disconnect()
        _screen.value = AppScreen.SCAN
    }

    fun forgetSavedDevice() {
        prefs.clearSavedDevice()
        _savedDevice.value = null
    }

    fun clearMessage() = ble.clearMessage()

    fun setAnc(mode: AncMode, level: Int = mode.defaultLevel) = ble.setAnc(mode, level)
    fun setGamingMode(enabled: Boolean) = ble.setGamingMode(enabled)
    fun setLdac(enabled: Boolean) = ble.setLdac(enabled)
    fun setDualDevice(enabled: Boolean) = ble.setDualDevice(enabled)
    fun setSleepMode(enabled: Boolean) = ble.setSleepMode(enabled)
    fun setInEarDetection(enabled: Boolean) = ble.setInEarDetection(enabled)
    fun setSpatialAudio(enabled: Boolean) = ble.setSpatialAudio(enabled)
    fun setFindEarbuds(enabled: Boolean) = ble.setFindEarbuds(enabled)
    fun setVolume(left: Int, right: Int) = ble.setVolume(left, right)
    fun setChannelBalance(value: Int) = ble.setChannelBalance(value)
    fun setAutoOff(minutes: Int) = ble.setAutoOff(minutes)
    fun selectEqPreset(index: Int) = ble.selectEqPreset(index)
    fun applyCustomEq(params: EqParams) = ble.applyCustomEq(params)
    fun updateKeyMapping(keyId: Int, funcId: Int) = ble.updateKeyMapping(keyId, funcId)
    fun renameDevice(name: String) = ble.renameDevice(name)
    fun resetDefaults() = ble.resetDefaults()
    fun factoryReset() = ble.factoryReset()
    fun refreshBattery() = ble.refreshBattery()
}
