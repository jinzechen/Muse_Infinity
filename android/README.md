# Muse Infinity Android 客户端

本目录以 [Kongbai333/muse-android](https://github.com/Kongbai333/muse-android)（MIT）为安卓基底，在其上集成 **注册机** 板块，形成 Muse Infinity：

- **会话 / 账号 / 工作室 / 代理 / 加密账号包**：沿用 Kongbai333/muse-android 的原生 Android 实现、WebView 网页适配脚本与离线 checks；保留其 `NOTICE`、`LICENSES/`、`THIRD_PARTY_NOTICES.md`。
- **注册机（Kotlin + Jetpack Compose）**：新增 `com.muse.infinity.registrar` 模块与 `RegistrarActivity`，在侧栏「会话 / 账号」旁新增「注册机」入口。通过 OkHttp 连接本机/局域网 Python 后端（默认 `http://127.0.0.1:8766/`），包含：
  - 注册机：概览 / 注册（单次、全自动批量）/ 数据（注册结果、Muse 安卓账号包导入与选中导出、失败邮箱删除与重试）/ 资源（导入邮箱、邮箱列表、邀请码池、代理池、运行记录）/ 日志
  - 设置：服务地址、2FA 配置（Cloudflare TOTP Worker）、邮箱配置、帮助教程摘要、关于与环境指纹
- 应用名 **Muse Infinity**，安装身份 `com.muse.infinity`（源码命名空间保留 `com.muse.workspace.mobile` 以兼容基底代码）；图标为蓝底白线 ∞ 无限环。
- 应用清单允许连接本机 HTTP 后端（`usesCleartextTraffic=true`）。

## 构建

环境：JDK 17、Android SDK 35 / build-tools 35.0.0、Gradle Wrapper 8.9（仓库自带）。

```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

产物位于 `app/build/outputs/apk/debug|release/MuseInfinity-v<版本>.apk`。

Release 签名从环境变量或本地忽略文件 `muse.local.properties` 读取（`MUSE_RELEASE_STORE_FILE`、`MUSE_RELEASE_STORE_PASSWORD`、`MUSE_RELEASE_KEY_ALIAS`、`MUSE_RELEASE_KEY_PASSWORD`），未配置时退回调试签名。环境指纹由默认服务地址、构建元数据、签名是否启用计算为 12 位短哈希写入 `BuildConfig` 并在「设置 → 关于」显示。

## 网页适配脚本与检查

网页适配器位于 `app/src/main/assets/`（`muse-observer.js`、`muse-studio.js`、`page-viewport.js`），来自 Kongbai333/muse-android 并保留其 MIT/第三方声明。对应回归检查：

```bash
node --test checks/check-observer.cjs
node checks/check-studio.cjs
node checks/check-original-media.cjs
node checks/check-reference-upload.cjs
```

## GitHub Actions 发布

`.github/workflows/android.yml`：

1. `verify`：Lint + Debug 构建，上传 Debug APK；
2. `build-release`：用 `MUSE_RELEASE_*` Secrets 签名构建 Release、apksigner 校验、上传 APK 与 mapping；
3. `publish-release`：推送 `v*` 标签时生成 `update.json` 并创建正式 GitHub Release（附 `MuseInfinity-v<版本>.apk`）。

发布前递增 `android/app/build.gradle` 的 `versionCode` / `versionName`，提交并推送与 `versionName` 一致的标签（如 `v1.0.0`）。
