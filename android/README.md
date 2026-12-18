# Muse Infinity Android 客户端（纯 Kotlin 原生）

本目录是 Muse Infinity 的安卓客户端工程，全部使用 Kotlin + Jetpack Compose（Material3）+ OkHttp 原生实现；**除会话/诊断页面按需在 AndroidView 中加载真实 muse.ai 网页外，不使用 WebView 作为界面框架**。界面与交互参考 Maple_Code 的工程与设计规范，并沿用其「环境指纹读取配置 → 发布构建」流程：

- `app/src/main/java/com/muse/regtool/MainActivity.kt`：单 Activity 入口（`ComponentActivity` + `setContent`）
- `MuseApp.kt`：原生 Compose 界面（概览 / 注册 / 数据 / 日志 / 设置五个标签，浅深色跟随系统）
- `MuseViewModel.kt`：业务状态、轮询与 SSE 实时日志流
- `ApiClient.kt`：OkHttp 直连后端 REST API，不加载网页
- 构建配置从 **环境变量 → 本地 `muse.local.properties`（git 忽略）→ 默认值** 读取；签名材料只来自环境变量或 GitHub Actions Secrets，绝不进入仓库
- 非敏感配置（默认服务地址、更新清单地址、提交号、是否配置签名）计算成 12 位**环境指纹**写入 `BuildConfig`，在「设置 → 关于」中显示，便于核对安装包来源

## 支持功能

- 应用名 Muse Infinity，包名 `com.muse.infinity`，蓝底白线 ∞ 无限图标
- 会话：选择账号后在 AndroidView WebView 中注入 hatch_sess 打开真实 muse.ai 页面（人工验证码/2FA/诊断）
- 账号：号池/注册结果、一键配置未配置 2FA、打开会话、查看凭证、删除

- 概览：连接状态、邮箱/成号/已配置 2FA/邀请码余量等统计
- 注册：单次注册、全自动批量启动/暂停/恢复/停止与状态展示
- 数据：注册结果列表（筛选、测活、补兑、查看凭证、配置/查看 2FA、删除）；失败邮箱列表（勾选/全选、重试间隔/次数/并发/代理、批量重试与停止、进度）
- 日志：OkHttp 实时读取 `/api/logs/stream` SSE，按级别筛选、清空
- 设置：服务地址切换/恢复默认、2FA 配置（TOTP Worker 地址、自动配置开关、保存、测试）、邮箱配置（动态 providers 与字段、保存、测试连通性）、版本与环境指纹

> 客户端通过 REST API 连接 Muse Infinity 后端；后端 Python 注册服务需在手机本机（默认 `http://127.0.0.1:8766/`）或局域网电脑上启动。服务地址可在「设置」中修改。

## 环境要求

- JDK 17
- Android SDK：`platforms;android-35`、`build-tools;35.0.0`
- 使用仓库自带的 `./gradlew`（Gradle 8.11.1 Wrapper）

## 本地构建

```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

APK 输出到 `app/build/outputs/apk/debug/` 与 `app/build/outputs/apk/release/`，文件名为 `MuseInfinity-v<version>.apk`。

## 环境变量 / 本地配置

复制 `muse.local.properties.example` 为 `muse.local.properties` 后填写（该文件已忽略），或直接设置同名环境变量：

| 变量 | 作用 |
| --- | --- |
| `MUSE_DEFAULT_SERVER_URL` | 默认后端地址，缺省 `http://127.0.0.1:8766/` |
| `MUSE_UPDATE_MANIFEST_URL` | 更新清单地址（写入 BuildConfig） |
| `MUSE_RELEASE_STORE_FILE` | 发布证书文件绝对路径 |
| `MUSE_RELEASE_STORE_PASSWORD` | 发布证书密码 |
| `MUSE_RELEASE_KEY_ALIAS` | 证书别名 |
| `MUSE_RELEASE_KEY_PASSWORD` | 证书密钥密码 |

未提供 Release 签名时 Release 构建退回调试签名（仅用于测试分发）。非标签构建可加 `-Pmuse.buildMetadata=<短提交号>` 生成 `+<提交号>` 版本后缀。

## GitHub Actions 云端构建与发布

`.github/workflows/android.yml` 会自动执行：

1. `verify`：编译检查 + Lint + Debug 构建，上传 Debug APK 产物；
2. `build-release`：读取签名 Secrets 构建并验证 Release APK，上传产物与 `mapping.txt`；
3. `publish-release`：仅在推送 `v*` 标签时运行，生成 `update.json` 并创建正式 GitHub Release，附带 `MuseInfinity-v<版本>.apk`。

在仓库 `Settings → Secrets and variables → Actions` 配置（可选，未配置时使用调试签名并在日志警告）：

- `MUSE_RELEASE_KEYSTORE_BASE64`：发布证书 Base64 文本
- `MUSE_RELEASE_STORE_PASSWORD`
- `MUSE_RELEASE_KEY_ALIAS`
- `MUSE_RELEASE_KEY_PASSWORD`

可选仓库变量：`MUSE_DEFAULT_SERVER_URL`、`MUSE_UPDATE_MANIFEST_URL`。

发布前更新 `android/app/build.gradle.kts` 的 `versionCode`/`versionName`，提交后创建与 `versionName` 一致的标签（如 `v1.0.0`）并推送，Actions 会自动构建并正式发布。
