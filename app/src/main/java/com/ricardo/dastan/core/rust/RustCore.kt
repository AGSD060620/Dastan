package com.ricardo.dastan.core.rust
/**
 * Rust 核心引擎 JNI 接口预留（第一阶段未实现解析，不要当作已实现）。
 * 后续：EPUB/TXT 解析、文本处理、全文索引与搜索在 rust/ crate 实现，
 * 经 JNI 暴露给 Kotlin。构建方式见 rust/README.md（cargo-ndk）。
 * 当前 native 库不存在时 isAvailable=false，Kotlin 侧走占位逻辑。
 */
object RustCore {
    val isAvailable: Boolean = runCatching { System.loadLibrary("dastan_core"); true }.getOrDefault(false)
    /** 后续：解析书籍文件，返回元数据 JSON。当前无 native 实现时不要调用。 */
    external fun parseBookMetadata(path: String): String
    /** 后续：全文搜索，返回命中位置 JSON。 */
    external fun searchInBook(path: String, query: String): String
}
