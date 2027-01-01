//! The bridge between tenfold.app.Ear and TinyASR's C functions.
use jni::{JNIEnv, objects::{JClass, JFloatArray, JString}, sys::{jint, jlong, jstring}};
use std::{ffi::{CStr, CString, c_char, c_void}, ptr};
use tinyasr as _;

unsafe extern "C" {
    fn tinyasr_load_file(asr: *const c_char, vad: *const c_char, err: *mut c_char, n: usize) -> *mut c_void;
    fn tinyasr_free(m: *mut c_void);
    fn tinyasr_set_threads(m: *mut c_void, n: u32);
    fn tinyasr_file_new(m: *const c_void, lang: *const c_char, beam: u32, err: *mut c_char, n: usize) -> *mut c_void;
    fn tinyasr_file_set_context(f: *mut c_void, title: *const c_char, description: *const c_char, caption: *const c_char, score: f32);
    fn tinyasr_file_push(f: *mut c_void, pcm: *const f32, n: usize);
    fn tinyasr_file_finish(f: *mut c_void);
    fn tinyasr_file_next(f: *mut c_void) -> *const c_char;
    fn tinyasr_file_free(f: *mut c_void);
}

fn text(env: &mut JNIEnv, s: &JString) -> Option<CString> { env.get_string(s).ok().and_then(|s| CString::new(String::from(s)).ok()) }

#[unsafe(no_mangle)]
pub extern "system" fn Java_tenfold_app_Ear_open(mut env: JNIEnv, _: JClass, asr: JString, vad: JString, threads: jint) -> jlong {
    let (Some(a), Some(v)) = (text(&mut env, &asr), text(&mut env, &vad)) else { return 0 };
    let mut err = [0 as c_char; 256];
    let m = unsafe { tinyasr_load_file(a.as_ptr(), v.as_ptr(), err.as_mut_ptr(), err.len()) };
    if !m.is_null() { unsafe { tinyasr_set_threads(m, threads.max(1) as u32) } }
    m as jlong
}

/// The pieces that were heard, as the JSON lines of tinyasr_file_next. `hint`: a word to lean towards, or null.
#[unsafe(no_mangle)]
pub extern "system" fn Java_tenfold_app_Ear_hear(mut env: JNIEnv, _: JClass, m: jlong, pcm: JFloatArray, hint: JString) -> jstring {
    let n = env.get_array_length(&pcm).unwrap_or(0).max(0) as usize;
    let mut x = vec![0f32; n];
    if m == 0 || env.get_float_array_region(&pcm, 0, &mut x).is_err() { return ptr::null_mut() }
    let hint = if hint.is_null() { None } else { text(&mut env, &hint) };
    let mut out = String::new();
    let mut err = [0 as c_char; 256];
    unsafe {
        let f = tinyasr_file_new(m as *const c_void, c"en".as_ptr(), 4, err.as_mut_ptr(), err.len());
        if f.is_null() { return ptr::null_mut() }
        if let Some(h) = &hint { tinyasr_file_set_context(f, h.as_ptr(), ptr::null(), ptr::null(), 0.0) }
        tinyasr_file_push(f, x.as_ptr(), n);
        tinyasr_file_finish(f);
        loop {
            let p = tinyasr_file_next(f);
            if p.is_null() { break }
            out.push_str(&CStr::from_ptr(p).to_string_lossy());
            out.push('\n');
        }
        tinyasr_file_free(f);
    }
    env.new_string(out).map(|s| s.into_raw()).unwrap_or(ptr::null_mut())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_tenfold_app_Ear_close(_: JNIEnv, _: JClass, m: jlong) { unsafe { tinyasr_free(m as *mut c_void) } }
