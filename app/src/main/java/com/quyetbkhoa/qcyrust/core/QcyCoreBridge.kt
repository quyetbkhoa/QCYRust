package com.quyetbkhoa.qcyrust.core

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object QcyUuids {
    const val COMPANY_ID: Int = 0x521C
    const val MELOBUDS_PRO_VENDOR_ID: Int = 19786

    val SERVICE: UUID = UUID.fromString("0000a001-0000-1000-8000-00805f9b34fb")
    val COMMAND: UUID = UUID.fromString("00001001-0000-1000-8000-00805f9b34fb")
    val NOTIFY: UUID = UUID.fromString("00001002-0000-1000-8000-00805f9b34fb")
    val BATTERY: UUID = UUID.fromString("00000008-0000-1000-8000-00805f9b34fb")
    val VERSION: UUID = UUID.fromString("00000007-0000-1000-8000-00805f9b34fb")
    val EQ: UUID = UUID.fromString("0000000b-0000-1000-8000-00805f9b34fb")
    val KEY_FUNCTION: UUID = UUID.fromString("0000000d-0000-1000-8000-00805f9b34fb")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class AncMode(
    val id: Int,
    val label: String,
    val levels: Int,
    val defaultLevel: Int,
) {
    OFF(0, "Off", 1, 0),
    INDOOR(1, "Indoor", 3, 2),
    COMMUTING(2, "Outdoor", 3, 2),
    NOISY(3, "Noisy", 3, 2),
    ANTI_WIND(4, "Wind", 1, 0),
    ADAPTIVE(5, "Adaptive", 1, 0),
    TRANSPARENCY(6, "Transparency", 7, 4);

    val isAncGroup: Boolean
        get() = this == INDOOR || this == COMMUTING || this == NOISY || this == ANTI_WIND || this == ADAPTIVE

    companion object {
        fun fromId(id: Int): AncMode? = entries.firstOrNull { it.id == id }
    }
}

data class QcyAdvertisement(
    val vendorId: Int,
    val productTitle: String,
    val leftBattery: Int,
    val rightBattery: Int,
    val boxBattery: Int,
    val leftCharging: Boolean,
    val rightCharging: Boolean,
    val boxCharging: Boolean,
    val controlMac: String,
)

data class ParsedCommand(
    val opcode: Int,
    val params: IntArray,
)

data class EqBand(
    val freqHz: Int,
    val gainDb: Float,
    val q: Float = 1.0f,
    val bandType: Int = 0,
)

data class EqPresetDef(
    val id: Int,
    val name: String,
    val bands: List<EqBand>,
    val relativeUi10Gains: List<Float>,
    val masterGainDb: Float = 0f,
)

data class EqParams(
    val presetIndex: Int,
    val masterGainDb: Float,
    val bands: List<EqBand>,
) {
    companion object {
        const val CUSTOM_EQ_TYPE = 128 // Official QCYConnectManager saveIndex = 128 (0x80) when combining with base acoustic curve
        val MELOBUDS_PRO_FREQS = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        private val USER_FREQ_SET = MELOBUDS_PRO_FREQS.toSet()

        private fun officialBands(
            freqs: List<Int>,
            gains: List<Float>,
            qs: List<Float>,
            types: List<Int>,
        ): List<EqBand> = freqs.indices.map { i ->
            EqBand(freqHz = freqs[i], gainDb = gains[i], q = qs[i], bandType = types[i])
        }

        // Hidden acoustic driver correction baseline (Default preset id=1 from official QCY JSON).
        // Official QCYConnectManager appends these 6 filters to the user's 10 custom graphic bands!
        val DEFAULT_BASELINE_BANDS = officialBands(
            listOf(30, 220, 900, 2800, 12000, 5300),
            listOf(0f, -8f, -2f, 4f, 3f, -3f),
            listOf(0.7f, 1f, 1.5f, 1f, 0.8f, 2f),
            listOf(4, 0, 0, 0, 0, 0),
        )

        // Exact official QCY MeloBuds Pro (19786) sys_eq table + true biquad relative 10-band UI curves (Preset - Default)
        val PRESET_CATALOG = listOf(
            EqPresetDef(
                id = 1,
                name = "Default",
                bands = DEFAULT_BASELINE_BANDS,
                relativeUi10Gains = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            ),
            EqPresetDef(
                id = 2,
                name = "Pop",
                bands = officialBands(
                    listOf(30, 220, 2800, 12000, 5300, 60),
                    listOf(0f, -8f, 3.5f, 3f, -3f, -3f),
                    listOf(0.4f, 1f, 1f, 0.8f, 2f, 0.5f),
                    listOf(4, 0, 0, 0, 0, 0),
                ),
                relativeUi10Gains = listOf(-2f, -3f, -2f, -0.5f, 0.5f, 1.5f, 0f, -0.5f, 0f, 0f),
            ),
            EqPresetDef(
                id = 3,
                name = "Heavy Bass",
                bands = officialBands(
                    listOf(30, 220, 2800, 12000, 5300, 60),
                    listOf(0f, -8f, 1f, 8f, -5f, 5f),
                    listOf(0.7f, 1f, 1f, 0.8f, 2f, 0.6f),
                    listOf(4, 0, 0, 0, 0, 0),
                ),
                relativeUi10Gains = listOf(3f, 5f, 2.5f, 1f, 0.5f, 1.5f, -1.5f, -2f, 2f, 2.5f),
            ),
            EqPresetDef(
                id = 4,
                name = "Rock",
                bands = officialBands(
                    listOf(30, 220, 2800, 12000, 5300, 60),
                    listOf(0f, -10f, 2f, 3f, -1f, 3f),
                    listOf(0.7f, 1f, 1f, 0.8f, 2f, 0.6f),
                    listOf(4, 0, 0, 0, 0, 0),
                ),
                relativeUi10Gains = listOf(1.5f, 3f, 0.5f, -1.5f, 0f, 1.5f, -1f, -0.5f, 0f, 0f),
            ),
            EqPresetDef(
                id = 5,
                name = "Soft",
                bands = officialBands(
                    listOf(30, 220, 2800, 12000, 5300, 60),
                    listOf(0f, -8f, 1f, 1f, -3f, -2f),
                    listOf(0.4f, 1f, 1f, 0.8f, 2f, 0.5f),
                    listOf(4, 0, 0, 0, 0, 0),
                ),
                relativeUi10Gains = listOf(-1.5f, -2f, -1f, -0.5f, 0f, 1.5f, -2f, -2f, -1.5f, -1f),
            ),
            EqPresetDef(
                id = 6,
                name = "Classic",
                bands = officialBands(
                    listOf(30, 220, 2800, 12000, 5300, 60),
                    listOf(0f, -5f, 1f, 1f, -5f, 2f),
                    listOf(0.7f, 1f, 1f, 0.8f, 2f, 0.6f),
                    listOf(4, 0, 0, 0, 0, 0),
                ),
                relativeUi10Gains = listOf(1f, 2.5f, 2.5f, 3f, 1f, 1.5f, -2f, -3f, -2f, -1f),
            ),
            EqPresetDef(
                id = 10,
                name = "Spatial",
                bands = DEFAULT_BASELINE_BANDS,
                relativeUi10Gains = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            ),
        )

        fun ui10ForPreset(preset: EqPresetDef): EqParams = EqParams(
            presetIndex = preset.id,
            masterGainDb = preset.masterGainDb,
            bands = MELOBUDS_PRO_FREQS.mapIndexed { idx, freq ->
                EqBand(freqHz = freq, gainDb = preset.relativeUi10Gains.getOrElse(idx) { 0f }, q = 1.0f, bandType = 0)
            },
        )

        fun nameForEqType(eqType: Int): String =
            PRESET_CATALOG.firstOrNull { it.id == eqType }?.name ?: "Custom"

        fun forPreset(preset: EqPresetDef): EqParams = EqParams(
            presetIndex = preset.id,
            masterGainDb = preset.masterGainDb,
            bands = preset.bands,
        )

        fun flat(presetIndex: Int = CUSTOM_EQ_TYPE): EqParams = EqParams(
            presetIndex = presetIndex,
            masterGainDb = 0f,
            bands = MELOBUDS_PRO_FREQS.map { EqBand(freqHz = it, gainDb = 0f, q = 1.0f, bandType = 0) },
        )

        /**
         * Combines the user's 10 graphic EQ bands (31Hz-16kHz) with QCY's 6 hidden Default
         * acoustic correction filters — matching official QCYConnectManager.setEQData() lines 489-505.
         */
        fun buildCustomPacketParams(user10: EqParams): EqParams {
            val clean10 = MELOBUDS_PRO_FREQS.map { freq ->
                user10.bands.firstOrNull { it.freqHz == freq }
                    ?: EqBand(freqHz = freq, gainDb = 0f, q = 1.0f, bandType = 0)
            }
            return EqParams(
                presetIndex = CUSTOM_EQ_TYPE,
                masterGainDb = user10.masterGainDb,
                bands = clean10 + DEFAULT_BASELINE_BANDS,
            )
        }

        /**
         * Extracts ONLY the 10 user graphic bands (31Hz-16kHz) from a device EQ readback.
         * If the device is on a built-in QCY preset (no 31Hz-16kHz user bands), returns that
         * preset's true relative 10-band acoustic curve so the UI accurately reflects the sound.
         */
        fun toUi10Bands(raw: EqParams): EqParams {
            val byFreq = raw.bands.filter { it.freqHz in USER_FREQ_SET }.associateBy { it.freqHz }
            if (byFreq.isEmpty()) {
                val preset = PRESET_CATALOG.firstOrNull { it.id == raw.presetIndex }
                if (preset != null) {
                    return ui10ForPreset(preset)
                }
            }
            val ten = MELOBUDS_PRO_FREQS.map { freq ->
                byFreq[freq] ?: EqBand(freqHz = freq, gainDb = 0f, q = 1.0f, bandType = 0)
            }
            return EqParams(
                presetIndex = raw.presetIndex,
                masterGainDb = if (byFreq.isEmpty()) 0f else raw.masterGainDb,
                bands = ten,
            )
        }
    }
}

data class KeyGestureDef(
    val name: String,
    val subtitle: String,
    val leftKeyId: Int,
    val rightKeyId: Int,
    val experimental: Boolean = false,
)

data class KeyFuncOption(
    val cmdId: Int,
    val label: String,
)

object QcyTouchCatalog {
    val STANDARD_GESTURES = listOf(
        KeyGestureDef("Single Tap", "1× touch", 0x01, 0x02),
        KeyGestureDef("Double Tap", "2× touch", 0x03, 0x04),
        KeyGestureDef("Triple Tap", "3× touch", 0x05, 0x06),
    )

    // Official QCY MeloBuds Pro (19786) cmd IDs from QCY server controlPanel JSON
    val OPTIONS = listOf(
        KeyFuncOption(0x00, "Disabled"),
        KeyFuncOption(0x01, "Play / Pause"),
        KeyFuncOption(0x02, "Previous Track"),
        KeyFuncOption(0x03, "Next Track"),
        KeyFuncOption(0x04, "Voice Assistant"),
        KeyFuncOption(0x05, "Volume Up"),
        KeyFuncOption(0x06, "Volume Down"),
        KeyFuncOption(0x07, "Gaming Mode"),
        KeyFuncOption(0x0B, "ANC Mode"), // Official cmd = 11 (0x0B)
    )

    fun labelForFunc(funcId: Int): String =
        OPTIONS.firstOrNull { it.cmdId == funcId }?.label ?: "Unknown (0x${funcId.toString(16)})"
}

object AutoOffCatalog {
    const val DISABLED = 50000
    val PRESETS = listOf(DISABLED, 30, 60, 90, 120)
    fun label(minutes: Int): String =
        if (minutes >= DISABLED || minutes <= 0) "Never" else "$minutes min"
}

/**
 * App-level BLE Intercept overrides for hardware-locked Long Press gestures on QCY MeloBuds Pro.
 */
enum class OverrideAction(
    val id: String,
    val label: String,
    val subtitle: String,
) {
    DEFAULT("default", "Default (Firmware)", "Keep original earbud behavior"),
    DISABLE_REVERT("disable", "Disable / Block", "Auto-revert firmware action immediately"),
    CYCLE_ANC("cycle_anc", "Cycle ANC → Ambient → Off", "Switch noise control modes"),
    TOGGLE_ANC_TRANS("anc_trans", "Toggle ANC ↔ Transparency", "Switch between ANC and Ambient"),
    TOGGLE_ANC_OFF("anc_off", "Toggle ANC ↔ Off", "Switch between ANC and Normal"),
    TOGGLE_GAMING("gaming", "Toggle Gaming Mode", "Low-latency mode on/off"),
    PLAY_PAUSE("play_pause", "Play / Pause", "Control media playback"),
    NEXT_TRACK("next_track", "Next Track", "Skip to next song"),
    PREV_TRACK("prev_track", "Previous Track", "Go to previous song"),
    VOLUME_UP("vol_up", "Volume Up", "Increase media volume"),
    VOLUME_DOWN("vol_down", "Volume Down", "Decrease media volume");

    companion object {
        fun fromId(id: String?): OverrideAction =
            entries.firstOrNull { it.id == id } ?: DEFAULT

        val LEFT_OPTIONS = listOf(
            DEFAULT,
            CYCLE_ANC,
            TOGGLE_ANC_TRANS,
            TOGGLE_ANC_OFF,
            DISABLE_REVERT,
            PLAY_PAUSE,
            NEXT_TRACK,
            PREV_TRACK,
            VOLUME_UP,
            VOLUME_DOWN,
        )

        val RIGHT_OPTIONS = listOf(
            DEFAULT,
            DISABLE_REVERT,
            TOGGLE_GAMING,
            PLAY_PAUSE,
            NEXT_TRACK,
            PREV_TRACK,
            VOLUME_UP,
            VOLUME_DOWN,
        )
    }
}

data class DiscoveredQcyDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val adv: QcyAdvertisement,
)

