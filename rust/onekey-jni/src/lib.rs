use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::Mutex;

use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jboolean, jfloat, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use once_cell::sync::Lazy;

use onekey_core::{EngineConfig, FieldContext, KeyboardEngine, KeyboardPanel, SuggestionItem};
use onekey_layout::DeviceMetrics;
use onekey_swipe::SwipePoint;
use onekey_translate::{
    PiiRedactionMap, ProviderCredentials, TranslateProviderId, TranslateRequest,
};

static ENGINE: Lazy<Mutex<KeyboardEngine>> = Lazy::new(|| Mutex::new(KeyboardEngine::new(None)));

fn read_jstring(env: &mut JNIEnv, s: &JString) -> String {
    if s.is_null() {
        return String::new();
    }
    env.get_string(s)
        .map(|js| js.into())
        .unwrap_or_default()
}

fn to_jstring(env: &mut JNIEnv, text: &str) -> jstring {
    env.new_string(text)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn safe_json<F>(env: &mut JNIEnv, f: F) -> jstring
where
    F: FnOnce(&mut KeyboardEngine) -> String,
{
    let result = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        f(&mut guard)
    }));
    let out = result.unwrap_or_else(|_| "{}".to_string());
    to_jstring(env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeInit(
    env: JNIEnv,
    _class: JClass,
    master_seed: JByteArray,
) -> jboolean {
    let seed_bytes = if master_seed.is_null() {
        None
    } else {
        env.convert_byte_array(master_seed).ok()
    };

    let ok = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        *guard = KeyboardEngine::new(seed_bytes.as_deref());
    }))
    .is_ok();

    if ok { JNI_TRUE } else { JNI_FALSE }
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeGetConfig(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    safe_json(&mut env, |eng| {
        serde_json::to_string(&eng.config).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeUpdateConfig(
    mut env: JNIEnv,
    _class: JClass,
    config_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &config_json);
    safe_json(&mut env, |eng| {
        if let Ok(cfg) = serde_json::from_str::<EngineConfig>(&raw) {
            let layout = eng.update_config(cfg);
            serde_json::to_string(&layout).unwrap_or_else(|_| "{}".to_string())
        } else {
            serde_json::to_string(&eng.computed_layout).unwrap_or_else(|_| "{}".to_string())
        }
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeUpdateMetrics(
    mut env: JNIEnv,
    _class: JClass,
    metrics_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &metrics_json);
    safe_json(&mut env, |eng| {
        if let Ok(m) = serde_json::from_str::<DeviceMetrics>(&raw) {
            let layout = eng.update_metrics(m);
            serde_json::to_string(&layout).unwrap_or_else(|_| "{}".to_string())
        } else {
            serde_json::to_string(&eng.computed_layout).unwrap_or_else(|_| "{}".to_string())
        }
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeGetLayout(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    safe_json(&mut env, |eng| {
        serde_json::to_string(&eng.computed_layout).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeOnStartField(
    mut env: JNIEnv,
    _class: JClass,
    field_json: JString,
    now_ms: jlong,
) -> jstring {
    let raw = read_jstring(&mut env, &field_json);
    safe_json(&mut env, |eng| {
        let field = serde_json::from_str::<FieldContext>(&raw).unwrap_or_default();
        let resp = eng.on_start_field(field, now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeHandleTap(
    mut env: JNIEnv,
    _class: JClass,
    x_dp: jfloat,
    y_dp: jfloat,
    now_ms: jlong,
) -> jstring {
    safe_json(&mut env, |eng| {
        let resp = eng.handle_tap(x_dp, y_dp, now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeHandleFlickUp(
    mut env: JNIEnv,
    _class: JClass,
    x_dp: jfloat,
    y_dp: jfloat,
    now_ms: jlong,
) -> jstring {
    safe_json(&mut env, |eng| {
        let resp = eng.handle_flick_up(x_dp, y_dp, now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeHandleSwipe(
    mut env: JNIEnv,
    _class: JClass,
    trace_json: JString,
    now_ms: jlong,
) -> jstring {
    let raw = read_jstring(&mut env, &trace_json);
    safe_json(&mut env, |eng| {
        let trace = serde_json::from_str::<Vec<SwipePoint>>(&raw).unwrap_or_default();
        let resp = eng.handle_swipe(&trace, now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeHandleBackspaceSwipe(
    mut env: JNIEnv,
    _class: JClass,
    word_count: jint,
    now_ms: jlong,
) -> jstring {
    safe_json(&mut env, |eng| {
        let resp = eng.handle_backspace_swipe_delete(word_count.max(1) as usize, now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeApplySuggestion(
    mut env: JNIEnv,
    _class: JClass,
    suggestion_json: JString,
    now_ms: jlong,
) -> jstring {
    let raw = read_jstring(&mut env, &suggestion_json);
    safe_json(&mut env, |eng| {
        if let Ok(item) = serde_json::from_str::<SuggestionItem>(&raw) {
            let resp = eng.apply_suggestion(&item, now_ms.max(0) as u64);
            serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
        } else {
            "{}".to_string()
        }
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeSetPanel(
    mut env: JNIEnv,
    _class: JClass,
    panel_json: JString,
    now_ms: jlong,
) -> jstring {
    let raw = read_jstring(&mut env, &panel_json);
    safe_json(&mut env, |eng| {
        let panel = serde_json::from_str::<KeyboardPanel>(&raw).unwrap_or(KeyboardPanel::Keys);
        let resp = eng.set_panel(panel, now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeUndo(
    mut env: JNIEnv,
    _class: JClass,
    now_ms: jlong,
) -> jstring {
    safe_json(&mut env, |eng| {
        let resp = eng.undo(now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeRedo(
    mut env: JNIEnv,
    _class: JClass,
    now_ms: jlong,
) -> jstring {
    safe_json(&mut env, |eng| {
        let resp = eng.redo(now_ms.max(0) as u64);
        serde_json::to_string(&resp).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeAnalyzeWritingAssist(
    mut env: JNIEnv,
    _class: JClass,
    text: JString,
) -> jstring {
    let input = read_jstring(&mut env, &text);
    safe_json(&mut env, |eng| {
        let bundle = eng.analyze_writing_assist(&input);
        serde_json::to_string(&bundle).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeVaultPush(
    mut env: JNIEnv,
    _class: JClass,
    text: JString,
    now_ms: jlong,
    sensitive: jboolean,
) -> jstring {
    let input = read_jstring(&mut env, &text);
    safe_json(&mut env, |eng| {
        let item = eng.vault_push(&input, now_ms.max(0) as u64, sensitive != 0);
        serde_json::to_string(&item).unwrap_or_else(|_| "null".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeVaultList(
    mut env: JNIEnv,
    _class: JClass,
    now_ms: jlong,
    query: JString,
) -> jstring {
    let q = read_jstring(&mut env, &query);
    safe_json(&mut env, |eng| {
        let q_opt = if q.trim().is_empty() { None } else { Some(q.as_str()) };
        let items = eng.vault_list(now_ms.max(0) as u64, q_opt);
        serde_json::to_string(&items).unwrap_or_else(|_| "[]".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeVaultTogglePin(
    _env: JNIEnv,
    _class: JClass,
    id: jlong,
) -> jboolean {
    let ok = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        guard.vault_toggle_pin(id.max(0) as u64)
    }))
    .unwrap_or(false);
    if ok { JNI_TRUE } else { JNI_FALSE }
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeVaultDelete(
    _env: JNIEnv,
    _class: JClass,
    id: jlong,
) -> jboolean {
    let ok = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        guard.vault_delete(id.max(0) as u64)
    }))
    .unwrap_or(false);
    if ok { JNI_TRUE } else { JNI_FALSE }
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeVaultWipe(
    _env: JNIEnv,
    _class: JClass,
) {
    let _ = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        guard.vault_wipe();
    }));
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeVaultExportEncrypted(
    mut env: JNIEnv,
    _class: JClass,
    now_ms: jlong,
) -> jstring {
    safe_json(&mut env, |eng| {
        eng.vault_export_encrypted(now_ms.max(0) as u64)
            .unwrap_or_default()
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeVaultImportEncrypted(
    mut env: JNIEnv,
    _class: JClass,
    blob: JString,
) -> jint {
    let raw = read_jstring(&mut env, &blob);
    catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        guard.vault_import_encrypted(&raw).map(|n| n as jint).unwrap_or(-1)
    }))
    .unwrap_or(-1)
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeSearchEmoji(
    mut env: JNIEnv,
    _class: JClass,
    query: JString,
    category: JString,
) -> jstring {
    let q = read_jstring(&mut env, &query);
    let cat = read_jstring(&mut env, &category);
    safe_json(&mut env, |eng| {
        let cat_opt = if cat.trim().is_empty() { None } else { Some(cat.as_str()) };
        let res = eng.search_emoji(&q, cat_opt);
        serde_json::to_string(&res).unwrap_or_else(|_| "[]".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeListSnippets(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    safe_json(&mut env, |eng| {
        let res = eng.list_snippets();
        serde_json::to_string(&res).unwrap_or_else(|_| "[]".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeUpsertSnippet(
    mut env: JNIEnv,
    _class: JClass,
    trigger: JString,
    expansion: JString,
    desc: JString,
) {
    let t = read_jstring(&mut env, &trigger);
    let e = read_jstring(&mut env, &expansion);
    let d = read_jstring(&mut env, &desc);
    let _ = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        guard.upsert_snippet(&t, &e, &d);
    }));
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeRemoveSnippet(
    mut env: JNIEnv,
    _class: JClass,
    trigger: JString,
) -> jboolean {
    let t = read_jstring(&mut env, &trigger);
    let ok = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        guard.remove_snippet(&t)
    }))
    .unwrap_or(false);
    if ok { JNI_TRUE } else { JNI_FALSE }
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeGetStats(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    safe_json(&mut env, |eng| {
        serde_json::to_string(&eng.stats).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeGetPrivacyStatus(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    safe_json(&mut env, |eng| {
        serde_json::to_string(&eng.privacy_status()).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeSetManualIncognito(
    mut env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jstring {
    safe_json(&mut env, |eng| {
        eng.manual_incognito = enabled != 0;
        serde_json::to_string(&eng.privacy_status()).unwrap_or_else(|_| "{}".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeListPersonalWords(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    safe_json(&mut env, |eng| {
        serde_json::to_string(&eng.list_personal_words()).unwrap_or_else(|_| "[]".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeWipePersonalData(
    _env: JNIEnv,
    _class: JClass,
) {
    let _ = catch_unwind(AssertUnwindSafe(|| {
        let mut guard = ENGINE.lock().unwrap_or_else(|p| p.into_inner());
        guard.wipe_personal_data();
    }));
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeTranslateOffline(
    mut env: JNIEnv,
    _class: JClass,
    req_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &req_json);
    safe_json(&mut env, |eng| {
        if let Ok(req) = serde_json::from_str::<TranslateRequest>(&raw) {
            let res = eng.translate_offline(&req);
            serde_json::to_string(&res).unwrap_or_else(|_| "{}".to_string())
        } else {
            "{}".to_string()
        }
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeCompareTranslations(
    mut env: JNIEnv,
    _class: JClass,
    req_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &req_json);
    safe_json(&mut env, |eng| {
        if let Ok(req) = serde_json::from_str::<TranslateRequest>(&raw) {
            let res = eng.compare_translations_offline(&req);
            serde_json::to_string(&res).unwrap_or_else(|_| "[]".to_string())
        } else {
            "[]".to_string()
        }
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeBuildTranslateHttpRequest(
    mut env: JNIEnv,
    _class: JClass,
    req_json: JString,
    creds_json: JString,
) -> jstring {
    let req_raw = read_jstring(&mut env, &req_json);
    let creds_raw = read_jstring(&mut env, &creds_json);
    safe_json(&mut env, |eng| {
        let Ok(req) = serde_json::from_str::<TranslateRequest>(&req_raw) else {
            return "null".to_string();
        };
        let Ok(creds) = serde_json::from_str::<ProviderCredentials>(&creds_raw) else {
            return "null".to_string();
        };
        let built = eng.build_translate_http_request(&req, &creds);
        serde_json::to_string(&built).unwrap_or_else(|_| "null".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeParseTranslateHttpResponse(
    mut env: JNIEnv,
    _class: JClass,
    provider_json: JString,
    raw_response_json: JString,
    req_json: JString,
    redaction_json: JString,
) -> jstring {
    let p_raw = read_jstring(&mut env, &provider_json);
    let resp_raw = read_jstring(&mut env, &raw_response_json);
    let req_raw = read_jstring(&mut env, &req_json);
    let red_raw = read_jstring(&mut env, &redaction_json);
    safe_json(&mut env, |eng| {
        let Ok(prov) = serde_json::from_str::<TranslateProviderId>(&p_raw) else {
            return "null".to_string();
        };
        let Ok(req) = serde_json::from_str::<TranslateRequest>(&req_raw) else {
            return "null".to_string();
        };
        let red = serde_json::from_str::<PiiRedactionMap>(&red_raw).unwrap_or_default();
        let parsed = eng.parse_translate_http_response(prov, &resp_raw, &req, &red);
        serde_json::to_string(&parsed).unwrap_or_else(|_| "null".to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_onewave_onekey_bridge_OneKeyNative_nativeDetectLanguage(
    mut env: JNIEnv,
    _class: JClass,
    text: JString,
) -> jstring {
    let input = read_jstring(&mut env, &text);
    safe_json(&mut env, |eng| {
        let lang = eng.detect_text_language(&input);
        serde_json::to_string(&lang).unwrap_or_else(|_| "\"English\"".to_string())
    })
}
