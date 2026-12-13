use crate::protocol::pack_command;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum AncMode {
    Off = 0,
    Indoor = 1,
    Commuting = 2,
    Noisy = 3,
    AntiWind = 4,
    Adaptive = 5,
    Transparency = 6,
}

impl AncMode {
    pub fn from_id(id: u8) -> Option<Self> {
        match id {
            0 => Some(Self::Off),
            1 => Some(Self::Indoor),
            2 => Some(Self::Commuting),
            3 => Some(Self::Noisy),
            4 => Some(Self::AntiWind),
            5 => Some(Self::Adaptive),
            6 => Some(Self::Transparency),
            _ => None,
        }
    }

    pub fn base_packed(self) -> u32 {
        match self {
            Self::Off => 131072,
            Self::Indoor => 65792,
            Self::Commuting => 66048,
            Self::Noisy => 66304,
            Self::AntiWind => 66560,
            Self::Adaptive => 66816,
            Self::Transparency => 196864,
        }
    }

    pub fn levels(self) -> u8 {
        match self {
            Self::Indoor | Self::Commuting | Self::Noisy => 3,
            Self::Transparency => 7,
            _ => 1,
        }
    }

    pub fn default_level(self) -> u8 {
        match self {
            Self::Indoor | Self::Commuting | Self::Noisy => 2,
            Self::Transparency => 4,
            _ => 0,
        }
    }

    pub fn packed_at(self, level: u8) -> u32 {
        let clamped = level.min(self.levels().saturating_sub(1));
        self.base_packed() + (clamped as u32)
    }

    pub fn from_ack(mode: u8, sub_scene: u8, noise: u8) -> Option<(Self, u8)> {
        let all = [
            Self::Off,
            Self::Indoor,
            Self::Commuting,
            Self::Noisy,
            Self::AntiWind,
            Self::Adaptive,
            Self::Transparency,
        ];
        for m in all {
            let (m_mode, m_sub, _) = unpack_packed(m.base_packed());
            if m_mode == mode && m_sub == sub_scene && noise < m.levels() {
                return Some((m, noise));
            }
        }
        if mode == 3 && (sub_scene == 1 || sub_scene == 2) {
            return Some((Self::Transparency, noise.min(6)));
        }
        if mode == 2 && sub_scene == 0 && noise == 0 {
            return Some((Self::Off, 0));
        }
        if mode == 1 && sub_scene == 1 {
            return Some((Self::Indoor, noise.min(2)));
        }
        if mode == 1 && sub_scene == 2 {
            return Some((Self::Commuting, noise.min(2)));
        }
        if mode == 1 && sub_scene == 5 {
            return Some((Self::Adaptive, 0));
        }
        None
    }
}

pub fn unpack_packed(packed: u32) -> (u8, u8, u8) {
    (
        ((packed >> 16) & 0xFF) as u8,
        ((packed >> 8) & 0xFF) as u8,
        (packed & 0xFF) as u8,
    )
}

pub fn build_anc_command(mode: AncMode, level: Option<u8>) -> Vec<u8> {
    let lvl = level.unwrap_or_else(|| mode.default_level());
    let (m, mut sub, noise) = unpack_packed(mode.packed_at(lvl));
    // Official app remaps transparency (3,1,0) -> (3,2,0).
    if m == 3 && sub == 1 && noise == 0 {
        sub = 2;
    }
    pack_command(0x17, &[m, sub, noise])
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_anc_commands_and_ack() {
        let cmd = build_anc_command(AncMode::Transparency, Some(0));
        // 196864 = 0x030100 -> remapped to (3, 2, 0)
        assert_eq!(cmd, vec![0xFF, 0x05, 0x17, 0x03, 0x03, 0x02, 0x00]);
        assert_eq!(AncMode::from_ack(3, 2, 0), Some((AncMode::Transparency, 0)));

        let cmd_indoor = build_anc_command(AncMode::Indoor, Some(2));
        assert_eq!(cmd_indoor, vec![0xFF, 0x05, 0x17, 0x03, 0x01, 0x01, 0x02]);
        assert_eq!(AncMode::from_ack(1, 1, 2), Some((AncMode::Indoor, 2)));
    }
}
