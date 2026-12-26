//! Portable HQLINK core. No Android state, networking or file access.
mod attest;
mod carousel;
mod catalog_load;
mod clock_display;
mod driving;
mod driving_overview;
mod image_cache;
mod integrity;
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
    // 1-based index into the theme store's major categories (1 sky .. 6 hall).
    cat: i32,
    sub: String,
    layout: Option<String>,
    dock: Option<String>,
}

/// Catalog-owned taxonomy. Unknown keys fall back to the legacy family table so
/// older cached manifests keep working, while new themes are fully data-driven.
fn category(key: &str) -> Option<i32> {
    match key {
        "sky" => Some(1),
        "obsidian" => Some(2),
        "magazine" => Some(3),
        "swiss" => Some(4),
        "neon" => Some(5),
        "hall" => Some(6),
        _ => None,
    }
}

fn style_of_cat(cat: i32) -> i32 {
    cat - 1
}

/// Render family declared by manifest v3 (`family`); unknown values fall back to the category.
fn family_style(key: &str) -> Option<i32> {
    match key {
        "sky" => Some(0),
        "obsidian" => Some(1),
        "magazine" => Some(2),
        "swiss" => Some(3),
        "neon" => Some(4),
        "hall" => Some(5),
        _ => None,
    }
}

fn manifest_category_keys(tree: &Value) -> Vec<String> {
    tree.get("categories")
        .and_then(Value::as_array)
        .map(|items| {
            items.iter()
                .filter_map(|item| item.get("key")?.as_str())
                .filter(|key| valid_layout(key))
                .take(16)
                .map(str::to_owned)
                .collect()
        })
        .unwrap_or_default()
}

fn fallback_category(id: &str, dark: bool) -> i32 {
    presentation::theme_style(id, dark) + 1
}

fn valid_sub(s: &str) -> bool {
    let n = s.chars().count();
    (1..=12).contains(&n) && s.chars().all(|c| !c.is_control())
}

fn valid_layout(s: &str) -> bool {
    (1..=40).contains(&s.len())
        && s.bytes().all(|c| c.is_ascii_alphanumeric() || matches!(c, b'_' | b'-'))
}

fn valid_dock(s: &str) -> bool {
    matches!(s, "family" | "round" | "text")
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
    // Manifest v3 owns the taxonomy order: `cat` is a key into `categories`.
    // Older manifests without that array keep the legacy key table below.
    let keys = manifest_category_keys(&tree);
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
        let cat = match obj.get("cat").and_then(Value::as_str) {
            Some(key) if !keys.is_empty() => keys.iter().position(|k| k == key)
                .map(|index| index as i32 + 1)
                .unwrap_or_else(|| fallback_category(&id, dark)),
            Some(key) => category(key).unwrap_or_else(|| fallback_category(&id, dark)),
            None => fallback_category(&id, dark),
        };
        let style = obj.get("family").and_then(Value::as_str).and_then(family_style)
            .unwrap_or_else(|| style_of_cat(cat));
        let sub = obj.get("sub").and_then(Value::as_str)
            .map(str::trim).filter(|s| valid_sub(s)).unwrap_or("").to_owned();
        let layout = obj.get("layout").and_then(Value::as_str)
            .filter(|s| valid_layout(s)).map(str::to_owned);
        let dock = obj.get("dock").and_then(Value::as_str)
            .filter(|s| valid_dock(s)).map(str::to_owned);
        themes.push(Theme {
            name: text(obj.get("name"), &id).into_owned(),
            id: id.as_ref().to_owned(),
            dark,
            style,
            cat,
            sub,
            layout,
            dock,
            accent_argb: accent(&text(obj.get("accent"), "888888")),
            asset_version: valid_version(&version).then(|| version.into_owned()),
        });
    }
    (!themes.is_empty()).then_some(themes)
}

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

