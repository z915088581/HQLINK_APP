//! Portable HQLINK core. No Android state, networking or file access.
mod carousel;
mod catalog_load;
mod clock_display;
mod driving;
mod driving_overview;
mod image_cache;
mod navigation;
mod presentation;
mod service_display;
mod theme_palette;
mod theme_profile;
mod theme_selection;
mod theme_store;
mod update;
mod update_display;
mod vehicle_display;
use jni::{
    objects::{JByteArray, JClass, JDoubleArray, JIntArray, JLongArray, JObjectArray, JString},
    sys::{jboolean, jbyteArray, jdouble, jdoubleArray, jfloat, jint, jintArray, jlong, jlongArray, jobjectArray, jstring},
    JNIEnv,
};
use serde::Serialize;
use serde_json::Value;
use std::{borrow::Cow, collections::HashSet, panic::AssertUnwindSafe, ptr};

const MAX_MANIFEST: usize = 1024 * 1024;
const FALLBACK_ACCENT: i32 = 0xFF88_8888u32 as i32;

#[derive(Debug, PartialEq, Serialize)]
#[serde(rename_all = "camelCase")]
struct Theme {
    id: String,
    name: String,
    dark: bool,
    accent_argb: i32,
    asset_version: Option<String>,
    style: i32,
}

// Match Android optString's conversion of scalar JSON values, including null.
fn text<'a>(v: Option<&'a Value>, default: &'a str) -> Cow<'a, str> {
    match v {
        None => Cow::Borrowed(default),
        Some(Value::String(s)) => Cow::Borrowed(s),
        Some(v) => Cow::Owned(v.to_string()),
    }
}

fn valid_id(s: &str) -> bool {
    (1..=80).contains(&s.len())
        && s.bytes().all(|c| c.is_ascii_alphanumeric() || matches!(c, b'_' | b'-'))
        && !s.as_bytes()[..s.len().min(4)].eq_ignore_ascii_case(b"v162")
}

fn valid_version(s: &str) -> bool {
    (1..=64).contains(&s.len())
        && s.as_bytes()[0].is_ascii_alphanumeric()
        && s.bytes().all(|c| c.is_ascii_alphanumeric() || matches!(c, b'_' | b'.' | b'-'))
}

fn accent(s: &str) -> i32 {
    let digits = s.strip_prefix('#').unwrap_or(s);
    if digits.len() > 13 || !digits.bytes().all(|c| c.is_ascii_hexdigit()) {
        return FALLBACK_ACCENT;
    }
    let size = digits.len().max(6);
    let value = if digits.is_empty() {
        0
    } else {
        // At most 13 hex digits above.
        u64::from_str_radix(digits, 16).unwrap_or_default()
    };
    ((0xFFu64 << (4 * size)) | value) as i32
}

