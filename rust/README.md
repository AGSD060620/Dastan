# Rust 核心（预留）
第一阶段仅目录与 JNI 接口，未实现解析。
构建（阶段二）：安装 cargo-ndk，`cargo ndk -t arm64-v8a -o ../app/src/main/jniLibs build --release`，产物 libdastan_core.so 放 jniLibs 后 Kotlin 侧 RustCore.isAvailable 即为 true。