data class SavedDevice(
    val address: String,
    val name: String,
    val vendorId: Int,
    val controlMac: String,
    val leftBattery: Int,
    val rightBattery: Int,
    val boxBattery: Int,
)

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
}

data class DeviceSession(
    val address: String,
    val name: String,
    val vendorId: Int,
    val productTitle: String,
    val controlMac: String,
    val firmwareVersion: String = "—",
    val rssi: Int = -60,
    val leftBattery: Int = 0,
    val rightBattery: Int = 0,
    val boxBattery: Int = 0,
    val leftCharging: Boolean = false,
    val rightCharging: Boolean = false,
    val boxCharging: Boolean = false,
    val ancMode: AncMode = AncMode.OFF,
    val ancLevel: Int = 0,
    val lastAncSubMode: AncMode = AncMode.INDOOR,
    val gamingMode: Boolean = false,
    val ldac: Boolean = false,
    val dualDevice: Boolean = false,
    val sleepMode: Boolean = false,
    val inEarDetection: Boolean = false,
    val spatialAudio: Boolean = false,
    val findEarbudsActive: Boolean = false,
    val volumeLeft: Int = 50,
    val volumeRight: Int = 50,
    val channelBalance: Int = 50,
    val autoOffMinutes: Int = AutoOffCatalog.DISABLED,
    val eqParams: EqParams = EqParams.flat(1),
    val activeEqPresetName: String = "Default",
    val keyMappings: Map<Int, Int> = emptyMap(),
    val deviceReportedExtendedKeys: Boolean = false,
)

