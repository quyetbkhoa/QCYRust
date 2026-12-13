package com.quyetbkhoa.qcyrust.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import com.quyetbkhoa.qcyrust.core.AncMode
import com.quyetbkhoa.qcyrust.core.ConnectionStatus
import com.quyetbkhoa.qcyrust.core.DeviceSession
import com.quyetbkhoa.qcyrust.core.DiscoveredQcyDevice
import com.quyetbkhoa.qcyrust.core.EqParams
import com.quyetbkhoa.qcyrust.core.OverrideAction
import com.quyetbkhoa.qcyrust.core.QcyCoreBridge
import com.quyetbkhoa.qcyrust.core.QcyUuids
import com.quyetbkhoa.qcyrust.core.SavedDevice
import com.quyetbkhoa.qcyrust.data.PrefsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

@SuppressLint("MissingPermission")
class QcyBleManager(
    private val context: Context,
    private val prefs: PrefsStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = btManager.adapter

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _devices = MutableStateFlow<List<DiscoveredQcyDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredQcyDevice>> = _devices.asStateFlow()

    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _session = MutableStateFlow<DeviceSession?>(null)
    val session: StateFlow<DeviceSession?> = _session.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _ancNotifyEvent = MutableSharedFlow<AncMode>(extraBufferCapacity = 4)
    val ancNotifyEvent: SharedFlow<AncMode> = _ancNotifyEvent.asSharedFlow()

    private var initialSyncComplete = false
    private var lastAppGamingWriteMs = 0L
    private var lastAppAncWriteMs = 0L
    private var lastOverrideTriggerMs = 0L
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var gatt: BluetoothGatt? = null
    private var commandChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    private var batteryChar: BluetoothGattCharacteristic? = null
    private var versionChar: BluetoothGattCharacteristic? = null
    private var eqChar: BluetoothGattCharacteristic? = null
    private var keyFuncChar: BluetoothGattCharacteristic? = null

    private val gattOpMutex = Mutex()
    private var pendingRead: CompletableDeferred<ByteArray?>? = null
    private var pendingWrite: CompletableDeferred<Boolean>? = null
    private var pendingDescriptor: CompletableDeferred<Boolean>? = null
    private var pendingMtu: CompletableDeferred<Int>? = null
    private var pendingEqNotify: CompletableDeferred<EqParams?>? = null
    private var negotiatedMtu: Int = 23

    private fun ByteArray.toHex(limit: Int = 32): String {
        val slice = if (size > limit) copyOf(limit) else this
        val hex = slice.joinToString(" ") { "%02X".format(it) }
        return if (size > limit) "$hex … ($size B)" else "$hex ($size B)"
    }

    private var scanJob: Job? = null
    private var reconnectJob: Job? = null
    private var pendingRebootReconnect = false
    private var userInitiatedDisconnect = false
    private var currentTarget: DiscoveredQcyDevice? = null

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun clearMessage() {
        _statusMessage.value = null
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val msd = result.scanRecord?.getManufacturerSpecificData(QcyUuids.COMPANY_ID) ?: return
            val adv = QcyCoreBridge.parseAdvertisementModel(msd) ?: return
            val rawName = result.device.name?.takeIf { it.isNotBlank() } ?: adv.productTitle
            val discovered = DiscoveredQcyDevice(
                address = result.device.address,
                name = rawName,
                rssi = result.rssi,
                adv = adv,
            )
            _devices.update { list ->
                val idx = list.indexOfFirst { it.address.equals(discovered.address, ignoreCase = true) }
                if (idx >= 0) {
                    list.toMutableList().apply { this[idx] = discovered }
                } else {
                    list + discovered
                }
            }
            // Live battery update if this is our active session
            val cur = _session.value
            if (cur != null && cur.address.equals(discovered.address, ignoreCase = true)) {
                _session.update { s ->
                    s?.copy(
                        rssi = discovered.rssi,
                        leftBattery = adv.leftBattery,
                        rightBattery = adv.rightBattery,
                        boxBattery = adv.boxBattery,
                        leftCharging = adv.leftCharging,
                        rightCharging = adv.rightCharging,
                        boxCharging = adv.boxCharging,
                    )
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _scanning.value = false
            _statusMessage.value = "BLE scan failed (code $errorCode)"
        }
    }

    fun startScan(timeoutMs: Long = 12_000L) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _statusMessage.value = "Please enable Bluetooth first"
            return
        }
        val scanner = btAdapter.bluetoothLeScanner ?: return
        stopScan()
        _devices.value = emptyList()
        _scanning.value = true

        val filter = ScanFilter.Builder()
            .setManufacturerData(QcyUuids.COMPANY_ID, byteArrayOf())
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            scanner.startScan(listOf(filter), settings, scanCallback)
        } catch (e: Exception) {
            _scanning.value = false
            _statusMessage.value = "Scan error: ${e.message}"
            return
        }

        scanJob = scope.launch {
            delay(timeoutMs)
            stopScan()
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (_scanning.value) {
            try {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: Exception) {
            }
            _scanning.value = false
        }
    }

    fun connect(device: DiscoveredQcyDevice) {
        stopScan()
        reconnectJob?.cancel()
        userInitiatedDisconnect = false
        currentTarget = device
        _status.value = ConnectionStatus.CONNECTING
        initialSyncComplete = false

        _session.value = DeviceSession(
            address = device.address,
            name = device.name,
            vendorId = device.adv.vendorId,
            productTitle = device.adv.productTitle,
            controlMac = device.adv.controlMac,
            rssi = device.rssi,
            leftBattery = device.adv.leftBattery,
            rightBattery = device.adv.rightBattery,
            boxBattery = device.adv.boxBattery,
            leftCharging = device.adv.leftCharging,
            rightCharging = device.adv.rightCharging,
            boxCharging = device.adv.boxCharging,
        )

        prefs.saveDevice(
            SavedDevice(
                address = device.address,
                name = device.name,
                vendorId = device.adv.vendorId,
                controlMac = device.adv.controlMac,
                leftBattery = device.adv.leftBattery,
                rightBattery = device.adv.rightBattery,
                boxBattery = device.adv.boxBattery,
            )
        )

        closeGattInternal()
        val btDevice = adapter?.getRemoteDevice(device.address)
        if (btDevice == null) {
            _status.value = ConnectionStatus.DISCONNECTED
            _statusMessage.value = "Bluetooth adapter unavailable"
            return
        }
        gatt = btDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun reconnectSaved() {
        val saved = prefs.getSavedDevice() ?: return
        val scanned = _devices.value.firstOrNull {
            it.address.equals(saved.address, ignoreCase = true) ||
                (saved.controlMac.isNotEmpty() && it.adv.controlMac.equals(saved.controlMac, ignoreCase = true))
        }
        if (scanned != null) {
            connect(scanned)
            return
        }
        connect(
            DiscoveredQcyDevice(
                address = saved.address,
                name = saved.name,
                rssi = -55,
                adv = com.quyetbkhoa.qcyrust.core.QcyAdvertisement(
                    vendorId = saved.vendorId,
                    productTitle = if (saved.vendorId == QcyUuids.MELOBUDS_PRO_VENDOR_ID) {
                        "QCY MeloBuds Pro"
                    } else {
                        saved.name
                    },
                    leftBattery = saved.leftBattery,
                    rightBattery = saved.rightBattery,
                    boxBattery = saved.boxBattery,
                    leftCharging = false,
                    rightCharging = false,
                    boxCharging = false,
                    controlMac = saved.controlMac,
                ),
            )
        )
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        pendingRebootReconnect = false
        initialSyncComplete = false
        reconnectJob?.cancel()
        closeGattInternal()
        QcyForegroundService.stop(context)
        _status.value = ConnectionStatus.DISCONNECTED
        _session.value = null
    }

    private fun closeGattInternal() {
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
        commandChar = null
        notifyChar = null
        batteryChar = null
        versionChar = null
        eqChar = null
        keyFuncChar = null
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                scope.launch {
                    requestMtuSuspend(g, 247)
                    g.discoverServices()
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                closeGattInternal()
                if (!userInitiatedDisconnect && (pendingRebootReconnect || prefs.autoReconnect)) {
                    val wasReboot = pendingRebootReconnect
                    pendingRebootReconnect = false
                    _status.value = ConnectionStatus.RECONNECTING
                    if (wasReboot) {
                        _statusMessage.value = "Earbuds rebooting… auto-reconnecting"
                    }
                    scheduleAutoReconnect(initialDelayMs = if (wasReboot) 3500L else 1500L)
                } else {
                    _status.value = ConnectionStatus.DISCONNECTED
                }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            Log.i(TAG, "onMtuChanged: mtu=$mtu status=$status")
            negotiatedMtu = mtu
            pendingMtu?.complete(mtu)
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _statusMessage.value = "Service discovery failed ($status)"
                return
            }
            val service = g.services.firstOrNull {
                it.uuid == QcyUuids.SERVICE || it.uuid.toString().lowercase().contains("0000a001")
            }
            if (service == null) {
                _statusMessage.value = "QCY GATT service (A001) not found. Close the official QCY app and retry."
                disconnect()
                return
            }

            commandChar = service.getCharacteristic(QcyUuids.COMMAND)
            notifyChar = service.getCharacteristic(QcyUuids.NOTIFY)
            batteryChar = service.getCharacteristic(QcyUuids.BATTERY)
            versionChar = service.getCharacteristic(QcyUuids.VERSION)
            eqChar = service.getCharacteristic(QcyUuids.EQ)
            keyFuncChar = service.getCharacteristic(QcyUuids.KEY_FUNCTION)

            _status.value = ConnectionStatus.CONNECTED
            if (prefs.overridesEnabled) {
                QcyForegroundService.start(context)
            }
            scope.launch {
                initializeSession(g)
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                val value = if (status == BluetoothGatt.GATT_SUCCESS) characteristic.value else null
                pendingRead?.complete(value)
            }
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            pendingRead?.complete(if (status == BluetoothGatt.GATT_SUCCESS) value else null)
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            pendingWrite?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            pendingDescriptor?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                characteristic.value?.let { handleNotification(it) }
            }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleNotification(value)
        }
    }

    private fun scheduleAutoReconnect(initialDelayMs: Long) {
        reconnectJob?.cancel()
        val target = currentTarget ?: return
        reconnectJob = scope.launch {
            delay(initialDelayMs)
            repeat(8) { attempt ->
                if (_status.value == ConnectionStatus.CONNECTED || userInitiatedDisconnect) return@launch
                val btDevice = adapter?.getRemoteDevice(target.address) ?: return@launch
                closeGattInternal()
                gatt = btDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                delay(3500L + attempt * 500L)
            }
            if (_status.value != ConnectionStatus.CONNECTED) {
                _status.value = ConnectionStatus.DISCONNECTED
                _statusMessage.value = "Could not reconnect automatically"
            }
        }
    }

    private suspend fun initializeSession(g: BluetoothGatt) {
        notifyChar?.let { enableNotifySuspend(g, it) }
        delay(120)

        // Read direct characteristics
        batteryChar?.let { ch ->
            readCharSuspend(g, ch)?.let { bytes -> updateBatteryBytes(bytes) }
        }
        versionChar?.let { ch ->
            readCharSuspend(g, ch)?.let { bytes -> updateVersionBytes(bytes) }
        }
        keyFuncChar?.let { ch ->
            readCharSuspend(g, ch)?.let { bytes -> updateKeyFuncBytes(bytes) }
        }
        eqChar?.let { ch ->
            readCharSuspend(g, ch)?.let { bytes ->
                QcyCoreBridge.parseEqModel(bytes)?.let { eq ->
                    _session.update { it?.copy(eqParams = eq) }
                }
            }
        }

        // Poll initial command states via 0xFE request-data (matches OpenQCY syncSettingsFromDevice)
        val pollOpcodes = listOf(0x2f, 0x09, 0x10, 0x06, 0x23, 0x24, 0x2d, 0x08, 0x16, 0x17, 0x0c, 0x14, 0x2b)
        for (op in pollOpcodes) {
            sendCommandBytes(QcyCoreBridge.buildRequestData(op))
            delay(70)
        }

        // Fetch full 10-band EQ (eqChar read first, then notify fallback)
        fetchEqParams(g)?.let { eq ->
            val inferredName = inferEqPresetName(eq)
            Log.i(TAG, "Initial EQ synced: preset=${eq.presetIndex}, bands=${eq.bands.size}, name=$inferredName")
            _session.update { it?.copy(eqParams = eq, activeEqPresetName = inferredName) }
        }

        delay(400)
        initialSyncComplete = true
        Log.i(TAG, "Initial sync complete — BLE Override Engine armed")
    }

    private fun updateBatteryBytes(bytes: ByteArray) {
        if (bytes.size >= 3) {
            val l = bytes[0].toInt() and 0xFF
            val r = bytes[1].toInt() and 0xFF
            val b = bytes[2].toInt() and 0xFF
            _session.update {
                it?.copy(
                    leftBattery = l and 0x7F,
                    rightBattery = r and 0x7F,
                    boxBattery = b and 0x7F,
                    leftCharging = (l and 0x80) != 0,
                    rightCharging = (r and 0x80) != 0,
                    boxCharging = (b and 0x80) != 0,
                )
            }
        }
    }

    private fun updateVersionBytes(bytes: ByteArray) {
        val ver = when {
            bytes.size >= 3 -> "${bytes[0].toInt() and 0xFF}.${bytes[1].toInt() and 0xFF}.${bytes[2].toInt() and 0xFF}"
            bytes.isNotEmpty() -> bytes.joinToString(".") { (it.toInt() and 0xFF).toString() }
            else -> "—"
        }
        _session.update { it?.copy(firmwareVersion = ver) }
    }

    private fun updateKeyFuncBytes(bytes: ByteArray) {
        val map = QcyCoreBridge.parseKeyFunctionsModel(bytes)
        Log.i(TAG, "KeyFunc raw=${bytes.toHex(32)} parsed=$map")
        if (map.isNotEmpty()) {
            val hasExt = map.keys.any { it >= 0x07 }
            _session.update {
                it?.copy(
                    keyMappings = map,
                    deviceReportedExtendedKeys = it.deviceReportedExtendedKeys || hasExt,
                )
            }
        }
    }

    private fun handleNotification(payload: ByteArray) {
        val cmds = QcyCoreBridge.parsePacketModels(payload)
        for (cmd in cmds) {
            val p = cmd.params
            when (cmd.opcode) {
                0x17 -> if (p.size >= 3) {
                    QcyCoreBridge.decodeAncAckModel(p[0], p[1], p[2])?.let { (mode, lvl) ->
                        val prevSession = _session.value
                        val prevMode = prevSession?.ancMode
                        val prevLvl = prevSession?.ancLevel ?: 0
                        val now = SystemClock.elapsedRealtime()
                        val fromApp = (now - lastAppAncWriteMs) < OVERRIDE_SUPPRESS_MS

                        if (initialSyncComplete && !fromApp && prevMode != null && prevMode != mode &&
                            prefs.overridesEnabled && prefs.rightLongPressOverride != OverrideAction.DEFAULT &&
                            (now - lastOverrideTriggerMs) > 600L
                        ) {
                            lastOverrideTriggerMs = now
                            val action = prefs.rightLongPressOverride
                            Log.i(TAG, "INTERCEPT Right Long Press (0x17 $prevMode->$mode) -> $action")
                            scope.launch {
                                // Revert earbuds back to previous ANC mode first
                                lastAppAncWriteMs = SystemClock.elapsedRealtime()
                                sendCommandBytes(QcyCoreBridge.buildAncCommand(prevMode.id, prevLvl))
                                executeOverrideAction(action, prevSession)
                            }
                        } else {
                            _session.update {
                                it?.copy(
                                    ancMode = mode,
                                    ancLevel = lvl,
                                    lastAncSubMode = if (mode.isAncGroup) mode else it.lastAncSubMode,
                                )
                            }
                            if (initialSyncComplete && prevMode != mode) {
                                _ancNotifyEvent.tryEmit(mode)
                            }
                        }
                        Unit
                    }
                }
                0x09 -> if (p.isNotEmpty()) {
                    val newGaming = p[0] == 0x01
                    val prevSession = _session.value
                    val prevGaming = prevSession?.gamingMode
                    val now = SystemClock.elapsedRealtime()
                    val fromApp = (now - lastAppGamingWriteMs) < OVERRIDE_SUPPRESS_MS

                    if (initialSyncComplete && !fromApp && prevGaming != null && prevGaming != newGaming &&
                        prefs.overridesEnabled && prefs.leftLongPressOverride != OverrideAction.DEFAULT &&
                        (now - lastOverrideTriggerMs) > 600L
                    ) {
                        lastOverrideTriggerMs = now
                        val action = prefs.leftLongPressOverride
                        Log.i(TAG, "INTERCEPT Left Long Press (0x09 $prevGaming->$newGaming) -> $action")
                        scope.launch {
                            // Revert Gaming Mode back to its previous state
                            lastAppGamingWriteMs = SystemClock.elapsedRealtime()
                            sendCommandBytes(QcyCoreBridge.buildLowLatency(prevGaming))
                            delay(80)
                            executeOverrideAction(action, prevSession)
                        }
                    } else {
                        _session.update { it?.copy(gamingMode = newGaming) }
                    }
                }
                0x23 -> if (p.isNotEmpty()) _session.update { it?.copy(ldac = p[0] == 0x01) }
                0x24 -> if (p.isNotEmpty()) _session.update { it?.copy(dualDevice = p[0] == 0x01) }
                0x10 -> if (p.isNotEmpty()) _session.update { it?.copy(sleepMode = p[0] == 0x01) }
                0x06 -> if (p.isNotEmpty()) _session.update { it?.copy(inEarDetection = p[0] == 0x01) }
                0x2d -> if (p.isNotEmpty()) _session.update { it?.copy(spatialAudio = p[0] == 0x01) }
                0x05 -> if (p.isNotEmpty()) _session.update { it?.copy(findEarbudsActive = p[0] == 0x01) }
                0x08 -> if (p.size >= 2) _session.update { it?.copy(volumeLeft = p[0], volumeRight = p[1]) }
                0x16 -> if (p.isNotEmpty()) _session.update { it?.copy(channelBalance = p[0]) }
                0x14 -> if (p.size >= 2) {
                    val mins = (p[0] and 0xFF) or ((p[1] and 0xFF) shl 8)
                    _session.update { it?.copy(autoOffMinutes = mins) }
                }
                0x20, 0x22 -> if (p.isNotEmpty()) {
                    val raw = ByteArray(p.size) { p[it].toByte() }
                    Log.i(TAG, "Notify EQ op=0x${cmd.opcode.toString(16)} payload=${raw.toHex(40)}")
                    val parsed = QcyCoreBridge.parseEqModel(raw)
                    if (parsed != null && parsed.bands.isNotEmpty()) {
                        Log.i(TAG, "Parsed EQ notify: preset=${parsed.presetIndex} bands=${parsed.bands.size}")
                        // Preserve activeEqPresetName chosen by user (firmware always echoes eqType=2 for custom curves)
                        _session.update { it?.copy(eqParams = parsed) }
                        pendingEqNotify?.complete(parsed)
                    } else {
                        Log.i(TAG, "Short EQ notify: eqType=${p[0]}")
                    }
                }
                0x2f -> if (p.size >= 3) {
                    updateBatteryBytes(byteArrayOf(p[0].toByte(), p[1].toByte(), p[2].toByte()))
                }
                0x30 -> if (p.size >= 3) {
                    updateVersionBytes(byteArrayOf(p[0].toByte(), p[1].toByte(), p[2].toByte()))
                }
                0x2b -> if (p.size >= 2) {
                    updateKeyFuncBytes(ByteArray(p.size) { p[it].toByte() })
                }
            }
        }
    }

    // ---- Sequential GATT primitives ----

    private suspend fun requestMtuSuspend(g: BluetoothGatt, mtu: Int): Int = gattOpMutex.withLock {
        val def = CompletableDeferred<Int>()
        pendingMtu = def
        if (!g.requestMtu(mtu)) {
            pendingMtu = null
            return 23
        }
        val res = withTimeoutOrNull(2000L) { def.await() } ?: 23
        pendingMtu = null
        res
    }

    private suspend fun enableNotifySuspend(g: BluetoothGatt, ch: BluetoothGattCharacteristic): Boolean =
        gattOpMutex.withLock {
            g.setCharacteristicNotification(ch, true)
            val desc = ch.getDescriptor(QcyUuids.CCCD) ?: return true
            val def = CompletableDeferred<Boolean>()
            pendingDescriptor = def
            val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(desc)
            }
            if (!ok) {
                pendingDescriptor = null
                return false
            }
            val res = withTimeoutOrNull(2000L) { def.await() } ?: false
            pendingDescriptor = null
            res
        }

    private suspend fun readCharSuspend(g: BluetoothGatt, ch: BluetoothGattCharacteristic): ByteArray? =
        gattOpMutex.withLock {
            val def = CompletableDeferred<ByteArray?>()
            pendingRead = def
            if (!g.readCharacteristic(ch)) {
                pendingRead = null
                return null
            }
            val res = withTimeoutOrNull(2500L) { def.await() }
            pendingRead = null
            res
        }

    private suspend fun writeCharSuspend(
        g: BluetoothGatt,
        ch: BluetoothGattCharacteristic,
        bytes: ByteArray,
        preferNoResponse: Boolean = true,
    ): Boolean = gattOpMutex.withLock {
        val def = CompletableDeferred<Boolean>()
        pendingWrite = def
        val supportsNoResp = (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
        val supportsDefault = (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
        val writeType = when {
            preferNoResponse && supportsNoResp -> BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            supportsDefault -> BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            supportsNoResp -> BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            else -> BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        Log.i(TAG, "writeChar uuid=${ch.uuid.toString().substring(4, 8)} props=0x${ch.properties.toString(16)} type=$writeType mtu=$negotiatedMtu data=${bytes.toHex(24)}")
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val code = g.writeCharacteristic(ch, bytes, writeType)
            if (code != BluetoothGatt.GATT_SUCCESS) {
                Log.w(TAG, "writeCharacteristic failed immediately code=$code")
            }
            code == BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            ch.writeType = writeType
            @Suppress("DEPRECATION")
            ch.value = bytes
            @Suppress("DEPRECATION")
            g.writeCharacteristic(ch)
        }
        if (!started) {
            pendingWrite = null
            return false
        }
        val res = withTimeoutOrNull(2500L) { def.await() } ?: true
        pendingWrite = null
        res
    }

    private suspend fun sendCommandBytes(bytes: ByteArray, opcodeHint: Int? = null): Boolean {
        val g = gatt ?: return false
        val ch = commandChar ?: return false
        if (opcodeHint != null && QcyCoreBridge.isRebootOpcode(opcodeHint)) {
            pendingRebootReconnect = true
        }
        return writeCharSuspend(g, ch, bytes, preferNoResponse = true)
    }

    private suspend fun fetchEqParams(g: BluetoothGatt, expectedBands: Int = 10): EqParams? {
        for (attempt in 0 until 6) {
            if (attempt > 0) {
                delay(120L + attempt * 100L)
            }
            // 1. Try direct characteristic read (0000000B)
            eqChar?.let { ch ->
                val data = readCharSuspend(g, ch)
                if (data != null && data.isNotEmpty()) {
                    Log.i(TAG, "readEqChar attempt=$attempt data=${data.toHex(40)}")
                    val parsed = QcyCoreBridge.parseEqModel(data)
                    if (parsed != null && parsed.bands.size >= expectedBands) {
                        return parsed
                    }
                }
            }
            // 2. Fallback: request via 0xFE -> 0x22 / 0x20 notify
            for (opcode in listOf(0x22, 0x20)) {
                val def = CompletableDeferred<EqParams?>()
                pendingEqNotify = def
                sendCommandBytes(QcyCoreBridge.buildRequestData(opcode))
                val res = withTimeoutOrNull(700L) { def.await() }
                if (pendingEqNotify === def) {
                    pendingEqNotify = null
                }
                if (res != null && res.bands.size >= expectedBands) {
                    return res
                }
            }
        }
        return null
    }

    private suspend fun executeOverrideAction(action: OverrideAction, current: DeviceSession) {
        when (action) {
            OverrideAction.DEFAULT, OverrideAction.DISABLE_REVERT -> Unit
            OverrideAction.CYCLE_ANC -> {
                val nextMode = when {
                    current.ancMode.isAncGroup -> AncMode.TRANSPARENCY
                    current.ancMode == AncMode.TRANSPARENCY -> AncMode.OFF
                    else -> current.lastAncSubMode
                }
                setAnc(nextMode, nextMode.defaultLevel)
            }
            OverrideAction.TOGGLE_ANC_TRANS -> {
                val nextMode = if (current.ancMode.isAncGroup) AncMode.TRANSPARENCY else current.lastAncSubMode
                setAnc(nextMode, nextMode.defaultLevel)
            }
            OverrideAction.TOGGLE_ANC_OFF -> {
                val nextMode = if (current.ancMode.isAncGroup) AncMode.OFF else current.lastAncSubMode
                setAnc(nextMode, nextMode.defaultLevel)
            }
            OverrideAction.TOGGLE_GAMING -> {
                setGamingMode(!current.gamingMode)
            }
            OverrideAction.PLAY_PAUSE -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            OverrideAction.NEXT_TRACK -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            OverrideAction.PREV_TRACK -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            OverrideAction.VOLUME_UP -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI,
                )
            }
            OverrideAction.VOLUME_DOWN -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI,
                )
            }
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    fun syncForegroundServiceState() {
        if (_status.value == ConnectionStatus.CONNECTED && prefs.overridesEnabled) {
            QcyForegroundService.start(context)
        } else if (!prefs.overridesEnabled) {
            QcyForegroundService.stop(context)
        }
    }

    // ---- High-level Device Commands (powered by Rust qcy-core) ----

    fun setAnc(mode: AncMode, level: Int = mode.defaultLevel) {
        val clamped = level.coerceIn(0, (mode.levels - 1).coerceAtLeast(0))
        lastAppAncWriteMs = SystemClock.elapsedRealtime()
        _session.update {
            it?.copy(
                ancMode = mode,
                ancLevel = clamped,
                lastAncSubMode = if (mode.isAncGroup) mode else it.lastAncSubMode,
            )
        }
        scope.launch {
            sendCommandBytes(QcyCoreBridge.buildAncCommand(mode.id, clamped))
        }
    }

    fun setGamingMode(enabled: Boolean) {
        lastAppGamingWriteMs = SystemClock.elapsedRealtime()
        _session.update { it?.copy(gamingMode = enabled) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildLowLatency(enabled)) }
    }

    fun setLdac(enabled: Boolean) {
        _session.update { it?.copy(ldac = enabled) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildLdac(enabled), opcodeHint = 0x23) }
    }

    fun setDualDevice(enabled: Boolean) {
        _session.update { it?.copy(dualDevice = enabled) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildDualDevice(enabled), opcodeHint = 0x24) }
    }

    fun setSleepMode(enabled: Boolean) {
        _session.update { it?.copy(sleepMode = enabled) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildSleepMode(enabled)) }
    }

    fun setInEarDetection(enabled: Boolean) {
        _session.update { it?.copy(inEarDetection = enabled) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildInEarDetection(enabled)) }
    }

    fun setSpatialAudio(enabled: Boolean) {
        _session.update { it?.copy(spatialAudio = enabled) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildSpatialAudio(enabled)) }
    }

    fun setFindEarbuds(enabled: Boolean) {
        _session.update { it?.copy(findEarbudsActive = enabled) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildLightFlash(enabled)) }
    }

    fun setVolume(left: Int, right: Int) {
        val l = left.coerceIn(0, 100)
        val r = right.coerceIn(0, 100)
        _session.update { it?.copy(volumeLeft = l, volumeRight = r) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildVolume(l, r)) }
    }

    fun setChannelBalance(value: Int) {
        val v = value.coerceIn(0, 100)
        _session.update { it?.copy(channelBalance = v) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildSoundBalance(v)) }
    }

    fun setAutoOff(minutes: Int) {
        _session.update { it?.copy(autoOffMinutes = minutes) }
        scope.launch { sendCommandBytes(QcyCoreBridge.buildPowerManager(minutes)) }
    }

    private fun inferEqPresetName(eq: EqParams): String {
        val isFlat = eq.masterGainDb == 0f && eq.bands.all { kotlin.math.abs(it.gainDb) < 0.05f }
        if (eq.presetIndex == 1 || isFlat) return "Default"
        val matched = EqParams.PRESET_CATALOG.firstOrNull { def ->
            !def.isDefaultFlat && def.gainsDb.size == eq.bands.size &&
                def.gainsDb.indices.all { i -> kotlin.math.abs(def.gainsDb[i] - eq.bands[i].gainDb) < 0.25f }
        }
        return matched?.name ?: "Custom"
    }

    fun selectEqPreset(presetIndex: Int) {
        val def = EqParams.PRESET_CATALOG.getOrElse(presetIndex) { EqParams.PRESET_CATALOG.first() }
        val targetEq = EqParams.forPreset(def)
        _session.update { it?.copy(eqParams = targetEq, activeEqPresetName = def.name) }
        scope.launch {
            val pkt = QcyCoreBridge.buildEqV2Packet(targetEq)
            val ok = sendCommandBytes(pkt)
            Log.i(TAG, "selectEqPreset(${def.name}) via 0x22 eqType=${targetEq.presetIndex} ok=$ok")
            delay(200)
            sendCommandBytes(QcyCoreBridge.buildRequestData(0x22))
        }
    }

    fun applyCustomEq(params: EqParams) {
        val isFlat = params.masterGainDb == 0f && params.bands.all { kotlin.math.abs(it.gainDb) < 0.05f }
        val effectivePreset = if (isFlat) 1 else 2
        val updated = params.copy(presetIndex = effectivePreset)
        val label = if (isFlat) "Default" else "Custom"
        _session.update { it?.copy(eqParams = updated, activeEqPresetName = label) }
        scope.launch {
            val pkt = QcyCoreBridge.buildEqV2Packet(updated)
            val ok = sendCommandBytes(pkt)
            Log.i(TAG, "applyCustomEq($label) eqType=$effectivePreset bands=${updated.bands.size} ok=$ok")
            delay(200)
            sendCommandBytes(QcyCoreBridge.buildRequestData(0x22))
        }
    }

    companion object {
        private const val TAG = "QCY_BLE"
        private const val OVERRIDE_SUPPRESS_MS = 1800L
    }

    fun updateKeyMapping(keyId: Int, funcId: Int) {
        val current = _session.value?.keyMappings?.filterKeys { it != 0 }?.toMutableMap() ?: mutableMapOf()
        current[keyId] = funcId
        _session.update { it?.copy(keyMappings = current) }
        scope.launch {
            val g = gatt ?: return@launch
            val ch = keyFuncChar ?: return@launch
            val payload = QcyCoreBridge.serializeKeyFunctionsMap(current)
            Log.i(TAG, "updateKeyMapping key=0x${keyId.toString(16)} func=$funcId payload=${payload.toHex(32)}")
            val ok = writeCharSuspend(g, ch, payload, preferNoResponse = true)
            if (!ok) {
                _statusMessage.value = "Failed to write key mapping"
                return@launch
            }
            delay(200)
            // Read back actual accepted mappings from firmware (0x2b + direct 0000000D)
            sendCommandBytes(QcyCoreBridge.buildRequestData(0x2b))
            delay(150)
            readCharSuspend(g, ch)?.let { bytes -> updateKeyFuncBytes(bytes) }
        }
    }

    fun renameDevice(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        _session.update { it?.copy(name = trimmed) }
        scope.launch {
            sendCommandBytes(QcyCoreBridge.buildRename(trimmed))
            _statusMessage.value = "Renamed to \"$trimmed\""
        }
    }

    fun resetDefaults() {
        scope.launch {
            sendCommandBytes(QcyCoreBridge.buildResetDefault())
            _statusMessage.value = "Reset settings to default"
        }
    }

    fun factoryReset() {
        scope.launch {
            sendCommandBytes(QcyCoreBridge.buildFactoryReset())
            _statusMessage.value = "Factory reset command sent"
        }
    }

    fun refreshBattery() {
        scope.launch {
            val g = gatt ?: return@launch
            batteryChar?.let { ch ->
                readCharSuspend(g, ch)?.let { updateBatteryBytes(it) }
            }
            sendCommandBytes(QcyCoreBridge.buildRequestData(0x2f))
        }
    }
}
