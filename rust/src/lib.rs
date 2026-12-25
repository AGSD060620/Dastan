//! 达斯坦 Rust 核心引擎（第一阶段：仅 JNI 接口预留，未实现解析）。
//! 后续负责 EPUB/TXT 解析、文本处理、索引与搜索。
use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
#[no_mangle]
pub extern "system" fn Java_com_ricardo_dastan_core_rust_RustCore_parseBookMetadata(
    mut env: JNIEnv, _class: JClass, _path: JString) -> jstring {
    // TODO(阶段二): 解析 EPUB/TXT 元数据并返回 JSON
    env.new_string("{\"error\":\"not implemented in phase 1\"}").unwrap().into_raw()
}
#[no_mangle]
pub extern "system" fn Java_com_ricardo_dastan_core_rust_RustCore_searchInBook(
    mut env: JNIEnv, _class: JClass, _path: JString, _query: JString) -> jstring {
    // TODO(阶段二): 全文索引与搜索
    env.new_string("[]").unwrap().into_raw()
}
