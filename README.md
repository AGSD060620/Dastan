# 达斯坦 Dastan

纯本地安卓文学阅读器，支持TXT/EPUB多本导入、侧边目录、书签摘抄与备份，黑白液态玻璃UI（书封面彩色）。

## v0.8.0 星尘墨夜

- 星尘极光动态背景（淡紫/鎏金双光晕 + 上升墨尘）
- 书架：封面取色光晕、进度环、渐变玻璃继续阅读、时段问候
- 藏书：封面厚度高光、进度徽章、页码指示点、空状态
- 扇形目录：玻璃扇面、刻度轨道、鎏金进度弧、章节编号
- 墨滴胶囊导航：选中标签显现
- 开屏：叶脉 + 达斯坦字标

## 安装与签名（覆盖安装说明）

签名不一致的根源：GitHub Actions 每台构建机都会新生成一把 debug 签名，所以未配置固定签名时，
每个 Release 包的签名都互不相同、也不能和固定签名版（signed）互相覆盖，只能卸载重装。
统一办法是把固定 keystore 通过仓库 Secrets 注入 CI（keystore 文件本身绝不提交到公开仓库），
之后每个 Release 包都与固定签名版一致，直接覆盖安装、书和进度保留。只需配置一次：

1. 打开仓库 Settings → Secrets and variables → Actions → New repository secret，依次添加 4 个：
   - `DASTAN_KEYSTORE_BASE64`：固定 keystore 文件（.p12）的 base64 全文
   - `DASTAN_KEYSTORE_PASSWORD`：keystore 密码
   - `DASTAN_KEY_ALIAS`：密钥别名（`dastan`）
   - `DASTAN_KEY_PASSWORD`：密钥密码
2. 打开 `.github/workflows/build.yml`，给 Build debug APK 这一步加上 env（网页上点铅笔编辑即可）：

   ```yaml
         - name: Build debug APK
           env:
             DASTAN_KEYSTORE_BASE64: ${{ secrets.DASTAN_KEYSTORE_BASE64 }}
             DASTAN_KEYSTORE_PASSWORD: ${{ secrets.DASTAN_KEYSTORE_PASSWORD }}
             DASTAN_KEY_ALIAS: ${{ secrets.DASTAN_KEY_ALIAS }}
             DASTAN_KEY_PASSWORD: ${{ secrets.DASTAN_KEY_PASSWORD }}
           run: gradle assembleDebug --stacktrace
   ```

3. 提交后下一次构建起，Release 包即为固定签名。`app/build.gradle` 已支持读取这些环境变量
   （base64 会在构建时解码到临时文件，`*.p12` 已被 .gitignore 忽略）；未配置时构建日志会打印
   WARNING 提示本次是 debug 签名。
4. 注意：配置完成后的第一个固定签名 Release 包，与手机上现装的旧 debug 包签名仍不同，
   需最后卸载重装一次（先在应用内导出备份含原文件，装好再恢复）；之后每版直接覆盖。

## v0.8.7

- 藏书网格/大封面模式持久化，重启保持
- 阅读页无退出/返回按钮，用手机返回；左下目录进度圆与右下设置圆同为 64dp、同水平线对称
- 示例书《此间的少年》保留封面与书目；全文请导入自己的 EPUB 阅读（不内置正文）

## v0.8.4

- 目录恢复正常目录式：从左侧边抽屉弹出（编号 + 章名，当前章高亮），替换扇形目录
- 阅读页左下角进度圆（原长条进度改圆，点按打开目录，功能不变），右下角设置按钮
- 多本书导入：文件选择器可多选 TXT/EPUB，逐本导入并汇总成功/失败；重复书（书名/作者/大小比对）提示重复、导入失败，不重复入库
- 示例书换成《此间的少年》（江南）：只展示封面与书目，不内置正文
- 签名统一：CI 可经 Secrets 注入固定签名（见上），Release 包可覆盖安装
