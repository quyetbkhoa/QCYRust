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
import android.os.Build
import com.quyetbkhoa.qcyrust.core.AncMode
import com.quyetbkhoa.qcyrust.core.ConnectionStatus
import com.quyetbkhoa.qcyrust.core.DeviceSession
import com.quyetbkhoa.qcyrust.core.DiscoveredQcyDevice
import com.quyetbkhoa.qcyrust.core.EqParams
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
        reconnectJob?.cancel()
        closeGattInternal()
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

        // Poll initial command states via 0xFE request-data
        val pollOpcodes = listOf(0x17, 0x22, 0x09, 0x23, 0x24, 0x10, 0x06, 0x2d, 0x14, 0x16, 0x08)
        for (op in pollOpcodes) {
            sendCommandBytes(QcyCoreBridge.buildRequestData(op))
            delay(70)
        }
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
                        _session.update {
                            it?.copy(
                                ancMode = mode,
                                ancLevel = lvl,
                                lastAncSubMode = if (mode.isAncGroup) mode else it.lastAncSubMode,
                            )
                        }
                    }
                }
                0x09 -> if (p.isNotEmpty()) _session.update { it?.copy(gamingMode = p[0] == 0x01) }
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
                    QcyCoreBridge.parseEqModel(raw)?.let { eq ->
                        _session.update { it?.copy(eqParams = eq) }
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
    ): Boolean = gattOpMutex.withLock {
        val def = CompletableDeferred<Boolean>()
        pendingWrite = def
        val writeType = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(ch, bytes, writeType) == BluetoothGatt.GATT_SUCCESS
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
        return writeCharSuspend(g, ch, bytes)
    }

    // ---- High-level Device Commands (powered by Rust qcy-core) ----

    fun setAnc(mode: AncMode, level: Int = mode.defaultLevel) {
        val clamped = level.coerceIn(0, (mode.levels - 1).coerceAtLeast(0))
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

    fun selectEqPreset(presetIndex: Int) {
        _session.update { s -> s?.copy(eqParams = s.eqParams.copy(presetIndex = presetIndex)) }
        scope.launch {
            sendCommandBytes(QcyCoreBridge.buildEqPresetSelect(presetIndex))
            val g = gatt
            val ch = eqChar
            if (g != null && ch != null) {
                writeCharSuspend(g, ch, QcyCoreBridge.buildEqDirectPreset(presetIndex))
            }
            delay(100)
            sendCommandBytes(QcyCoreBridge.buildRequestData(0x22))
        }
    }

    fun applyCustomEq(params: EqParams) {
        _session.update { it?.copy(eqParams = params) }
        scope.launch {
            sendCommandBytes(QcyCoreBridge.buildEqV2Packet(params))
        }
    }

    fun updateKeyMapping(keyId: Int, funcId: Int) {
        val current = _session.value?.keyMappings?.toMutableMap() ?: mutableMapOf()
        current[keyId] = funcId
        _session.update { it?.copy(keyMappings = current) }
        scope.launch {
            val g = gatt ?: return@launch
            val ch = keyFuncChar ?: return@launch
            val payload = QcyCoreBridge.serializeKeyFunctionsMap(current)
            val ok = writeCharSuspend(g, ch, payload)
            if (!ok) {
                _statusMessage.value = "Failed to write key mapping (firmware may not support this gesture)"
            }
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
