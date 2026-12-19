@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.muse.infinity.registrar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.muse.workspace.mobile.BuildConfig
import com.muse.workspace.mobile.R as MuseR
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 使用 Kongbai333/muse-android 原版「暗房 / 白昼」色板与 Inter 字体，保持与 Muse 外观一致。
private val LightColors = lightColorScheme(
    primary = Color(0xFFE84D2B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x1AE84D2B),
    onPrimaryContainer = Color(0xFF141413),
    secondary = Color(0xFF52525B),
    background = Color(0xFFF6F6F4),
    onBackground = Color(0xFF141413),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141413),
    surfaceVariant = Color(0xFFECECE8),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFCFCFC7),
    error = Color(0xFFEF4444),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF5A36),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x24FF5A36),
    onPrimaryContainer = Color(0xFFF4F4F6),
    secondary = Color(0xFFA1A1AA),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFF4F4F6),
    surface = Color(0xFF161619),
    onSurface = Color(0xFFF4F4F6),
    surfaceVariant = Color(0xFF222227),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF3A3A44),
    error = Color(0xFFEF4444),
)

private data class TabItem(val label: String, val icon: String)

private val Tabs = listOf(
    TabItem("会话", "◎"),
    TabItem("账号", "▤"),
    TabItem("注册机", "▦"),
    TabItem("后端", "▣"),
    TabItem("设置", "⚙"),
)

@Composable
fun RegistrarApp(vm: MuseViewModel = viewModel(), initialTab: Int = 0) {
    val dark = isSystemInDarkTheme()
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(initialTab.coerceIn(0, Tabs.lastIndex)) }
    LaunchedEffect(initialTab) { tab = initialTab.coerceIn(0, Tabs.lastIndex) }
    var selectedAccount by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(vm.message) {
        val msg = vm.message
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.message = null
        }
    }

    val museFont = FontFamily(
        Font(MuseR.font.inter_regular, FontWeight.Normal),
        Font(MuseR.font.inter_medium, FontWeight.Medium),
        Font(MuseR.font.inter_semibold, FontWeight.SemiBold),
        Font(MuseR.font.inter_bold, FontWeight.Bold),
    )
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = Typography().let { base ->
            androidx.compose.material3.Typography(
                displayLarge = base.displayLarge.copy(fontFamily = museFont),
                displayMedium = base.displayMedium.copy(fontFamily = museFont),
                displaySmall = base.displaySmall.copy(fontFamily = museFont),
                headlineLarge = base.headlineLarge.copy(fontFamily = museFont),
                headlineMedium = base.headlineMedium.copy(fontFamily = museFont),
                headlineSmall = base.headlineSmall.copy(fontFamily = museFont),
                titleLarge = base.titleLarge.copy(fontFamily = museFont, fontWeight = FontWeight.SemiBold),
                titleMedium = base.titleMedium.copy(fontFamily = museFont),
                titleSmall = base.titleSmall.copy(fontFamily = museFont),
                bodyLarge = base.bodyLarge.copy(fontFamily = museFont),
                bodyMedium = base.bodyMedium.copy(fontFamily = museFont),
                bodySmall = base.bodySmall.copy(fontFamily = museFont),
                labelLarge = base.labelLarge.copy(fontFamily = museFont),
                labelMedium = base.labelMedium.copy(fontFamily = museFont),
                labelSmall = base.labelSmall.copy(fontFamily = museFont),
            )
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text(Tabs[tab].label, fontWeight = FontWeight.SemiBold) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    actions = {
                        Text(
                            if (vm.connected) "● 已连接" else "● 未连接",
                            color = if (vm.connected) Color(0xFF34C759) else MaterialTheme.colorScheme.outline,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Tabs.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = {
                                tab = index
                                if (index == 1) vm.loadRegistered()
                                if (index == 2) vm.refreshStats()
                                if (index == 4) {
                                    vm.loadTwoFactor()
                                    vm.loadMailConfig()
                                }
                            },
                            icon = { Text(item.icon, fontSize = 18.sp) },
                            label = { Text(item.label, fontSize = 11.sp) },
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            androidx.compose.foundation.layout.Box(Modifier.padding(padding).fillMaxSize()) {
                when (tab) {
                    0 -> SessionScreen(
                        vm = vm,
                        selectedEmail = selectedAccount,
                        onSelect = { selectedAccount = it },
                    )
                    1 -> AccountsScreen(vm) { email ->
                        selectedAccount = email
                        tab = 0
                    }
                    2 -> MachineScreen(vm)
                    3 -> BackendConsoleScreen(vm)
                    4 -> SettingsScreen(vm)
                }
            }
        }

        if (vm.dialogVisible) {
            AlertDialog(
                onDismissRequest = { vm.dialogVisible = false },
                confirmButton = { TextButton(onClick = { vm.dialogVisible = false }) { Text("关闭") } },
                title = { Text(vm.dialogTitle, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
                text = {
                    SelectionContainer {
                        Text(vm.dialogContent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                },
            )
        }
    }
}

@Composable
private fun BackendConsoleScreen(vm: MuseViewModel) {
    var webRef by remember { mutableStateOf<WebView?>(null) }
    val url = vm.serverUrl
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(url, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            Btn("刷新", { webRef?.reload() })
            Btn("返回", { if (webRef?.canGoBack() == true) webRef?.goBack() })
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    webRef = this
                    loadUrl(url)
                }
            },
        )
    }
    LaunchedEffect(url) { webRef?.loadUrl(url) }
}

@Composable
private fun MachineScreen(vm: MuseViewModel) {
    var sub by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(sub) {
        if (sub == 4) {
            vm.loadPooledProviders()
            vm.loadAccounts()
            vm.loadInvites()
            vm.loadProxyPool()
            vm.loadRuns()
        }
    }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = sub) {
            listOf("概览", "注册", "数据", "资源", "日志").forEachIndexed { index, label ->
                Tab(
                    selected = sub == index,
                    onClick = {
                        sub = index
                        if (index == 0) vm.refreshStats()
                        if (index == 1) vm.loadRegistered()
                        if (index == 2) {
                            vm.loadRegistered()
                            vm.loadFailed()
                        }
                    },
                    text = { Text(label) },
                )
            }
        }
        Box(Modifier.weight(1f)) {
            when (sub) {
                0 -> DashboardScreen(vm)
                1 -> RegisterScreen(vm)
                2 -> DataScreen(vm)
                3 -> ResourcesScreen(vm)
                4 -> LogsScreen(vm)
            }
        }
    }
}

