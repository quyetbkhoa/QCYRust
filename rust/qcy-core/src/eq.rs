use crate::protocol::pack_command;

pub const MELOBUDS_PRO_FREQS: [u16; 10] = [31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000];

#[derive(Debug, Clone, PartialEq)]
pub struct EqBand {
    pub freq_hz: u16,
    pub gain_db: f32,
    pub q: f32,
    pub band_type: u8,
}

#[derive(Debug, Clone, PartialEq)]
pub struct EqParams {
    pub preset_index: u8,
    pub master_gain_db: f32,
    pub bands: Vec<EqBand>,
}

fn clamp_gain_centidb(db: f32, limit_db: f32) -> i16 {
    let centidb = (db * 100.0).round() as i32;
    let hard = centidb.clamp(-1270, 1270);
    let lim = (limit_db * 100.0).round() as i32;
    hard.clamp(-lim, lim) as i16
}

fn read_i16_le(data: &[u8], offset: usize) -> i16 {
    i16::from_le_bytes([data[offset], data[offset + 1]])
}

fn read_u16_le(data: &[u8], offset: usize) -> u16 {
    u16::from_le_bytes([data[offset], data[offset + 1]])
}

pub fn parse_eq_v2_params(params: &[u8]) -> Option<EqParams> {
    if params.len() < 3 {
        return None;
    }
    let preset_index = params[0];
    let master_gain_db = read_i16_le(params, 1) as f32 / 100.0;
    let mut bands = Vec::new();
    let mut offset = 3;
    while offset + 7 <= params.len() {
        let freq_hz = read_u16_le(params, offset);
        let gain_db = read_i16_le(params, offset + 2) as f32 / 100.0;
        let q = read_u16_le(params, offset + 4) as f32 / 100.0;
        let band_type = params[offset + 6];
        if (20..=20000).contains(&freq_hz) {
            bands.push(EqBand {
                freq_hz,
                gain_db,
                q: if q > 0.0 { q } else { 1.0 },
                band_type,
            });
        }
        offset += 7;
    }
    if bands.is_empty() {
        None
    } else {
        Some(EqParams {
            preset_index,
            master_gain_db,
            bands,
        })
    }
}

pub fn parse_eq_v1_params(params: &[u8]) -> Option<EqParams> {
    if params.len() < 3 {
        return None;
    }
    let preset_index = params[0];
    let master_gain_db = read_i16_le(params, 1) as f32 / 100.0;
    let mut bands = Vec::new();
    let mut offset = 3;
    while offset + 6 <= params.len() {
        let freq_hz = read_u16_le(params, offset);
        let gain_db = read_i16_le(params, offset + 2) as f32 / 100.0;
        let q = read_u16_le(params, offset + 4) as f32 / 100.0;
        if (20..=20000).contains(&freq_hz) {
            bands.push(EqBand {
                freq_hz,
                gain_db,
                q: if q > 0.0 { q } else { 1.0 },
                band_type: 0,
            });
        }
        offset += 6;
    }
    if bands.is_empty() {
        None
    } else {
        Some(EqParams {
            preset_index,
            master_gain_db,
            bands,
        })
    }
}

pub fn parse_eq_data(data: &[u8]) -> Option<EqParams> {
    parse_eq_v2_params(data).or_else(|| parse_eq_v1_params(data))
}

pub fn build_eq_preset_select_command(preset_index: u8) -> Vec<u8> {
    pack_command(0x22, &[preset_index, 0x00, 0x00])
}

pub fn build_eq_direct_preset(preset_index: u8) -> Vec<u8> {
    vec![preset_index]
}

pub fn build_eq_v2_body(params: &EqParams, gain_limit_db: f32) -> Vec<u8> {
    // Firmware ignores custom band records when preset_index == 1 (factory Default curve).
    // Use custom preset type 2 whenever sending custom non-flat EQ from Default.
    let is_non_flat = params.master_gain_db.abs() > 0.01
        || params.bands.iter().any(|b| b.gain_db.abs() > 0.01);
    let effective_preset = if params.preset_index == 1 && is_non_flat {
        2
    } else {
        params.preset_index
    };
    let valid_bands: Vec<&EqBand> = params
        .bands
        .iter()
        .filter(|b| (20..=20000).contains(&b.freq_hz))
        .take(10)
        .collect();

    let mut out = Vec::with_capacity(3 + valid_bands.len() * 7);
    out.push(effective_preset);
    let master = (params.master_gain_db * 100.0).round() as i16;
    out.extend_from_slice(&master.to_le_bytes());
    for b in valid_bands {
        out.extend_from_slice(&b.freq_hz.to_le_bytes());
        let g = clamp_gain_centidb(b.gain_db, gain_limit_db);
        out.extend_from_slice(&g.to_le_bytes());
        let q = (b.q * 100.0).round().clamp(1.0, 65535.0) as u16;
        out.extend_from_slice(&q.to_le_bytes());
        out.push(b.band_type);
    }
    out
}

pub fn build_eq_v2_command(params: &EqParams) -> Vec<u8> {
    pack_command(0x22, &build_eq_v2_body(params, 12.7))
}

impl EqParams {
    pub fn to_json(&self) -> String {
        let mut s = format!(
            "{{\"presetIndex\":{},\"masterGainDb\":{:.2},\"bands\":[",
            self.preset_index, self.master_gain_db
        );
        for (i, b) in self.bands.iter().enumerate() {
            if i > 0 {
                s.push(',');
            }
            s.push_str(&format!(
                "{{\"freqHz\":{},\"gainDb\":{:.2},\"q\":{:.2},\"bandType\":{}}}",
                b.freq_hz, b.gain_db, b.q, b.band_type
            ));
        }
        s.push_str("]}");
        s
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_eq_roundtrip() {
        let params = EqParams {
            preset_index: 1,
            master_gain_db: 0.5,
            bands: vec![
                EqBand { freq_hz: 31, gain_db: 4.5, q: 1.0, band_type: 0 },
                EqBand { freq_hz: 1000, gain_db: -3.25, q: 1.4, band_type: 0 },
            ],
        };
        let body = build_eq_v2_body(&params, 8.0);
        let parsed = parse_eq_v2_params(&body).unwrap();
        // Non-flat custom EQ from Default (1) automatically promotes to custom preset type (2)
        assert_eq!(parsed.preset_index, 2);
        assert!((parsed.master_gain_db - 0.5).abs() < 0.01);
        assert_eq!(parsed.bands.len(), 2);
        assert_eq!(parsed.bands[0].freq_hz, 31);
        assert!((parsed.bands[0].gain_db - 4.5).abs() < 0.01);
        assert!((parsed.bands[1].gain_db + 3.25).abs() < 0.01);
    }
}
