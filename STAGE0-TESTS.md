# 达斯坦阶段 0：自动化测试地基

## 当前工程版本

以 `app/build.gradle` 为准：`versionName = 0.3.5`，`versionCode = 8`。
本 ZIP 未附带可验证的 Git 历史或 GitHub Actions 运行记录，因此不把旧文档中的提交哈希、运行编号或 APK 大小当作已核实事实。

## 单元测试

测试目录：`app/src/test/java/com/ricardo/dastan/data/`。当前源码中共有 30 个 `@Test`：

- `TxtParserTest`（12）：UTF-8/BOM、UTF-16LE/BE BOM、GBK 回退、多章、中文数字回、Chapter 英文、CRLF、短正文误切防护、无章长文自动分节、空文件、章前前言保留。
- `EpubParserTest`（5）：内存构造 EPUB 样本（container/OPF/nav/封面）、元数据、目录标题、titlepage 跳过、实体解码、缺 OPF/非 ZIP 异常、`htmlToText`。
- `ZhConvertTest`（5）：繁转简、简转繁、原文直通、空/非中文/emoji、补充平面字符对齐回归。
- `NameAuthorTest`（8）：书名-作者、作者-《书名》、《书名》作者/带横线/佚名、纯书名、破折号空格、空串。

本地执行：

```bash
./gradlew testDebugUnitTest --stacktrace
```

也可在 Android Studio 中运行 `app/src/test` 下的测试。

## 阶段 0 已有代码修复

`ZhConvert` 映射表包含补充平面字符（可能占用两个 UTF-16 code unit）。原实现按 `Char` 成对读取可能造成映射错位；当前实现按 Unicode code point 读取，并保留原 API。对应回归测试位于 `ZhConvertTest`。

## CI 行为

`.github/workflows/build.yml` 在以下事件运行：推送 `main`、针对 `main` 的 Pull Request、手动触发。

执行顺序：

1. 配置 JDK 17 和 Android SDK。
2. 从 `assets-base64/*.b64` 还原图标资源。
3. 执行 `./gradlew testDebugUnitTest --stacktrace`。
4. 只有测试成功才执行 `./gradlew assembleDebug --stacktrace`。
5. 上传 Debug APK 为 Actions Artifact。

测试失败会因 GitHub Actions 默认 `fail-fast` 步骤行为而停止后续步骤。本工作流不再自动创建或覆盖固定的 `v0.2.0` Release。

注意：工作流文件已配置，但必须推送到 GitHub 并成功运行一次，才能证明远端 CI 实际通过。本地当前交付环境未能提供远端运行记录。

## 阶段 0 范围边界

本阶段仅建立测试地基和 CI。未开始 Room 迁移、未重构阅读器、未调整阅读器 UI，也未开始阶段 1。