@Composable
private fun SessionScreen(vm: MuseViewModel, selectedEmail: String, onSelect: (String) -> Unit) {
    if (selectedEmail.isBlank()) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            SectionCard("会话 · 打开 Muse 网页") {
                Text("选择一个账号，在独立网页视图里打开真实 muse.ai 页面（登录态由该账号 hatch_sess Cookie 提供）。", fontSize = 13.sp)
                ActionRow { Btn("刷新账号列表", { vm.loadRegistered() }) }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.registered.isEmpty()) item { Text("暂无账号，请先在「注册机」注册或到「账号」刷新。", color = MaterialTheme.colorScheme.outline, fontSize = 13.sp) }
                items(vm.registered, key = { it.optString("email") }) { row ->
                    val email = row.optString("email")
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(email, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(statusText(row.optString("status")), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Btn("打开网页", { onSelect(email) }, primary = true)
                        }
                    }
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(selectedEmail, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Btn("返回列表", { onSelect("") })
        }
        AccountBrowser(vm, selectedEmail, Modifier.weight(1f))
    }
}

@Composable
private fun AccountBrowser(vm: MuseViewModel, email: String, modifier: Modifier = Modifier) {
    var detail by remember(email) { mutableStateOf<JSONObject?>(null) }
    var loading by remember(email) { mutableStateOf(true) }
    LaunchedEffect(email) {
        loading = true
        detail = vm.fetchAccountDetail(email)
        loading = false
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (loading) {
            CircularProgressIndicator()
        } else if (detail == null) {
            Text("读取账号信息失败，请检查后端连接。", color = MaterialTheme.colorScheme.error)
        } else {
            val rawHeader = detail!!.optString("cookie_header").trim()
            val sessionToken = detail!!.optString("session_token").trim()
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.setSupportZoom(false)
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.userAgentString = settings.userAgentString + " MuseInfinity/1.0"
                        webViewClient = WebViewClient()
                        webChromeClient = WebChromeClient()
                        val cookies = CookieManager.getInstance()
                        cookies.setAcceptCookie(true)
                        cookies.setAcceptThirdPartyCookies(this, true)
                        val cookieValue = when {
                            rawHeader.contains("=") -> rawHeader
                            sessionToken.isNotBlank() -> "hatch_sess=$sessionToken"
                            else -> ""
                        }
                        if (cookieValue.isNotBlank()) {
                            cookies.setCookie(
                                "https://muse.ai",
                                cookieValue,
                                object : ValueCallback<Boolean> {
                                    override fun onReceiveValue(value: Boolean?) {
                                        cookies.flush()
                                        loadUrl("https://muse.ai/")
                                    }
                                },
                            )
                        } else {
                            loadUrl("https://muse.ai/")
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun AccountsScreen(vm: MuseViewModel, onOpenSession: (String) -> Unit) {
    LaunchedEffect(Unit) { vm.loadRegistered() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionCard("账号 · 号池与注册结果") {
                Text("共 ${vm.registered.size} 个账号；打开会话可进入真实 muse.ai 网页，用于人工验证码、2FA 绑定/验证与排查。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ActionRow {
                    Btn("刷新", { vm.loadRegistered() })
                    Btn("同步注册结果到账号", { vm.importAllRegisteredToMuse() }, primary = true)
                    Btn("一键配置未配置 2FA", { vm.configureAll2fa() })
                }
            }
        }
        if (vm.registered.isEmpty()) {
            item { Text("暂无账号", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.outline) }
        }
        items(vm.registered, key = { it.optString("email") }) { row ->
            val email = row.optString("email")
            val has2fa = row.optInt("has_2fa") == 1 || row.optBoolean("has_2fa")
            SectionCard {
                Text(email, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Badge(statusText(row.optString("status")), statusColor(row.optString("status")))
                    if (has2fa) Badge("已配置 2FA", Color(0xFF34C759)) else Badge("未配置 2FA", Color(0xFF8E8E93))
                }
                ActionRow {
                    Btn("打开会话网页", { onOpenSession(email) }, primary = true)
                    Btn(if (has2fa) "查看 2FA" else "配置 2FA", { if (has2fa) vm.view2fa(email) else vm.configure2fa(email) })
                    Btn("查看凭证", { vm.viewCredential(email) })
                    Btn("删除", { vm.deleteRegistered(email) })
                }
            }
        }
    }
}

// ──────────────────────────── 通用组件 ────────────────────────────

@Composable
private fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun SectionCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    password: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 13.sp) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        shape = RoundedCornerShape(10.dp),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
private fun Btn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
) {
    if (primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.height(44.dp),
            shape = RoundedCornerShape(10.dp),
        ) { Text(text, fontSize = 14.sp) }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.height(44.dp),
            shape = RoundedCornerShape(10.dp),
        ) { Text(text, fontSize = 14.sp) }
    }
}

