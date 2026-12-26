//! Java's "modified UTF-8", the text format inside NBT files. It differs from UTF-8 in two
//! places: an emoji (any character above U+FFFF) is written as two halves of three bytes each,
//! and the zero character as two bytes. Java refuses a whole file with a plain UTF-8 emoji in it.

/// `text` in at most `max` bytes; longer text is cut between characters.
pub fn encode(text: &str, max: usize) -> Vec<u8> {
    let mut out = Vec::with_capacity(text.len());
    for c in text.chars() {
        let before = out.len();
        let mut halves = [0u16; 2];
        for &mut unit in c.encode_utf16(&mut halves) {
            match unit {
                0x01..=0x7F => out.push(unit as u8),
                0 | 0x80..=0x7FF => {
                    out.push(0xC0 | (unit >> 6) as u8);
                    out.push(0x80 | (unit & 0x3F) as u8);
                }
                _ => {
                    out.push(0xE0 | (unit >> 12) as u8);
                    out.push(0x80 | (unit >> 6 & 0x3F) as u8);
                    out.push(0x80 | (unit & 0x3F) as u8);
                }
            }
        }
        if out.len() > max {
            out.truncate(before);
            break;
        }
    }
    out
}

/// Reads modified UTF-8, and plain UTF-8 too: older launcher versions wrote it. Bytes that are
/// neither become `\u{FFFD}`.
pub fn decode(bytes: &[u8]) -> String {
    // Plain UTF-8 is the same for all but emoji and zeros, and those don't pass as UTF-8.
    if let Ok(s) = std::str::from_utf8(bytes) {
        return s.to_owned();
    }
    let mut units: Vec<u16> = Vec::with_capacity(bytes.len());
    let mut rest = bytes;
    while let Some(&first) = rest.first() {
        let more = |i: usize| {
            rest.get(i)
                .filter(|b| *b & 0xC0 == 0x80)
                .map(|b| u16::from(b & 0x3F))
        };
        let (unit, len) = match first {
            0x00..=0x7F => (Some(u16::from(first)), 1),
            0xC0..=0xDF => (more(1).map(|b| u16::from(first & 0x1F) << 6 | b), 2),
            0xE0..=0xEF => (
                more(1)
                    .zip(more(2))
                    .map(|(b, c)| u16::from(first & 0x0F) << 12 | b << 6 | c),
                3,
            ),
            _ => (None, 1),
        };
        units.push(unit.unwrap_or(0xFFFD));
        rest = &rest[if unit.is_some() { len } else { 1 }..];
    }
    String::from_utf16_lossy(&units)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn writes_what_java_writes() {
        assert_eq!(encode("Mój", 99), "Mój".as_bytes());
        // `DataOutputStream.writeUTF("🎮")`.
        assert_eq!(encode("🎮", 99), [0xED, 0xA0, 0xBC, 0xED, 0xBE, 0xAE]);
        assert_eq!(encode("a\0", 99), [b'a', 0xC0, 0x80]);
    }

    #[test]
    fn reads_both_kinds_and_rubbish() {
        for s in ["", "Mój serwer 🎮 ⚔ 漢字", "zero \0 inside"] {
            assert_eq!(decode(&encode(s, 999)), s);
            assert_eq!(decode(s.as_bytes()), s);
        }
        assert_eq!(
            decode(&[b'a', 0xFF, b'b', 0xE2, 0x82]),
            "a\u{FFFD}b\u{FFFD}\u{FFFD}"
        );
    }

    #[test]
    fn long_text_is_cut_between_characters() {
        assert_eq!(encode("aa🎮", 7), b"aa");
        assert_eq!(encode("ąą", 3), "ą".as_bytes());
    }
}
