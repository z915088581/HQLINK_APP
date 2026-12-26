use std::{env, fs, path::PathBuf};

const DEV_KEY: [u8; 32] = [0x5a; 32];
const DEV_TOKEN_PUBKEY: [u8; 32] = [0x33; 32];

fn parse_hex_key(text: &str) -> Option<[u8; 32]> {
    let hex = text.trim();
    if hex.len() != 64 || !hex.bytes().all(|b| b.is_ascii_hexdigit()) {
        return None;
    }
    let mut key = [0u8; 32];
    for index in 0..32 {
        key[index] = u8::from_str_radix(&hex[index * 2..index * 2 + 2], 16).ok()?;
    }
    Some(key)
}

fn read_env_or_file(name: &str, file_name: &str) -> Option<[u8; 32]> {
    println!("cargo:rerun-if-env-changed={name}");
    println!("cargo:rerun-if-env-changed={file_name}");
    let direct = env::var(name).ok();
    let key_file = env::var(file_name).ok();
    if let Some(path) = &key_file {
        println!("cargo:rerun-if-changed={path}");
    }
    direct
        .as_deref()
        .and_then(parse_hex_key)
        .or_else(|| {
            key_file
                .as_deref()
                .and_then(|path| fs::read_to_string(path).ok())
                .as_deref()
                .and_then(parse_hex_key)
        })
}

fn mask_bytes(key: &[u8; 32], seed: u8, step: u8) -> Vec<String> {
    key.iter()
        .enumerate()
        .map(|(index, byte)| {
            let mask = seed.wrapping_add((index as u8).wrapping_mul(step));
            format!("0x{:02x}", byte ^ mask)
        })
        .collect()
}

fn main() {
    let key = match read_env_or_file("HQLINK_ATTEST_KEY", "HQLINK_ATTEST_KEY_FILE") {
        Some(key) => key,
        None => {
            println!("cargo:warning=HQLINK_ATTEST_KEY / HQLINK_ATTEST_KEY_FILE 未配置，使用开发占位密钥（云端校验不会通过正式 moibox）");
            DEV_KEY
        }
    };
    let token_pubkey = match read_env_or_file("HQLINK_TOKEN_PUBKEY", "HQLINK_TOKEN_PUBKEY_FILE") {
        Some(key) => key,
        None => {
            println!("cargo:warning=HQLINK_TOKEN_PUBKEY / HQLINK_TOKEN_PUBKEY_FILE 未配置，Ed25519 令牌校验将使用占位公钥");
            DEV_TOKEN_PUBKEY
        }
    };
    let token_next_pubkey = match read_env_or_file("HQLINK_TOKEN_NEXT_PUBKEY", "HQLINK_TOKEN_NEXT_PUBKEY_FILE") {
        Some(key) => key,
        None => token_pubkey,
    };
    let masked = mask_bytes(&key, 0x6d, 17);
    let masked_token = mask_bytes(&token_pubkey, 0x3b, 13);
    let masked_token_next = mask_bytes(&token_next_pubkey, 0x7d, 19);
    let out = PathBuf::from(env::var("OUT_DIR").expect("OUT_DIR"));
    let source = format!(
        "pub(crate) const MASKED_ATTEST_KEY: [u8; 32] = [{}];\npub(crate) const MASKED_TOKEN_PUBKEY: [u8; 32] = [{}];\npub(crate) const MASKED_TOKEN_NEXT_PUBKEY: [u8; 32] = [{}];\n",
        masked.join(", "),
        masked_token.join(", "),
        masked_token_next.join(", ")
    );
    fs::write(out.join("attest_key.rs"), source).expect("write attest_key.rs");
}