@Composable
private fun Badge(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
        Text(
            text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ActionRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

private fun statusText(status: String): String = when (status) {
    "redeemed" -> "已兑换全权"
    "activated" -> "已激活"
    "registered_pending_redemption" -> "待兑码"
    "registered_waitlist" -> "地区受限"
    "registered_unactivated" -> "未激活"
    else -> status.ifBlank { "未知" }
}

private fun statusColor(status: String): Color = when (status) {
    "redeemed", "live", "done", "success" -> Color(0xFF34C759)
    "activated", "running" -> Color(0xFF0071EC)
    "registered_pending_redemption", "retrying", "waitlist" -> Color(0xFFFF9F0A)
    "token_invalid", "forbidden", "failed", "error" -> Color(0xFFFF3B30)
    else -> Color(0xFF8E8E93)
}

// ──────────────────────────── 概览 ────────────────────────────

@Composable
private fun DashboardScreen(vm: MuseViewModel) {
    PageColumn {
        SectionCard("服务状态") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (vm.connected) "● 后端已连接" else "● 后端未连接",
                    color = if (vm.connected) Color(0xFF34C759) else Color(0xFFFF3B30),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Btn("刷新全部", { vm.refreshAll() })
            }
            Text(vm.serverUrl, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text("如果无法连接，请确认后端已启动，并到「设置」修改服务地址。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        val stats = vm.stats?.obj("stats")
        val invites = vm.stats?.obj("invites")
        val reg = vm.stats?.obj("registered")
        SectionCard("数据概览") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("可用邮箱", stats?.optInt("available") ?: 0, Modifier.weight(1f))
                StatBox("使用中", stats?.optInt("in_use") ?: 0, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("已成号", reg?.optInt("total") ?: 0, Modifier.weight(1f))
                StatBox("已配置 2FA", reg?.optInt("two_factor") ?: 0, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("已兑换", reg?.optInt("redeemed") ?: 0, Modifier.weight(1f))
                StatBox("邀请码余量", invites?.optInt("remaining_uses") ?: 0, Modifier.weight(1f))
            }
        }

        SectionCard("原生客户端说明") {
            Text(
                "原生界面使用 Kotlin + Jetpack Compose；会话/诊断按需在 AndroidView 中加载真实 muse.ai 网页，不用 WebView 做整个客户端壳。注册机由本机/局域网的 Python 后端执行。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "标签页：会话（真实网页/人工接管）、账号（号池/2FA/导出）、注册机（概览/注册/数据/日志）、设置（服务地址/2FA/邮箱/帮助）。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatBox(label: String, value: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(value.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ──────────────────────────── 注册 ────────────────────────────

@Composable
private fun RegisterScreen(vm: MuseViewModel) {
    PageColumn {
        SectionCard("单次注册") {
            Field("指定池内邮箱（留空自动领取）", vm.singleEmail, { vm.singleEmail = it })
            Field("代理（可留空）", vm.singleProxy, { vm.singleProxy = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = vm.singleRedeemMode == "pool",
                    onClick = { vm.singleRedeemMode = "pool" },
                    label = { Text("从邀请码池兑换") },
                )
                FilterChip(
                    selected = vm.singleRedeemMode == "none",
                    onClick = { vm.singleRedeemMode = "none" },
                    label = { Text("仅注册激活") },
                )
            }
            Btn(
                if (vm.singleRunning) "注册进行中…" else "开始单次注册",
                { vm.startSingle() },
                primary = true,
                enabled = !vm.singleRunning,
                modifier = Modifier.fillMaxWidth(),
            )
            if (vm.singleStatus.isNotBlank()) {
                Text(vm.singleStatus, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("提示：出现人工验证码/二次认证时，需要在本机网页端完成输入。", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
        }

        SectionCard("全自动批量") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("并发", vm.autoConcurrency, { vm.autoConcurrency = it }, Modifier.weight(1f))
                Field("单 IP 上限", vm.autoMaxPerIp, { vm.autoMaxPerIp = it }, Modifier.weight(1f))
            }
            Field("目标成功数（0=不限）", vm.autoTarget, { vm.autoTarget = it })
            Field("代理池（每行一条，可留空回退单条代理）", vm.autoProxyPool, { vm.autoProxyPool = it }, singleLine = false)
            ActionRow {
                Btn("启动批量", { vm.autoAction("start") }, primary = true)
                Btn("暂停", { vm.autoAction("pause") })
                Btn("恢复", { vm.autoAction("resume") })
                Btn("停止", { vm.autoAction("stop") })
                Btn("刷新状态", { vm.refreshAutoStatus() })
            }
            val st = vm.autoStatus
            if (st != null) {
                Text(
                    "状态=${st.optString("state")}  成功=${st.optInt("registered_ok")}  受限=${st.optInt("registered_waitlist")}  失败=${st.optInt("registered_fail")}  并发=${st.optInt("concurrency")}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (st.optString("last_message").isNotBlank()) {
                    Text(st.optString("last_message"), fontSize = 12.sp)
                }
            }
        }
    }
}

// ──────────────────────────── 数据 ────────────────────────────

@Composable
private fun DataScreen(vm: MuseViewModel) {
    var sub by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = sub) {
            Tab(selected = sub == 0, onClick = { sub = 0; vm.loadRegistered() }, text = { Text("注册结果") })
            Tab(selected = sub == 1, onClick = { sub = 1; vm.loadFailed() }, text = { Text("失败邮箱") })
        }
        if (sub == 0) RegisteredTab(vm, Modifier.weight(1f))
        else FailedTab(vm, Modifier.weight(1f))
    }
}

@Composable
private fun RegisteredTab(vm: MuseViewModel, modifier: Modifier) {
    val selected = remember { mutableStateListOf<String>() }
    var showImport by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    LaunchedEffect(vm.registered.size) {
        val valid = vm.registered.map { it.optString("email") }.toSet()
        selected.removeAll { it !in valid }
    }
    Box(modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ActionRow {
                    Btn("刷新", { vm.loadRegistered() })
                    Btn("测活本页", { vm.checkLive(vm.registered.map { it.optString("email") }) })
                    Btn("一键配置 2FA", { vm.configureAll2fa() })
                    Btn("同步到 Muse 账号", { vm.importAllRegisteredToMuse() })
                }
            }
            item {
                ActionRow {
                    Btn("导入 Muse 安卓", { showImport = true }, primary = true)
                    Btn("全选 / 取消", {
                        val all = vm.registered.map { it.optString("email") }
                        if (selected.size == all.size && all.isNotEmpty()) selected.clear()
                        else { selected.clear(); selected.addAll(all) }
                    })
                    Btn("导出选中 Muse 包 (${selected.size})", { showExport = true }, enabled = selected.isNotEmpty())
                }
            }
            item {
                val filters = listOf(
                    "all" to "全部", "redeemed" to "已兑换", "activated" to "已激活",
                    "has_own_code" to "有码", "live" to "测活正常", "token_invalid" to "失效",
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filters.forEach { (key, label) ->
                        FilterChip(
                            selected = vm.regFilter == key,
                            onClick = { vm.changeRegFilter(key) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            if (vm.registered.isEmpty()) {
                item { Text("暂无注册结果", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.outline) }
            }
            items(vm.registered, key = { it.optString("email") }) { row ->
                val email = row.optString("email")
                RegisteredCard(
                    vm, row,
                    checked = email in selected,
                    onChecked = { if (email in selected) selected.remove(email) else selected.add(email) },
                )
            }
        }
        if (showImport) MuseImportDialog(vm) { showImport = false }
        if (showExport) MuseExportDialog(vm, selected.toList()) { showExport = false }
    }
}

@Composable
private fun RegisteredCard(vm: MuseViewModel, row: JSONObject, checked: Boolean, onChecked: () -> Unit) {
    val email = row.optString("email")
    val has2fa = row.optInt("has_2fa") == 1 || row.optBoolean("has_2fa")
    val live = row.obj("live_check")
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked, onCheckedChange = { onChecked() })
            Text(email, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Badge(statusText(row.optString("status")), statusColor(row.optString("status")))
            if (has2fa) Badge("已配置 2FA", Color(0xFF34C759)) else Badge("未配置 2FA", Color(0xFF8E8E93))
            if (live != null) Badge(live.optString("label"), statusColor(live.optString("status")))
        }
        val accountId = row.optString("account_id")
        val ip = row.optString("ip")
        if (accountId.isNotBlank()) Text("Account ID: $accountId", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        if (ip.isNotBlank()) Text("出口 IP: $ip", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        ActionRow {
            Btn("查看凭证", { vm.viewCredential(email) })
            Btn(
                if (has2fa) "查看 2FA" else "配置 2FA",
                { if (has2fa) vm.view2fa(email) else vm.configure2fa(email) },
                primary = true,
            )
            Btn("测活", { vm.checkLive(listOf(email)) })
            Btn("补兑", { vm.redeemOne(email) })
            Btn("导入到账号", { vm.importRegisteredToMuse(email) })
            Btn("导出凭据", {
                scope.launch {
                    try {
                        val text = vm.exportRegisteredText("json_all", listOf(email))
                        vm.showText("导出 · $email", text)
                    } catch (e: Exception) { vm.message = e.message ?: "导出失败" }
                }
            })
            Btn("删除", { vm.deleteRegistered(email) })
        }
    }
}

@Composable
private fun FailedTab(vm: MuseViewModel, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionCard("失败邮箱批量重试") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("间隔(秒)", vm.retryInterval, { vm.retryInterval = it }, Modifier.weight(1f))
                    Field("最大次数(0=不限)", vm.retryMaxAttempts, { vm.retryMaxAttempts = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("并发", vm.retryConcurrency, { vm.retryConcurrency = it }, Modifier.weight(1f))
                }
                Field("重试代理（可留空）", vm.retryProxy, { vm.retryProxy = it })
                ActionRow {
                    Btn("全选 / 取消", { vm.toggleSelectAllFailed() })
                    Btn("开始重试 (${vm.selectedFailed.size})", { vm.startRetry() }, primary = true, enabled = vm.selectedFailed.isNotEmpty())
                    Btn("停止", { vm.stopRetry() })
                    Btn("刷新", { vm.loadFailed() })
                    Btn("删除选中失败记录", { vm.deleteFailedSelected() })
                    Btn("清空失败记录", { vm.deleteAllFailed() })
                }
                val st = vm.retryStatus
                if (st != null) {
                    val counts = st.obj("counts")
                    Text(
                        "状态=${st.optString("state")}  成功=${counts?.optInt("success") ?: 0}  执行中=${counts?.optInt("running") ?: 0}  等待重试=${counts?.optInt("retrying") ?: 0}  排队=${counts?.optInt("queued") ?: 0}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (vm.failed.isEmpty()) {
            item { Text("没有待重试的失败邮箱", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.outline) }
        }
        items(vm.failed, key = { it.optString("email") }) { row ->
            val email = row.optString("email")
            SectionCard {
                Row(verticalAlignment = Alignment.Top) {
                    Checkbox(
                        checked = vm.selectedFailed.contains(email),
                        onCheckedChange = { vm.toggleFailed(email) },
                    )
                    Column(Modifier.weight(1f)) {
                        Text(email, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "尝试 ${row.optInt("attempts")} 次 · ${row.optString("error_category").ifBlank { "失败" }} · 阶段 ${row.optString("stage").ifBlank { "-" }}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            row.optString("error").take(180),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ──────────────────────────── 资源（导入邮箱 / 邮箱列表 / 邀请码池 / 代理池 / 运行记录） ────────────────────────────

@Composable
private fun ResourcesScreen(vm: MuseViewModel) {
    var sub by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = sub) {
            listOf("导入邮箱", "邮箱列表", "邀请码池", "代理池", "运行记录").forEachIndexed { index, label ->
                Tab(selected = sub == index, onClick = { sub = index }, text = { Text(label, fontSize = 12.sp) })
            }
        }
        Box(Modifier.weight(1f)) {
            when (sub) {
                0 -> ImportMailTab(vm)
                1 -> AccountsListTab(vm)
                2 -> InvitePoolTab(vm)
                3 -> ProxyPoolTab(vm)
                else -> RunsTab(vm)
            }
        }
    }
}

@Composable
private fun ImportMailTab(vm: MuseViewModel) {
    PageColumn {
        SectionCard("导入邮箱（号池型来源）") {
            if (vm.pooledProviders.isEmpty()) {
                Text("正在读取可导入的邮箱来源；如果为空，请先到「设置 → 邮箱配置」选择来源并保存（例如 iCloud 中转 / Hotmail / Outlook）。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.pooledProviders.forEach { provider ->
                    val kind = provider.optString("kind")
                    FilterChip(selected = vm.importKind == kind, onClick = { vm.importKind = kind }, label = { Text(provider.optString("display_name")) })
                }
            }
            Field("粘贴邮箱列表（每行一条，空行和 # 注释会忽略）", vm.importText, { vm.importText = it }, singleLine = false)
            ActionRow {
                Btn("批量导入", { vm.importEmails() }, primary = true)
                Btn("刷新来源", { vm.loadPooledProviders() })
            }
            if (vm.importMsg.isNotBlank()) Text(vm.importMsg, fontSize = 12.sp, color = Color(0xFF34C759))
            Text("格式：iCloud 中转 = 邮箱----取件链接；Hotmail / Outlook = 邮箱----密码----client_id----refresh_token。自建 Cloud Mail 无需导入，注册时自动创建邮箱。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AccountsListTab(vm: MuseViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ActionRow {
                Btn("刷新", { vm.loadAccounts() })
                Btn("重置失败邮箱", { vm.resetFailedAccounts() })
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to "全部", "available" to "可用", "in_use" to "使用中", "done" to "已完成", "failed" to "失败").forEach { (key, label) ->
                    FilterChip(selected = vm.accountsFilter == key, onClick = { vm.changeAccountsFilter(key) }, label = { Text(label) })
                }
            }
            Text("共 ${vm.accountsTotal} 个邮箱", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
        }
        items(vm.accounts, key = { it.optString("email") }) { row ->
            val email = row.optString("email")
            val status = row.optString("status")
            SectionCard {
                Text(email, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Badge(status, statusColor(status))
                    Badge(row.optString("kind").ifBlank { "邮箱" }, MaterialTheme.colorScheme.primary)
                }
                val reason = row.optString("fail_reason")
                if (reason.isNotBlank()) Text(reason.take(160), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ActionRow {
                    if (status == "failed" || status == "in_use") Btn("重置可用", { vm.resetAccount(email) })
                    Btn("删除", { vm.deleteAccount(email) })
                }
            }
        }
    }
}

@Composable
private fun InvitePoolTab(vm: MuseViewModel) {
    PageColumn {
        SectionCard("添加邀请码") {
            Field("每行一个邀请码（可粘贴带 ?invite= 的链接）", vm.inviteText, { vm.inviteText = it }, singleLine = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("单码可用次数（按 Muse 当前规则）", vm.inviteMaxUses, { vm.inviteMaxUses = it }, Modifier.weight(1f))
            }
            ActionRow {
                Btn("导入邀请码池", { vm.importInvites() }, primary = true)
                Btn("刷新", { vm.loadInvites() })
            }
            if (vm.inviteMsg.isNotBlank()) Text(vm.inviteMsg, fontSize = 12.sp, color = Color(0xFF34C759))
            Text("Muse 已调整新号邀请规则，旧的“邀请 30 人增加 token”奖励取消；默认按 1 次可用计算，请以官方当前规则为准。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard("邀请码列表（共 ${vm.invitesTotal} 个）") {
            if (vm.invites.isEmpty()) Text("暂无邀请码", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
            vm.invites.take(100).forEach { row ->
                val code = row.optString("code")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(code, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        Text("${row.optString("status")} · 已用 ${row.optInt("used_count")}/${row.optInt("max_uses")} · ${row.optString("source")}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Btn("重置", { vm.resetInvite(code) })
                    Btn("删除", { vm.deleteInvite(code) })
                }
            }
        }
    }
}

@Composable
private fun ProxyPoolTab(vm: MuseViewModel) {
    PageColumn {
        SectionCard("代理池（用于全自动批量调度）") {
            Field("每行一条代理（支持 http://、socks5://、host:port:user:pass）", vm.proxyPoolText, { vm.proxyPoolText = it }, singleLine = false)
            ActionRow {
                Btn("保存代理池", { vm.saveProxyPool() }, primary = true)
                Btn("同步到批量调度", { vm.pushProxyPoolToBatch() })
                Btn("测试全部", { vm.testProxies() })
            }
            if (vm.proxyTestMsg.isNotBlank()) Text(vm.proxyTestMsg, fontSize = 12.sp, color = Color(0xFF34C759))
        }
    }
}

@Composable
private fun RunsTab(vm: MuseViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ActionRow { Btn("刷新运行记录", { vm.loadRuns() }) } }
        if (vm.runs.isEmpty()) item { Text("暂无运行记录", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.outline) }
        items(vm.runs, key = { it.optString("run_id") }) { row ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(row.optString("email").ifBlank { "(未分配邮箱)" }, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Badge(row.optString("status"), statusColor(row.optString("status")))
                }
                Text("阶段 ${row.optString("stage").ifBlank { "-" }} · 分类 ${row.optString("error_category").ifBlank { "-" }}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("run_id ${row.optString("run_id")}", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.outline)
                val err = row.optString("error")
                if (err.isNotBlank()) Text(err.take(200), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MuseImportDialog(vm: MuseViewModel, onDismiss: () -> Unit) {
    var format by remember { mutableStateOf("bundle") }
    var text by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var proxy by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<JSONObject?>(null) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (content.isNotEmpty()) text = content
            } catch (e: Exception) {
                vm.message = "读取文件失败: ${e.message}"
            }
        }
    }
    val res = result
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("导入 Muse 安卓账号") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = format == "bundle", onClick = { format = "bundle" }, label = { Text("加密账号包") })
                    FilterChip(selected = format == "cookie", onClick = { format = "cookie" }, label = { Text("Cookie 文本") })
                }
                if (format == "bundle") {
                    Field("迁移密码（导出时设置的密码）", password, { password = it }, password = true)
                } else {
                    Field("账号名称（可留空）", name, { name = it })
                    Field("邮箱地址（可留空自动匹配）", email, { email = it })
                }
                Field("可选静态代理（Cookie 文本可绑定）", proxy, { proxy = it })
                ActionRow { Btn("选择 .muse-account 文件", { picker.launch("*/*") }) }
                Field(
                    if (format == "bundle") ".muse-account 文件内容（可粘贴）" else "Cookie 请求头（例如 hatch_sess=...; hatch_vml=...）",
                    text, { text = it }, singleLine = false,
                )
                if (res != null) {
                    Text("已导入 ${res.optInt("count")} 个账号，失败 ${res.optJSONArray("errors")?.length() ?: 0} 个", fontSize = 12.sp, color = Color(0xFF34C759))
                    res.arr("imported").forEach {
                        Text("✅ ${it.optString("email")}" + if (it.optString("proxy").isNotBlank()) " · ${it.optString("proxy")}" else "", fontSize = 11.sp)
                    }
                    res.arr("errors").forEach {
                        Text("⚠ 第${it.optInt("index")}个 ${it.optString("name")}: ${it.optString("error")}", fontSize = 11.sp, color = Color(0xFFFF9F0A))
                    }
                    val proxyList = res.optJSONArray("proxies")
                    if (proxyList != null && proxyList.length() > 0) {
                        val joined = (0 until proxyList.length()).map { proxyList.optString(it) }.filter { it.isNotBlank() }
                        if (joined.isNotEmpty()) Text("账号包内代理：${joined.joinToString("、")}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && text.isNotBlank(), onClick = {
                busy = true
                vm.importMuseAndroid(format, text, password, name, email, proxy) { r ->
                    result = r; busy = false
                }
            }) { Text(if (busy) "导入中…" else "导入到注册结果") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun MuseExportDialog(vm: MuseViewModel, emails: List<String>, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var proxy by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("导出 Muse 安卓加密账号包") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("将选中的 ${emails.size} 个账号导出为 Kongbai333/muse-android 的 .muse-account（PBKDF2-HMAC-SHA256 + AES-256-GCM）。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Field("迁移密码（至少 8 个字节）", password, { password = it }, password = true)
                Field("确认密码", confirm, { confirm = it }, password = true)
                Field("附带静态代理（可选）", proxy, { proxy = it })
                if (error.isNotBlank()) Text(error, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && emails.isNotEmpty(), onClick = {
                if (password.toByteArray().size < 8) { error = "密码至少 8 个字节"; return@TextButton }
                if (password != confirm) { error = "两次密码不一致"; return@TextButton }
                error = ""
                busy = true
                vm.exportMuseAndroid(emails, password, proxy) { ok -> busy = false; if (ok) onDismiss() }
            }) { Text(if (busy) "生成中…" else "生成加密账号包") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") } },
    )
}

// ──────────────────────────── 日志 ────────────────────────────

@Composable
private fun LogsScreen(vm: MuseViewModel, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val filtered = vm.logs.filter { entry ->
        when (vm.logLevel) {
            "error" -> entry.optString("level") == "ERROR" || entry.optString("level") == "CRITICAL"
            "warn" -> entry.optString("level") == "WARNING"
            "info" -> entry.optString("level") == "INFO" || entry.optString("level") == "DEBUG"
            else -> true
        }
    }
    LaunchedEffect(filtered.size, vm.logLevel) {
        if (filtered.isNotEmpty()) listState.animateScrollToItem(filtered.lastIndex)
    }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("all" to "全部", "info" to "信息", "warn" to "警告", "error" to "错误").forEach { (key, label) ->
                FilterChip(
                    selected = vm.logLevel == key,
                    onClick = { vm.logLevel = key },
                    label = { Text(label) },
                )
            }
            Btn("清空", { vm.logs.clear() })
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (filtered.isEmpty()) {
                item { Text("等待后端运行日志…", color = MaterialTheme.colorScheme.outline, fontSize = 12.sp) }
            }
            items(filtered) { entry ->
                val level = entry.optString("level")
                val time = try {
                    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date((entry.optDouble("ts") * 1000).toLong()))
                } catch (_: Exception) { "" }
                Text(
                    "$time [${level}] ${entry.optString("source")}: ${entry.optString("message")}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = when (level) {
                        "ERROR", "CRITICAL" -> Color(0xFFFF453A)
                        "WARNING" -> Color(0xFFFF9F0A)
                        "INFO" -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

// ──────────────────────────── 设置 ────────────────────────────

@Composable
private fun SettingsScreen(vm: MuseViewModel) {
    var serverDraft by rememberSaveable { mutableStateOf(vm.serverUrl) }
    LaunchedEffect(vm.serverUrl) { serverDraft = vm.serverUrl }
    PageColumn {
        SectionCard("服务地址") {
            Field("后端地址", serverDraft, { serverDraft = it })
            ActionRow {
                Btn("保存并重连", { vm.switchServerUrl(serverDraft) }, primary = true)
                Btn("恢复默认", { vm.resetServerUrl() })
            }
            Text("默认 ${BuildConfig.DEFAULT_SERVER_URL}；APK 只负责原生界面，后端需在本机或局域网运行。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard("2FA 配置") {
            Field("Cloudflare TOTP Worker 地址", vm.tfaBaseUrl, { vm.tfaBaseUrl = it })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = vm.tfaAuto, onCheckedChange = { vm.tfaAuto = it })
                Spacer(Modifier.width(8.dp))
                Text("自动配置 2FA", fontSize = 14.sp)
            }
            ActionRow {
                Btn("保存配置", { vm.saveTwoFactor() }, primary = true)
                Btn("测试 Worker", { vm.testTwoFactor() })
            }
            if (vm.tfaTestMsg.isNotBlank()) Text(vm.tfaTestMsg, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("验证码由你部署的 TOTP Worker 生成；本工具只在本地保存密钥与验证码链接，不修改 muse 服务端安全设置。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard("邮箱配置") {
            if (vm.mailProviders.isEmpty()) {
                Text("正在读取邮箱来源…", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                vm.mailProviders.forEach { provider ->
                    val kind = provider.optString("kind")
                    FilterChip(
                        selected = vm.mailKind == kind,
                        onClick = { vm.selectMailKind(kind) },
                        label = { Text(provider.optString("display_name")) },
                    )
                }
            }
            vm.mailFields.forEach { field ->
                val key = field.optString("key")
                val type = field.optString("type")
                val placeholder = if (type == "password" && vm.mailSaved?.optString(key) == "***") "已设置（留空不修改）" else field.optString("placeholder")
                Field(field.optString("label").ifBlank { key }, vm.mailForm[key] ?: "", { vm.mailForm[key] = it }, password = type == "password")
                if (placeholder.isNotBlank()) Text(placeholder, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
            }
            ActionRow {
                Btn("保存邮箱配置", { vm.saveMailConfig() }, primary = true)
                Btn("测试连通性", { vm.testMail() })
            }
            if (vm.mailMsg.isNotBlank()) Text(vm.mailMsg, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard("帮助与教程") {
            Text("零基础流程：邮箱配置 → 导入/自动建邮箱 → 代理池 → 单次注册/全自动批量 → 激活 → 兑换 → 绑定 2FA → 分享链接。", fontSize = 12.sp)
            Text("名词：TOTP 是基于时间的一次性密码；本 App 的验证码统一由你部署的 Cloudflare Worker 生成，链接格式 <Worker>/tok/<密钥>。", fontSize = 12.sp)
            Text("失败处理：先在「注册机 → 数据 → 失败邮箱」查看错误分类；测活 403 表示会话无 Hatch 权限/未激活，可点击补兑或在「会话」网页中人工接管。", fontSize = 12.sp)
            Text("资料姓名默认使用易读的中文姓名。原开源注册工具都不会上传照片；如果在 Muse 网页登录时弹出认证自拍 / 身份验证页面，那是 Meta 对登录的风控验证，与注册工具无关，本工具不会自动化或上传任何照片，可放弃该账号或按原站要求人工处理。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("完整教程和名词解释同时保存在仓库 docs/tutorial.md，以及网页控制台的「帮助」页。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard("关于") {
            Text("Muse 注册机", fontWeight = FontWeight.SemiBold)
            Text("版本 ${BuildConfig.VERSION_NAME}", fontSize = 13.sp)
            Text("环境指纹 ${BuildConfig.BUILD_FINGERPRINT}", fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text("纯 Kotlin + Jetpack Compose + OkHttp 原生开发；Muse 页面仅在 AndroidView 中加载真实网页；遵循 Maple_Code 风格的环境指纹构建与发布流程。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
