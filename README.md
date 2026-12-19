# Muse Infinity

[![版本](https://img.shields.io/badge/version-1.5.0-blue)](docs/changelog.md)
[![Python](https://img.shields.io/badge/Python-3.10%2B-blue)](requirements/runtime.txt)
[![许可证](https://img.shields.io/badge/license-AGPL--3.0-green)](LICENSE)

**Muse Infinity** 是整合型 Muse.ai 工作台：以 Kongbai333/muse-android 为安卓基底（会话/账号/工作室/网页适配 + 新增 Kotlin Compose 注册机模块）+ Python 纯 HTTP 注册机后端（FastAPI + SQLite + 协议引擎）+ 自建 Cloudflare TOTP Worker。

> 本仓库为全新整合项目，独立维护；保留上游 `gujiangjiang/muse-reg-tool`、`kakawaa/muse-JP-Reg`、`snowfishgo/muse-protocol` 与 `Kongbai333/muse-android` 的设计参考与许可证声明（AGPL-3.0 / MIT 等，详见 LICENSE、NOTICE 与文档致谢）。

## 功能

- **协议与业务流**：HTTP 协议客户端、引导解析、验证码筛选及批量执行，连接邮箱与注册流程。
- **邮箱来源**：支持 iCloud 邮件中继、标准 OTP JSON 源、Cloudflare Temp Mail，以及 Outlook IMAP / Graph。
- **任务与状态**：单次任务支持自定义邮箱、手动验证码与二次认证码；提供批量启停、代理配置、实时日志、地区候补及服务端拒绝保护。注册后优先保存核心凭据，保留受限或待处理账号。
- **Muse Android 协议互操作**：支持导入/导出 Kongbai333/muse-android 的 `.muse-account` 加密账号包（PBKDF2-HMAC-SHA256 600000 次 + AES-256-GCM + 固定 AAD，和其官方合成 fixtures 互通）与单账号 Cookie 请求头文本；注册结果页可勾选账号导出为加密包（可附静态代理）或 Cookie 文本，并可导入 Muse 安卓账号包/ Cookie 文本。
- **账号与邀请码**：按状态查询、检测、补兑及文本 / JSON 导出；邀请码余量以本地设置和服务端返回为准。
- **内置帮助与关于**：左下角可查阅 iCloud、Hotmail / Outlook 和代理池导入指南，搜索常见问题，查看软件版本及项目来源。
- **SVG 与 PWA**：界面图标和品牌标志由本地 SVG 模块绘制；支持浏览器安装，首次联网后可离线打开界面资源。

上游快照按日语和日本地区场景实现。服务端协议及地区策略可能变化，实际可用性以站点规则和返回结果为准。

## 项目结构

```text
.
├── backend/                      # Python 后端
│   ├── core/                     # 配置、阶段策略与姓名数据
│   ├── integrations/icloud.py    # 本地 iCloud 集成
│   ├── mail/
│   │   ├── compat/               # 旧邮箱入口的兼容封装
│   │   ├── providers/            # Outlook / iCloud / Cloudflare Provider
│   │   ├── relay/                # 日期、HTML/JSON 解析与取件传输
│   │   └── outlook/              # OAuth、Graph、IMAP 与邮件解析
│   ├── network/                  # 代理、TLS 重试与 HTTP 工具
│   ├── paths.py                  # 源码、静态资源及运行数据路径
│   ├── protocol/musepy/          # Muse 协议、验证码、事件与批量执行
│   ├── registration/             # 注册门面、阶段编排、验证、兑换及维护
│   ├── storage/                  # 连接、迁移与各领域持久化
│   └── webui/                    # FastAPI 装配与兼容入口
│       ├── routes/               # 八个领域路由
│       ├── schemas/              # 请求模型
│       ├── services/             # 统计、测活、补兑与导出编排
│       └── auto/                 # 批量代理、事件快照及 worker
├── frontend/                     # 独立 Vue 前端工程
│   ├── public/                   # PWA manifest 与 SVG 应用图标
│   ├── pwa/                      # Service worker 源码
│   ├── src/
│   │   ├── icons/                # 自绘 SVG 图标路径与注册模块
│   │   ├── components/           # 页面共享组件
│   │   ├── views/                # 控制台页面
│   │   ├── features/registered/  # 注册结果列表、测活、补兑与导出
│   │   ├── composables/          # 分页、确认与按需读取凭证
│   │   ├── stores/               # Pinia 状态与日志、批量 SSE 协作模块
│   │   └── api/                  # 领域请求与兼容入口
│   └── dist/                     # 后端托管的生产构建资源
├── scripts/                      # 服务启动与维护入口
│   ├── import_icloud.py          # 可选的 iCloud 同步命令
│   ├── start_webui.py            # WebUI 启动器
│   ├── macos/start.command       # macOS 双击启动入口
│   └── windows/                  # Windows 启停脚本
├── tests/
│   ├── frontend/                 # Node.js 前端逻辑与状态交互测试
│   ├── integration/              # 数据库、API 和跨模块离线测试
│   ├── unit/                     # 协议、邮箱、流程与调度测试
│   └── contracts/                # OpenAPI 与邮箱元数据基线
├── requirements/                 # runtime.txt / dev.txt
├── docs/
│   ├── tutorial.md               # 零基础完整教程（原理、名词、全功能指南）
│   ├── guide.md                  # 使用与开发指南
│   ├── release-notes.md          # 发行说明（通用占位示例，无个人隐私）
│   ├── architecture.md           # 模块边界、共享状态与兼容约定
│   ├── verification.md           # 架构重构验收与本地联调清单
│   └── changelog.md              # 版本变更记录
├── var/                          # 本地运行数据（运行时创建，Git 忽略）
│   ├── webui.db                   # SQLite 数据库
│   ├── logs/                     # 任务日志
│   └── exports/                  # iCloud 密钥导出
├── .github/workflows/            # CI 验收配置
├── .gitignore
├── AGENTS.md
├── LICENSE
├── README.md
└── pytest.ini
```

后端源码统一放在根目录 `backend/`，与 `frontend/` 对应，Python 包导入名为 `backend`。启动入口为 `scripts/start_webui.py`，本地 iCloud 同步入口为 `scripts/import_icloud.py`；前后端源码、构建输出和运行数据各自独立存放。

## 文档

- [安装与启动](docs/guide.md#安装与启动)：macOS 一键启动、Windows 与 Linux 启动方式。
- [使用流程](docs/guide.md#使用流程)：邮箱配置、导入、注册与结果管理。
- [数据目录与配置](docs/guide.md#数据目录与配置)：数据库、日志、环境变量及本地 iCloud 同步。
- [开发与验收](docs/guide.md#开发与验收)：离线测试、前端构建及 CI。
- [架构与维护](docs/architecture.md) · [重构验收与本地联调](docs/verification.md)
- [变更记录](docs/changelog.md) · [维护约定](AGENTS.md)

## 致谢

- [kakawaa/muse-JP-Reg](https://github.com/kakawaa/muse-JP-Reg)：原始代码作者与项目来源。
- [duwqijlk/muse-protocol](https://github.com/duwqijlk/muse-protocol)：上游注明的纯 HTTP 协议实现与研究来源。

本项目延续原始代码的 [AGPL-3.0 许可证](LICENSE)。请遵守目标站点服务条款及适用法律，仅对自己有权使用的邮箱和账号进行操作。


## 项目说明（Muse Infinity 整合版）

本仓库是在 [gujiangjiang/muse-reg-tool](https://github.com/jinzechen/Muse_Infinity) 基础上做的二次创作，新增了对自部署 **Cloud Mail**（[maillab/cloud-mail](https://github.com/maillab/cloud-mail)）无限邮箱的支持：

- 新增 provider `cloud_mail`：`backend/mail/providers/cloud_mail.py`
- WebUI「邮箱配置」里选择「Cloud Mail（自建邮箱）」，填写 4 项即可：
  - 站点地址（如 `https://mail.example.com`，自动拼 `/api`）
  - 管理员邮箱（Wrangler 配置里的 `admin`）
  - 管理员密码
  - 收件域名（已配 catch-all 的域名）
- 注册时自动 `POST /api/public/addUser` 建新邮箱、读验证码走 `POST /api/public/emailList`，用完即弃
- 不含任何硬编码账号/密钥，全部由使用者在 WebUI 里填
- 其余功能与原项目一致


### 2FA 配置（使用你已部署的 Cloudflare TOTP Worker）

验证码由 Cloudflare 上的 TOTP Worker 生成（例如你已搭建的 `https://totp.example.com/tok/<BASE32_SECRET>`），本工具不在本地计算 TOTP：

- 侧栏「配置 → 2FA 配置」（`/#/settings/2fa`）填写你自己部署的 TOTP Worker 根地址（格式示例 `https://totp.example.com`，请替换成自己的地址，不在公开文档使用任何真实个人域名），可点击「测试 Worker」检查连通性。
- 打开「自动配置 2FA」开关并保存后，新注册成功的账号会自动生成并保存本地 TOTP 密钥，不需要再手动点按钮。
- 「注册结果」页新增「已配置 2FA」列与统计数量；每行未配置账号显示「配置 2FA」按钮，已配置账号显示「查看 2FA」，弹窗内可复制 2FA 链接（`<Worker 地址>/tok/<密钥>`）、TOTP 密钥与 otpauth 链接，并支持确认后重新生成密钥。
- 说明：muse 暂未开放给账号绑定 TOTP 的公开接口，此配置是在本工具内生成并保存密钥及 Worker 验证码链接，不会修改 muse 服务端账号设置；链接包含密钥，请只发给账号本人。
- 如需调整 Worker 地址，直接在同一页面修改并保存即可；本版本已移除之前的本地 `/tok` 接口。
- **实时运行日志**：任意页面右下角悬浮按钮打开实时窗口，查看后端每一步动作、阶段、接口状态与错误。
- **失败邮箱批量重试**：「失败邮箱」页勾选/全选失败邮箱，设置重试间隔、最大次数（0=直到成功）、并发和代理后批量重新执行，可随时停止。
- **Android APK（Kongbai333/muse-android 基底 + Kotlin Compose 注册机模块）**：`android/` 保留 Kongbai333/muse-android（MIT）的会话/账号/工作室/网页适配与加密账号包能力；新增 `com.muse.infinity.registrar`（Kotlin + Jetpack Compose + OkHttp）注册机板块，在侧栏「会话 / 账号」旁进入。参考 Maple_Code 的「环境指纹读取配置 → 发布构建」：默认服务地址、更新清单、签名材料从环境变量或本地忽略文件 `muse.local.properties` 读取，非敏感配置生成 12 位环境指纹写入 BuildConfig 并在设置/错误页显示；不写任何证书或密码进仓库。默认连接 `http://127.0.0.1:8766/`，可在注册机「设置」中修改服务地址。GitHub Actions 工作流 `.github/workflows/android.yml` 自动校验并构建 Debug/Release APK，推送 `v*` 标签时自动生成 `update.json` 并创建正式 Release；详见 [android/README.md](android/README.md)。APK 是控制台客户端，Python 注册后端需在电脑或运行环境中启动。
- **规则提示**：Muse 官方新号规则已调整，旧的「邀请 30 人增加 token」奖励已取消，邀请码默认按 1 次可用计算，请以官方当前规则与返回结果为准。
