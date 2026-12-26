//! Installer integrity gate. The official certificate digest and package name are
//! not stored as plain text: they are masked and only reconstructed at runtime
//! inside the native library. Kotlin callers cannot answer this check alone.

use jni::{
    objects::{JByteArray, JClass, JObject, JObjectArray, JString, JValue},
    sys::jboolean,
    JNIEnv,
};
use std::panic::AssertUnwindSafe;

/// XOR-masked SHA-256 of the official signing certificate (DER bytes).
const MASKED_CERT_SHA256: [u8; 32] = [
    0x99, 0xe8, 0x73, 0x40, 0x0e, 0xd3, 0xdd, 0x94,
    0xae, 0xc4, 0xa8, 0x1e, 0xb4, 0x33, 0xc2, 0x67,
    0x24, 0x6f, 0xa9, 0xc0, 0x7a, 0x29, 0x07, 0xdc,
    0x39, 0x15, 0x53, 0xd6, 0x2f, 0x06, 0xce, 0x27,
];
/// XOR-masked package name.
const MASKED_PACKAGE: [u8; 15] = [
    0xc4, 0xdd, 0xd0, 0xe6, 0x8a, 0x8b, 0xa4,
    0xbd, 0xd1, 0x62, 0x64, 0x4c, 0x42, 0x58, 0x2a,
];

const SHA256_K: [u32; 64] = [
    0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
];

fn unpack_cert_digest() -> [u8; 32] {
    let mut out = [0u8; 32];
    for (index, byte) in out.iter_mut().enumerate() {
        let key = 0x5au8.wrapping_add((index as u8).wrapping_mul(7));
        *byte = MASKED_CERT_SHA256[index] ^ key;
    }
    out
}

fn unpack_package() -> String {
    let bytes: Vec<u8> = MASKED_PACKAGE
        .iter()
        .enumerate()
        .map(|(index, byte)| {
            let key = 0xa7u8.wrapping_add((index as u8).wrapping_mul(11));
            byte ^ key
        })
        .collect();
    String::from_utf8(bytes).unwrap_or_default()
}

pub(crate) fn sha256(data: &[u8]) -> [u8; 32] {
    let mut state: [u32; 8] = [
        0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a,
        0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19,
    ];
    let bit_len = (data.len() as u64).wrapping_mul(8);
    let mut padded = Vec::with_capacity(data.len() + 72);
    padded.extend_from_slice(data);
    padded.push(0x80);
    while padded.len() % 64 != 56 {
        padded.push(0);
    }
    padded.extend_from_slice(&bit_len.to_be_bytes());
    let mut w = [0u32; 64];
    for chunk in padded.chunks_exact(64) {
        for i in 0..16 {
            w[i] = u32::from_be_bytes([
                chunk[i * 4],
                chunk[i * 4 + 1],
                chunk[i * 4 + 2],
                chunk[i * 4 + 3],
            ]);
        }
        for i in 16..64 {
            let s0 = w[i - 15].rotate_right(7) ^ w[i - 15].rotate_right(18) ^ (w[i - 15] >> 3);
            let s1 = w[i - 2].rotate_right(17) ^ w[i - 2].rotate_right(19) ^ (w[i - 2] >> 10);
            w[i] = w[i - 16]
                .wrapping_add(s0)
                .wrapping_add(w[i - 7])
                .wrapping_add(s1);
        }
        let [mut a, mut b, mut c, mut d, mut e, mut f, mut g, mut h] = state;
        for i in 0..64 {
            let s1 = e.rotate_right(6) ^ e.rotate_right(11) ^ e.rotate_right(25);
            let ch = (e & f) ^ ((!e) & g);
            let temp1 = h
                .wrapping_add(s1)
                .wrapping_add(ch)
                .wrapping_add(SHA256_K[i])
                .wrapping_add(w[i]);
            let s0 = a.rotate_right(2) ^ a.rotate_right(13) ^ a.rotate_right(22);
            let maj = (a & b) ^ (a & c) ^ (b & c);
            let temp2 = s0.wrapping_add(maj);
            h = g;
            g = f;
            f = e;
            e = d.wrapping_add(temp1);
            d = c;
            c = b;
            b = a;
            a = temp1.wrapping_add(temp2);
        }
        state[0] = state[0].wrapping_add(a);
        state[1] = state[1].wrapping_add(b);
        state[2] = state[2].wrapping_add(c);
        state[3] = state[3].wrapping_add(d);
        state[4] = state[4].wrapping_add(e);
        state[5] = state[5].wrapping_add(f);
        state[6] = state[6].wrapping_add(g);
        state[7] = state[7].wrapping_add(h);
    }
    let mut out = [0u8; 32];
    for (index, word) in state.iter().enumerate() {
        out[index * 4..index * 4 + 4].copy_from_slice(&word.to_be_bytes());
    }
    out
}

