@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.muse.regtool

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LightColors = lightColorScheme(
    primary = Color(0xFF0071EC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = Color(0xFF001D36),
    secondary = Color(0xFF0062CE),
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF3C3C43),
    outline = Color(0xFF8E8E93),
    error = Color(0xFFD70015),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0B3A69),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = Color(0xFF3F9EFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFEBEBF5),
    outline = Color(0xFF636366),
    error = Color(0xFFFF453A),
)

private data class TabItem(val label: String, val icon: String)

private val Tabs = listOf(
    TabItem("概览", "▦"),
    TabItem("注册", "＋"),
    TabItem("数据", "☰"),
    TabItem("日志", "▤"),
    TabItem("设置", "⚙"),
)

@Composable
fun MuseApp(vm: MuseViewModel = viewModel()) {
    val dark = isSystemInDarkTheme()
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(vm.message) {
        val msg = vm.message
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.message = null
        }
    }

    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors) {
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
                                if (index == 0) vm.refreshStats()
                                if (index == 2) {
                                    vm.loadRegistered()
                                    vm.loadFailed()
                                }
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
            if (tab == 3) {
                LogsScreen(vm, Modifier.padding(padding))
            } else {
                androidx.compose.foundation.layout.Box(Modifier.padding(padding).fillMaxSize()) {
                    when (tab) {
                        0 -> DashboardScreen(vm)
                        1 -> RegisterScreen(vm)
                        2 -> DataScreen(vm)
                        4 -> SettingsScreen(vm)
                    }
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
                "本客户端使用纯 Kotlin + Jetpack Compose 原生渲染，不使用 WebView。所有操作通过 OkHttp 直接调用你本机/局域网的 Muse Reg Tool 后端。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "标签页：注册（单次/批量）、数据（注册结果/失败重试）、日志（实时 SSE）、设置（服务地址/2FA/邮箱/关于）。",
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
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ActionRow {
                Btn("刷新", { vm.loadRegistered() })
                Btn("测活本页", { vm.checkLive(vm.registered.map { it.optString("email") }) })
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
            RegisteredCard(vm, row)
        }
    }
}

@Composable
private fun RegisteredCard(vm: MuseViewModel, row: JSONObject) {
    val email = row.optString("email")
    val has2fa = row.optInt("has_2fa") == 1 || row.optBoolean("has_2fa")
    val live = row.obj("live_check")
    SectionCard {
        Text(email, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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

        SectionCard("关于") {
            Text("Muse Reg Tool 原生安卓客户端", fontWeight = FontWeight.SemiBold)
            Text("版本 ${BuildConfig.VERSION_NAME}", fontSize = 13.sp)
            Text("环境指纹 ${BuildConfig.BUILD_FINGERPRINT}", fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text("纯 Kotlin + Jetpack Compose + OkHttp，无 WebView；遵循 Maple_Code 风格的环境指纹构建与发布流程。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
