# Muse Reg Tool Android 客户端（纯 Kotlin）

本目录是 Muse Reg Tool 二创版的安卓客户端工程，**全部业务界面代码使用 Kotlin 编写**（`app/src/main/java/com/muse/regtool/MainActivity.kt`），通过系统 WebView 加载 Muse Reg Tool 控制台，并参考 Maple_Code 的「环境指纹读取配置 → 发布构建」流程：

- 构建配置从 **环境变量 → 本地 `muse.local.properties`（已被 git 忽略）→ 默认值** 依次读取；
- 敏感签名材料只来自环境变量或 GitHub Actions Secrets，绝不进入仓库；
- 无需敏感值的配置（默认服务地址、更新清单地址、构建提交号）会计算成短**环境指纹**写入 BuildConfig，并在设置/错误页与 User-Agent 中展示，方便核对当前安装包来自哪次构建配置。

## 环境要求

- JDK 17（Gradle Wrapper 使用 Gradle 8.11.1）
- Android SDK：`platforms;android-35`、`build-tools;35.0.0`
- 使用仓库自带的 `./gradlew`（无需全局安装 Gradle）

## 本地构建

```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

产物位于 `app/build/outputs/apk/debug/` 与 `app/build/outputs/apk/release/`，文件名为 `MuseRegTool-v<version>.apk`。

## 环境变量 / 本地配置

可以直接用环境变量，也可以复制 `muse.local.properties.example` 为 `muse.local.properties` 后填写：

| 变量 | 作用 |
| --- | --- |
| `MUSE_DEFAULT_SERVER_URL` | APK 默认连接的后端地址，缺省 `http://127.0.0.1:8766/` |
| `MUSE_UPDATE_MANIFEST_URL` | 预留的更新清单地址（写入 BuildConfig） |
| `MUSE_RELEASE_STORE_FILE` | 发布证书文件绝对路径 |
| `MUSE_RELEASE_STORE_PASSWORD` | 发布证书密码 |
| `MUSE_RELEASE_KEY_ALIAS` | 证书别名 |
| `MUSE_RELEASE_KEY_PASSWORD` | 证书密钥密码 |

未提供 Release 签名配置时，Release 构建退回调试签名（仅用于测试分发）。非标签构建可通过 `-Pmuse.buildMetadata=<短提交号>` 生成 `+<短提交号>` 版本后缀。

## GitHub Actions 发布

`.github/workflows/android.yml` 会自动执行：

1. `verify`：Lint 与 Debug 构建，上传 Debug APK 产物；
2. `build-release`：读取签名 Secrets，构建并验证 Release APK，上传产物与 `mapping.txt`；
3. `publish-release`：仅在推送 `v*` 标签时运行，生成 `update.json` 并创建正式 GitHub Release，附带 `MuseRegTool-v<版本>.apk`。

在仓库 `Settings → Secrets and variables → Actions` 配置以下 Secrets（可选，未配置时使用调试签名并在日志警告）：

- `MUSE_RELEASE_KEYSTORE_BASE64`：发布证书的 Base64 文本
- `MUSE_RELEASE_STORE_PASSWORD`
- `MUSE_RELEASE_KEY_ALIAS`
- `MUSE_RELEASE_KEY_PASSWORD`

可选仓库变量：`MUSE_DEFAULT_SERVER_URL`、`MUSE_UPDATE_MANIFEST_URL`。

发布前更新 `android/app/build.gradle.kts` 的 `versionCode`/`versionName`，提交后创建与 `versionName` 一致的标签（如 `v1.0.0`）并推送到 GitHub，Actions 会自动构建并发布。

> APK 是控制台客户端：后端 Python 服务需在手机本机（`127.0.0.1:8766`）或局域网电脑上启动。打开 APK 连不上时，在错误页点「修改服务地址」填写后端地址。
