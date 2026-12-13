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
    val name: String,
    val gainsDb: List<Float>,
    val isDefaultFlat: Boolean = false,
)

data class EqParams(
    val presetIndex: Int,
    val masterGainDb: Float,
    val bands: List<EqBand>,
) {
    companion object {
        val MELOBUDS_PRO_FREQS = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        val MELOBUDS_PRO_PRESETS = listOf(
            "Spatial",
            "Default",
            "Pop",
            "Heavy Bass",
            "Rock",
            "Soft",
            "Classic",
        )

        val PRESET_CATALOG = listOf(
            EqPresetDef("Default", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), isDefaultFlat = true),
            EqPresetDef("Pop", listOf(-1f, 1.5f, 3.5f, 4f, 2f, 0f, -1f, 1f, 2.5f, 3f)),
            EqPresetDef("Heavy Bass", listOf(6f, 5.5f, 4f, 2f, 0f, 0f, 0.5f, 1f, 1.5f, 1f)),
            EqPresetDef("Rock", listOf(4.5f, 3.5f, 1.5f, -1f, -1.5f, 0.5f, 2.5f, 4f, 4.5f, 4f)),
            EqPresetDef("Soft", listOf(1f, 1.5f, 1f, 0f, -1f, -1.5f, -1f, 0.5f, 1.5f, 2f)),
            EqPresetDef("Classic", listOf(3f, 2.5f, 1f, 0f, 0f, 0f, -1f, -1.5f, 1f, 2.5f)),
            EqPresetDef("Spatial", listOf(2f, 1f, 0f, -1f, 0f, 1.5f, 3f, 3.5f, 4f, 3f)),
        )

        fun forPreset(preset: EqPresetDef): EqParams = EqParams(
            presetIndex = if (preset.isDefaultFlat) 1 else 2,
            masterGainDb = 0f,
            bands = MELOBUDS_PRO_FREQS.mapIndexed { idx, freq ->
                EqBand(freqHz = freq, gainDb = preset.gainsDb.getOrElse(idx) { 0f }, q = 1.5f, bandType = 0)
            },
        )

        fun flat(presetIndex: Int = 1): EqParams = EqParams(
            presetIndex = presetIndex,
            masterGainDb = 0f,
            bands = MELOBUDS_PRO_FREQS.map { EqBand(freqHz = it, gainDb = 0f, q = 1.5f, bandType = 0) },
        )
    }
}

data class KeyGestureDef(
    val name: String,
    val subtitle: String,
    val leftKeyId: Int,
    val rightKeyId: Int,
    val experimental: Boolean = false,
)

object QcyTouchCatalog {
    val STANDARD_GESTURES = listOf(
        KeyGestureDef("Single Tap", "1× touch", 0x01, 0x02),
        KeyGestureDef("Double Tap", "2× touch", 0x03, 0x04),
        KeyGestureDef("Triple Tap", "3× touch", 0x05, 0x06),
    )

    val EXPERIMENTAL_GESTURES = listOf(
        KeyGestureDef("Long Press", "Hold 1.5s (FW dependent)", 0x09, 0x0A, experimental = true),
        KeyGestureDef("Quad Tap", "4× touch (FW dependent)", 0x07, 0x08, experimental = true),
    )

    val FUNCTIONS = listOf(
        "Disabled",
        "Play / Pause",
        "Previous Track",
        "Next Track",
        "Voice Assistant",
        "Volume Up",
        "Volume Down",
        "Gaming Mode",
        "ANC Mode",
    )

    fun labelForFunc(funcId: Int): String =
        FUNCTIONS.getOrElse(funcId) { "Disabled" }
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
