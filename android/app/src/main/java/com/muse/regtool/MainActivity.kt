package com.muse.regtool

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast

/**
 * 纯 Kotlin 编写的 Android WebView 客户端。
 * 构建参数（默认服务地址、环境指纹）由 Gradle 从环境变量或本地 property 读取后写入 BuildConfig，
 * 参考 Maple_Code 的“环境指纹读取配置发布构建”流程：敏感值只从环境变量/本地忽略文件读取，不写入仓库。
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var prefs: android.content.SharedPreferences
    private val fallbackUrl = "http://127.0.0.1:8766/"
    private val defaultUrl: String
        get() = BuildConfig.DEFAULT_SERVER_URL.ifBlank { fallbackUrl }

    private fun serverUrl(): String {
        val saved = prefs.getString("server_url", defaultUrl)
        return if (saved.isNullOrBlank()) defaultUrl else saved
    }

    private fun isNight(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("muse_reg", Context.MODE_PRIVATE)

        val root = FrameLayout(this)
        webView = WebView(this)
        root.addView(
            webView,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        setContentView(root)
        applySystemBars()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            mediaPlaybackRequiresUserGesture = false
            userAgentString = "$userAgentString MuseRegToolAndroid/${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_FINGERPRINT})"
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                val uri = request.url
                val url = uri.toString()
                if (url.startsWith("museapp://settings")) {
                    showServerSettings()
                    return true
                }
                if (url.startsWith("museapp://retry")) {
                    loadHome()
                    return true
                }
                if (uri.scheme == "http" || uri.scheme == "https") {
                    val host = uri.host ?: ""
                    val localHost = Uri.parse(serverUrl()).host ?: "127.0.0.1"
                    val isLocal = host == "127.0.0.1" || host == "localhost" || host == localHost
                    if (!isLocal) {
                        openExternal(uri)
                        return true
                    }
                }
                return false
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (request?.isForMainFrame == true) {
                    showErrorPage(error?.description?.toString() ?: "无法连接本地服务")
                }
            }
        }
        webView.webChromeClient = WebChromeClient()
        loadHome()
    }

    private fun applySystemBars() {
        val night = isNight()
        val surface = if (night) Color.BLACK else Color.rgb(242, 242, 247)
        window.statusBarColor = surface
        window.navigationBarColor = surface
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        var flags = window.decorView.systemUiVisibility
        if (night) {
            flags = flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            flags = flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        } else {
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        window.decorView.systemUiVisibility = flags
        webView.setBackgroundColor(surface)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySystemBars()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    private fun loadHome() {
        webView.loadUrl(serverUrl())
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "没有可打开链接的浏览器", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showServerSettings() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setText(serverUrl())
            hint = defaultUrl
            setSelection(text.length)
        }
        val padding = (20 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(this).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(
                input,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
            )
        }
        AlertDialog.Builder(this)
            .setTitle("服务地址")
            .setMessage(
                "填写已启动的 Muse Reg Tool 后端地址。默认本机服务：$defaultUrl\n" +
                    "版本：${BuildConfig.VERSION_NAME} · 环境指纹：${BuildConfig.BUILD_FINGERPRINT}"
            )
            .setView(container)
            .setPositiveButton("保存并重试") { _, _ ->
                var value = input.text.toString().trim().ifBlank { defaultUrl }
                if (!value.endsWith("/")) value += "/"
                prefs.edit().putString("server_url", value).apply()
                loadHome()
            }
            .setNeutralButton("恢复默认") { _, _ ->
                prefs.edit().remove("server_url").apply()
                loadHome()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun showErrorPage(reason: String) {
        val night = isNight()
        val bg = if (night) "#000000" else "#F2F2F7"
        val card = if (night) "#1C1C1E" else "#FFFFFF"
        val label = if (night) "#FFFFFF" else "#000000"
        val secondary = if (night) "#AEAEB2" else "#3C3C4399"
        val accent = if (night) "#0A84FF" else "#0071EC"
        val current = escapeHtml(serverUrl())
        val detail = escapeHtml(reason)
        val version = escapeHtml(BuildConfig.VERSION_NAME)
        val fingerprint = escapeHtml(BuildConfig.BUILD_FINGERPRINT)
        val html = """
            <!doctype html><html><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{margin:0;padding:48px 20px;background:$bg;color:$label;
                font-family:-apple-system,Roboto,'PingFang SC',sans-serif;text-align:center}
              .card{max-width:420px;margin:0 auto;background:$card;border-radius:16px;padding:24px}
              h1{font-size:22px;margin:0 0 10px}p{font-size:14px;line-height:1.7;color:$secondary;margin:0 0 14px}
              code{font-size:12px;word-break:break-all;color:$label}
              a{display:block;min-height:48px;line-height:48px;margin:10px 0;border-radius:12px;
                text-decoration:none;font-weight:600;background:$accent;color:#fff}
              a.secondary{background:transparent;color:$accent;border:1px solid $accent}
              .meta{font-size:11px;color:$secondary;margin-top:14px}
            </style></head><body><div class="card">
              <h1>连接不上服务</h1>
              <p>请先在运行环境中启动 Muse Reg Tool 后端（默认端口 8766）。当前地址：</p>
              <p><code>$current</code></p>
              <p>$detail</p>
              <a href="museapp://retry">重试连接</a>
              <a class="secondary" href="museapp://settings">修改服务地址</a>
              <div class="meta">v$version · 指纹 $fingerprint</div>
            </div></body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(serverUrl(), html, "text/html", "utf-8", null)
    }
}