fn parse(input: &[u8]) -> Option<Vec<Theme>> {
    if input.len() > MAX_MANIFEST {
        return None;
    }
    // JSONObject accepted a UTF-8 BOM; keep cached files with one readable.
    let input = input.strip_prefix(b"\xef\xbb\xbf").unwrap_or(input);
    let tree: Value = serde_json::from_slice(input).ok()?;
    let array = tree.get("themes")?.as_array()?;
    let mut seen = HashSet::new();
    let mut themes = Vec::new();
    for obj in array.iter().filter_map(Value::as_object) {
        let id = text(obj.get("id"), "");
        if !valid_id(&id) || id == "m2" || !seen.insert(id.clone()) {
            continue;
        }
        let version = text(obj.get("assetVersion"), "");
        let dark = match obj.get("dark") {
            Some(Value::Bool(v)) => *v,
            Some(Value::String(s)) => s.eq_ignore_ascii_case("true"),
            _ => false,
        };
        themes.push(Theme {
            name: text(obj.get("name"), &id).into_owned(),
            id: id.as_ref().to_owned(),
            dark,
            style: presentation::theme_style(&id, dark),
            accent_argb: accent(&text(obj.get("accent"), "888888")),
            asset_version: valid_version(&version).then(|| version.into_owned()),
        });
    }
    (!themes.is_empty()).then_some(themes)
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustThemeManifest_normalize(
    env: JNIEnv,
    _class: JClass,
    input: JByteArray,
) -> jbyteArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        if env.get_array_length(&input).ok()? as usize > MAX_MANIFEST {
            return None;
        }
        let data = env.convert_byte_array(&input).ok()?;
        let output = serde_json::to_vec(&parse(&data)?).ok()?;
        Some(env.byte_array_from_slice(&output).ok()?.into_raw())
    }))
    .ok()
    .flatten()
    .unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_updateNext(
    _env: JNIEnv, _class: JClass, stage: jint, event: jint,
) -> jint {
    update::next(stage, event)
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_style(
    mut env: JNIEnv, _class: JClass, id: JString, dark: jboolean,
) -> jint {
    // Keep Java bytes entirely within the JNI call.
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        env.get_string(&id).ok().map(|s| presentation::theme_style(&s.to_string_lossy(), dark != 0))
    })).ok().flatten().unwrap_or(i32::from(dark != 0))
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_imageSample(
    _env: JNIEnv, _class: JClass, width: jint, height: jint, target: jint,
) -> jint {
    presentation::image_sample(width, height, target)
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_sizeUnit(
    _env: JNIEnv, _class: JClass, bytes: jlong,
) -> jint {
    presentation::size_unit(bytes)
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_backTarget(
    _env: JNIEnv, _class: JClass, subpage: jboolean, radial: jboolean,
) -> jint {
    navigation::back_target(subpage != 0, radial != 0)
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_navigationNext(
    _env: JNIEnv, _class: JClass, state: jint, event: jint, tab: jint,
) -> jint {
    navigation::next(state, event, tab)
}

/// -1 means the input could not be read; the caller must not discard saved settings.
#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_themeRestore(
    mut env: JNIEnv, _class: JClass, id: JString,
) -> jint {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let id = String::from(env.get_string(&id).ok()?);
        Some(theme_selection::restore(&id) as jint)
    })).ok().flatten().unwrap_or(-1)
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_carouselSettle(
    _env: JNIEnv, _class: JClass, page: jint, count: jint, width: jfloat,
    distance: jfloat, visible: jfloat,
) -> jlong {
    carousel::settle(page, count, width, distance, visible).pack()
}

/// Normalized numeric display fields only; no identifiers or control state.
#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_vehicleDisplay(
    env: JNIEnv, _class: JClass, guest: jboolean, online: jboolean, bat: jdouble,
    oil: jdouble, liters: jdouble, tire: jdouble, consumption: jdouble,
) -> jdoubleArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let data = vehicle_display::project(guest != 0, online != 0, bat, oil, liters, tire, consumption);
        let result = env.new_double_array(vehicle_display::WIRE as jint).ok()?;
        env.set_double_array_region(&result, 0, &data).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

/// No personal data is passed; one bit selects demo or unavailable.
#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_serviceDisplay(
    env: JNIEnv, _class: JClass, guest: jboolean,
) -> jintArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let data = service_display::project(guest != 0);
        let result = env.new_int_array(data.len() as jint).ok()?;
        env.set_int_array_region(&result, 0, data).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

/// Existing non-identifying statistics, normalized for presentation.
#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_drivingOverview(
    env: JNIEnv, _class: JClass, guest: jboolean, mileage: jdouble, days: jdouble,
    trips: jdouble, score: jdouble, fuel: jdouble, speed: jdouble,
) -> jdoubleArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let data = driving_overview::project(guest != 0, mileage, days, trips, score, fuel, speed);
        let result = env.new_double_array(driving_overview::WIRE as jint).ok()?;
        env.set_double_array_region(&result, 0, &data).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

/// Read-only driving math; no account fields, addresses or vehicle identifiers cross JNI.
#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_drivingSummary(
    env: JNIEnv, _class: JClass, guest: jboolean, now: jlong, bounds: JLongArray,
    supplied: jlong, times: JLongArray, distances: JDoubleArray,
) -> jdoubleArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let n = env.get_array_length(&times).ok()? as usize;
        if n > driving::MAX_TRIPS || env.get_array_length(&distances).ok()? as usize != n
            || env.get_array_length(&bounds).ok()? != 8
        {
            return None;
        }
        let mut days = [0; 8];
        let mut time = vec![0; n];
        let mut km = vec![0.0; n];
        env.get_long_array_region(&bounds, 0, &mut days).ok()?;
        env.get_long_array_region(&times, 0, &mut time).ok()?;
        env.get_double_array_region(&distances, 0, &mut km).ok()?;
        let data = driving::summary(guest != 0, now, &days, i32::try_from(supplied).ok(), &time, &km)?;
        let result = env.new_double_array(driving::WIRE as jint).ok()?;
        env.set_double_array_region(&result, 0, &data).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

