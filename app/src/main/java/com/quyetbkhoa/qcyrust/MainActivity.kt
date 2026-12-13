package com.quyetbkhoa.qcyrust

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quyetbkhoa.qcyrust.core.AppThemeMode
import com.quyetbkhoa.qcyrust.ui.AppScreen
import com.quyetbkhoa.qcyrust.ui.QcyViewModel
import com.quyetbkhoa.qcyrust.ui.screens.DashboardScreen
import com.quyetbkhoa.qcyrust.ui.screens.DeviceSettingsScreen
import com.quyetbkhoa.qcyrust.ui.screens.EqStudioScreen
import com.quyetbkhoa.qcyrust.ui.screens.ScanScreen
import com.quyetbkhoa.qcyrust.ui.screens.TouchControlsScreen
import com.quyetbkhoa.qcyrust.ui.theme.QcyRustTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val requiredPermissions = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.POST_NOTIFICATIONS,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
            )
            else -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
            )
        }

        fun hasAllPerms(): Boolean {
            val blePerms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
            }
            return blePerms.all {
                ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
            }
        }

        setContent {
            val vm: QcyViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val screen by vm.screen.collectAsState()
            val scanning by vm.scanning.collectAsState()
            val devices by vm.devices.collectAsState()
            val savedDevice by vm.savedDevice.collectAsState()
            val status by vm.status.collectAsState()
            val session by vm.session.collectAsState()
            val autoReconnect by vm.autoReconnect.collectAsState()
            val overridesEnabled by vm.overridesEnabled.collectAsState()
            val leftLongPressOverride by vm.leftLongPressOverride.collectAsState()
            val rightLongPressOverride by vm.rightLongPressOverride.collectAsState()
            val statusMessage by vm.statusMessage.collectAsState()

            var permsGranted by remember { mutableStateOf(hasAllPerms()) }
            val permLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                permsGranted = hasAllPerms()
                if (permsGranted) {
                    vm.startScan()
                }
            }

            LaunchedEffect(Unit) {
                if (permsGranted) {
                    if (autoReconnect && savedDevice != null) {
                        vm.reconnectSaved()
                    } else {
                        vm.startScan()
                    }
                } else {
                    permLauncher.launch(requiredPermissions)
                }
            }

            LaunchedEffect(statusMessage) {
                statusMessage?.let { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    vm.clearMessage()
                }
            }

            BackHandler(enabled = screen != AppScreen.SCAN && screen != AppScreen.DASHBOARD) {
                vm.navigateBack()
            }

            QcyRustTheme(themeMode = themeMode) {
                when (screen) {
                    AppScreen.SCAN -> ScanScreen(
                        scanning = scanning,
                        devices = devices,
                        savedDevice = savedDevice,
                        themeMode = themeMode,
                        hasPermissions = permsGranted,
                        onRequestPermissions = { permLauncher.launch(requiredPermissions) },
                        onToggleScan = { if (scanning) vm.stopScan() else vm.startScan() },
                        onConnect = { vm.connect(it) },
                        onReconnectSaved = { vm.reconnectSaved() },
                        onCycleTheme = {
                            val next = when (themeMode) {
                                AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                                AppThemeMode.LIGHT -> AppThemeMode.DARK
                                AppThemeMode.DARK -> AppThemeMode.SYSTEM
                            }
                            vm.setThemeMode(next)
                        },
                    )

                    AppScreen.DASHBOARD -> {
                        val s = session
                        if (s == null) {
                            vm.navigate(AppScreen.SCAN)
                        } else {
                            DashboardScreen(
                                session = s,
                                status = status,
                                onRefreshBattery = { vm.refreshBattery() },
                                onSetAnc = { mode, lvl -> vm.setAnc(mode, lvl) },
                                onToggleGaming = { vm.setGamingMode(it) },
                                onToggleInEar = { vm.setInEarDetection(it) },
                                onToggleDualDevice = { vm.setDualDevice(it) },
                                onToggleSleep = { vm.setSleepMode(it) },
                                onToggleLdac = { vm.setLdac(it) },
                                onToggleSpatial = { vm.setSpatialAudio(it) },
                                onNavigate = { vm.navigate(it) },
                                onDisconnect = { vm.disconnect() },
                            )
                        }
                    }

                    AppScreen.EQ_STUDIO -> {
                        val s = session
                        if (s == null) {
                            vm.navigate(AppScreen.SCAN)
                        } else {
                            EqStudioScreen(
                                eqParams = s.eqParams,
                                activePresetName = s.activeEqPresetName,
                                onSelectPreset = { vm.selectEqPreset(it) },
                                onApplyCustomEq = { vm.applyCustomEq(it) },
                                onBack = { vm.navigateBack() },
                            )
                        }
                    }

                    AppScreen.TOUCH_CONTROLS -> {
                        val s = session
                        if (s == null) {
                            vm.navigate(AppScreen.SCAN)
                        } else {
                            TouchControlsScreen(
                                keyMappings = s.keyMappings,
                                overridesEnabled = overridesEnabled,
                                leftLongPressOverride = leftLongPressOverride,
                                rightLongPressOverride = rightLongPressOverride,
                                onToggleOverrides = { vm.setOverridesEnabled(it) },
                                onSetLeftLongPress = { vm.setLeftLongPressOverride(it) },
                                onSetRightLongPress = { vm.setRightLongPressOverride(it) },
                                onUpdateKey = { k, f -> vm.updateKeyMapping(k, f) },
                                onBack = { vm.navigateBack() },
                            )
                        }
                    }

                    AppScreen.SETTINGS -> {
                        val s = session
                        if (s == null) {
                            vm.navigate(AppScreen.SCAN)
                        } else {
                            DeviceSettingsScreen(
                                session = s,
                                themeMode = themeMode,
                                autoReconnect = autoReconnect,
                                onSetThemeMode = { vm.setThemeMode(it) },
                                onSetAutoReconnect = { vm.setAutoReconnect(it) },
                                onSetVolume = { l, r -> vm.setVolume(l, r) },
                                onSetBalance = { vm.setChannelBalance(it) },
                                onSetAutoOff = { vm.setAutoOff(it) },
                                onSetFindEarbuds = { vm.setFindEarbuds(it) },
                                onRename = { vm.renameDevice(it) },
                                onResetDefaults = { vm.resetDefaults() },
                                onFactoryReset = { vm.factoryReset() },
                                onForgetSaved = { vm.forgetSavedDevice() },
                                onBack = { vm.navigateBack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
