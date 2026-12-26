# 达斯坦阶段0：自动化测试地基

基线：v0.3.5（versionCode 8，以 app/build.gradle 实际为准；阶段0测试提交 d50b117，转盘目录 2fb85ec）。
本地无 Java/Android SDK，编译与测试在 GitHub Actions 验证。

## 单测（app/src/test/java/com/ricardo/dastan/data/，共30个）
- TxtParserTest（12）：UTF-8/BOM、UTF-16LE/BE BOM、GBK回退、多章、中文数字回、Chapter英文、CRLF、短正文误切防护、无章长文自动分节、空文件、章前前言保留。
- EpubParserTest（5）：内存构造真实EPUB（container/OPF/nav/封面），元数据、目录标题、titlepage跳过、实体解码、缺OPF/非ZIP抛错、htmlToText。
- ZhConvertTest（5）：繁→简、简→繁、原文直通、空/非中文/emoji、补充平面字对齐回归。
- NameAuthorTest（8）：书名-作者、作者-《书名》、《书名》作者/带横线/佚名、纯书名、破折号空格、空串。

运行：gradle testDebugUnitTest（或 Android Studio 右键 app/src/test 运行）。

## 阶段0发现并修复的真bug
ZhConvert 映射表含补充平面字（占两个UTF-16单元），原按Char成对读取导致对齐冲乱，
書/門/愛/這/裡/麼/髮/頭等常用字繁→简转不了。已改按码点成对，API不变。
CI真跑30测3失败后修复（未改测试）：
- TxtParser utf16LeBom/utf16BeBom：decodeText 未剥离UTF-16 BOM，解出U+FEFF前缀，
  首行章节标题正则匹配失败。已同UTF-8剥离2字节BOM。
- ZhConvert simplifiedToTraditional：单字表「发」=發，「头发」应为頭髮。
  已加高频词组优先映射（头发/理发/干杯/面条/公里等），再逐字转换。

## CI（待父代理浏览器改 workflow，连接器无 workflow 写权限）
在 Build debug APK 步骤前插入：
      - name: Unit tests
        run: gradle testDebugUnitTest --stacktrace
测试失败则后续打包/发布不执行（默认行为）。
同时修正 Release 写死 v0.2.0：发布步骤改用 app/build.gradle 的 versionName 生成标签
（如 VER=$(grep versionName app/build.gradle | sed ...) 后 gh release create "v$VER" ...），
不得再把新 APK 冒充 v0.2.0 发布。

## 编译安装
GitHub Actions push main 自动编译；本地 Android Studio 打开工程根目录（纯英文路径），
Sync 后 Run。装新版前卸载旧版避签名冲突（固定签名Secrets未注入）。

## 未解决
- workflow 测试步骤待浏览器添加后 CI 才真正跑单测。
- 固定签名 Secrets 未注入，覆盖安装仍冲突。
- Release 标签写死 v0.2.0 待浏览器改 workflow（改为按 versionName 生成标签，如 v0.3.5），改前新 APK 仍覆盖旧标签资产。
- 阶段1未开始，暂停等验收。
