# 本次源码整理说明

基于用户上传的 `达斯坦-阶段0-工程.zip` 整理。保留原工程模块、Kotlin/Compose 页面、数据层、Rust/Filament 预留接口、已有测试和扇形目录组件。

## 本次修改

- `.github/workflows/build.yml`：增加 push、PR、手动触发；先执行 `./gradlew testDebugUnitTest`，通过后才构建 APK；上传 Actions Artifact；删除自动覆盖固定 `v0.2.0` Release 的行为。
- `STAGE0-TESTS.md`：将版本记录统一为工程配置中的 `0.3.5 / versionCode 8`；移除未经本 ZIP 证实的提交哈希、Actions 运行号和 APK 大小；记录 CI 流程与验证限制。
- `README.md`：更新当前版本和 CI 行为说明。

## 未修改范围

- 未修改阅读器 UI 或 `ReaderScreen`。
- 未进行 Room / DataStore 迁移。
- 未更改书籍数据模型、JSON 存储格式或用户数据。
- 未推进阶段 1。

## 验证状态

- ZIP 文件结构与 Gradle 配置已检查。
- 当前源码测试目录中有 30 个 `@Test` 注解。
- 本次交付环境未能联网下载 Gradle Wrapper 指定的 Gradle 发行版，因此未能在本机完成 Gradle 测试或 APK 编译。
- GitHub Actions 的远端成功记录需要将工程推送到仓库后才能取得；本文件不宣称远端 CI 已通过。

## 打开工程

使用 Android Studio 打开解压后的 `Dastan` 根目录（包含 `settings.gradle` 的目录），等待 Gradle Sync。建议先运行 `./gradlew testDebugUnitTest --stacktrace`，再运行 `./gradlew assembleDebug --stacktrace`。