pub(crate) fn constant_time_eq(a: &[u8], b: &[u8]) -> bool {
    if a.len() != b.len() {
        return false;
    }
    let mut diff = 0u8;
    for (x, y) in a.iter().zip(b.iter()) {
        diff |= x ^ y;
    }
    diff == 0
}

pub(crate) fn debugger_attached(env: &mut JNIEnv) -> Result<bool, jni::errors::Error> {
    let connected = env
        .call_static_method("android/os/Debug", "isDebuggerConnected", "()Z", &[])?
        .z()?;
    let waiting = env
        .call_static_method("android/os/Debug", "waitingForDebugger", "()Z", &[])?
        .z()?;
    Ok(connected || waiting)
}

// XOR-masked hook framework markers; reconstructed only on the stack at runtime.
const MFRIDA: [u8; 5] = [0x51, 0x26, 0x18, 0xea, 0xca];
const MGADGET_SO: [u8; 9] = [0x3e, 0x17, 0xf7, 0xd7, 0xa8, 0x9e, 0x29, 0x57, 0x2e];
const MSUBSTRATE: [u8; 9] = [0x00, 0xe5, 0xcf, 0xb9, 0x93, 0x76, 0x40, 0x4a, 0x3e];
const MLIBXPOSED: [u8; 9] = [0xf7, 0xd1, 0xb7, 0x8a, 0x7f, 0x43, 0x3a, 0x03, 0xe7];
const MXPOSEDBRIDGE: [u8; 12] = [0xcb, 0xa0, 0x82, 0x79, 0x42, 0x20, 0x03, 0x0c, 0xf2, 0xdc, 0xb2, 0x97];
const MLSPOSED: [u8; 7] = [0xa1, 0x99, 0x77, 0x4b, 0x32, 0x3b, 0x1f];
const MZYGISK: [u8; 6] = [0x3b, 0x27, 0x1c, 0xf1, 0xc6, 0xb9];
const MLSPOSED2: [u8; 7] = [0x3f, 0x03, 0xfd, 0xc5, 0xb4, 0x81, 0x65];
const MFRIDASRV: [u8; 12] = [0x01, 0xf6, 0xc8, 0xda, 0xba, 0xd5, 0x66, 0x57, 0x3d, 0x1a, 0xec, 0xd4];
const MGUMLOOP: [u8; 11] = [0x1e, 0xe3, 0xde, 0xfd, 0x87, 0x79, 0x0a, 0x28, 0x0e, 0x11, 0xeb];
const MRIRU: [u8; 4] = [0xf9, 0xc1, 0xb7, 0x97];
const MLSPD: [u8; 14] = [0xb2, 0xde, 0xb6, 0x80, 0x70, 0x01, 0x2a, 0x0c, 0xe7, 0x8d, 0xd3, 0xaf, 0x89, 0x72];

fn decode_marker(masked: &[u8], seed: u8) -> Vec<u8> {
    masked
        .iter()
        .enumerate()
        .map(|(index, byte)| byte ^ seed.wrapping_add((index as u8).wrapping_mul(29)))
        .collect()
}

fn contains_ignore_ascii_case(haystack: &[u8], needle: &[u8]) -> bool {
    if needle.is_empty() || haystack.len() < needle.len() {
        return false;
    }
    haystack.windows(needle.len()).any(|window| {
        window
            .iter()
            .zip(needle.iter())
            .all(|(a, b)| a.to_ascii_lowercase() == *b)
    })
}