pub extern "system" fn Java_com_hqzl_car_RustAppCore_updateNext(
    _env: JNIEnv, _class: JClass, stage: jint, event: jint,
) -> jint {
    update::next(stage, event)
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_style(
    mut env: JNIEnv, _class: JClass, id: JString, dark: jboolean,
) -> jint {
    // Keep Java bytes entirely within the JNI call.
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        env.get_string(&id).ok().map(|s| presentation::theme_style(&s.to_string_lossy(), dark != 0))
    })).ok().flatten().unwrap_or(i32::from(dark != 0))
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_imageSample(
    _env: JNIEnv, _class: JClass, width: jint, height: jint, target: jint,
) -> jint {
    presentation::image_sample(width, height, target)
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_sizeUnit(
    _env: JNIEnv, _class: JClass, bytes: jlong,
) -> jint {
    presentation::size_unit(bytes)
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_backTarget(
    _env: JNIEnv, _class: JClass, subpage: jboolean, radial: jboolean,
) -> jint {
    navigation::back_target(subpage != 0, radial != 0)
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_navigationNext(
    _env: JNIEnv, _class: JClass, state: jint, event: jint, tab: jint,
) -> jint {
    navigation::next(state, event, tab)
}

/// -1 means the input could not be read; the caller must not discard saved settings.
pub extern "system" fn Java_com_hqzl_car_RustAppCore_themeRestore(
    mut env: JNIEnv, _class: JClass, id: JString,
) -> jint {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let id = String::from(env.get_string(&id).ok()?);
        Some(theme_selection::restore(&id) as jint)
    })).ok().flatten().unwrap_or(-1)
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_carouselSettle(
    _env: JNIEnv, _class: JClass, page: jint, count: jint, width: jfloat,
    distance: jfloat, visible: jfloat,
) -> jlong {
    carousel::settle(page, count, width, distance, visible).pack()
}

/// Normalized numeric display fields only; no identifiers or control state.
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
pub extern "system" fn Java_com_hqzl_car_RustAppCore_themePalette(
    env: JNIEnv, _class: JClass, session: jlong, style: jint, dark: jboolean,
) -> jintArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        // Capability handle: without a live native session only a zeroed palette is returned.
        let colors: [i32; 14] = if attest::session_valid(session) {
            theme_palette::argb(style, dark != 0)
        } else {
            [0; 14]
        };
        let result = env.new_int_array(colors.len() as jint).ok()?;
        env.set_int_array_region(&result, 0, &colors).ok()?;
        Some(result.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}
pub extern "system" fn Java_com_hqzl_car_RustAppCore_themeProfile(
    mut env: JNIEnv, _class: JClass, id: JString,
) -> jstring {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let id = String::from(env.get_string(&id).ok()?);
        let row = theme_profile::row(&id).unwrap_or_default();
        Some(env.new_string(row).ok()?.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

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

pub extern "system" fn Java_com_hqzl_car_RustAppCore_clockDisplay(
    mut env: JNIEnv, _class: JClass, month: jint, day: jint, weekday: jint, hour: jint, minute: jint,
) -> jobjectArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let values = clock_display::display(month, day, weekday, hour, minute)?;
        display_strings(&mut env, values)
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_telemetryTimeDisplay(
    mut env: JNIEnv, _class: JClass, state: jint, year: jint, month: jint, day: jint, hour: jint, minute: jint,
) -> jobjectArray {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let values = clock_display::telemetry(state, year, month, day, hour, minute)?;
        display_strings(&mut env, values)
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_telemetryTripDate(
    env: JNIEnv, _class: JClass, year: jint, month: jint, day: jint,
) -> jstring {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        Some(env.new_string(clock_display::trip_date(year, month, day)?).ok()?.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

pub extern "system" fn Java_com_hqzl_car_RustAppCore_updateVersionTag(
    mut env: JNIEnv, _class: JClass, raw: JString,
) -> jstring {
    std::panic::catch_unwind(AssertUnwindSafe(|| {
        let raw = String::from(env.get_string(&raw).ok()?);
        Some(env.new_string(update_display::version_tag(&raw)).ok()?.into_raw())
    })).ok().flatten().unwrap_or(ptr::null_mut())
}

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
    fn catalog_taxonomy_is_data_driven_with_legacy_fallback() {
        let data = r##"{"themes":[
            {"id":"sky2","name":"天空·海岸","dark":false,"accent":"88B3E0","cat":"sky","sub":" 海岸 ","layout":"sky2","dock":"round"},
            {"id":"h","name":"概念 H","dark":true,"accent":"C29C48","cat":"hall","sub":"概念","layout":"h","dock":"family"},
            {"id":"old","name":"旧清单","dark":false,"accent":"112233"},
            {"id":"bad","name":"坏数据","dark":false,"cat":"nope","sub":"   ","layout":"../x","dock":"wheel"}
        ]}"##;
        let themes = parse(data.as_bytes()).unwrap();
        assert_eq!(themes.len(), 4);
        assert_eq!((themes[0].cat, themes[0].style), (1, 0));
        assert_eq!(themes[0].sub, "海岸");
        assert_eq!(themes[0].layout.as_deref(), Some("sky2"));
        assert_eq!(themes[0].dock.as_deref(), Some("round"));
        assert_eq!((themes[1].cat, themes[1].style), (6, 5));
        // Legacy manifests without taxonomy fields derive the family from the old table.
        assert_eq!((themes[2].cat, themes[2].style), (1, 0));
        assert_eq!(themes[2].sub, "");
        assert_eq!((themes[2].layout.as_deref(), themes[2].dock.as_deref()), (None, None));
        // Invalid taxonomy values are dropped instead of leaking into the store.
        assert_eq!((themes[3].cat, themes[3].style), (1, 0));
        assert_eq!(themes[3].sub, "");
        assert_eq!((themes[3].layout.as_deref(), themes[3].dock.as_deref()), (None, None));
    }

    #[test]
    fn catalog_v3_reads_category_order_and_render_family() {
        let data = r##"{"categories":[{"key":"sky","name":"天空"},{"key":"obsidian","name":"曜石"},{"key":"concept","name":"概念"}],"themes":[
            {"id":"sky3","name":"天空·晴空","dark":false,"accent":"5491D5","cat":"sky","sub":"晴空","family":"sky","layout":"sky3","dock":"text"},
            {"id":"h","name":"概念 H","dark":true,"accent":"C29C48","cat":"concept","sub":"墨绿","family":"hall","layout":"h","dock":"family"},
            {"id":"ghost","name":"未知分类","dark":false,"accent":"888888","cat":"missing"},
            {"id":"plain","name":"无分类","dark":true,"accent":"888888","family":"magazine"}
        ]}"##;
        let themes = parse(data.as_bytes()).unwrap();
        assert_eq!((themes[0].cat, themes[0].style), (1, 0));
        // `cat` follows the manifest's category order (concept is the third bucket here)
        // while `family` keeps the render family used by docks, palettes and fallback homes.
        assert_eq!((themes[1].cat, themes[1].style), (3, 5));
        assert_eq!((themes[2].cat, themes[2].style), (1, 0));
        assert_eq!((themes[3].cat, themes[3].style), (2, 2));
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


/// Single exported JNI entry point. Every native method is registered by
/// RegisterNatives and the 36 Java_* wrapper symbols are no longer exported.
#[no_mangle]
pub extern "system" fn JNI_OnLoad(vm: *mut jni::sys::JavaVM, _reserved: *mut std::ffi::c_void) -> jint {
    use jni::sys::{JNINativeInterface_, JNINativeMethod, JNI_VERSION_1_6};
    use std::ffi::CString;

    unsafe fn register_table(
        env: &mut JNIEnv<'_>,
        table: &JNINativeInterface_,
        class_name: &str,
        entries: &[(&str, &str, *const ())],
    ) -> bool {
        let Ok(class) = env.find_class(class_name) else { return false; };
        let Some(register) = table.RegisterNatives else { return false; };
        let mut names = Vec::with_capacity(entries.len());
        let mut sigs = Vec::with_capacity(entries.len());
        for (name, sig, _) in entries {
            let Ok(n) = CString::new(*name) else { return false; };
            let Ok(s) = CString::new(*sig) else { return false; };
            names.push(n);
            sigs.push(s);
        }
        let methods: Vec<JNINativeMethod> = entries
            .iter()
            .enumerate()
            .map(|(i, (_, _, f))| JNINativeMethod {
                name: names[i].as_ptr() as *mut _,
                signature: sigs[i].as_ptr() as *mut _,
                fnPtr: *f as *mut std::ffi::c_void,
            })
            .collect();
        register(
            env.get_raw(),
            class.as_raw(),
            methods.as_ptr(),
            methods.len() as jint,
        ) == 0
    }

    unsafe {
        if vm.is_null() { return -1; }
        let Ok(java_vm) = jni::JavaVM::from_raw(vm) else { return -1; };
        let Ok(mut env) = java_vm.get_env() else { return -1; };
        let raw_env = env.get_raw();
        let Some(table) = (*raw_env).as_ref() else { return -1; };
        let core: &[(&str, &str, *const ())] = &[
            ("updateNext", "(II)I", Java_com_hqzl_car_RustAppCore_updateNext as *const ()),
            ("style", "(Ljava/lang/String;Z)I", Java_com_hqzl_car_RustAppCore_style as *const ()),
            ("imageSample", "(III)I", Java_com_hqzl_car_RustAppCore_imageSample as *const ()),
            ("sizeUnit", "(J)I", Java_com_hqzl_car_RustAppCore_sizeUnit as *const ()),
            ("backTarget", "(ZZ)I", Java_com_hqzl_car_RustAppCore_backTarget as *const ()),
            ("navigationNext", "(III)I", Java_com_hqzl_car_RustAppCore_navigationNext as *const ()),
            ("themeRestore", "(Ljava/lang/String;)I", Java_com_hqzl_car_RustAppCore_themeRestore as *const ()),
            ("carouselSettle", "(IIFFF)J", Java_com_hqzl_car_RustAppCore_carouselSettle as *const ()),
            ("themeProfile", "(Ljava/lang/String;)Ljava/lang/String;", Java_com_hqzl_car_RustAppCore_themeProfile as *const ()),
            ("vehicleDisplay", "(ZZDDDDD)[D", Java_com_hqzl_car_RustAppCore_vehicleDisplay as *const ()),
            ("serviceDisplay", "(Z)[I", Java_com_hqzl_car_RustAppCore_serviceDisplay as *const ()),
            ("drivingOverview", "(ZDDDDDD)[D", Java_com_hqzl_car_RustAppCore_drivingOverview as *const ()),
            ("drivingSummary", "(ZJ[JJ[J[D)[D", Java_com_hqzl_car_RustAppCore_drivingSummary as *const ()),
            ("themePalette", "(JIZ)[I", Java_com_hqzl_car_RustAppCore_themePalette as *const ()),
            ("themeProjection", "([II)[I", Java_com_hqzl_car_RustAppCore_themeProjection as *const ()),
            ("clockDisplay", "(IIIII)[Ljava/lang/String;", Java_com_hqzl_car_RustAppCore_clockDisplay as *const ()),
            ("telemetryTimeDisplay", "(IIIIII)[Ljava/lang/String;", Java_com_hqzl_car_RustAppCore_telemetryTimeDisplay as *const ()),
            ("telemetryTripDate", "(III)Ljava/lang/String;", Java_com_hqzl_car_RustAppCore_telemetryTripDate as *const ()),
            ("updateVersionTag", "(Ljava/lang/String;)Ljava/lang/String;", Java_com_hqzl_car_RustAppCore_updateVersionTag as *const ()),
            ("updateProgress", "(JJJ)[J", Java_com_hqzl_car_RustAppCore_updateProgress as *const ()),
            ("catalogLoadNext", "([JIJJ)[J", Java_com_hqzl_car_RustAppCore_catalogLoadNext as *const ()),
            ("imagePlan", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)[Ljava/lang/String;", Java_com_hqzl_car_RustAppCore_imagePlan as *const ()),
            ("imageCandidates", "(Ljava/lang/String;Ljava/lang/String;[Ljava/lang/String;[JZ)[I", Java_com_hqzl_car_RustAppCore_imageCandidates as *const ()),
            ("verifyOfficialSigner", "(Landroid/content/Context;)Z", integrity::Java_com_hqzl_car_RustAppCore_verifyOfficialSigner as *const ()),
            ("attestSignRequest", "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", attest::Java_com_hqzl_car_RustAppCore_attestSignRequest as *const ()),
            ("attestSignRequestV3", "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", attest::Java_com_hqzl_car_RustAppCore_attestSignRequestV3 as *const ()),
            ("verifySignedPayload", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", attest::Java_com_hqzl_car_RustAppCore_verifySignedPayload as *const ()),
            ("apiAtsCode", "(Landroid/content/Context;JLjava/lang/String;)Ljava/lang/String;", attest::Java_com_hqzl_car_RustAppCore_apiAtsCode as *const ()),
            ("authorizeControl", "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z", attest::Java_com_hqzl_car_RustAppCore_authorizeControl as *const ()),
            ("attestVerifyToken", "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;)Z", attest::Java_com_hqzl_car_RustAppCore_attestVerifyToken as *const ()),
            ("attestUnlocked", "()Z", attest::Java_com_hqzl_car_RustAppCore_attestUnlocked as *const ()),
            ("openSecureSession", "(Landroid/content/Context;)J", attest::Java_com_hqzl_car_RustAppCore_openSecureSession as *const ()),
            ("secureSessionValid", "(J)Z", attest::Java_com_hqzl_car_RustAppCore_secureSessionValid as *const ()),
            ("closeSecureSession", "(J)V", attest::Java_com_hqzl_car_RustAppCore_closeSecureSession as *const ()),
            ("revokeCloudSession", "()V", attest::Java_com_hqzl_car_RustAppCore_revokeCloudSession as *const ()),
        ];
        let manifest: &[(&str, &str, *const ())] = &[
            ("normalize", "([B)[B", Java_com_hqzl_car_RustThemeManifest_normalize as *const ()),
        ];
        if !register_table(&mut env, table, "com/hqzl/car/RustAppCore", core) { return -1; }
        if !register_table(&mut env, table, "com/hqzl/car/RustThemeManifest", manifest) { return -1; }
        JNI_VERSION_1_6
    }
}
