use std::collections::BTreeMap;

use jni::objects::{JByteArray, JClass, JFloatArray, JIntArray, JString};
use jni::sys::{jboolean, jbyteArray, jfloat, jint, jstring};
use jni::JNIEnv;

use crate::adv::parse_advertisement;
use crate::anc::{build_anc_command, AncMode};
use crate::eq::{
    build_eq_direct_preset, build_eq_preset_select_command, build_eq_v2_command, parse_eq_data,
    EqBand, EqParams,
};
use crate::keys::{key_map_to_json, parse_key_function_data, serialize_key_functions};
use crate::protocol::{
    build_dual_device_command, build_factory_reset_command, build_in_ear_detection_command,
    build_ldac_command, build_light_flash_command, build_low_latency_command,
    build_power_manager_command, build_rename_command, build_request_data_command,
    build_reset_default_command, build_sleep_mode_command, build_sound_balance_command,
    build_spatial_audio_command, build_volume_command, is_reboot_opcode, parse_packet,
};

fn vec_to_jbytearray(env: &JNIEnv, bytes: &[u8]) -> jbyteArray {
    env.byte_array_from_slice(bytes)
        .map(|arr| arr.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn str_to_jstring(env: &JNIEnv, s: &str) -> jstring {
    env.new_string(s)
        .map(|js| js.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_parseAdvertisement(
    env: JNIEnv,
    _class: JClass,
    data: JByteArray,
) -> jstring {
    let bytes = match env.convert_byte_array(data) {
        Ok(b) => b,
        Err(_) => return std::ptr::null_mut(),
    };
    match parse_advertisement(&bytes) {
        Some(adv) => str_to_jstring(&env, &adv.to_json()),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_parsePacket(
    env: JNIEnv,
    _class: JClass,
    packet: JByteArray,
) -> jstring {
    let bytes = match env.convert_byte_array(packet) {
        Ok(b) => b,
        Err(_) => return str_to_jstring(&env, "[]"),
    };
    let cmds = parse_packet(&bytes);
    let mut json = String::from("[");
    for (i, c) in cmds.iter().enumerate() {
        if i > 0 {
            json.push(',');
        }
        json.push_str(&format!("{{\"opcode\":{},\"params\":[", c.opcode));
        for (j, p) in c.params.iter().enumerate() {
            if j > 0 {
                json.push(',');
            }
            json.push_str(&p.to_string());
        }
        json.push_str("]}");
    }
    json.push(']');
    str_to_jstring(&env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_decodeAncAck(
    env: JNIEnv,
    _class: JClass,
    mode: jint,
    sub_scene: jint,
    noise: jint,
) -> jstring {
    match AncMode::from_ack(mode as u8, sub_scene as u8, noise as u8) {
        Some((m, lvl)) => str_to_jstring(
            &env,
            &format!("{{\"modeId\":{},\"level\":{}}}", m as u8, lvl),
        ),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildAncCommand(
    env: JNIEnv,
    _class: JClass,
    mode_id: jint,
    level: jint,
) -> jbyteArray {
    let mode = AncMode::from_id(mode_id as u8).unwrap_or(AncMode::Off);
    let lvl = if level < 0 { None } else { Some(level as u8) };
    vec_to_jbytearray(&env, &build_anc_command(mode, lvl))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildEqPresetSelect(
    env: JNIEnv,
    _class: JClass,
    preset_index: jint,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_eq_preset_select_command(preset_index as u8))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildEqDirectPreset(
    env: JNIEnv,
    _class: JClass,
    preset_index: jint,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_eq_direct_preset(preset_index as u8))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_parseEqData(
    env: JNIEnv,
    _class: JClass,
    data: JByteArray,
) -> jstring {
    let bytes = match env.convert_byte_array(data) {
        Ok(b) => b,
        Err(_) => return std::ptr::null_mut(),
    };
    match parse_eq_data(&bytes) {
        Some(eq) => str_to_jstring(&env, &eq.to_json()),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildEqV2Command(
    env: JNIEnv,
    _class: JClass,
    preset_index: jint,
    master_gain_db: jfloat,
    freqs: JIntArray,
    gains: JFloatArray,
    qs: JFloatArray,
    types: JIntArray,
) -> jbyteArray {
    let len = env.get_array_length(&freqs).unwrap_or(0) as usize;
    let mut f_buf = vec![0i32; len];
    let mut g_buf = vec![0f32; len];
    let mut q_buf = vec![1f32; len];
    let mut t_buf = vec![0i32; len];
    let _ = env.get_int_array_region(&freqs, 0, &mut f_buf);
    let _ = env.get_float_array_region(&gains, 0, &mut g_buf);
    let _ = env.get_float_array_region(&qs, 0, &mut q_buf);
    let _ = env.get_int_array_region(&types, 0, &mut t_buf);

    let mut bands = Vec::with_capacity(len);
    for i in 0..len {
        bands.push(EqBand {
            freq_hz: f_buf[i].clamp(1, 65535) as u16,
            gain_db: g_buf[i],
            q: q_buf[i],
            band_type: t_buf[i].clamp(0, 255) as u8,
        });
    }
    let params = EqParams {
        preset_index: preset_index as u8,
        master_gain_db,
        bands,
    };
    vec_to_jbytearray(&env, &build_eq_v2_command(&params))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_parseKeyFunctions(
    env: JNIEnv,
    _class: JClass,
    data: JByteArray,
) -> jstring {
    let bytes = match env.convert_byte_array(data) {
        Ok(b) => b,
        Err(_) => return str_to_jstring(&env, "{}"),
    };
    let map = parse_key_function_data(&bytes);
    str_to_jstring(&env, &key_map_to_json(&map))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_serializeKeyFunctions(
    env: JNIEnv,
    _class: JClass,
    keys: JIntArray,
    funcs: JIntArray,
) -> jbyteArray {
    let len = env.get_array_length(&keys).unwrap_or(0) as usize;
    let mut k_buf = vec![0i32; len];
    let mut f_buf = vec![0i32; len];
    let _ = env.get_int_array_region(&keys, 0, &mut k_buf);
    let _ = env.get_int_array_region(&funcs, 0, &mut f_buf);
    let mut map = BTreeMap::new();
    for i in 0..len {
        map.insert(k_buf[i] as u8, f_buf[i] as u8);
    }
    vec_to_jbytearray(&env, &serialize_key_functions(&map))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildLowLatency(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_low_latency_command(enabled != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildLightFlash(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_light_flash_command(enabled != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildVolume(
    env: JNIEnv,
    _class: JClass,
    left: jint,
    right: jint,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_volume_command(left as u8, right as u8))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildSoundBalance(
    env: JNIEnv,
    _class: JClass,
    value: jint,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_sound_balance_command(value as u8))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildRename(
    mut env: JNIEnv,
    _class: JClass,
    name: JString,
) -> jbyteArray {
    let s: String = env.get_string(&name).map(|js| js.into()).unwrap_or_default();
    vec_to_jbytearray(&env, &build_rename_command(&s))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildResetDefault(
    env: JNIEnv,
    _class: JClass,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_reset_default_command())
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildFactoryReset(
    env: JNIEnv,
    _class: JClass,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_factory_reset_command())
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildLdac(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_ldac_command(enabled != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildSleepMode(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_sleep_mode_command(enabled != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildSpatialAudio(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_spatial_audio_command(enabled != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildInEarDetection(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_in_ear_detection_command(enabled != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildDualDevice(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_dual_device_command(enabled != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildRequestData(
    env: JNIEnv,
    _class: JClass,
    cmd_id: jint,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_request_data_command(cmd_id as u8))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_buildPowerManager(
    env: JNIEnv,
    _class: JClass,
    minutes: jint,
) -> jbyteArray {
    vec_to_jbytearray(&env, &build_power_manager_command(minutes.clamp(0, 65535) as u16))
}

#[no_mangle]
pub extern "system" fn Java_com_quyetbkhoa_qcyrust_core_QcyCoreBridge_isRebootOpcode(
    _env: JNIEnv,
    _class: JClass,
    opcode: jint,
) -> jboolean {
    if is_reboot_opcode(opcode as u8) { 1 } else { 0 }
}
