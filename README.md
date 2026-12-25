# 达斯坦 Dastan — 本地电子书阅读器

Kotlin + Jetpack Compose。Rust 核心引擎与 Filament 真 3D 为接口预留（未实现，不冒充）。
纯本地：AndroidManifest 无 INTERNET 权限；网盘备份走系统 SAF，用户自选保存位置，不绑账号。

## 已实现（v0.3.0「我的」页功能版，UI 简洁沿用，待依布拉音后续定 UI）
- 我的：头像（选图本地存）+昵称 Ricardo 可编辑；阅历阅读时长统计（阅读页计时累积）；
  里程碑勋章墙（阅读 10/50/100/300/500/1000 小时、读完 1/10/50 本，显示已解锁/进度）；
  摘抄（阅读页长按选字点「摘抄」保存，列表查看删除）；
  读过（进度100%自动或阅读页对勾手动标记，列表可取消）；
  同步=网盘备份入口（导出/恢复 zip，含摘抄/阅历/头像）；
  设置：系统主题跟随、自动解析书名作者（文件名）、TXT 自动生成封面、
  网盘自动备份（选定位置后离开阅读自动写入）、系统字体兼容。
  无订阅/签到/探索/书评/退出登录（纯本地无账号）。
- 阅读页 v0.3 追加：EPUB 跳过 titlepage/cover/toc 等非正文章节（不把文件名当正文）；
  目录左侧扇形弧度弹出选章；详情（进度/章/字数/累计阅读/书签/摘抄）；
  更多：主题/字体/字号/行距/段距/翻页模式（滚动/点击）/定位/全文搜索/音量键翻页/
  屏幕常亮/时间电量/沉浸式/点击动画/下拉书签/全屏下一页/背景图+遮罩+跟随滚动/
  状态栏/导航栏/锁定竖屏，均已实现。
- 签名：build.gradle 支持固定签名（环境变量 GitHub Secrets 或本地 keystore.properties，
  已 gitignore，keystore 不入仓）；无配置时默认 debug 签名。Secrets/workflow 步骤见签名说明。
- v0.2.0 功能保留：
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
- GitHub Actions：push main 自动编译 debug APK 并发布到 Release（workflow 写死 v0.2.0 时覆盖同名 APK，版本号以 app 内为准）。
  图标 PNG 在仓库中以 assets-base64/*.b64 文本存放，workflow 编译前解码还原
  （本地工程 res/ 里已有真实 PNG，Android Studio 直接打开即可）。
- 本地：Android Studio 打开本目录（路径勿含中文）→ Gradle Sync → Run。

## 备份用法
我的 → 选是否含书籍原文件 → 导出备份 → 系统保存界面选位置（本地或网盘 App）→ dastan-backup.zip。
恢复：我的 → 恢复备份 → 选该 zip。
