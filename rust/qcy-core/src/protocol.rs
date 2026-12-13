/// QCY BLE GATT UUIDs & protocol constants.
pub const QCY_COMPANY_ID: u16 = 0x521c;
pub const MELOBUDS_PRO_VENDOR_ID: u16 = 19786;

/// Opcodes that reboot the earbuds after being sent (LDAC, Dual-Device).
pub fn is_reboot_opcode(opcode: u8) -> bool {
    matches!(opcode, 0x23 | 0x24)
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParsedCommand {
    pub opcode: u8,
    pub params: Vec<u8>,
}

/// Builds a QCY 0xFF-framed command packet for characteristic 00001001.
pub fn pack_command(opcode: u8, parameters: &[u8]) -> Vec<u8> {
    let body_len = 2 + parameters.len();
    let mut out = Vec::with_capacity(2 + body_len);
    out.push(0xFF);
    out.push(body_len as u8);
    out.push(opcode);
    out.push(parameters.len() as u8);
    out.extend_from_slice(parameters);
    out
}

/// Parses one or more commands from a 0xFF-framed notification payload.
pub fn parse_packet(packet: &[u8]) -> Vec<ParsedCommand> {
    if packet.len() < 4 || packet[0] != 0xFF {
        return Vec::new();
    }
    let body_len = packet[1] as usize;
    if body_len + 2 != packet.len() {
        return Vec::new();
    }

    let mut commands = Vec::new();
    let mut offset = 2;
    while offset < packet.len() {
        if offset + 2 > packet.len() {
            break;
        }
        let opcode = packet[offset];
        let param_len = packet[offset + 1] as usize;
        offset += 2;
        if offset + param_len > packet.len() {
            break;
        }
        commands.push(ParsedCommand {
            opcode,
            params: packet[offset..offset + param_len].to_vec(),
        });
        offset += param_len;
    }
    commands
}

/// QCY toggles use 0x01 = on, 0x02 = off.
pub fn toggle_value_from_byte(byte: u8) -> bool {
    byte == 0x01
}

pub fn build_toggle_command(opcode: u8, enabled: bool) -> Vec<u8> {
    pack_command(opcode, &[if enabled { 0x01 } else { 0x02 }])
}

pub fn build_low_latency_command(enabled: bool) -> Vec<u8> {
    build_toggle_command(0x09, enabled)
}

pub fn build_light_flash_command(enabled: bool) -> Vec<u8> {
    pack_command(0x05, &[if enabled { 0x01 } else { 0x00 }])
}

pub fn build_volume_command(left: u8, right: u8) -> Vec<u8> {
    pack_command(0x08, &[left.min(100), right.min(100), 0x00])
}

pub fn build_sound_balance_command(value: u8) -> Vec<u8> {
    pack_command(0x16, &[value.min(100)])
}

pub fn build_rename_command(name: &str) -> Vec<u8> {
    pack_command(0x18, name.as_bytes())
}

pub fn build_reset_default_command() -> Vec<u8> {
    pack_command(0x01, &[])
}

pub fn build_factory_reset_command() -> Vec<u8> {
    pack_command(0x03, &[])
}

pub fn build_ldac_command(enabled: bool) -> Vec<u8> {
    build_toggle_command(0x23, enabled)
}

pub fn build_sleep_mode_command(enabled: bool) -> Vec<u8> {
    build_toggle_command(0x10, enabled)
}

pub fn build_spatial_audio_command(enabled: bool) -> Vec<u8> {
    build_toggle_command(0x2d, enabled)
}

pub fn build_in_ear_detection_command(enabled: bool) -> Vec<u8> {
    build_toggle_command(0x06, enabled)
}

pub fn build_dual_device_command(enabled: bool) -> Vec<u8> {
    build_toggle_command(0x24, enabled)
}

pub fn build_request_data_command(cmd_id: u8) -> Vec<u8> {
    pack_command(0xfe, &[cmd_id])
}

pub fn build_power_manager_command(minutes: u16) -> Vec<u8> {
    let lo = (minutes & 0xff) as u8;
    let hi = ((minutes >> 8) & 0xff) as u8;
    pack_command(0x14, &[lo, hi, 0x00, 0x00])
}

pub fn parse_power_off_minutes(params: &[u8]) -> u16 {
    if params.len() < 2 {
        return 50000;
    }
    (params[0] as u16) | ((params[1] as u16) << 8)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_pack_and_parse_single() {
        let pkt = build_low_latency_command(true);
        assert_eq!(pkt, vec![0xFF, 0x03, 0x09, 0x01, 0x01]);
        let parsed = parse_packet(&pkt);
        assert_eq!(parsed.len(), 1);
        assert_eq!(parsed[0].opcode, 0x09);
        assert_eq!(parsed[0].params, vec![0x01]);
    }

    #[test]
    fn test_parse_multi_command_packet() {
        let pkt = vec![0xFF, 0x06, 0x09, 0x01, 0x01, 0x10, 0x01, 0x02];
        let parsed = parse_packet(&pkt);
        assert_eq!(parsed.len(), 2);
        assert_eq!(parsed[0].opcode, 0x09);
        assert!(toggle_value_from_byte(parsed[0].params[0]));
        assert_eq!(parsed[1].opcode, 0x10);
        assert!(!toggle_value_from_byte(parsed[1].params[0]));
    }
}
