use crate::json_escape;
use crate::protocol::MELOBUDS_PRO_VENDOR_ID;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct QcyAdvertisement {
    pub vendor_id: u16,
    pub product_title: String,
    pub left_battery: u8,
    pub right_battery: u8,
    pub box_battery: u8,
    pub left_charging: bool,
    pub right_charging: bool,
    pub box_charging: bool,
    pub control_mac: String,
}

pub fn product_title_for_vendor(vendor_id: u16) -> String {
    match vendor_id {
        MELOBUDS_PRO_VENDOR_ID => "QCY MeloBuds Pro".to_string(),
        23155 => "QCY MeloBuds Neo".to_string(),
        21020 => "QCY MeloBuds".to_string(),
        other => format!("QCY Device ({})", other),
    }
}

pub fn parse_advertisement(data: &[u8]) -> Option<QcyAdvertisement> {
    if data.len() < 20 {
        return None;
    }

    let vendor_id = ((data[0] as u16) << 8) | (data[1] as u16);
    let left = data[5];
    let right = data[6];
    let box_b = data[7];

    let control_mac = format!(
        "{:02x}:{:02x}:{:02x}:{:02x}:{:02x}:{:02x}",
        data[12], data[11], data[13], data[16], data[15], data[14]
    );

    Some(QcyAdvertisement {
        vendor_id,
        product_title: product_title_for_vendor(vendor_id),
        left_battery: left & 0x7F,
        right_battery: right & 0x7F,
        box_battery: box_b & 0x7F,
        left_charging: (left & 0x80) != 0,
        right_charging: (right & 0x80) != 0,
        box_charging: (box_b & 0x80) != 0,
        control_mac,
    })
}

impl QcyAdvertisement {
    pub fn to_json(&self) -> String {
        format!(
            "{{\"vendorId\":{},\"productTitle\":\"{}\",\"leftBattery\":{},\"rightBattery\":{},\"boxBattery\":{},\"leftCharging\":{},\"rightCharging\":{},\"boxCharging\":{},\"controlMac\":\"{}\"}}",
            self.vendor_id,
            json_escape(&self.product_title),
            self.left_battery,
            self.right_battery,
            self.box_battery,
            self.left_charging,
            self.right_charging,
            self.box_charging,
            json_escape(&self.control_mac),
        )
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parse_melobuds_pro_adv() {
        let mut data = vec![0u8; 20];
        // 19786 = 0x4D4A
        data[0] = 0x4D;
        data[1] = 0x4A;
        data[5] = 0x80 | 85; // left 85% charging
        data[6] = 90;        // right 90% not charging
        data[7] = 0x80 | 60; // box 60% charging
        data[11] = 0x22;
        data[12] = 0x11;
        data[13] = 0x33;
        data[14] = 0x66;
        data[15] = 0x55;
        data[16] = 0x44;

        let adv = parse_advertisement(&data).unwrap();
        assert_eq!(adv.vendor_id, 19786);
        assert_eq!(adv.product_title, "QCY MeloBuds Pro");
        assert_eq!(adv.left_battery, 85);
        assert!(adv.left_charging);
        assert_eq!(adv.right_battery, 90);
        assert!(!adv.right_charging);
        assert_eq!(adv.box_battery, 60);
        assert!(adv.box_charging);
        assert_eq!(adv.control_mac, "11:22:33:44:55:66");
    }
}
