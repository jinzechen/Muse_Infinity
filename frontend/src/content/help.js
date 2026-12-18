export const helpCategories = [
  { id: 'all', label: '全部指南' },
  { id: 'start', label: '快速开始' },
  { id: 'mail', label: '邮箱导入' },
  { id: 'proxy', label: '代理配置' },
  { id: 'basics', label: '零基础原理' },
  { id: 'tasks', label: '任务与结果' },
  { id: 'cloudmail', label: '自建邮箱' },
  { id: 'twofactor', label: '2FA 配置' },
  { id: 'faq', label: '常见问题' },
]

export const helpGuides = [
  {
    id: 'quickstart', category: 'start', icon: 'Odometer', title: '第一次使用，从哪里开始？',
    description: '选好邮箱来源、准备代理，再从一条任务开始。',
    keywords: '入门 配置 顺序 新手',
    steps: [
      '使用自动收码时，先到「邮箱配置」选择 iCloud 中转 / OTP 链接池或 Hotmail / Outlook 接码池，点击「保存配置」。',
      '到「导入邮箱」按对应来源粘贴邮箱列表，导入后在「邮箱列表」确认可用数量。不同来源请分批导入。',
      '批量运行前，在「代理池」保存代理；若只做单次任务，在「单次注册」填写一条代理即可。',
      '需要兑换时先向「邀请码池」导入邀请码；暂时不兑换，可选择「仅注册激活（不兑码）」。',
      '先用「单次注册」检查收码和网络，确认结果后，再按需开启「全自动批量」。',
      '需要 2FA 验证码链接时，到「2FA 配置」填写你在 Cloudflare 部署的 TOTP Worker 地址，并可打开「自动配置 2FA」；注册结果页会显示「已配置 2FA」。',
      '任务进行中可打开右下角「运行日志」实时查看每一步动作；失败邮箱可在「失败邮箱」页勾选后批量重新执行。',
    ],
    notes: ['只想使用自己的邮箱？在「单次注册」选择「自定义邮箱」并手动输入验证码，可以直接开始，无需准备邮箱池。'],
    actions: [{ label: '邮箱配置', to: '/settings/mail' }, { label: '单次注册', to: '/register' }],
  },
  {
    id: 'icloud', category: 'mail', icon: 'Message', title: '如何批量导入 iCloud 邮箱？',
    description: '每行一个邮箱和取件链接，用四个短横线分隔。',
    keywords: 'icloud 隐藏我的邮件 中转 OTP 两段 txt 批量导入',
    steps: [
      '准备包含邮箱地址和取件链接的列表。取件链接需要能够返回该邮箱的邮件内容或受支持的 OTP JSON，仅有 iCloud 邮箱地址无法自动收码。',
      '打开「导入邮箱」，在「手动批量粘贴导入」的邮箱来源中选择「iCloud 中转 / OTP 链接池」。',
      '从文本文件复制内容到输入框，每行一条，使用 ---- 分隔邮箱与链接，再点击「批量导入」。',
      '在「邮箱列表」查看新增邮箱；到「邮箱配置」选中该来源并保存后，任务才会从对应池中领取邮箱。',
    ],
    sample: {
      label: 'iCloud 两段格式',
      text: 'alias-one@icloud.com----https://mail.example/otp/alias-one\nalias-two@icloud.com----https://mail.example/otp/alias-two',
      caption: '请把示例地址和链接替换成自己的有效数据。保留完整的链接参数和取件密钥。',
    },
    notes: [
      '已有本地 iCloud 工作台时，可使用导入页上方的「一键同步本地 iCloud 隐藏邮箱」。它需要兼容的工作台数据库及取信服务；数量上限 0 表示全部可领取邮箱。',
      '一键同步仅领取 unused 且尚未分配取件密钥的邮箱。提示没有新邮箱时，先检查工作台状态；已有密钥的邮箱可用对应取件链接手动导入。',
      '每批最多 5,000 个邮箱，文本不超过 2 MB。空行和以 # 开头的注释会忽略；任意一行格式不合法时，整批不会写入，请按报错行号修正。',
    ],
    actions: [{ label: '前往导入邮箱', to: '/import?kind=icloud_relay' }, { label: '查看邮箱列表', to: '/pool' }],
  },
  {
    id: 'outlook', category: 'mail', icon: 'Message', title: '如何批量导入 Hotmail / Outlook？',
    description: '选择 Hotmail / Outlook 接码池，按四段格式导入。',
    keywords: 'hotmail outlook 微软 四段 microsoft refresh_token client_id IMAP Graph',
    steps: [
      '准备每个邮箱对应的 email、password、client_id 和 refresh_token。Hotmail 与 Outlook 使用同一种导入方式。',
      '打开「导入邮箱」，将邮箱来源切换为「Hotmail / Outlook 接码池」。',
      '按下面的顺序粘贴，每行一个邮箱，四段之间均使用 ---- 分隔，点击「批量导入」。不要混入 iCloud 的两段内容。',
      '前往「邮箱配置」选择「Hotmail / Outlook 接码池」并保存，再到「单次注册」使用邮箱池模式检查收码。',
    ],
    sample: {
      label: 'Hotmail / Outlook 四段格式',
      text: 'example-one@hotmail.com----ExamplePassword----11111111-2222-3333-4444-555555555555----M.example_refresh_token_replace_with_your_own\nexample-two@outlook.com----ExamplePassword----11111111-2222-3333-4444-555555555555----M.another_refresh_token_replace_with_your_own',
      caption: '字段顺序：邮箱 ---- 密码 ---- client_id ---- refresh_token。示例令牌仅用于说明格式。',
    },
    notes: [
      'client_id 不能为空；refresh_token 至少 20 个字符，且需要与应用和邮箱匹配并具有读取邮件的权限。通过格式校验不代表令牌有效。',
      '当前批量导入需要保留四段结构，仅有「邮箱＋密码」两段不能按此来源导入。没有 OAuth 凭据时，可改用自定义邮箱并手动输入验证码。',
      '取信会尝试 Graph 和 IMAP。出现 invalid_grant、invalid_client 或认证失败时，先更新邮箱授权与凭据；IMAP 密码登录能否使用取决于邮箱策略。',
    ],
    actions: [{ label: '前往导入邮箱', to: '/import?kind=outlook' }, { label: '选择邮箱来源', to: '/settings/mail' }],
  },
  {
    id: 'proxy', category: 'proxy', icon: 'Connection', title: '如何导入并使用代理池？',
    description: '每行一条，支持 HTTP、SOCKS5 和四段认证格式。',
    keywords: '代理池 proxy proxies sticky socks5 socks5h http ip 覆盖 追加 导入',
    steps: [
      '打开「代理池」，把代理列表粘贴到左侧输入框，每行一条。可从 txt 文件复制，空行和以 # 开头的注释会忽略。',
      '第一次导入可点击「覆盖保存」；已有代理需要保留时，点击「追加合并」。相同文本会自动去重。',
      '在右侧查看格式检查结果；点击单条「测试」或「测试全部」，核对连通性和出口 IP。测试会实际通过代理访问外网，但不会发起注册。',
      '打开「全自动批量」，确认「代理池状态」显示已配置的数量，再设置并发和单 IP 上限。每个 Worker 会领取代理，并按上限轮换。',
    ],
    sample: {
      label: '支持的代理格式',
      text: '# 四段认证：主机:端口:用户名:密码\njp.proxy.example:8000:username:password\n# HTTP 认证代理\nhttp://username:password@203.0.113.10:8080\n# 无认证代理\n127.0.0.1:7890\n# SOCKS5 代理\nsocks5://username:password@203.0.113.20:1080',
      caption: '每种格式任选其一。SOCKS5 在请求时会规范为 socks5h，使用代理端解析 DNS。',
    },
    notes: [
      '「覆盖保存」会替换整个当前池；「追加合并」保留原有条目；「载入当前池」可把现有内容放回输入框编辑。',
      '代理池保存在当前浏览器的本地存储中。更换浏览器、访问地址或清除站点数据后，需要重新导入；建议自行保留一份代理列表。',
      '单次注册使用该页自己的单条代理输入，不自动从代理池挑选。批量任务的代理池为空时，会回退到单次注册中填写的代理。',
      '优先选择稳定且地区符合站点要求的节点。连通测试成功仅表示网络可达，账号是否通过地区检查以服务端结果为准。',
    ],
    actions: [{ label: '前往代理池', to: '/proxy' }, { label: '查看批量设置', to: '/auto' }],
  },
  {
    id: 'verification', category: 'tasks', icon: 'VideoPlay', title: '如何使用自己的邮箱和手动验证码？',
    description: '无需导入邮箱池，也可处理邮箱验证码和二次认证。',
    keywords: '验证码 自定义邮箱 手动 验证器 短信 TOTP 二次认证 2fa 超时',
    steps: [
      '在「单次注册」将邮箱来源切换为「自定义邮箱」，填写自己可以收信的地址，并检查代理和邀请码策略。',
      '点击「发送验证码并开始」，打开邮箱获取本次最新的 6 位验证码，在页面的验证区域提交。',
      '如需二次认证，选择页面提供的验证器、短信、恢复码或管理员码方式，再提交对应的认证码。',
      '验证通过后流程自动继续，任务结果会保存在「注册结果」。暂时不继续时，可点击「取消等待」。',
    ],
    notes: [
      '邮箱池也支持「手动输入」；自动收码超时或验证码无效时会提示人工输入。',
      '重发间隔为 60 秒，每个验证阶段最多重发 3 次；连续输错 3 次会结束任务。默认等待 300 秒，可在高级参数中调整为 60～900 秒。',
      '同一标签页刷新或切换页面后，可回到「单次注册」继续等待中的任务；服务重启后需要重新开始。验证码不会写入数据库、日志或浏览器存储。',
    ],
    actions: [{ label: '前往单次注册', to: '/register' }],
  },
  {
    id: 'invites', category: 'tasks', icon: 'Ticket', title: '邀请码与批量任务怎么配置？',
    description: '了解兑换策略、并发设置和自动暂停后的处理。',
    keywords: '邀请码 批量 并发 Worker 余量 兑换 暂停 恢复 waitlist',
    steps: [
      '在「邀请码池」每行粘贴一个邀请码并导入，按实际情况设置可用次数（默认 1 次；Muse 已取消旧的邀请 30 人奖励规则）；服务端返回的额度和兑换结果优先。',
      '单次任务可从池中兑换、指定一个邀请码，或选择不兑换。批量任务可选择从池中兑换或仅注册激活。',
      '在「全自动批量」确认邮箱来源、代理池、并发数量、目标成功数和冷却时间。目标成功数 0 表示不设数量上限。',
      '若任务因地区候补、服务端拒绝等原因自动暂停，先查看日志并处理邮箱或代理问题，再决定是否恢复。',
    ],
    notes: [
      '启用「自有邀请码自动入池」后，成功获取的新邀请码会加入本地池。可用次数仍以服务端实际返回为准。',
      '规则变更：Muse 官方已调整新号邀请规则，不再提供“邀请 30 人增加 token”的旧奖励；新导入邀请码默认按 1 次可用计算，请按官方当前规则自行调整可用次数，不要按旧规则预设 30 次。',
      '批次因地区候补、服务端拒绝等原因自动暂停时，先打开右下角「运行日志」和对应任务日志确认原因，再决定是否恢复。',
    ],
    actions: [{ label: '管理邀请码池', to: '/invites' }, { label: '批量任务', to: '/auto' }],
  },
  {
    id: 'results', category: 'tasks', icon: 'CircleCheck', title: '在哪里查看任务结果和导出账号？',
    description: '邮箱状态、任务日志和注册凭据分别查看。',
    keywords: '结果 导出 下载 日志 记录 凭据 数据库 备份',
    steps: [
      '「邮箱列表」用于查看待使用、进行中、已完成和失败的邮箱；更换凭据后可重新导入。',
      '「运行记录」用于查看每次任务的状态和日志，定位失败发生的阶段。',
      '「注册结果」保存已获取的账号信息，可按状态筛选、检测、补兑，并按页面提供的格式复制或导出。',
      '备份时停止服务，保存本项目的 var/ 运行目录；若仍使用旧版数据位置或环境变量指定路径，请同时备份实际数据。',
    ],
    notes: ['重复导入会更新变更的邮箱凭据，并保留正在使用和已经完成的邮箱状态。导出文件可能含账号凭据和取件密钥，请自行妥善保存。'],
    actions: [{ label: '查看注册结果', to: '/registered' }, { label: '查看运行记录', to: '/runs' }],
  },
  {
    id: 'troubleshooting', category: 'faq', icon: 'QuestionFilled', title: '导入失败、收不到码或启动报错？',
    description: '常见问题的检查顺序与处理方法。',
    keywords: '错误 失败 500 Internal Server Error 无邮箱 端口 找不到 4173',
    questions: [
      { title: '导入提示第几行格式不合法', answer: '检查来源是否选对、---- 分隔符是否完整、字段顺序和段数是否正确。iCloud 为两段，Hotmail / Outlook 为四段；任意一行错误会拒绝整批，修正后重新导入即可。' },
      { title: '已经导入，却提示没有可用邮箱', answer: '到「邮箱配置」确认当前启用的来源，并在「邮箱列表」检查该来源是否还有可用条目。导入页选择来源只决定本批数据如何解析，不会自动切换任务使用的来源。' },
      { title: '没有收到验证码，或总是提示无效', answer: '先确认邮箱能收信，检查垃圾邮件和取件链接，使用本次任务最新邮件中的验证码。Hotmail / Outlook 检查令牌与读取邮件权限。单次任务可改为手动输入，并按页面冷却时间重发。' },
      { title: '本地 iCloud 一键同步报错', answer: '确认已配置兼容的本地工作台，数据库路径正确，且 4173 取信服务正常。没有工作台时，可以直接手动导入每个邮箱的取件链接；不需要使用本地同步按钮。' },
      { title: '代理测试成功，注册仍进入候补', answer: '连通测试只检查网络和出口 IP，不代表地区或账号符合站点要求。查看任务日志中的服务端返回，不要反复恢复同一个被拒绝的批量任务。' },
      { title: '启动后显示 Internal Server Error', answer: '先检查启动窗口是否提示 8766 端口被占用。移动或删除旧项目不会停止后台进程；停止旧服务后从当前项目重新启动，或使用 --port 9000 换一个端口。' },
      { title: '更换浏览器后代理池不见了', answer: '代理池保存在浏览器本地。不同浏览器、不同访问地址与端口之间不会共享，请重新导入自己的代理列表。邮箱和注册结果保存在服务端数据库中。' },
      { title: '为什么测活显示“无 Hatch 权限 (403)”？', answer: '测活是用注册结果里保存的 hatch_sess 去请求 /api/hatch/invite。出现 403 说明这次会话还没有通过激活/引导（例如流程停在 session_bootstrap，报 disclosure_context_unresolved），或者会话已失效。先看运行日志确认是否停在激活阶段；可尝试在注册结果里点「补兑」重新引导会话，若会话已过期则需重新注册。' },
      { title: '注册到提交资料时报 register-completion 403 怎么办？', answer: '响应里的 registrationBlocked 表示 muse.ai 服务端拒绝了这次注册（常见于当前 IP/代理被风控、请求过快或该邮箱无法继续）。不要连续猛点；先看运行日志确认阶段，换更稳定的目标地区代理、降低并发，或到「失败邮箱」页勾选后稍后重试。' },
      { title: '失败邮箱批量重试会怎样执行？', answer: '它会使用原邮箱地址反复尝试注册，每次都是真实的注册任务；默认间隔 8 秒、并发 2、不限制次数直到成功或你点击「停止重试」。重试过程实时写入右下角运行日志，结果成功后会进入注册结果并从失败列表移除。' },
    ],
    actions: [{ label: '查看运行记录', to: '/runs' }],
  },

  {
    id: 'basics', category: 'basics', icon: 'InfoFilled', title: '零基础总览：这个软件在做什么？',
    description: '不懂编程也能看懂：从邮箱、注册、激活到 2FA 的完整流程和原理。',
    keywords: '原理 零基础 入门 流程 激活 注册 邮箱 2FA 教程 总览',
    sections: [
      { title: '一句话理解', paragraphs: [
        '这个软件是一个运行在本机的网页控制台：它替你创建邮箱或读取邮箱里 muse.ai 发来的 6 位验证码，再按照 muse.ai 网页注册流程一步步创建账号，最后把账号凭证保存到本机数据库。你不需要写代码，只需要在页面上点按钮。',
      ]},
      { title: '完整流程（按顺序做）', paragraphs: [
        '1. 准备邮箱：「邮箱配置」选择收验证码的来源；如果使用号池型来源，到「导入邮箱」把邮箱凭证放进来。使用自建 Cloud Mail 时无需手动导入，软件会在注册时自动创建新地址。',
        '2. 准备网络：在「代理池」保存代理，或在「单次注册」填一条代理。代理是让访问 muse.ai 的流量从指定地区网络发出的中转服务；使用稳定的日本等目标地区代理通常更容易成功。',
        '3. 单次注册试试看：「单次注册」里选邮箱来源/自定义邮箱、代理和邀请码策略，点开始。软件会：分配邮箱 → 请求 muse.ai 发送验证码 → 自动从邮箱读取 6 位验证码 → 提交验证码和姓名生日 → 创建账号。',
        '4. 激活账号：注册完成后拿到会话 Cookie（hatch_sess）和访问令牌，软件继续进行 session bootstrap（会话引导）与 accept_tos（接受服务条款），让账号拥有 Hatch 功能权限。',
        '5. 兑换邀请码（可选）：如需要邀请权益，在邀请码池导入可用邀请码，任务会按策略领取并兑换；兑换成功后可保存自有邀请码。若没有可用邀请码，可选「仅注册激活（不兑码）」。',
        '6. 配置 2FA（可选）：到「2FA 配置」填写你自己部署在 Cloudflare 的 TOTP Worker 地址并测试；打开「自动配置 2FA」后，新注册成功的账号会自动生成并保存 TOTP 密钥，在「注册结果」显示为「已配置 2FA」。也可在某一行点击「配置 2FA / 查看 2FA」手动生成和查看链接。',
        '7. 查看结果与排错：在「注册结果」查看状态、测活、补兑邀请码、配置 2FA、导出账号；右下角「运行日志」会实时显示软件每一步执行和反馈；失败邮箱可在「失败邮箱」页勾选后批量重新执行。',
      ]},
      { title: '为什么要分这些页面？', paragraphs: [
        '「邮箱配置」决定验证码送到哪里、由哪个服务读取；「邮箱列表」显示邮箱池里每个邮箱的状态；「代理池」决定每次请求从哪里出去；「单次注册/全自动批量」负责发起任务；「注册结果」保存已经拿到的账号；「2FA 配置」只负责生成并保存 2FA 密钥和验证码链接；「失败邮箱」把失败记录拿出来再跑；「运行日志」是所有动作的实时播报。',
      ]},
      { title: '重要规则与安全提醒', paragraphs: [
        'Muse 官方新号邀请规则已经变化：过去“邀请 30 人增加 token”的奖励没有了。本软件仍保留邀请码池与自有邀请码回流功能，但默认每个邀请码按可用 1 次计算，请以 muse.ai 当前页面实际规则和返回结果为准。',
        '所有邮箱、代理、账号凭证与 TOTP 密钥保存在你自己的本机或浏览器本地，不会上传到本工具作者的服务器。2FA 验证码由你自己部署的 Cloudflare TOTP Worker 生成，本工具不在本地计算验证码。',
        '自动化注册可能受 muse.ai 服务条款、地区策略、风控影响，成功与否以服务端返回为准；请仅用于你有权操作的邮箱和账号，并遵守适用法律与服务条款。',
      ]},
    ],
    actions: [{ label: '查看名词解释', to: '/help?topic=glossary' }, { label: '开始单次注册', to: '/register' }],
  },
  {
    id: 'glossary', category: 'basics', icon: 'QuestionFilled', title: '名词解释：每个词是什么意思？',
    description: '邮箱、代理、激活、测活、补兑、2FA 等术语的通俗解释。',
    keywords: '名词 术语 解释 邮箱池 OTP 代理 TOTP 2FA 激活 测活 补兑 hatch_sess 邀请码 waitlist 403',
    questions: [
      { title: '邮箱池 / 号池', answer: '预先导入的一组邮箱账号，软件每次注册从里面领取一个。邮箱有 available（可用）、in_use（使用中）、done（已完成）、failed（失败）等状态。' },
      { title: '自建 Cloud Mail', answer: '你自己部署的 Cloud Mail 邮箱服务（基于 Cloudflare Workers）。本软件通过它的管理员接口自动创建新邮箱地址并读取验证码；每次注册可自动造一个新地址，无需提前导入。' },
      { title: 'iCloud 中转 / OTP 链接', answer: '一个两段格式的邮箱来源：邮箱地址 + 一个可以取到该邮箱最新邮件/验证码的链接，写入每行时用四个短横线分隔。' },
      { title: '微软邮箱接码池（Outlook 类）', answer: '使用微软邮箱的 OAuth 授权凭据（邮箱、密码、应用编号、授权令牌）读取验证码的邮箱来源，每行四段。' },
      { title: '验证码（OTP）', answer: 'One-Time Password，一次性验证码。muse.ai 会向邮箱发送 6 位数字，软件从邮箱读取后提交给服务端完成验证。' },
      { title: '代理 / 代理池 / Sticky 代理', answer: '代理是中转网络请求的服务器。代理池是多条代理的列表；Sticky 代理表示一个并发工人固定使用某条代理，达到单 IP 次数上限再换下一条。' },
      { title: '出口 IP', answer: 'muse.ai 服务器看到的你的网络来源地址。使用代理时通常显示代理服务器的 IP；同一个 IP 注册太频繁容易被风控。' },
      { title: '并发 / Worker', answer: '并发是一次同时跑几个注册任务；每个并发任务叫一个 Worker。并发越高越快，但同一 IP 频率过高更容易失败。' },
      { title: '邀请码 / 邀请码池 / 自有邀请码 / 兑换', answer: '邀请码是用于兑换邀请权益的代码；邀请码池是本地保存的一批可用码；账号兑换成功后服务端可能返回属于该账号的自有邀请码；兑换就是把码提交给服务端。注意官方已取消旧的“邀请 30 人增加 token”规则。' },
      { title: '激活（session bootstrap / accept_tos）', answer: '注册创建账号后，还要用返回的访问令牌进行会话引导并接受服务条款，账号才真正拥有完整 Hatch 会话权限；没有完成激活时，测活可能出现 403。' },
      { title: 'hatch_sess / 会话 Cookie', answer: '保存登录状态的字符串，测活、补兑、导出都会用到它。它相当于账号钥匙，不要发给不信任的人。' },
      { title: 'frl_access_token / Account ID', answer: '注册成功后服务端返回的访问令牌与账号编号；Account ID 用来标识账号，令牌用于会话激活与部分恢复流程。' },
      { title: '测活（Hatch 测活）', answer: '用已保存的 hatch_sess 请求服务端接口，判断账号会话是否有效、是否有 Hatch 权限。200 表示活号；403 表示无权限（常见于未激活）；401 表示会话失效。' },
      { title: '补兑', answer: '对已注册但未完成邀请码兑换的账号重新执行兑换流程（包含必要的会话引导、唤醒等步骤）。需要账号仍有可用会话且邀请码池有可用码或填指定码。' },
      { title: 'waitlist / 地区受限', answer: '服务端认为当前账号处于候补或地区受限状态，暂时不能正常使用；任务会保留该账号记录。' },
      { title: 'registrationBlocked 403', answer: '提交注册资料时被服务端拒绝，常见原因包括当前 IP/代理风控、请求过快、账号/邮箱被限制等；需要查看运行日志阶段并更换网络或稍后重试。' },
      { title: '2FA / TOTP / 密钥（Base32）', answer: '2FA 是双重认证；TOTP 是基于时间的一次性密码算法，用一串 Base32 密钥加当前时间按算法算出 6 位数字。密钥等于账号的 2FA 钥匙，不能公开。' },
      { title: 'TOTP Worker / 验证码链接', answer: '你部署在 Cloudflare 上的小型服务，打开链接 <Worker 地址>/tok/<密钥> 就会显示当前 6 位验证码。本软件只生成密钥并拼接这个链接，不在本机计算 TOTP。' },
      { title: '已配置 2FA / 配置 2FA 按钮', answer: '注册结果页用于标记该账号是否已在本工具保存 2FA 密钥；点击「配置 2FA」会为这一行生成并保存密钥，再弹出可复制的验证码链接、密钥和 otpauth 链接。' },
      { title: '运行日志', answer: '右下角的实时窗口，显示软件执行了什么动作、任务到了哪个阶段、服务端返回了什么反馈与错误。也可在「运行记录」查看历史任务列表。' },
      { title: '失败邮箱 / 批量重新执行', answer: '「失败邮箱」页按邮箱汇总失败过的任务（排除未注册成功的占位邮箱、已成功或已保存到注册结果的邮箱）；勾选后可批量重试，软件会使用同一邮箱地址反复尝试直到成功或你点击停止。' },
      { title: '导出', answer: '把注册结果按页面提供的格式复制或下载成文本/JSON，便于备份或导入其他工具。导出的文件含有账号凭证和密钥，请妥善保管。' },
    ],
    actions: [{ label: '回到零基础总览', to: '/help?topic=basics' }],
  },
  {
    id: 'cloudmail', category: 'cloudmail', icon: 'Message', title: '如何使用自建 Cloud Mail 无限邮箱？',
    description: '填写站点地址、管理员邮箱与密码、收件域名，让注册自动创建新邮箱。',
    keywords: 'cloud mail 自建邮箱 catch-all 收件域名 管理员 自动创建 无限邮箱',
    steps: [
      '先确保你已经部署好 Cloud Mail（maillab/cloud-mail 项目），并在 Cloudflare 域名 DNS 中配置好 catch-all 收件规则，让发到「任意名称@你的域名」的邮件都能进入 Cloud Mail。',
      '打开「邮箱配置」，邮箱来源选择「Cloud Mail（自建邮箱）」，依次填写：Cloud Mail 站点地址（如 https://mail.example.com，程序会自动拼接 /api）、管理员邮箱、管理员密码、收件域名（如 example.com）。',
      '点击「保存配置」，再点击「测试连通性」；提示连接成功说明管理员账号和 API 可用。字段里的密码不会明文回显，显示为 *** 时留空保存即可保持原密码。',
      '到「单次注册」选择「已配置邮箱 / 邮箱池」并点开始：软件会先在 Cloud Mail 里创建一个随机新邮箱地址，再拿这个地址去 muse.ai 注册并自动读取验证码。',
      '批量运行时在「全自动批量」启动即可，每个 Worker 会创建自己的新地址；若注册失败，可到「失败邮箱」页勾选该地址批量重试（重试模式复用原邮箱地址，不再新建）。',
    ],
    sample: {
      label: 'Cloud Mail 配置示例（占位内容，请替换成你自己的真实信息）',
      text: '站点地址: https://mail.example.com\n管理员邮箱: admin@example.com\n管理员密码: 你的管理员密码\n收件域名: example.com',
      caption: '示例仅为格式占位，不包含任何真实账号或域名。',
    },
    notes: [
      '收件域名必须和 Cloud Mail 中配置的域名一致，且 catch-all 要能收到 muse.ai 发来的验证码邮件；否则软件会一直等待验证码直到超时。',
      'Cloud Mail 密码保存在本机数据库的配置里，不会上传到其他服务器；请勿把本机数据库或导出文件发给不信任的人。',
      '遇到创建邮箱失败（如 genToken 失败、网络超时）时先打开运行日志查看具体原因：检查站点地址、管理员账号密码、网络代理是否可用。',
    ],
    actions: [{ label: '去配置邮箱来源', to: '/settings/mail' }, { label: '单次注册试试', to: '/register' }],
  },
  {
    id: 'twofactor', category: 'twofactor', icon: 'Key', title: '2FA 配置与验证码链接怎么用？',
    description: '用你已经部署在 Cloudflare 的 TOTP Worker 生成验证码，并给账号配置 2FA 链接。',
    keywords: '2FA TOTP 验证码 Worker Cloudflare 密钥 otpauth 自动配置 已配置 2FA 链接',
    steps: [
      '先按你自己的 Cloudflare 账号部署 TOTP Worker（开源 worker 脚本或你自己的实现均可），它需要提供 <你的Worker地址>/tok/<BASE32密钥> 页面或 JSON；本软件不会替你本地计算验证码。',
      '打开侧栏「配置 → 2FA 配置」，在「Cloudflare TOTP Worker 地址」填写你的 Worker 根地址（示例格式 https://totp.example.com，不要填真实他人域名），点击「测试 Worker」检查连通性，再保存配置。',
      '如果你希望新注册的账号自动带上 2FA，打开「自动配置 2FA」开关并保存。之后每个注册成功（含已注册但后续受限）的账号都会自动生成并保存一条随机 TOTP 密钥，在「注册结果」显示为「已配置 2FA」。',
      '单个账号手动配置：在「注册结果」找到账号，点击该行的「配置 2FA」；弹窗里会显示可以打开的验证码链接（<Worker地址>/tok/<密钥>）、TOTP 密钥和 otpauth 链接，都可以点按钮复制。',
      '查看或重新生成：已配置的账号按钮变为「查看 2FA」，可再次查看链接；弹窗底部「重新生成密钥」会在确认后生成新密钥，旧链接随即失效。',
    ],
    sample: {
      label: '2FA 配置与链接格式示例（占位内容）',
      text: 'Worker 地址: https://totp.example.com\n生成的链接: https://totp.example.com/tok/EXAMPLEBASE32SECRET\n打开链接后会显示当前 6 位验证码',
      caption: '密钥和链接相当于账号 2FA 钥匙，请只交给账号本人，不要发到公开群组或截图外传。',
    },
    notes: [
      '原理：TOTP 用「密钥 + 当前时间」按公开算法算出 6 位数字；只要保存了密钥，就能用你的 Worker 或验证器 App 随时生成验证码。本工具只生成随机密钥、拼链接和记录，不修改 muse.ai 服务端账号安全设置。',
      'muse 目前没有公开的“给账号绑定 TOTP”接口，所以这里的“配置 2FA”是在本工具注册结果里保存本地密钥和你的 Worker 链接，用于后续给账号本人使用；请勿误以为已经在 muse 官网打开了 2FA。',
      '不要把真实密钥、链接示例或账号密码写进教程/发布说明；你给别人的只需要具体账号对应的那条链接。',
    ],
    actions: [{ label: '打开 2FA 配置', to: '/settings/2fa' }, { label: '查看注册结果', to: '/registered' }],
  },
  {
    id: 'liveretry', category: 'tasks', icon: 'Warning', title: '实时运行日志与失败邮箱批量重试怎么用？',
    description: '看软件每一步在做什么，并把失败的邮箱丢回去反复执行。',
    keywords: '运行日志 实时窗口 失败邮箱 批量重试 重新执行 403 timeout 重试参数 停止',
    steps: [
      '任何页面右下角都有一个「运行日志」悬浮按钮；点击打开实时窗口，里面按时间显示后端日志、API 动作（如 POST /api/register）、任务阶段、警告和错误。顶部可筛选信息/警告/错误、搜索或复制日志。',
      '打开「失败邮箱」页（侧栏 数据 → 失败邮箱，手机底部也有入口），页面会按邮箱汇总失败任务、失败阶段、次数和最近错误；用搜索框可以找特定邮箱。',
      '在失败邮箱列表勾选要重跑的邮箱（可点「全选本页」），然后在「重试参数」里设置：重试间隔（秒）、最大次数（0 表示直到成功）、并发数、兑换策略和代理。',
      '点击「批量重新执行 (N)」，软件会使用原邮箱地址依次重复注册，进度卡片显示每个邮箱排队中/执行中/等待重试/已成功，运行日志同步滚动显示每一步；成功后记录进入「注册结果」并从失败列表消失。',
      '想停止时点击「停止重试」，软件不会立刻强杀正在跑的单个任务，而是等当前这次注册结束后停止后续尝试。',
    ],
    notes: [
      '失败列表来源是运行记录：只列出真正有邮箱地址的失败记录，排除占位邮箱、已注册成功或已有成功运行的邮箱。',
      '重试前先看运行日志判断失败类型：如果是超时/网络错误，换稳定代理；如果是 register-completion 403 registrationBlocked，说明服务端拒绝，降低并发、换代理或稍后再试；如果是收码超时，检查 Cloud Mail/取件链接是否正常。',
      '自动化重试会真实请求 muse.ai；不要设置过高并发或无限猛试，避免账号和 IP 被进一步限制。',
    ],
    actions: [{ label: '打开失败邮箱', to: '/failed' }, { label: '查看运行记录', to: '/runs' }],
  },
]

export function filterHelpGuides(query = '', category = 'all') {
  const terms = String(query).trim().toLowerCase().split(/\s+/).filter(Boolean)
  return helpGuides.filter(guide => {
    if (category !== 'all' && guide.category !== category) return false
    const content = JSON.stringify(guide).toLowerCase()
    return terms.every(term => content.includes(term))
  })
}