#[cfg(target_arch = "x86_64")]
unsafe fn read_proc_file(path_with_nul: &[u8]) -> Option<Vec<u8>> {
    use std::arch::asm;
    let ret: i64;
    asm!(
        "syscall",
        inlateout("rax") 257usize => ret, // openat
        in("rdi") -100i64,
        in("rsi") path_with_nul.as_ptr(),
        in("rdx") 0usize, // O_RDONLY
        lateout("rcx") _,
        lateout("r11") _,
        options(nostack),
    );
    if ret < 0 {
        return None;
    }
    let fd = ret;
    let mut out = Vec::with_capacity(16384);
    let mut buf = [0u8; 8192];
    loop {
        let n: i64;
        asm!(
            "syscall",
            inlateout("rax") 0usize => n, // read
            in("rdi") fd,
            in("rsi") buf.as_mut_ptr(),
            in("rdx") buf.len(),
            lateout("rcx") _,
            lateout("r11") _,
            options(nostack),
        );
        if n <= 0 || out.len() >= 131072 {
            break;
        }
        out.extend_from_slice(&buf[..n as usize]);
    }
    let _close: i64;
    asm!(
        "syscall",
        inlateout("rax") 3usize => _close, // close
        in("rdi") fd,
        lateout("rcx") _,
        lateout("r11") _,
        options(nostack),
    );
    Some(out)
}

#[cfg(target_arch = "aarch64")]
unsafe fn read_proc_file(path_with_nul: &[u8]) -> Option<Vec<u8>> {
    use std::arch::asm;
    let ret: i64;
    let dirfd: i64 = -100;
    asm!(
        "svc 0",
        in("x8") 56i64, // openat
        inlateout("x0") dirfd => ret,
        in("x1") path_with_nul.as_ptr(),
        in("x2") 0x80000usize, // O_CLOEXEC, read-only
        options(nostack),
    );
    if ret < 0 {
        return None;
    }
    let fd = ret;
    let mut out = Vec::with_capacity(16384);
    let mut buf = [0u8; 8192];
    loop {
        let n: i64;
        let fd_arg = fd;
        asm!(
            "svc 0",
            in("x8") 63i64, // read
            inlateout("x0") fd_arg => n,
            in("x1") buf.as_mut_ptr(),
            in("x2") buf.len(),
            options(nostack),
        );
        if n <= 0 || out.len() >= 131072 {
            break;
        }
        out.extend_from_slice(&buf[..n as usize]);
    }
    let fd_close = fd;
    let _close: i64;
    asm!(
        "svc 0",
        in("x8") 57i64, // close
        inlateout("x0") fd_close => _close,
        options(nostack),
    );
    Some(out)
}

#[cfg(not(any(target_arch = "x86_64", target_arch = "aarch64")))]
unsafe fn read_proc_file(path_with_nul: &[u8]) -> Option<Vec<u8>> {
    let path = std::str::from_utf8(path_with_nul).ok()?.trim_end_matches('\0');
    std::fs::read(path).ok()
}

fn read_proc(path_with_nul: &[u8]) -> Option<Vec<u8>> {
    // The direct syscall bypasses libc/fopen hooks installed by Frida/Riru/Xposed.
    unsafe { read_proc_file(path_with_nul) }
}

