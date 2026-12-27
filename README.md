# 达斯坦 Dastan

纯本地安卓文学阅读器，支持TXT/EPUB、扇形目录、书签摘抄与备份，墨香液态玻璃UI。

## v0.8.0 星尘墨夜

- 星尘极光动态背景（淡紫/鎏金双光晕 + 上升墨尘）
- 书架：封面取色光晕、进度环、渐变玻璃继续阅读、时段问候
- 藏书：封面厚度高光、进度徽章、页码指示点、空状态
- 扇形目录：玻璃扇面、刻度轨道、鎏金进度弧、章节编号
- 墨滴胶囊导航：选中标签显现
- 开屏：叶脉 + 达斯坦字标

## 安装与签名（覆盖安装说明）

- 固定签名版（文件名带 `signed`）：用达斯坦固定 keystore 签名。已装固定签名版的用户，下载新版 signed 包可直接覆盖安装，书和进度保留。
- GitHub Release 页的 CI 包（`dastan-vX.Y.Z.apk`）：由 GitHub Actions 构建，未注入固定签名时是 CI 机器的 debug 签名，与固定签名版不一致，不能互相覆盖；从 CI 包切换到固定签名版（或反之）需先在应用内导出备份（含原文件）、卸载旧版、安装新版、再恢复备份。切换一次后，后续同签名版本均可直接覆盖。
- 维护者如需让 Release 包与固定签名一致：把 keystore 以 base64 存入仓库 Secrets（切勿把 keystore 文件提交到公开仓库），并在 workflow 中解码后通过环境变量 `DASTAN_KEYSTORE_PATH` / `DASTAN_KEYSTORE_PASSWORD` / `DASTAN_KEY_ALIAS` / `DASTAN_KEY_PASSWORD` 注入构建（`app/build.gradle` 已支持读取这些环境变量）。
