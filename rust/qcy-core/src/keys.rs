use std::collections::BTreeMap;

/// Touch control Key IDs (QCY protocol, characteristic 0000000D).
pub mod key_id {
    pub const LEFT_SINGLE: u8 = 0x01;
    pub const RIGHT_SINGLE: u8 = 0x02;
    pub const LEFT_DOUBLE: u8 = 0x03;
    pub const RIGHT_DOUBLE: u8 = 0x04;
    pub const LEFT_TRIPLE: u8 = 0x05;
    pub const RIGHT_TRIPLE: u8 = 0x06;
    // Extended / Experimental QCY protocol gestures (firmware-dependent on MeloBuds Pro):
    pub const LEFT_QUAD: u8 = 0x07;
    pub const RIGHT_QUAD: u8 = 0x08;
    pub const LEFT_LONG_PRESS: u8 = 0x09;
    pub const RIGHT_LONG_PRESS: u8 = 0x0A;
}

/// Official QCY MeloBuds Pro (19786) Function IDs from QCY server controlPanel JSON.
pub mod func_id {
    pub const NONE: u8 = 0x00;
    pub const PLAY_PAUSE: u8 = 0x01;
    pub const PREVIOUS: u8 = 0x02;
    pub const NEXT: u8 = 0x03;
    pub const VOICE_ASSISTANT: u8 = 0x04;
    pub const VOLUME_UP: u8 = 0x05;
    pub const VOLUME_DOWN: u8 = 0x06;
    pub const GAME_MODE: u8 = 0x07;
    pub const ANC_MODE: u8 = 0x0B; // 11 (official QCY cmd=11, NOT 8!)
}

pub fn parse_key_function_data(data: &[u8]) -> BTreeMap<u8, u8> {
    let mut map = BTreeMap::new();
    let mut i = 0;
    while i + 1 < data.len() {
        let k = data[i];
        let v = data[i + 1];
        // Ignore trailing 0x00 padding pairs from fixed-size 20-byte firmware buffers
        if k != 0x00 {
            map.insert(k, v);
        }
        i += 2;
    }
    map
}

pub fn serialize_key_functions(mappings: &BTreeMap<u8, u8>) -> Vec<u8> {
    let mut out = Vec::with_capacity(mappings.len() * 2);
    for (&k, &v) in mappings {
        if k != 0x00 {
            out.push(k);
            out.push(v);
        }
    }
    out
}

pub fn key_map_to_json(mappings: &BTreeMap<u8, u8>) -> String {
    let mut s = String::from("{");
    for (idx, (k, v)) in mappings.iter().enumerate() {
        if idx > 0 {
            s.push(',');
        }
        s.push_str(&format!("\"{}\":{}", k, v));
    }
    s.push('}');
    s
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_key_function_roundtrip_with_long_press() {
        let raw = vec![
            key_id::LEFT_SINGLE, func_id::VOLUME_DOWN,
            key_id::RIGHT_SINGLE, func_id::VOLUME_UP,
            key_id::LEFT_LONG_PRESS, func_id::ANC_MODE,
            key_id::RIGHT_LONG_PRESS, func_id::VOICE_ASSISTANT,
        ];
        let parsed = parse_key_function_data(&raw);
        assert_eq!(parsed.get(&key_id::LEFT_LONG_PRESS), Some(&func_id::ANC_MODE));
        assert_eq!(serialize_key_functions(&parsed), raw);
    }
}
