# 学情助手 Android 版（XueQing for Android）

每天拍学生作业，AI 自动批改并归类错误，按任意时间段一键生成学情总结。

本项目移植自 [lonvision/xueqing-ios](https://github.com/lonvision/xueqing-ios)，采用原生 **Kotlin + Jetpack Compose + Material 3 + Room** 重构为 Android 8.0+（API 26+）应用。**不需要在本地安装庞大的 Android Studio**：推送到 GitHub 后直接用 GitHub Actions 云端编译出已签名的 APK，传到 Android 手机即可直接安装使用（无 iOS 自签每 7 天过期的限制）。

## 功能一览

界面与 [iOS 版](https://github.com/lonvision/xueqing-ios) 对齐（方案 B：深空底色 + 白纸作业 + 红圈错题 + 三色上升柱 + 金色星光），底部四个 Tab：今日 / 学生 / 学情 / 设置。

| 页面 | 功能 |
|---|---|
| 今日 | 当天连拍进度卡片（已拍 / 已批改 / 错题三色柱），一键「继续连拍」从上次停下的学生接着拍；待批改作业一键 AI 批改；今天录入的作业带缩略图、红圈和状态。**按名单连拍**为深色全屏：学生头像条可跳转任意学生，支持谷歌文档扫描（自动裁边、多页）、系统相机逐页拍（兼容没有谷歌服务的国产手机）和从相册导入（**自动识别照片拍摄日期**，旧照片按当天日期存档），默认只保存照片 |
| 学生 | 顶部班级胶囊切换、搜索姓名；本周平均、今日未交、需关注统计；每个学生显示本周正确率、最近 5 次趋势和今日状态（正确率连续下滑会标红）；批量粘贴名单导入，调整连拍顺序。学生详情页可**从相册批量导入作业**：读取拍摄日期（EXIF，没有时用相册记录的时间），同一天的照片合成一份作业；**用本机文字识别自动判断科目**，导入前可核对日期、科目和作业名 |
| 作业详情 | 顶部大分数、对错比例条和确认状态；查看多页照片（全屏双指缩放）；**AI 批改后在照片上用红圈标出错题和题号**，可开关显示，可保存到相册或分享；错题卡片用红色椭圆题号，可改类型、知识点、说明或去掉圈注 |
| 学情 | **自定义时间段**做学情总结：本周 / 上周 / 本月 / 近 30 天，或任选起止日期；全班平均正确率及与之前同长度时段的对比、正确率走势、高频错误和共性薄弱点；单个或一键为全班生成学情总结；导出 PDF 并分享 |
| 设置 | 管理多个 AI 服务（Claude、通义千问、豆包、DeepSeek、Kimi、智谱 GLM、OpenAI、Gemini、自定义）；批改和学情总结可分别选用；**本机文字识别引擎**（手机自带 / PaddleOCR）及识别测试页；年级、读者、自定义错误类型 |

## 本机文字识别（手机自带 / PaddleOCR）

设置 →「本机文字识别」可以选两种引擎，都在手机上运行，不联网、不花 API 费用：

| 引擎 | 说明 |
|---|---|
| 手机自带 | Google ML Kit 中文文字识别（模型打包在安装包里，不需要谷歌服务），印刷体好，中文手写一般 |
| PaddleOCR（默认） | 内置百度开源的 PP-OCRv5 手机版（`app/src/main/assets/ocr`，检测 4.7 MB + 识别 16 MB），用微软 ONNX Runtime 运行；中文手写识别更好 |

目前用于导入照片时自动识别科目；「文字识别测试」页可以选一张作业照片，分别用两种引擎识别，对比框出的文字、准确度和耗时。PaddleOCR 出错时会自动退回手机自带识别。

模型来自 [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR)（Apache-2.0）的 ONNX 版本（[RapidOCR](https://github.com/RapidAI/RapidOCR) 发布，`ch_PP-OCRv5_det_mobile.onnx` / `ch_PP-OCRv5_rec_mobile.onnx`），字典为 PaddleOCR 的 `ppocrv5_dict.txt`。安装包只包含 arm64-v8a 和 armeabi-v7a 两种架构。

## 目录结构

```
settings.gradle.kts / build.gradle.kts   Gradle 工程配置
gradle/libs.versions.toml                依赖版本管理目录
.github/workflows/build.yml              GitHub Actions 云端编译已签名 APK
app/src/main/
  AndroidManifest.xml                    权限、明文 HTTP 支持与 FileProvider 配置
  java/com/example/xueqing/
    XueQingApplication.kt                全局初始化入口
    MainActivity.kt                      主界面与四大 Tab 导航栈
    data/                                Room 数据库实体、DAO 与 Android Keystore 加密存储
    model/                               AI 服务商模型、偏好配置、学情时间段、错题模型
    service/                             Claude/OpenAI 统一客户端、并发批改队列、红圈标注、学情总结与 PDF、相册导入与日期识别、科目识别
      ocr/                               本机文字识别：ML Kit 与 PaddleOCR（ONNX Runtime）
  assets/ocr/                            PaddleOCR PP-OCRv5 手机版模型和字典
    ui/                                  Jetpack Compose 各功能页面与通用组件
```

## 一、云端编译：GitHub Actions（无需本地环境）

1. 在 GitHub 新建仓库并推送本项目代码：
   ```bash
   cd xueqing-android
   git init && git add . && git commit -m "init"
   git branch -M main
   git remote add origin https://github.com/<你的用户名>/xueqing-android.git
   git push -u origin main
   ```
2. 需要安装包时，打开 GitHub 仓库的 **Actions → Build Android APK → Run workflow** 手动运行，或推送 `v` 开头的标签（如 `git tag v0.1.0 && git push origin v0.1.0`），等待约 2–4 分钟编译完成。
3. 在运行详情页底部的 **Artifacts** 下载 `XueQing-apk`，解压得到 `XueQing.apk`，发送到 Android 手机直接点击安装即可。

### 可选：配置固定签名（便于后续版本直接覆盖升级保留数据）

如果不配置签名密钥，GitHub Actions 每次会使用临时生成的默认调试签名，下载后可直接安装，但下次升级新版时手机可能提示签名不一致。若希望以后每次升级直接覆盖安装保留数据，可生成一份自己的密钥库并填入仓库 **Settings → Secrets and variables → Actions**：

```bash
keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias xueqing
base64 -w 0 release.jks   # macOS 请用 base64 -i release.jks
```

添加以下 4 个 Repository Secrets：
- `SIGNING_KEYSTORE_BASE64`：上一步输出的 Base64 字符串
- `SIGNING_KEYSTORE_PASSWORD`：密钥库密码
- `SIGNING_KEY_ALIAS`：`xueqing`
- `SIGNING_KEY_PASSWORD`：密钥密码

## 二、首次使用

1. **设置 → 管理 AI 服务**：添加或编辑服务，填入模型名称和 API Key，点击「测试连接与 JSON 输出」；回到设置页，分别选择「作业批改」和「学情总结」使用的服务；再填年级、选报告读者，按学科调整错误类型。
2. **学生**：右上角 `+` → 新建班级 → 批量导入名单（直接粘贴）。
3. **今日**：右上角选班级 → 按名单连拍。默认只保存照片（可在设置里打开「拍完照自动 AI 批改」）。
4. 需要批改时，在作业详情、今日列表、学生页或学情页点「AI 批改」（后台队列并发最多 2 份），或手动录入结果。核对后勾选「已人工确认」。
5. **学情**：选时间段 → 为全班生成学情总结 → 点进某个学生 → 右上角分享 PDF。

## 三、关于 AI 调用与隐私

- **多服务分流**：批改作业必须选用支持图片（视觉）的模型；DeepSeek 等纯文字模型适合用来生成学情总结，成本更低。
- **结构化 JSON 兼容**：Claude 使用原生 Messages API 结构化输出；OpenAI 兼容接口提供「JSON Schema（最严格）/ JSON 模式 / 仅靠提示词」三种模式，测试报错时依次往后切换即可。
- **本机加密与隐私保护**：
  - 每个服务的 API Key 使用 Android Keystore (`EncryptedSharedPreferences` AES256-GCM) 加密保存在本机，不会进入代码或 GitHub。
  - **不会把学生真实姓名发给 AI**。学情总结中称呼「孩子」或「该生」，学生姓名只在本机拼接。
  - 照片自动纠正 EXIF 旋转并将长边压缩至 `1600px` 后上传，兼顾手写识别率与 Token 费用。
  - 支持连接 `http://` 与 `https://` 地址（例如局域网内自建中转或本地模型 `http://192.168.1.10:8000/v1`）。`http` 明文传输不加密，仅建议在局域网内使用。

## 四、本地开发（可选）

使用 Android Studio Ladybug (2024.2+) 打开本目录等待 Gradle Sync 完成即可运行，或在配置好 JDK 17 与 Android SDK (`ANDROID_HOME`) 的终端执行：

```bash
./gradlew assembleDebug
```