/**
 * JNI bridge to the Rust `qcy-core` native library (`libqcy_core.so`).
 */
object QcyCoreBridge {
    init {
        System.loadLibrary("qcy_core")
    }

    private external fun parseAdvertisement(data: ByteArray): String?
    private external fun parsePacket(packet: ByteArray): String
    private external fun decodeAncAck(mode: Int, subScene: Int, noise: Int): String?
    external fun buildAncCommand(modeId: Int, level: Int): ByteArray
    external fun buildEqPresetSelect(presetIndex: Int): ByteArray
    external fun buildEqDirectPreset(presetIndex: Int): ByteArray
    private external fun parseEqData(data: ByteArray): String?
    external fun buildEqV2Command(
        presetIndex: Int,
        masterGainDb: Float,
        freqs: IntArray,
        gains: FloatArray,
        qs: FloatArray,
        types: IntArray,
    ): ByteArray

    private external fun parseKeyFunctions(data: ByteArray): String
    external fun serializeKeyFunctions(keys: IntArray, funcs: IntArray): ByteArray

    external fun buildLowLatency(enabled: Boolean): ByteArray
    external fun buildLightFlash(enabled: Boolean): ByteArray
    external fun buildVolume(left: Int, right: Int): ByteArray
    external fun buildSoundBalance(value: Int): ByteArray
    external fun buildRename(name: String): ByteArray
    external fun buildResetDefault(): ByteArray
    external fun buildFactoryReset(): ByteArray
    external fun buildLdac(enabled: Boolean): ByteArray
    external fun buildSleepMode(enabled: Boolean): ByteArray
    external fun buildSpatialAudio(enabled: Boolean): ByteArray
    external fun buildInEarDetection(enabled: Boolean): ByteArray
    external fun buildDualDevice(enabled: Boolean): ByteArray
    external fun buildRequestData(cmdId: Int): ByteArray
    external fun buildPowerManager(minutes: Int): ByteArray
    external fun isRebootOpcode(opcode: Int): Boolean

