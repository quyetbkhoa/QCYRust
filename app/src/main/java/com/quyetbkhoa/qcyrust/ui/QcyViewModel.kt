package com.quyetbkhoa.qcyrust.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.quyetbkhoa.qcyrust.audio.SoundFeedbackManager
import com.quyetbkhoa.qcyrust.ble.QcyBleManager
import com.quyetbkhoa.qcyrust.core.AncMode
import com.quyetbkhoa.qcyrust.core.AppThemeMode
import com.quyetbkhoa.qcyrust.core.ConnectionStatus
import com.quyetbkhoa.qcyrust.core.DeviceSession
import com.quyetbkhoa.qcyrust.core.DiscoveredQcyDevice
import com.quyetbkhoa.qcyrust.core.EqParams
import com.quyetbkhoa.qcyrust.core.SavedDevice
import com.quyetbkhoa.qcyrust.data.PrefsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AppScreen {
    SCAN,
    DASHBOARD,
    EQ_STUDIO,
    TOUCH_CONTROLS,
    SETTINGS,
}

class QcyViewModel(application: Application) : AndroidViewModel(application) {
    val prefs = PrefsStore(application)
    val ble = QcyBleManager(application, prefs)
    val sound = SoundFeedbackManager(application).apply {
        enabled = prefs.soundFeedbackEnabled
    }

    private val _themeMode = MutableStateFlow(prefs.themeMode)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _autoReconnect = MutableStateFlow(prefs.autoReconnect)
    val autoReconnect: StateFlow<Boolean> = _autoReconnect.asStateFlow()

    private val _experimentalGestures = MutableStateFlow(prefs.experimentalGestures)
    val experimentalGestures: StateFlow<Boolean> = _experimentalGestures.asStateFlow()

    private val _soundFeedback = MutableStateFlow(prefs.soundFeedbackEnabled)
    val soundFeedback: StateFlow<Boolean> = _soundFeedback.asStateFlow()

    private val _savedDevice = MutableStateFlow(prefs.getSavedDevice())
    val savedDevice: StateFlow<SavedDevice?> = _savedDevice.asStateFlow()

    private val _screen = MutableStateFlow(AppScreen.SCAN)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    val scanning: StateFlow<Boolean> = ble.scanning
    val devices: StateFlow<List<DiscoveredQcyDevice>> = ble.devices
    val status: StateFlow<ConnectionStatus> = ble.status
    val session: StateFlow<DeviceSession?> = ble.session
    val statusMessage: StateFlow<String?> = ble.statusMessage

    init {
        // Announce mode changes triggered from earbud physical touch sensor too
        viewModelScope.launch {
            ble.ancNotifyEvent.collect { mode ->
                sound.announceAncMode(mode)
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        sound.playTap()
        prefs.themeMode = mode
        _themeMode.value = mode
    }

    fun setAutoReconnect(enabled: Boolean) {
        sound.playToggle(enabled)
        prefs.autoReconnect = enabled
        _autoReconnect.value = enabled
    }

    fun setExperimentalGestures(enabled: Boolean) {
        sound.playToggle(enabled)
        prefs.experimentalGestures = enabled
        _experimentalGestures.value = enabled
    }

    fun setSoundFeedback(enabled: Boolean) {
        prefs.soundFeedbackEnabled = enabled
        sound.enabled = enabled
        _soundFeedback.value = enabled
        if (enabled) {
            sound.playToggle(true)
        }
    }

    fun navigate(target: AppScreen) {
        sound.playTap()
        _screen.value = target
    }

    fun navigateBack(): Boolean {
        return when (_screen.value) {
            AppScreen.EQ_STUDIO, AppScreen.TOUCH_CONTROLS, AppScreen.SETTINGS -> {
                sound.playTap()
                _screen.value = AppScreen.DASHBOARD
                true
            }
            AppScreen.DASHBOARD, AppScreen.SCAN -> false
        }
    }

    fun startScan() {
        sound.playTap()
        ble.startScan()
    }

    fun stopScan() {
        sound.playTap()
        ble.stopScan()
    }

    fun connect(device: DiscoveredQcyDevice) {
        sound.playTap()
        ble.connect(device)
        _savedDevice.value = prefs.getSavedDevice()
        _screen.value = AppScreen.DASHBOARD
    }

    fun reconnectSaved() {
        sound.playTap()
        ble.reconnectSaved()
        _screen.value = AppScreen.DASHBOARD
    }

    fun disconnect() {
        sound.playToggle(false)
        ble.disconnect()
        _screen.value = AppScreen.SCAN
    }

    fun forgetSavedDevice() {
        sound.playTap()
        prefs.clearSavedDevice()
        _savedDevice.value = null
    }

    fun clearMessage() = ble.clearMessage()

    // Device actions with non-ducking audio feedback
    fun setAnc(mode: AncMode, level: Int = mode.defaultLevel) {
        sound.announceAncMode(mode)
        ble.setAnc(mode, level)
    }

    fun setGamingMode(enabled: Boolean) {
        sound.playToggle(enabled)
        ble.setGamingMode(enabled)
    }

    fun setLdac(enabled: Boolean) {
        sound.playToggle(enabled)
        ble.setLdac(enabled)
    }

    fun setDualDevice(enabled: Boolean) {
        sound.playToggle(enabled)
        ble.setDualDevice(enabled)
    }

    fun setSleepMode(enabled: Boolean) {
        sound.playToggle(enabled)
        ble.setSleepMode(enabled)
    }

    fun setInEarDetection(enabled: Boolean) {
        sound.playToggle(enabled)
        ble.setInEarDetection(enabled)
    }

    fun setSpatialAudio(enabled: Boolean) {
        sound.playToggle(enabled)
        ble.setSpatialAudio(enabled)
    }

    fun setFindEarbuds(enabled: Boolean) {
        sound.playToggle(enabled)
        ble.setFindEarbuds(enabled)
    }

    fun setVolume(left: Int, right: Int) {
        sound.playTap()
        ble.setVolume(left, right)
    }

    fun setChannelBalance(value: Int) {
        sound.playTap()
        ble.setChannelBalance(value)
    }

    fun setAutoOff(minutes: Int) {
        sound.playTap()
        ble.setAutoOff(minutes)
    }

    fun selectEqPreset(index: Int) {
        sound.playTap()
        ble.selectEqPreset(index)
    }

    fun applyCustomEq(params: EqParams) {
        sound.playTap()
        ble.applyCustomEq(params)
    }

    fun updateKeyMapping(keyId: Int, funcId: Int) {
        sound.playTap()
        ble.updateKeyMapping(keyId, funcId)
    }

    fun renameDevice(name: String) {
        sound.playTap()
        ble.renameDevice(name)
    }

    fun resetDefaults() {
        sound.playTap()
        ble.resetDefaults()
    }

    fun factoryReset() {
        sound.playTap()
        ble.factoryReset()
    }

    fun refreshBattery() {
        sound.playTap()
        ble.refreshBattery()
    }

    override fun onCleared() {
        super.onCleared()
        sound.release()
        ble.stopScan()
        ble.disconnect()
    }
}
