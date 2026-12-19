# Muse Infinity 二创版发布说明

本发布包在开源项目基础上二次创作，新增 Cloud Mail 自建邮箱、2FA 配置、实时运行日志、失败邮箱批量重试、Apple Design 风格移动端界面和 Android APK 客户端。以下示例均为通用占位内容，不包含任何个人账号、真实域名或密钥。

## 本版重点

- **注册机内嵌页面**：侧栏「注册机 / 后端」直接在同一个 App 页面内显示，不再有单独窗口或底部重复导航；后端网页控制台内嵌手机视口 WebView。
- **简体中文注册**：Android 请求默认 lang=zh-CN，只保留中文姓名；只有选日本語时才使用日文和日本 region。
- **5 步注册进度条**：准备启动 → 发送验证码 → 校验验证码 → 创建账号 → 激活完成；完成为亮绿色、未完成灰色、失败红色。
- **注册结果直接同步账号**：支持搜索、筛选、单选/全选、同步选中/全部到账号与「同步并打开」，原生账号数量不设 32 个/包限制。

- **内置「后端」栏目**：侧栏「会话 / 账号 / 注册机 / 后端」，注册机也可以直接从底部「后端」标签进入；后端网页控制台在应用内 WebView 直接加载，带刷新/返回，不再单独打开浏览器。

- **注册机内置页面**：注册机改为 Muse 应用内页面（侧栏「注册机」直接切换，不再单独弹窗/新窗口），注册成功后按 Muse 安卓 `.muse-account` 协议自动导入到「账号」列表，也可在注册结果中手动点「导入到账号」或「同步到 Muse 账号」。
- **简体中文**：应用语言固定为简体中文（zh-CN），不再默认日本资料/日文语言；中文注册时由出口 IP 推断地区（香港节点不再被强制成日本）。

- **外观与资料对齐 Muse**：安卓端还原原版 Muse 图标、启动器名称、侧栏标题与页签样式，注册机界面使用原版暗房/白昼色板与强调色、Inter 字体；注册默认资料改为易读中文姓名，默认中文语言（可切换），不再默认生成片假名日文名。
- **关于照片验证**：原开源注册工具都不会上传照片；Muse 网页登录时出现的「认证自拍 / 上传照片」页面是 Meta 的登录风控验证，与注册流程和注册资料无关，本工具不会自动化或上传照片。

- **Muse Android 协议互操作**：完整支持 Kongbai333/muse-android 的 `.muse-account` 加密账号包（PBKDF2-HMAC-SHA256 600000 次 + AES-256-GCM）与单账号 Cookie 请求头文本。注册结果页勾选账号后可从导出菜单选择「Muse 安卓加密账号包」设置迁移密码（可附静态代理）生成 `.muse-account`，也会跳过没有 hatch_sess 的账号；「导入 Muse 安卓账号」可读取 `.muse-account` 文件或粘贴 Cookie 文本，写回注册结果并同步代理池。已使用 Muse Android 官方合成 fixtures 与真实 Java 解析代码验证互通。

- **2FA 配置**：新增「2FA 配置」页面，填写你自己部署的 Cloudflare TOTP Worker 根地址（示例 `https://totp.example.com`），可测试连通性并打开「自动配置 2FA」开关；注册结果新增「已配置 2FA」列/统计与每行「配置 2FA / 查看 2FA」按钮，可复制验证码链接、TOTP 密钥和 otpauth 链接，并支持确认后重新生成密钥。验证码由你部署的 Worker 生成，不在本工具本地计算。
- **实时运行日志**：所有页面右下角都有「运行日志」悬浮按钮，实时显示后端动作、阶段报告、接口状态和错误；支持筛选、搜索、复制和回到底部。
- **失败邮箱批量重试**：新增「失败邮箱」页，按邮箱汇总失败任务，支持勾选、全选、搜索，可设置重试间隔、最大次数（0 表示直到成功）、并发数、代理与兑换策略，批量重新执行；右下角运行日志同步显示进度，可随时停止。
- **移动端界面**：按 Apple Design Skill 语义色与排版规范重构亮/暗色主题，窄屏采用底部标签导航与卡片式列表，注册页与注册结果页在手机和桌面都不再需要左右拖动；跟随系统深色模式。
- **自建 Cloud Mail 邮箱**：延续上一版 `cloud_mail` provider，注册时自动创建邮箱并读取验证码；失败重试会复用原邮箱地址。
- **教程与帮助**：保留原有全部指南并新增零基础总览、完整名词解释、2FA 配置、失败邮箱与运行日志、Cloud Mail 指南；README、使用指南与内置帮助同步更新。
- **规则更新**：Muse 官方已调整新号邀请规则，不再提供“邀请 30 人增加 token”的旧奖励；邀请码默认按 1 次可用计算，请以官方当前规则和实际返回为准。
- **Android APK（Kongbai333/muse-android 基底 + Kotlin 注册机）**：`android/` 以 Kongbai333/muse-android（MIT）为基底，保留会话/账号/工作室/WebView 网页适配与加密账号包；新增 Kotlin + Jetpack Compose + OkHttp 的「注册机」板块（注册机/设置）与 ∞ 蓝底白线图标，参考 Maple_Code 的环境指纹读取配置发布流程：默认服务地址、更新清单、签名配置从环境变量或本地忽略文件读取，非敏感配置生成环境指纹写入构建产物；GitHub Actions 自动校验、构建 Debug/Release APK，推送 `v*` 标签时自动生成 `update.json` 并创建正式 Release。默认连接本机服务 `http://127.0.0.1:8766/`；可在「设置」中修改服务地址（例如局域网电脑地址）。APK 是控制台客户端，后端注册服务需在电脑或运行环境中启动。

## 安装使用

1. 下载 Release 中的 `app-release.apk` 安装到 Android 手机（需要允许安装未知来源应用）。
2. 确保 Muse Infinity 后端服务已启动：
   ```bash
   python scripts/start_webui.py --host 0.0.0.0 --port 8766
   ```
3. 打开 APK，默认加载 `http://127.0.0.1:8766/`；如果服务在另一台电脑上，请在连接失败页面点「修改服务地址」，填写类似 `http://192.168.1.10:8766/` 的地址。

## 云端构建

- GitHub Actions 工作流 `.github/workflows/android.yml` 会在推送 `main` 或手动触发时校验 Kotlin 编译、构建 Debug/Release APK 并上传产物；推送形如 `v*` 的标签时会自动生成 `update.json` 并创建正式 GitHub Release（附带 APK）。
- 可选签名 Secrets：`MUSE_RELEASE_KEYSTORE_BASE64`、`MUSE_RELEASE_STORE_PASSWORD`、`MUSE_RELEASE_KEY_ALIAS`、`MUSE_RELEASE_KEY_PASSWORD`；可选仓库变量：`MUSE_DEFAULT_SERVER_URL`、`MUSE_UPDATE_MANIFEST_URL`。未配置 Secrets 时会自动使用调试签名并给出警告。
- 本地构建：进入 `android/` 目录使用仓库自带 Wrapper 执行 `./gradlew :app:assembleRelease`（需要 JDK 17 与 Android SDK 35 / build-tools 35.0.0）；详细环境变量见 `android/README.md`。