    fun parseAdvertisementModel(data: ByteArray): QcyAdvertisement? {
        val raw = parseAdvertisement(data) ?: return null
        return try {
            val j = JSONObject(raw)
            QcyAdvertisement(
                vendorId = j.getInt("vendorId"),
                productTitle = j.getString("productTitle"),
                leftBattery = j.getInt("leftBattery"),
                rightBattery = j.getInt("rightBattery"),
                boxBattery = j.getInt("boxBattery"),
                leftCharging = j.getBoolean("leftCharging"),
                rightCharging = j.getBoolean("rightCharging"),
                boxCharging = j.getBoolean("boxCharging"),
                controlMac = j.getString("controlMac"),
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parsePacketModels(packet: ByteArray): List<ParsedCommand> {
        val raw = parsePacket(packet)
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val pArr = obj.getJSONArray("params")
                    val params = IntArray(pArr.length()) { idx -> pArr.getInt(idx) }
                    add(ParsedCommand(obj.getInt("opcode"), params))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun decodeAncAckModel(mode: Int, subScene: Int, noise: Int): Pair<AncMode, Int>? {
        val raw = decodeAncAck(mode, subScene, noise) ?: return null
        return try {
            val j = JSONObject(raw)
            val m = AncMode.fromId(j.getInt("modeId")) ?: return null
            m to j.getInt("level")
        } catch (_: Exception) {
            null
        }
    }

    fun parseEqModel(data: ByteArray): EqParams? {
        val raw = parseEqData(data) ?: return null
        return try {
            val j = JSONObject(raw)
            val bArr = j.getJSONArray("bands")
            val bands = buildList(bArr.length()) {
                for (i in 0 until bArr.length()) {
                    val b = bArr.getJSONObject(i)
                    add(
                        EqBand(
                            freqHz = b.getInt("freqHz"),
                            gainDb = b.getDouble("gainDb").toFloat(),
                            q = b.getDouble("q").toFloat(),
                            bandType = b.getInt("bandType"),
                        )
                    )
                }
            }
            EqParams(
                presetIndex = j.getInt("presetIndex"),
                masterGainDb = j.getDouble("masterGainDb").toFloat(),
                bands = bands,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun buildEqV2Packet(params: EqParams): ByteArray {
        val freqs = IntArray(params.bands.size) { params.bands[it].freqHz }
        val gains = FloatArray(params.bands.size) { params.bands[it].gainDb }
        val qs = FloatArray(params.bands.size) { params.bands[it].q }
        val types = IntArray(params.bands.size) { params.bands[it].bandType }
        return buildEqV2Command(params.presetIndex, params.masterGainDb, freqs, gains, qs, types)
    }

    fun parseKeyFunctionsModel(data: ByteArray): Map<Int, Int> {
        val raw = parseKeyFunctions(data)
        return try {
            val j = JSONObject(raw)
            val out = mutableMapOf<Int, Int>()
            val keys = j.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k.toInt()] = j.getInt(k)
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun serializeKeyFunctionsMap(map: Map<Int, Int>): ByteArray {
        val sorted = map.entries.sortedBy { it.key }
        val keys = IntArray(sorted.size) { sorted[it].key }
        val funcs = IntArray(sorted.size) { sorted[it].value }
        return serializeKeyFunctions(keys, funcs)
    }
}