pub(crate) fn hooked_runtime() -> bool {
    if let Some(status) = read_proc(b"/proc/self/status\0") {
        let text = String::from_utf8_lossy(&status);
        for line in text.lines() {
            if let Some(rest) = line.trim_start().strip_prefix("TracerPid:") {
                if rest.trim() != "0" {
                    return true;
                }
            }
        }
    }
    if let Some(maps) = read_proc(b"/proc/self/maps\0") {
        let markers: [(&[u8], u8); 12] = [
            (&MFRIDA, 0x37),
            (&MGADGET_SO, 0x59),
            (&MSUBSTRATE, 0x73),
            (&MLIBXPOSED, 0x9b),
            (&MXPOSEDBRIDGE, 0xb3),
            (&MLSPOSED, 0xcd),
            (&MZYGISK, 0x41),
            (&MLSPOSED2, 0x53),
            (&MFRIDASRV, 0x67),
            (&MGUMLOOP, 0x79),
            (&MRIRU, 0x8b),
            (&MLSPD, 0x9d),
        ];
        for (masked, seed) in markers {
            let marker = decode_marker(masked, seed);
            if contains_ignore_ascii_case(&maps, &marker) {
                return true;
            }
        }
    }
    // Frida server default listen ports 27042 / 27043 (hex 69A2 / 69A3) in /proc/net/tcp.
    if let Some(tcp) = read_proc(b"/proc/net/tcp\0") {
        let text = String::from_utf8_lossy(&tcp).to_ascii_uppercase();
        if text.contains(":69A2 ") || text.contains(":69A3 ") {
            return true;
        }
    }
    false
}

fn emulator_traces() -> bool {
    if let Some(cpu) = read_proc(b"/proc/cpuinfo\0") {
        let lower = String::from_utf8_lossy(&cpu).to_ascii_lowercase();
        if lower.contains("hypervisor") || lower.contains("genuineintel") || lower.contains("authenticamd") {
            return true;
        }
    }
    for path in ["/system/bin/nemuinit", "/dev/qemu_pipe", "/dev/goldfish_pipe", "/system/lib/libc_malloc_debug_qemu.so"] {
        if std::fs::metadata(path).is_ok() {
            return true;
        }
    }
    false
}

/// Risk telemetry reported to moibox. Bit 0: root/overlay mount traces, bit 1: hook/debug runtime,
    /// bit 2 (value 4): emulator/VM environment. A rooted real device is rejected by policy; emulator
    /// can be separately allowed only for compatibility testing via server env.
    pub(crate) fn root_risk() -> i64 {
    let mut risk = 0i64;
    if hooked_runtime() {
        risk |= 2;
    }
    if emulator_traces() {
        risk |= 4;
    }
    let markers = ["magisk", "kernelsu", "/ksu", "supersu"];
    if let Some(mounts) = read_proc(b"/proc/mounts\0") {
        let lower = String::from_utf8_lossy(&mounts).to_ascii_lowercase();
        if markers.iter().any(|marker| lower.contains(marker)) {
            risk |= 1;
        }
    }
    if risk & 1 == 0 {
        for path in ["/system/bin/su", "/system/xbin/su", "/sbin/su", "/data/adb/modules", "/data/adb/ksu"] {
            if std::fs::metadata(path).is_ok() {
                risk |= 1;
                break;
            }
        }
    }
    risk
}

pub(crate) struct LocalIdentity {
    pub package: String,
    pub cert_hex: String,
    pub version_code: i32,
    pub version_name: String,
}