/// Fixed palette colors, in platform slot order and with their Java bit patterns intact.
#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_themePalette(
    env: JNIEnv, _class: JClass, style: jint, dark: jboolean,
) -> jintArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let colors = theme_palette::argb(style, dark != 0);
        let result = env.new_int_array(colors.len() as jint).ok()?;
        env.set_int_array_region(&result, 0, &colors).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

/// Empty means no custom profile; null means the JNI operation failed.
#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_themeProfile(
    mut env: JNIEnv, _class: JClass, id: JString,
) -> jstring {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let id = String::from(env.get_string(&id).ok()?);
        let row = theme_profile::row(&id).unwrap_or_default();
        Some(env.new_string(row).ok()?.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_themeProjection(
    env: JNIEnv, _class: JClass, input: JIntArray, category: jint,
) -> jintArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let length = env.get_array_length(&input).ok()? as usize;
        if length > theme_store::MAX_ROWS {
            return None;
        }
        let mut styles = vec![0; length];
        env.get_int_array_region(&input, 0, &mut styles).ok()?;
        let result = theme_store::projection(&styles, category)?;
        let output = env.new_int_array(result.len() as jint).ok()?;
        env.set_int_array_region(&output, 0, &result).ok()?;
        Some(output.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_imagePlan(
    mut env: JNIEnv, _class: JClass, kind: JString, id: JString, version: JString,
) -> jobjectArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let kind = env.get_string(&kind).ok()?.to_str().ok()?.to_owned();
        let id = env.get_string(&id).ok()?.to_str().ok()?.to_owned();
        let version = if version.is_null() {
            None
        } else {
            Some(env.get_string(&version).ok()?.to_str().ok()?.to_owned())
        };
        let plan = image_cache::plan(&kind, &id, version.as_deref())?;
        let array = env.new_object_array(6, "java/lang/String", jni::objects::JObject::null()).ok()?;
        let bundled = if plan.bundled { "1" } else { "0" };
        for (i, s) in [&plan.source, &plan.revision, &plan.stem, &plan.filename, &plan.remote, bundled].into_iter().enumerate() {
            let value = env.new_string(s).ok()?;
            env.set_object_array_element(&array, i as jint, &value).ok()?;
            env.delete_local_ref(value).ok()?;
        }
        Some(array.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_imageCandidates(
    mut env: JNIEnv, _class: JClass, stem: JString, current: JString,
    names: JObjectArray, modified: JLongArray, cleanup: jboolean,
) -> jintArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let size = env.get_array_length(&names).ok()? as usize;
        if size > image_cache::MAX_ENTRIES || env.get_array_length(&modified).ok()? as usize != size {
            return None;
        }
        let stem = env.get_string(&stem).ok()?.to_str().ok()?.to_owned();
        let current = env.get_string(&current).ok()?.to_str().ok()?.to_owned();
        let mut times = vec![0; size];
        env.get_long_array_region(&modified, 0, &mut times).ok()?;
        let mut filenames = Vec::with_capacity(size);
        for i in 0..size {
            let name = JString::from(env.get_object_array_element(&names, i as jint).ok()?);
            // Lossy conversion is sufficient: valid cache filenames are ASCII.
            let converted = env.get_string(&name).ok()?.to_string_lossy().into_owned();
            env.delete_local_ref(name).ok()?;
            filenames.push(converted);
        }
        let candidates = image_cache::candidates(&stem, &current, &filenames, &times, cleanup != 0)?;
        let result = env.new_int_array(candidates.len() as jint).ok()?;
        env.set_int_array_region(&result, 0, &candidates).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_catalogLoadNext(
    env: JNIEnv, _class: JClass, input: JLongArray, event: jint, now: jlong, token: jlong,
) -> jlongArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        if env.get_array_length(&input).ok()? as usize != catalog_load::WIRE {
            return None;
        }
        let mut wire = [0; catalog_load::WIRE];
        env.get_long_array_region(&input, 0, &mut wire).ok()?;
        let next = catalog_load::next(&wire, event, now, token)?;
        let result = env.new_long_array(catalog_load::WIRE as jint).ok()?;
        env.set_long_array_region(&result, 0, &next).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

fn display_strings<const N: usize>(env: &mut JNIEnv, values: [String; N]) -> Option<jobjectArray> {
    let array = env.new_object_array(N as jint, "java/lang/String", jni::objects::JObject::null()).ok()?;
    for (index, value) in values.into_iter().enumerate() {
        let string = env.new_string(&value).ok()?;
        env.set_object_array_element(&array, index as jint, &string).ok()?;
        env.delete_local_ref(string).ok()?;
    }
    Some(array.into_raw())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_clockDisplay(
    mut env: JNIEnv, _class: JClass, month: jint, day: jint, weekday: jint, hour: jint, minute: jint,
) -> jobjectArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let values = clock_display::display(month, day, weekday, hour, minute)?;
        display_strings(&mut env, values)
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_telemetryTimeDisplay(
    mut env: JNIEnv, _class: JClass, state: jint, year: jint, month: jint, day: jint, hour: jint, minute: jint,
) -> jobjectArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let values = clock_display::telemetry(state, year, month, day, hour, minute)?;
        display_strings(&mut env, values)
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_telemetryTripDate(
    env: JNIEnv, _class: JClass, year: jint, month: jint, day: jint,
) -> jstring {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        Some(env.new_string(clock_display::trip_date(year, month, day)?).ok()?.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_updateVersionTag(
    mut env: JNIEnv, _class: JClass, raw: JString,
) -> jstring {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let raw = String::from(env.get_string(&raw).ok()?);
        Some(env.new_string(update_display::version_tag(&raw)).ok()?.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hqzl_car_RustAppCore_updateProgress(
    env: JNIEnv, _class: JClass, got: jlong, latest_total: jlong, known_total: jlong,
) -> jlongArray {
    let values = update_display::progress(got, latest_total, known_total);
    let Ok(result) = env.new_long_array(values.len() as jint) else { return ptr::null_mut(); };
    if env.set_long_array_region(&result, 0, &values).is_err() {
        return ptr::null_mut();
    }
    result.into_raw()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ordered_first_wins_and_keeps_chinese_text() {
        let data = r##"{"themes":[null,{"id":"m2"},{"id":"V162_legacy"},{"id":"../foo"},{"id":"sky","name":"通透天空","dark":"TRUE","accent":"#ADD","assetVersion":"2026.12-rc1"},{"id":"sky","name":"丢弃"},{"id":123,"name":true,"assetVersion":27},{"id":"purple","assetVersion":"../x"}]}"##;
        let themes = parse(data.as_bytes()).unwrap();
        assert_eq!(themes.iter().map(|t| t.id.as_str()).collect::<Vec<_>>(), ["sky", "123", "purple"]);
        assert_eq!(themes[0].name, "通透天空");
        assert!(themes[0].dark);
        assert_eq!(themes[0].accent_argb as u32, 0xff000add);
        assert_eq!(themes[0].asset_version.as_deref(), Some("2026.12-rc1"));
        assert_eq!(themes[1].name, "true");
        assert_eq!(themes[1].asset_version.as_deref(), Some("27"));
        assert_eq!(themes[2].name, "purple");
        assert_eq!(themes[2].asset_version, None);
    }

    #[test]
    fn rejects_empty_bad_and_oversized() {
        for data in [r#"{}"#, r#"{"themes":[{"id":"m2"},{"id":"v162"}]}"#, r#"{"themes":["#, r#"{"themes":[]}"#, r#"{"themes":{}}"#, r#"{"themes":[{"id":"ok"}]} trailing"#] {
            assert!(parse(data.as_bytes()).is_none(), "{data}");
        }
        assert!(parse(&vec![b' '; MAX_MANIFEST + 1]).is_none());
        assert!(parse(b"\xff").is_none());
    }

    #[test]
    fn preserves_color_bom_and_ascii_boundaries() {
        assert_eq!(accent(""), 0xff000000u32 as i32);
        assert_eq!(accent("oops"), FALLBACK_ACCENT);
        assert_eq!(accent("#88112233"), 0x88112233u32 as i32);
        assert_eq!(accent("001122"), 0xff001122u32 as i32);
        assert!(valid_id(&"a".repeat(80)));
        assert!(!valid_id(&"a".repeat(81)));
        assert!(!valid_id("中文"));
        assert!(valid_version(&"a".repeat(64)));
        assert!(!valid_version(&"a".repeat(65)));
        assert!(!valid_version("-1"));
        let mut data = b"\xef\xbb\xbf".to_vec();
        data.extend_from_slice(br#"{"themes":[{"id":"legacy","assetVersion":null,"name":null,"dark":"false"}]}"#);
        let parsed = parse(&data).unwrap();
        assert_eq!(parsed[0].name, "null");
        assert!(!parsed[0].dark);
        // Android JSONObject optString on explicit JSON null is the literal "null".
        assert_eq!(parsed[0].asset_version.as_deref(), Some("null"));
    }
}
