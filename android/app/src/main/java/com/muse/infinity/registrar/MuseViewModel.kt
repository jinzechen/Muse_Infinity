package com.muse.infinity.registrar

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class MuseViewModel(app: Application) : AndroidViewModel(app) {
    val api = ApiClient(app)

    var serverUrl by mutableStateOf(api.baseUrl)
    var connected by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)

    var stats by mutableStateOf<JSONObject?>(null)
    val registered = mutableStateListOf<JSONObject>()
    var regSummary by mutableStateOf<JSONObject?>(null)
    var regFilter by mutableStateOf("all")

    val failed = mutableStateListOf<JSONObject>()
    var failedSummary by mutableStateOf<JSONObject?>(null)
    val selectedFailed = mutableStateListOf<String>()
    var retryStatus by mutableStateOf<JSONObject?>(null)
    var retryInterval by mutableStateOf("8")
    var retryMaxAttempts by mutableStateOf("0")
    var retryConcurrency by mutableStateOf("2")
    var retryProxy by mutableStateOf("")

    val logs = mutableStateListOf<JSONObject>()
    var logLevel by mutableStateOf("all")
    private var sseCall: Call? = null

    var tfaConfig by mutableStateOf<JSONObject?>(null)
    var tfaBaseUrl by mutableStateOf("")
    var tfaAuto by mutableStateOf(false)
    var tfaTestMsg by mutableStateOf("")

    val mailProviders = mutableStateListOf<JSONObject>()
    var mailKind by mutableStateOf("")
    val mailFields = mutableStateListOf<JSONObject>()
    val mailForm = mutableStateMapOf<String, String>()
    var mailSaved by mutableStateOf<JSONObject?>(null)
    var mailMsg by mutableStateOf("")

    // 单次注册
    var singleEmail by mutableStateOf("")
    var singleProxy by mutableStateOf("")
    var singleRedeemMode by mutableStateOf("pool")
    var singleRunning by mutableStateOf(false)
    var singleStatus by mutableStateOf("")
    var singleStage by mutableStateOf("")
    var singleFailed by mutableStateOf(false)
    var singleEmailReal by mutableStateOf("")
    var singleRunId by mutableStateOf("")
    var singleErrorText by mutableStateOf("")
    private var singleLogFromId: Long = 0L
    private var lastLogIdForCopy: Long = 0L

    // 全自动批量
    var autoStatus by mutableStateOf<JSONObject?>(null)
    var autoConcurrency by mutableStateOf("3")
    var autoMaxPerIp by mutableStateOf("2")
    var autoTarget by mutableStateOf("0")
    var autoProxyPool by mutableStateOf("")

    var dialogVisible by mutableStateOf(false)
    var dialogTitle by mutableStateOf("")
    var dialogContent by mutableStateOf("")

    private var logJob: Job? = null
    private var logPollJob: Job? = null
    private var retryPollJob: Job? = null
    private var singlePollJob: Job? = null
    private var lastLogId: Long = 0L

    init {
        startLogStream()
        startLogPolling()
        refreshAll()
        viewModelScope.launch {
            while (isActive) {
                delay(8000)
                try {
                    refreshStatsQuiet()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun toast(text: String) {
        message = text
    }

    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) { api.request(method, path, body) }

    private fun launchSafe(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                toast(e.message ?: "请求失败")
            }
        }
    }

    fun refreshAll() {
        refreshStats()
        loadRegistered()
        loadFailed()
        loadTwoFactor()
        loadMailConfig()
        refreshAutoStatus()
        refreshRetryStatus()
    }

    fun refreshStats() = launchSafe {
        val res = call("GET", "/api/health")
        stats = res
        connected = true
    }

    private suspend fun refreshStatsQuiet() {
        val res = call("GET", "/api/health")
        stats = res
        connected = true
    }

    fun loadRegistered() = launchSafe {
        val res = call("GET", "/api/registered?limit=50&offset=0&filter=${enc(regFilter)}")
        registered.clear()
        registered.addAll(res.arr("items"))
        regSummary = res.obj("summary")
        connected = true
    }

    fun changeRegFilter(filter: String) {
        regFilter = filter
        loadRegistered()
    }

    fun checkLive(emails: List<String>) = launchSafe {
        if (emails.isEmpty()) return@launchSafe
        val body = JSONObject()
            .put("emails", JSONArray(emails))
            .put("proxy", singleProxy.trim())
            .put("fetch_own_code", true)
            .put("auto_pool_own_code", true)
        val res = call("POST", "/api/registered/check_live", body)
        val results = res.optJSONObject("results") ?: JSONObject()
        var live = 0
        var bad = 0
        for (email in emails) {
            val status = results.optJSONObject(email)?.optString("status") ?: ""
            if (status == "live") live++ else bad++
        }
        toast("测活完成：活号 $live，其他 $bad")
        loadRegistered()
        refreshStats()
    }

    fun redeemOne(email: String) = launchSafe {
        val body = JSONObject()
            .put("emails", JSONArray(listOf(email)))
            .put("redeem_mode", "pool")
            .put("proxy", singleProxy.trim())
            .put("auto_pool_own_code", true)
        val res = call("POST", "/api/registered/redeem", body)
        val detail = res.optJSONObject("details")?.getJSONObject(email) ?: JSONObject()
        toast(if (res.optInt("redeemed") > 0) "补兑成功" else "补兑失败：${detail.optString("reason")}")
        loadRegistered()
        refreshStats()
    }

    fun deleteRegistered(email: String) = launchSafe {
        call("DELETE", "/api/registered/${enc(email)}")
        toast("已删除 $email")
        loadRegistered()
        refreshStats()
    }

    suspend fun fetchAccountDetail(email: String): JSONObject? {
        return try {
            call("GET", "/api/registered/${enc(email)}").optJSONObject("data")
        } catch (e: Exception) {
            toast(e.message ?: "读取账号失败")
            null
        }
    }

    fun configureAll2fa() = launchSafe {
        val targets = registered.filter {
            !(it.optInt("has_2fa") == 1 || it.optBoolean("has_2fa"))
        }.map { it.optString("email") }.filter { it.isNotBlank() }
        if (targets.isEmpty()) {
            toast("没有未配置 2FA 的账号")
            return@launchSafe
        }
        val res = call("POST", "/api/registered/2fa", JSONObject().put("emails", JSONArray(targets)))
        val results = res.optJSONObject("results") ?: JSONObject()
        var ok = 0
        for (email in targets) {
            if (results.optJSONObject(email)?.optBoolean("ok") == true) ok++
        }
        toast("已为 $ok/${targets.size} 个账号生成 2FA 密钥")
        loadRegistered()
        refreshStats()
    }

    fun deleteFailedSelected() = launchSafe {
        if (selectedFailed.isEmpty()) {
            toast("请先勾选要删除的失败邮箱")
            return@launchSafe
        }
        val res = call("POST", "/api/failed-emails/delete",
            JSONObject().put("emails", JSONArray(selectedFailed.toList())))
        toast("已删除 ${res.optInt("deleted")} 条失败记录")
        selectedFailed.clear()
        loadFailed()
    }

    fun deleteAllFailed() = launchSafe {
        val res = call("POST", "/api/failed-emails/delete", JSONObject().put("all", true))
        toast("已清空 ${res.optInt("deleted")} 条失败记录")
        selectedFailed.clear()
        loadFailed()
    }

    fun viewCredential(email: String) = launchSafe {
        val res = call("GET", "/api/registered/${enc(email)}")
        val data = res.optJSONObject("data") ?: JSONObject()
        val keys = listOf(
            "own_code", "used_invite_code", "account_id", "status", "stage",
            "session_token", "cookie_header", "access_token", "device_id", "ip", "relay_url",
        )
        val sb = StringBuilder()
        for (key in keys) {
            val value = data.optString(key)
            if (value.isNotBlank()) sb.append(key).append(":\n").append(value).append("\n\n")
        }
        dialogTitle = email
        dialogContent = sb.toString().ifBlank { "无凭证字段" }
        dialogVisible = true
    }

    fun configure2fa(email: String, regenerate: Boolean = false) = launchSafe {
        val res = call(
            "POST", "/api/registered/2fa",
            JSONObject().put("emails", JSONArray(listOf(email))).put("regenerate", regenerate)
        )
        val payload = res.optJSONObject("results")?.optJSONObject(email)
        if (payload == null || !payload.optBoolean("ok")) {
            toast(payload?.optString("label") ?: "配置 2FA 失败")
            return@launchSafe
        }
        show2faDialog(email, payload)
        loadRegistered()
        refreshStats()
    }

    fun view2fa(email: String) = launchSafe {
        val payload = call("GET", "/api/registered/${enc(email)}/2fa")
        show2faDialog(email, payload)
    }

    private fun show2faDialog(email: String, payload: JSONObject) {
        dialogTitle = "2FA · $email"
        dialogContent = buildString {
            append("2FA 验证码链接：\n").append(payload.optString("link")).append("\n\n")
            append("TOTP 密钥：\n").append(payload.optString("secret")).append("\n\n")
            append("otpauth 链接：\n").append(payload.optString("otpauth_uri"))
        }
        dialogVisible = true
    }

    fun loadFailed() = launchSafe {
        val res = call("GET", "/api/failed-emails?limit=200&offset=0&search=")
        failed.clear()
        failed.addAll(res.arr("items"))
        failedSummary = res.obj("summary")
        val valid = failed.map { it.optString("email") }.toSet()
        val iterator = selectedFailed.iterator()
        while (iterator.hasNext()) {
            if (iterator.next() !in valid) iterator.remove()
        }
    }

    fun toggleFailed(email: String) {
        if (selectedFailed.contains(email)) selectedFailed.remove(email) else selectedFailed.add(email)
    }

    fun toggleSelectAllFailed() {
        val all = failed.map { it.optString("email") }
        if (all.isNotEmpty() && selectedFailed.containsAll(all)) {
            selectedFailed.clear()
        } else {
            selectedFailed.clear()
            selectedFailed.addAll(all)
        }
    }

    fun startRetry() = launchSafe {
        if (selectedFailed.isEmpty()) {
            toast("请先勾选要重试的失败邮箱")
            return@launchSafe
        }
        val body = JSONObject()
            .put("emails", JSONArray(selectedFailed.toList()))
            .put("interval_seconds", retryInterval.toDoubleOrNull() ?: 8.0)
            .put("max_attempts", retryMaxAttempts.toIntOrNull() ?: 0)
            .put("concurrency", retryConcurrency.toIntOrNull() ?: 2)
            .put("proxy", retryProxy.trim())
            .put("otp_timeout", 120)
            .put("redeem_mode", "pool")
            .put("auto_pool_own_code", true)
        val res = call("POST", "/api/failed-emails/retry", body)
        retryStatus = res
        toast("失败邮箱重试已启动")
        pollRetryLoop()
    }

    fun stopRetry() = launchSafe {
        retryStatus = call("POST", "/api/failed-emails/retry/stop")
        toast("已请求停止重试")
    }

    fun refreshRetryStatus() = launchSafe {
        retryStatus = call("GET", "/api/failed-emails/retry/status")
        if (retryStatus?.optString("state") == "running") pollRetryLoop()
    }

    private fun pollRetryLoop() {
        if (retryPollJob?.isActive == true) return
        retryPollJob = viewModelScope.launch {
            try {
                while (isActive) {
                    val status = try {
                        call("GET", "/api/failed-emails/retry/status")
                    } catch (_: Exception) {
                        delay(2000)
                        continue
                    }
                    retryStatus = status
                    if (status.optString("state") != "running") {
                        loadFailed()
                        loadRegistered()
                        refreshStats()
                        toast("失败邮箱重试任务已结束")
                        break
                    }
                    delay(1500)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun loadTwoFactor() = launchSafe {
        val res = call("GET", "/api/settings/2fa")
        val cfg = res.optJSONObject("config") ?: JSONObject()
        tfaConfig = cfg
        tfaBaseUrl = cfg.optString("base_url")
        tfaAuto = cfg.optBoolean("auto_configure")
    }

    fun saveTwoFactor() = launchSafe {
        val res = call(
            "POST", "/api/settings/2fa",
            JSONObject().put("base_url", tfaBaseUrl.trim()).put("auto_configure", tfaAuto)
        )
        val cfg = res.optJSONObject("config") ?: JSONObject()
        tfaConfig = cfg
        tfaBaseUrl = cfg.optString("base_url")
        tfaAuto = cfg.optBoolean("auto_configure")
        tfaTestMsg = "已保存"
        toast("2FA 配置已保存")
    }

    fun testTwoFactor() = launchSafe {
        val res = call("POST", "/api/settings/2fa/test")
        tfaTestMsg = res.optString("message")
        toast(tfaTestMsg)
    }

    fun loadMailConfig() = launchSafe {
        val providersRes = call("GET", "/api/mail/providers")
        val configRes = call("GET", "/api/settings/mail")
        mailProviders.clear()
        mailProviders.addAll(providersRes.arr("providers"))
        val cfg = configRes.optJSONObject("config") ?: JSONObject()
        mailSaved = cfg
        val current = cfg.optString("mail_source").ifBlank { providersRes.optString("current") }
        selectMailKindInternal(current.ifBlank { mailProviders.firstOrNull()?.optString("kind") ?: "" }, cfg)
    }

    fun selectMailKind(kind: String) {
        selectMailKindInternal(kind, mailSaved ?: JSONObject())
    }

    private fun selectMailKindInternal(kind: String, cfg: JSONObject) {
        mailKind = kind
        val provider = mailProviders.firstOrNull { it.optString("kind") == kind } ?: return
        mailFields.clear()
        mailFields.addAll(provider.arr("config_fields"))
        val next = LinkedHashMap<String, String>()
        for (field in mailFields) {
            val key = field.optString("key")
            val saved = cfg.optString(key)
            next[key] = if (field.optString("type") == "password") "" else saved
        }
        mailForm.clear()
        mailForm.putAll(next)
    }

    fun saveMailConfig() = launchSafe {
        val body = JSONObject().put("mail_source", mailKind)
        for (field in mailFields) {
            val key = field.optString("key")
            val value = mailForm[key].orEmpty().trim()
            if (field.optString("type") == "password" && value.isBlank() &&
                mailSaved?.optString(key) == "***"
            ) continue
            body.put(key, value)
        }
        call("POST", "/api/settings/mail", body)
        mailMsg = "邮箱配置已保存"
        toast(mailMsg)
        loadMailConfig()
    }

    fun testMail() = launchSafe {
        val res = call("POST", "/api/settings/mail/test")
        mailMsg = res.optString("message").ifBlank { "连接成功" }
        toast(mailMsg)
    }

    fun startSingle() = launchSafe {
        if (singleRunning) return@launchSafe
        val body = JSONObject()
            .put("email_mode", "pool")
            .put("otp_mode", "auto")
            .put("proxy", singleProxy.trim())
            .put("otp_timeout", 120)
            .put("lang", "zh-CN")
            .put("impersonate", "chrome142")
            .put("send_caa", true)
            .put("send_falco", true)
            .put("resolve_ip", true)
            .put("redeem_mode", singleRedeemMode)
            .put("invite_code", "")
            .put("auto_pool_own_code", true)
        if (singleEmail.trim().isNotBlank()) body.put("email", singleEmail.trim())
        val res = call("POST", "/api/register", body)
        val runId = res.optString("run_id")
        singleRunning = true
        singleFailed = false
        singleStage = "initialized"
        singleErrorText = ""
        singleRunId = runId
        singleLogFromId = logs.mapNotNull { it.optLong("id").takeIf { id -> id > lastLogIdForCopy } }.maxOrNull() ?: lastLogIdForCopy
        singleEmailReal = res.optString("email")
        singleStatus = "已启动 run_id=$runId，邮箱=${res.optString("email")}"
        singlePollJob?.cancel()
        singlePollJob = viewModelScope.launch {
            try {
                while (isActive && singleRunning) {
                    delay(1000)
                    val state = try {
                        call("GET", "/api/runs/${enc(runId)}/state")
                    } catch (e: Exception) {
                        singleStatus = "状态查询失败：${e.message}"
                        continue
                    }
                    val status = state.optString("status")
                    val verification = state.optJSONObject("verification")
                    val result = state.optJSONObject("result")
                    val stage = state.optString("stage")
                    if (stage.isNotBlank()) singleStage = stage
                    val shownEmail = state.optString("email").takeIf { it.isNotBlank() && !it.contains("placeholder.local") }
                    if (shownEmail != null) singleEmailReal = shownEmail
                    singleFailed = status == "failed"
                    if (status == "done") singleStage = "done"
                    if (status == "failed") {
                        singleErrorText = result?.optString("error") ?: state.optString("error")
                    }
                    singleStatus = when {
                        verification != null -> "需要人工验证（可在「后端」页或网页端完成输入）"
                        status == "done" -> "注册完成：${result?.optString("email") ?: singleEmailReal} 状态=${result?.optString("status") ?: ""}"
                        status == "failed" -> "注册失败：${result?.optString("error") ?: state.optString("error")}"
                        else -> "运行中… ${stageLabel(stage)} · 邮箱=${singleEmailReal.ifBlank { state.optString("email") }}"
                    }
                    if (status != "running") {
                        singleRunning = false
                        loadRegistered()
                        refreshStats()
                        if (status == "done") {
                            val doneEmail = result?.optString("email")?.takeIf { it.isNotBlank() } ?: ""
                            if (doneEmail.isNotBlank()) importRegisteredToMuse(doneEmail)
                        }
                    }
                }
            } catch (_: Exception) {
                singleRunning = false
            }
        }
    }

    fun refreshAutoStatus() = launchSafe {
        autoStatus = call("GET", "/api/auto/status")
    }

    fun autoAction(action: String) = launchSafe {
        when (action) {
            "start" -> {
                val body = JSONObject()
                    .put("proxy", singleProxy.trim())
                    .put("proxy_pool", autoProxyPool.trim())
                    .put("concurrency", autoConcurrency.toIntOrNull() ?: 3)
                    .put("max_per_ip", autoMaxPerIp.toIntOrNull() ?: 2)
                    .put("otp_timeout", 120)
                    .put("cool_down_seconds", 1.0)
                    .put("target_count", autoTarget.toIntOrNull() ?: 0)
                    .put("lang", "zh-CN")
                    .put("impersonate", "chrome142")
                    .put("send_caa", true)
                    .put("send_falco", true)
                    .put("resolve_ip", true)
                    .put("redeem_mode", "pool")
                    .put("auto_pool_own_code", true)
                    .put("stop_on_reject", true)
                autoStatus = call("POST", "/api/auto/start", body)
                toast("批量任务已启动")
            }
            "pause" -> {
                autoStatus = call("POST", "/api/auto/pause")
                toast("已暂停")
            }
            "resume" -> {
                autoStatus = call("POST", "/api/auto/resume")
                toast("已恢复")
            }
            "stop" -> {
                autoStatus = call("POST", "/api/auto/stop")
                toast("已请求停止")
            }
        }
        refreshStats()
    }

    fun switchServerUrl(input: String) = launchSafe {
        val value = input.trim().ifBlank { api.defaultUrl }
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            toast("服务地址需以 http:// 或 https:// 开头")
            return@launchSafe
        }
        api.baseUrl = value
        serverUrl = api.baseUrl
        connected = false
        sseCall?.cancel()
        logJob?.cancel()
        logs.clear()
        lastLogId = 0L
        startLogStream()
        startLogPolling()
        refreshAll()
        toast("已切换服务地址")
    }

    fun resetServerUrl() = launchSafe {
        api.resetBaseUrl()
        serverUrl = api.baseUrl
        connected = false
        sseCall?.cancel()
        logJob?.cancel()
        logs.clear()
        lastLogId = 0L
        startLogStream()
        startLogPolling()
        refreshAll()
        toast("已恢复默认服务地址")
    }

    private fun startLogStream() {
        logJob?.cancel()
        logJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    val req = Request.Builder().url(api.url("/api/logs/stream?limit=200")).build()
                    val call = api.streamClient.newCall(req)
                    sseCall = call
                    call.execute().use { resp ->
                        if (!resp.isSuccessful) throw RuntimeException("日志流 HTTP ${resp.code}")
                        val source = resp.body?.source() ?: return@use
                        var event = ""
                        val data = StringBuilder()
                        while (isActive) {
                            val line = source.readUtf8Line() ?: break
                            when {
                                line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                                line.startsWith("data:") -> {
                                    if (data.isNotEmpty()) data.append('\n')
                                    data.append(line.removePrefix("data:").trim())
                                }
                                line.isEmpty() -> {
                                    if (data.isNotEmpty()) {
                                        handleLogEvent(event, data.toString())
                                        event = ""
                                        data.clear()
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (isActive) delay(3000)
                }
            }
        }
    }

    private fun mergeLogItems(items: List<JSONObject>, replace: Boolean = false) {
        if (replace) {
            logs.clear()
            for (item in items.takeLast(800)) {
                logs.add(item)
                val id = item.optLong("id")
                if (id > lastLogId) lastLogId = id
            }
            return
        }
        val existing = logs.mapNotNull { it.optLong("id").takeIf { id -> id > 0 } }.toSet()
        for (item in items) {
            val id = item.optLong("id")
            if (id > 0 && id in existing) continue
            logs.add(item)
            if (id > lastLogId) lastLogId = id
        }
        while (logs.size > 1000) logs.removeAt(0)
        val maxId = logs.mapNotNull { it.optLong("id").takeIf { id -> id > 0 } }.maxOrNull()
        if (maxId != null && maxId > lastLogIdForCopy) lastLogIdForCopy = maxId
    }

    private suspend fun handleLogEvent(event: String, data: String) {
        withContext(Dispatchers.Main) {
            try {
                if (event == "snapshot") {
                    mergeLogItems(JSONArray(data).objects(), replace = true)
                } else if (event == "log") {
                    mergeLogItems(listOf(JSONObject(data)))
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun startLogPolling() {
        logPollJob?.cancel()
        logPollJob = viewModelScope.launch {
            while (isActive) {
                delay(2500)
                try {
                    val res = call("GET", "/api/logs?limit=200&after_id=$lastLogId")
                    val items = res.arr("items")
                    if (items.isNotEmpty()) mergeLogItems(items)
                } catch (_: Exception) {
                }
            }
        }
    }

    // ──────────────────────── 资源：邮箱导入、邮箱列表、邀请码池、代理池、运行记录、导出 ────────────────────────

    val pooledProviders = mutableStateListOf<JSONObject>()
    var importKind by mutableStateOf("")
    var importText by mutableStateOf("")
    var importMsg by mutableStateOf("")

    val accounts = mutableStateListOf<JSONObject>()
    var accountsFilter by mutableStateOf("")
    var accountsTotal by mutableStateOf(0)

    val invites = mutableStateListOf<JSONObject>()
    var invitesTotal by mutableStateOf(0)
    var inviteText by mutableStateOf("")
    var inviteMaxUses by mutableStateOf("1")
    var inviteMsg by mutableStateOf("")

    var proxyPoolText by mutableStateOf("")
    var proxyTestMsg by mutableStateOf("")
    var runs = mutableStateListOf<JSONObject>()

    fun loadPooledProviders() = launchSafe {
        val res = call("GET", "/api/mail/providers?pooled_only=true")
        pooledProviders.clear()
        pooledProviders.addAll(res.arr("providers"))
        if (importKind.isBlank() || pooledProviders.none { it.optString("kind") == importKind }) {
            importKind = pooledProviders.firstOrNull()?.optString("kind") ?: ""
        }
    }

    fun importEmails() = launchSafe {
        val text = importText.trim()
        if (text.isEmpty()) { toast("请先粘贴邮箱列表"); return@launchSafe }
        val res = call("POST", "/api/import", JSONObject().put("text", text).put("kind", importKind))
        val inserted = res.optInt("inserted")
        val updated = res.optInt("updated")
        importMsg = "已导入：新增 $inserted，更新 $updated"
        toast(importMsg)
        importText = ""
        loadAccounts()
        refreshStats()
    }

    fun loadAccounts() = launchSafe {
        val res = call("GET", "/api/accounts?status=${enc(accountsFilter)}&limit=100&offset=0")
        accounts.clear()
        accounts.addAll(res.arr("items"))
        accountsTotal = res.optInt("total")
    }

    fun changeAccountsFilter(status: String) {
        accountsFilter = status
        loadAccounts()
    }

    fun resetAccount(email: String) = launchSafe {
        call("POST", "/api/accounts/reset/${enc(email)}")
        toast("已重置为可用：$email")
        loadAccounts()
        refreshStats()
    }

    fun resetFailedAccounts() = launchSafe {
        val res = call("POST", "/api/accounts/reset_failed")
        toast("已重置失败邮箱 ${res.optInt("reset")} 个")
        loadAccounts()
        refreshStats()
    }

    fun deleteAccount(email: String) = launchSafe {
        call("DELETE", "/api/accounts/${enc(email)}")
        toast("已删除邮箱 $email")
        loadAccounts()
        refreshStats()
    }

    fun loadInvites() = launchSafe {
        val res = call("GET", "/api/invites?limit=100&offset=0")
        invites.clear()
        invites.addAll(res.arr("items"))
        invitesTotal = res.optInt("total")
    }

    fun importInvites() = launchSafe {
        val text = inviteText.trim()
        if (text.isEmpty()) { toast("请先粘贴邀请码"); return@launchSafe }
        val maxUses = inviteMaxUses.toIntOrNull()?.takeIf { it >= 1 } ?: 1
        val res = call("POST", "/api/invites/import", JSONObject().put("text", text).put("max_uses", maxUses))
        inviteMsg = "邀请码新增 ${res.optInt("inserted")} 个"
        toast(inviteMsg)
        inviteText = ""
        loadInvites()
        refreshStats()
    }

    fun resetInvite(code: String) = launchSafe {
        call("POST", "/api/invites/reset", JSONObject().put("codes", JSONArray(listOf(code))))
        toast("邀请码已重置：$code")
        loadInvites()
        refreshStats()
    }

    fun deleteInvite(code: String) = launchSafe {
        call("POST", "/api/invites/bulk_delete", JSONObject().put("codes", JSONArray(listOf(code))))
        toast("邀请码已删除：$code")
        loadInvites()
        refreshStats()
    }

    fun loadProxyPool() {
        val prefs = getApplication<Application>().getSharedPreferences("muse_reg", android.content.Context.MODE_PRIVATE)
        proxyPoolText = prefs.getString("proxy_pool_text", "") ?: ""
    }

    fun saveProxyPool() {
        val prefs = getApplication<Application>().getSharedPreferences("muse_reg", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("proxy_pool_text", proxyPoolText).apply()
        autoProxyPool = proxyPoolText
        toast("代理池已保存（本地）并同步到批量调度")
    }

    fun pushProxyPoolToBatch() {
        autoProxyPool = proxyPoolText
        toast("已同步到批量调度代理池")
    }

    fun testProxies() = launchSafe {
        val proxies = proxyPoolText.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        if (proxies.isEmpty()) { toast("代理池为空"); return@launchSafe }
        val res = call("POST", "/api/proxy/test", JSONObject().put("proxies", JSONArray(proxies)).put("timeout", 8))
        val results = res.optJSONObject("results") ?: JSONObject()
        var ok = 0
        for (p in proxies) if (results.optJSONObject(p)?.optBoolean("ok") == true) ok++
        proxyTestMsg = "测试完成：正常 $ok / ${proxies.size}"
        toast(proxyTestMsg)
    }

    fun loadRuns() = launchSafe {
        val res = call("GET", "/api/runs?limit=60")
        runs.clear()
        runs.addAll(res.arr("items"))
    }

    suspend fun exportRegisteredText(format: String, emails: List<String>?, all: Boolean = false): String {
        val body = JSONObject().put("format", format)
        if (all) body.put("all", true) else body.put("emails", JSONArray(emails ?: emptyList<String>()))
        val res = call("POST", "/api/registered/export", body)
        return if (res.has("text")) res.optString("text") else res.optString("message")
    }

    // ──────────────────────── Muse Android 账号包互操作 ────────────────────────

    fun importMuseAndroid(
        format: String, text: String, password: String, name: String, email: String, proxy: String,
        onDone: (JSONObject?) -> Unit = {},
    ) = launchSafe {
        val body = JSONObject()
            .put("format", format)
            .put("text", text)
            .put("password", password)
            .put("name", name)
            .put("email", email)
            .put("proxy", proxy)
        val res = call("POST", "/api/registered/import/muse", body)
        val msg = "已导入 ${res.optInt("count")} 个账号" + if (res.optInt("count") == 0 && !res.arr("errors").isEmpty()) "（有失败项）" else ""
        toast(msg)
        loadRegistered()
        refreshStats()
        onDone(res)
    }

    fun exportMuseAndroid(
        emails: List<String>, password: String, proxy: String,
        onDone: (Boolean) -> Unit = {},
    ) = launchSafe {
        val body = JSONObject().put("password", password).put("proxy", proxy)
        if (emails.isNotEmpty()) body.put("emails", JSONArray(emails)) else body.put("all", true)
        val res = call("POST", "/api/registered/export/muse", body)
        dialogTitle = "Muse 安卓加密账号包 (${res.optInt("count")} 个账号)"
        dialogContent = res.optString("content")
        dialogVisible = true
        val skipped = res.optJSONArray("skipped")?.length() ?: 0
        toast(if (skipped > 0) "已生成，跳过 $skipped 个无 hatch_sess 的账号" else "加密账号包已生成，可复制保存为 .muse-account")
        onDone(true)
    }

    fun showText(title: String, content: String) {
        dialogTitle = title
        dialogContent = content.ifBlank { "无内容" }
        dialogVisible = true
    }

    // ──────────────────────── 注册结果 → 原生 Muse 账号内置导入 ────────────────────────

    private fun importPrefs() = getApplication<Application>().getSharedPreferences("muse_reg", Context.MODE_PRIVATE)

    private fun importedEmails(): MutableSet<String> =
        (importPrefs().getStringSet("muse_imported_accounts", emptySet()) ?: emptySet()).toMutableSet()

    private fun markImported(email: String) {
        val next = importedEmails()
        next.add(email.lowercase())
        importPrefs().edit().putStringSet("muse_imported_accounts", next).apply()
    }

    fun isImportedToMuse(email: String): Boolean = importedEmails().contains(email.lowercase())

    private fun randomPassphrase(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
        return buildString { repeat(24) { append(alphabet[(Math.random() * alphabet.length).toInt()]) } }
    }

    private suspend fun importOneToMuse(email: String): Boolean {
        val listener = RegistrarBridge.getListener() ?: return false
        val passphrase = randomPassphrase()
        val res = call("POST", "/api/registered/export/muse",
            JSONObject().put("password", passphrase).put("emails", JSONArray(listOf(email))))
        if (res.optInt("count") <= 0) return false
        val content = res.optString("content")
        if (content.isBlank()) return false
        return suspendCancellableCoroutine { cont ->
            listener.importBundle(content, passphrase, RegistrarBridge.ImportCallback { ok ->
                if (cont.isActive) cont.resume(ok)
            })
        }
    }

    fun importRegisteredToMuse(email: String, openAfter: Boolean = false) = launchSafe {
        val target = email.trim().lowercase()
        if (target.isBlank()) return@launchSafe
        if (RegistrarBridge.getListener() == null) { toast("账号模块未就绪，请在应用主界面操作"); return@launchSafe }
        val ok = try { importOneToMuse(target) } catch (e: Exception) { false }
        if (ok) {
            markImported(target)
            toast("已同步到 Muse 账号：$target")
            if (openAfter) RegistrarBridge.getListener()?.openRegisteredAccount(target)
        } else {
            toast("$target：导入失败（可能缺少 hatch_sess 或账号模块正忙）")
        }
    }

    fun importRegisteredListToMuse(emails: List<String>) = launchSafe {
        if (RegistrarBridge.getListener() == null) { toast("账号模块未就绪"); return@launchSafe }
        val targets = emails.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) { toast("请先勾选要同步的账号"); return@launchSafe }
        var okCount = 0
        var failCount = 0
        for (email in targets) {
            val ok = try { importOneToMuse(email) } catch (_: Exception) { false }
            if (ok) { okCount++; markImported(email) } else failCount++
        }
        loadRegistered(); refreshStats()
        toast("同步完成：成功 $okCount 个，失败 $failCount 个")
    }

    fun importAllRegisteredToMuse() = launchSafe {
        if (RegistrarBridge.getListener() == null) { toast("账号模块未就绪"); return@launchSafe }
        loadRegistered()
        val pending = registered.map { it.optString("email").lowercase() }
            .filter { it.isNotBlank() && !isImportedToMuse(it) }
            .distinct()
        if (pending.isEmpty()) { toast("没有需要同步的新注册账号"); return@launchSafe }
        var okCount = 0
        var failCount = 0
        for (email in pending) {
            val ok = try { importOneToMuse(email) } catch (_: Exception) { false }
            if (ok) { okCount++; markImported(email) } else failCount++
        }
        toast("已同步 $okCount 个账号到「账号」，失败 $failCount 个")
    }

    fun stageLabel(stage: String): String = when (stage) {
        "started", "initialized", "starting" -> "准备启动"
        "ip_check" -> "检测出口 IP"
        "bootstrap" -> "打开 Muse 首页"
        "restart" -> "初始化注册流程"
        "send_otp" -> "发送邮箱验证码"
        "wait_otp" -> "等待邮箱验证码"
        "confirm_otp" -> "校验邮箱验证码"
        "two_factor" -> "二次认证"
        "completion" -> "提交注册资料"
        "session_bootstrap" -> "激活会话"
        "accept_tos" -> "确认服务条款"
        "redeem" -> "兑换邀请码"
        "own_code" -> "提取自有邀请码"
        "done" -> "全部完成"
        "failed" -> "失败"
        else -> if (stage.isBlank()) "进行中" else stage
    }

    private fun logLine(entry: JSONObject): String {
        val ts = try {
            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                .format(java.util.Date((entry.optDouble("ts") * 1000).toLong()))
        } catch (_: Exception) { "" }
        return "$ts [${entry.optString("level")}] ${entry.optString("source")}: ${entry.optString("message")}"
    }

    fun allLogsText(filterLevel: String = "all", onlyFiltered: Boolean = false): String {
        val src = logs.filter { e ->
            when (filterLevel) {
                "error" -> e.optString("level") in setOf("ERROR", "CRITICAL")
                "warn" -> e.optString("level") == "WARNING"
                "info" -> e.optString("level") in setOf("INFO", "DEBUG")
                else -> true
            }
        }
        return src.joinToString("\n") { logLine(it) }
    }

    fun singleRunLogsText(): String {
        val from = singleLogFromId
        val src = logs.filter { entry ->
            val id = entry.optLong("id")
            id > from
        }
        val sb = StringBuilder()
        if (singleRunId.isNotBlank()) sb.append("run_id: ").append(singleRunId).append('\n')
        if (singleEmailReal.isNotBlank()) sb.append("email: ").append(singleEmailReal).append('\n')
        if (singleStage.isNotBlank()) sb.append("stage: ").append(singleStage).append(" (${stageLabel(singleStage)})\n")
        if (singleStatus.isNotBlank()) sb.append("status: ").append(singleStatus).append('\n')
        val diag = diagnoseFailure(singleErrorText)
        if (diag.isNotBlank()) sb.append("诊断建议: ").append(diag).append('\n')
        sb.append("---- 运行日志 ----\n")
        if (src.isEmpty()) sb.append("(暂无本次运行日志，可在「日志」页查看全部日志)")
        else sb.append(src.joinToString("\n") { logLine(it) })
        return sb.toString()
    }

    fun diagnoseFailure(error: String): String {
        val text = error ?: ""
        if (text.isBlank()) return ""
        return when {
            text.contains("registrationBlocked", ignoreCase = true) || (text.contains("403") && text.contains("register-completion")) ->
                "Muse 服务端在「提交注册资料」阶段拒绝了本次注册（registrationBlocked 403）。已成功发送并校验邮箱验证码，说明流程本身正常；被拒通常是当前出口 IP/网络被风控（VPN/机房/数据中心 IP 常见）、同 IP 注册过于频繁，或账号环境被判定异常。建议：改用干净的日本目标地区住宅/原生节点代理，关闭 VPN 或在代理池更换其他出口 IP，降低频率后稍后重试，不要对同一 IP 连续猛试。"
            text.contains("activate_session") || text.contains("重定向目标不受信任") ->
                "会话引导重定向域名变化/不信任，可能是协议白名单需要更新或账号会话异常；可在「后端」网页端人工接管或更新协议白名单后重试。"
            text.contains("disclosure_context_unresolved") ->
                "会话引导页面披露解析失败，可能 muse.ai 页面/协议更新；请在「后端」网页端打开该账号人工完成引导/激活。"
            text.contains("two_factor") ->
                "账号需要二次认证（2FA）；如已保存 TOTP 密钥会通过 Cloudflare Worker 自动取码，否则请在网页端人工输入验证码。"
            text.contains("otp_timeout") || text.contains("Timeout") || text.contains("超时") ->
                "验证码未收到或超时，请检查 Cloudflare 邮箱/接收配置与收件规则，或改用自定义邮箱手动输入验证码。"
            text.contains("region_waitlist") || text.contains("waitlist") ->
                "该账号进入地区候补（waitlist），当前节点地区可能不受支持，请更换目标地区代理。"
            else -> ""
        }
    }

    fun copyTextToClipboard(text: String, successMessage: String = "已复制运行日志") {
        try {
            val ctx = getApplication<Application>()
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Muse Infinity 运行日志", text))
            toast(successMessage)
        } catch (e: Exception) {
            toast("复制失败：${e.message}")
        }
    }

    fun copySingleRunLogs() {
        val text = singleRunLogsText()
        copyTextToClipboard(text, "已复制本次运行日志")
    }

    fun copyAllLogs(filterLevel: String = "all") {
        copyTextToClipboard(allLogsText(filterLevel), "已复制运行日志")
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    override fun onCleared() {
        sseCall?.cancel()
        logJob?.cancel()
        logPollJob?.cancel()
        retryPollJob?.cancel()
        singlePollJob?.cancel()
        super.onCleared()
    }
}