/// 同时验包名、官方签名摘要并读取版本号；任何一步不匹配返回 None。
pub(crate) fn checked_identity(
    env: &mut JNIEnv,
    context: &JObject,
) -> Result<Option<LocalIdentity>, jni::errors::Error> {
    if hooked_runtime() || debugger_attached(env)? {
        return Ok(None);
    }
    let package_obj = env
        .call_method(context, "getPackageName", "()Ljava/lang/String;", &[])?
        .l()?;
    if package_obj.is_null() {
        return Ok(None);
    }
    let package_ref = env.new_local_ref(&package_obj)?;
    let package_text: String = env.get_string(&JString::from(package_ref))?.into();
    if package_text != unpack_package() {
        return Ok(None);
    }
    let package_manager = env
        .call_method(context, "getPackageManager", "()Landroid/content/pm/PackageManager;", &[])?
        .l()?;
    if package_manager.is_null() {
        return Ok(None);
    }
    let sdk_int = env
        .get_static_field("android/os/Build$VERSION", "SDK_INT", "I")?
        .i()?;
    let signers_obj = if sdk_int >= 28 {
        let info = env
            .call_method(
                &package_manager,
                "getPackageInfo",
                "(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;",
                &[JValue::Object(&package_obj), JValue::Int(0x0800_0000)],
            )?
            .l()?;
        if info.is_null() {
            return Ok(None);
        }
        let signing_info = env
            .get_field(&info, "signingInfo", "Landroid/content/pm/SigningInfo;")?
            .l()?;
        if signing_info.is_null() {
            return Ok(None);
        }
        env.call_method(
            &signing_info,
            "getApkContentsSigners",
            "()[Landroid/content/pm/Signature;",
            &[],
        )?
        .l()?
    } else {
        let info = env
            .call_method(
                &package_manager,
                "getPackageInfo",
                "(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;",
                &[JValue::Object(&package_obj), JValue::Int(0x0000_0040)],
            )?
            .l()?;
        if info.is_null() {
            return Ok(None);
        }
        env.get_field(&info, "signatures", "[Landroid/content/pm/Signature;")?
            .l()?
    };
    if signers_obj.is_null() {
        return Ok(None);
    }
    let signers = JObjectArray::from(signers_obj);
    let count = env.get_array_length(&signers)?;
    if count <= 0 {
        return Ok(None);
    }
    let expected = unpack_cert_digest();
    let mut matched_hex: Option<String> = None;
    for index in 0..count {
        let signature = env.get_object_array_element(&signers, index)?;
        if signature.is_null() {
            continue;
        }
        let bytes_obj = env
            .call_method(&signature, "toByteArray", "()[B", &[])?
            .l()?;
        if bytes_obj.is_null() {
            continue;
        }
        let bytes_arr = JByteArray::from(bytes_obj);
        let length = env.get_array_length(&bytes_arr)?;
        if length <= 0 || length > 16_384 {
            continue;
        }
        let der = env.convert_byte_array(&bytes_arr)?;
        let digest = sha256(&der);
        if constant_time_eq(&digest, &expected) {
            matched_hex = Some(digest.iter().map(|b| format!("{b:02x}")).collect());
            break;
        }
    }
    let Some(cert_hex) = matched_hex else { return Ok(None); };
    let info = env
        .call_method(
            &package_manager,
            "getPackageInfo",
            "(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;",
            &[JValue::Object(&package_obj), JValue::Int(0)],
        )?
        .l()?;
    if info.is_null() {
        return Ok(None);
    }
    let version_code = env.get_field(&info, "versionCode", "I")?.i()?;
    let name_obj = env.get_field(&info, "versionName", "Ljava/lang/String;")?.l()?;
    let version_name: String = if name_obj.is_null() {
        String::new()
    } else {
        env.get_string(&JString::from(name_obj))?.into()
    };
    Ok(Some(LocalIdentity { package: package_text, cert_hex, version_code, version_name }))
}

fn verify_inner(env: &mut JNIEnv, context: &JObject) -> Result<bool, jni::errors::Error> {
    Ok(checked_identity(env, context)?.is_some())
}

pub(crate) fn verify_official_signer(env: &mut JNIEnv, context: &JObject) -> bool {
    match verify_inner(env, context) {
        Ok(true) => true,
        _ => {
            let _ = env.exception_clear();
            false
        }
    }
}

/// Single JNI entry so the Kotlin layer cannot verify the certificate on its own.
pub extern "system" fn Java_com_hqzl_car_RustAppCore_verifyOfficialSigner(
    mut env: JNIEnv,
    _class: JClass,
    context: JObject,
) -> jboolean {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        if context.is_null() {
            return false;
        }
        verify_official_signer(&mut env, &context)
    }))
    .unwrap_or(false) as jboolean
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn unmask_constants() {
        assert_eq!(unpack_package(), "com.YUMI.hqlink");
        let digest = unpack_cert_digest();
        let hex: String = digest.iter().map(|b| format!("{b:02x}")).collect();
        assert_eq!(
            hex,
            "c3891b2f78ae591f3c5d08b91a867ea4eebe711f9cc4f3273b1c43c13123e214"
        );
    }

    #[test]
    fn sha256_known_vector() {
        let digest = sha256(b"abc");
        let hex: String = digest.iter().map(|b| format!("{b:02x}")).collect();
        assert_eq!(
            hex,
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }
}