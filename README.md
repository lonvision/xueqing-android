# 学情助手 Android 版（XueQing for Android）

每天拍学生作业，AI 自动批改并归类错误，每周一键生成学情报告。

本项目移植自 [lonvision/xueqing-ios](https://github.com/lonvision/xueqing-ios)，采用原生 **Kotlin + Jetpack Compose + Material 3 + Room** 重构为 Android 8.0+（API 26+）应用。**不需要在本地安装庞大的 Android Studio**：推送到 GitHub 后直接用 GitHub Actions 云端编译出已签名的 APK，传到 Android 手机即可直接安装使用（无 iOS 自签每 7 天过期的限制）。

## 功能一览

| 页面 | 功能 |
|---|---|
| 拍作业 | 选班级和科目，**按名单连拍**：拍完一位自动切到下一位；支持 **自动寻边多页文档扫描**（ML Kit）、**通用系统相机多页连拍**（兼容无 GMS 的国产手机）和 **从相册多选导入**。默认只保存照片，不强制 AI 批改 |
| 学生 | 班级/学生管理，批量粘贴名单导入（支持换行、逗号、顿号、空格分隔），上下调整连拍顺序，删除时自动清理关联照片 |
| 作业详情 | 查看多页照片（支持全屏双指缩放与双击放大）；手动点「AI 批改」或「手动录入结果」；**AI 批改后在照片上用红圈标出错题和题号**，可开关显示，可保存到系统相册或直接分享；校对题数、正确数、错题类型、知识点、评语，圈错了可一键去掉 |
| 报告 | 按周切换；全班概况（平均正确率、高频错误、共性薄弱点）；单个或全班批量生成学情周报；支持编辑正文、一键导出高清 PDF 并分享给微信/家长 |
| 设置 | 管理多个 AI 服务（Claude、通义千问、豆包、DeepSeek、Kimi、智谱 GLM、OpenAI、Gemini、自定义）；批改和周报可分别选用不同模型；内置连通性与结构化 JSON 输出实测；支持年级、报告读者与自定义错误类型 |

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
    model/                               AI 服务商模型、偏好配置、按周日期计算、错题模型
    service/                             Claude/OpenAI 统一客户端、并发批改队列、红圈标注、周报与 PDF 渲染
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

1. **设置 → 管理 AI 服务**：添加或编辑服务，填入模型名称和 API Key，点击「测试连接与 JSON 输出」；回到设置页，分别选择「作业批改」和「周报生成」使用的服务；再填年级、选报告读者，按学科调整错误类型。
2. **学生**：新建班级 → 右上角 `+` → 批量导入名单（直接粘贴）。
3. **拍作业**：选班级 → 按名单连拍。默认只保存照片（可在设置里打开「拍完照自动 AI 批改」）。
4. 需要批改时，在作业详情、今日列表、学生页或报告页点「AI 批改」（后台队列并发最多 2 份），或手动录入结果。核对后勾选「已人工确认」。
5. **报告**：选周 → 为全班生成报告 → 点进某个学生 → 右上角分享 PDF。

## 三、关于 AI 调用与隐私

- **多服务分流**：批改作业必须选用支持图片（视觉）的模型；DeepSeek 等纯文字模型适合用来生成周报，成本更低。
- **结构化 JSON 兼容**：Claude 使用原生 Messages API 结构化输出；OpenAI 兼容接口提供「JSON Schema（最严格）/ JSON 模式 / 仅靠提示词」三种模式，测试报错时依次往后切换即可。
- **本机加密与隐私保护**：
  - 每个服务的 API Key 使用 Android Keystore (`EncryptedSharedPreferences` AES256-GCM) 加密保存在本机，不会进入代码或 GitHub。
  - **不会把学生真实姓名发给 AI**。周报中称呼「孩子」或「该生」，学生姓名只在本机拼接。
  - 照片自动纠正 EXIF 旋转并将长边压缩至 `1600px` 后上传，兼顾手写识别率与 Token 费用。
  - 支持连接 `http://` 与 `https://` 地址（例如局域网内自建中转或本地模型 `http://192.168.1.10:8000/v1`）。`http` 明文传输不加密，仅建议在局域网内使用。

## 四、本地开发（可选）

使用 Android Studio Ladybug (2024.2+) 打开本目录等待 Gradle Sync 完成即可运行，或在配置好 JDK 17 与 Android SDK (`ANDROID_HOME`) 的终端执行：

```bash
./gradlew assembleDebug
```
