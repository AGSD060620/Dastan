# 达斯坦 Dastan — 本地电子书阅读器

Kotlin + Jetpack Compose。Rust 核心引擎与 Filament 真 3D 为接口预留（未实现，不冒充）。
纯本地：AndroidManifest 无 INTERNET 权限；网盘备份走系统 SAF，用户自选保存位置，不绑账号。

## 已实现（v0.2.0 功能版，UI 沿用第一阶段，待依布拉音后续定 UI）
- 图标：DASTAN 字标自适应图标（各密度 mipmap + adaptive-icon），关于页/书架页眉同图。
- TXT 真解析：UTF-8/UTF-16 BOM、严格 UTF-8 试解失败回退 GB18030（兼容 GBK）；
  章节识别（第X章/回/卷、Chapter、序章/番外等），无章节长文自动分节。
- EPUB 真解析：ZipInputStream 读 container.xml/OPF/spine，nav/ncx 目录标题，
  提取书名、作者、封面图，正文 XHTML 转纯文本。
- 导入即复制原文件到应用私有目录（books/），封面存 covers/，不依赖原 Uri 长期权限。
- 阅读页：目录跳转、上一章/下一章、进度自动保存续读（章节+滚动位置）、
  字号/行距/主题（纸色/护眼/夜间）生效。
- 书签：阅读页添加、列表跳转、删除。
- 藏书：封面显示、搜索、排序（最近阅读/书名）、删除（连文件/封面/书签）、网格/列表。
- 备份：导出 zip（backup.json 书架+书签+设置，可选含 books/ 原文件与 covers/），
  SAF 自选本地/网盘位置；导入恢复兼容 zip 与旧版 JSON。
- 书架：立体书交互原型（Canvas 手势旋转+惯性），明确非真 3D。

## 未实现
- Rust EPUB/TXT 解析/索引/全文搜索（当前 Kotlin 解析；rust/ 为 JNI 接口预留）。
- Filament 真 3D 书籍（book3d/ 为接口与接入步骤）。
- UI 美化：按依布拉音要求先功能后 UI，等他指令再做。

## 编译
- GitHub Actions：push main 自动编译 debug APK 并发布到 Release v0.2.0。
  图标 PNG 在仓库中以 assets-base64/*.b64 文本存放，workflow 编译前解码还原
  （本地工程 res/ 里已有真实 PNG，Android Studio 直接打开即可）。
- 本地：Android Studio 打开本目录（路径勿含中文）→ Gradle Sync → Run。

## 备份用法
我的 → 选是否含书籍原文件 → 导出备份 → 系统保存界面选位置（本地或网盘 App）→ dastan-backup.zip。
恢复：我的 → 恢复备份 → 选该 zip。
