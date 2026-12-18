package com.muse.infinity.registrar

import android.content.Context
import com.muse.workspace.mobile.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 原生客户端网络层：全部通过 OkHttp 请求本机/局域网 Muse Infinity 后端。
 * 不再使用 WebView，所有界面由 Jetpack Compose 原生渲染。
 */
class ApiClient(context: Context) {
    private val prefs = context.getSharedPreferences("muse_reg", Context.MODE_PRIVATE)
    val defaultUrl: String = BuildConfig.DEFAULT_SERVER_URL.ifBlank { "http://127.0.0.1:8766/" }

    var baseUrl: String
        get() {
            val raw = (prefs.getString("server_url", "") ?: "").ifBlank { defaultUrl }.trim()
            return if (raw.endsWith("/")) raw else "$raw/"
        }
        set(value) {
            var v = value.trim().ifBlank { defaultUrl }
            if (!v.endsWith("/")) v += "/"
            prefs.edit().putString("server_url", v).apply()
        }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val streamClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun url(path: String): String = baseUrl + path.trimStart('/')

    fun request(method: String, path: String, body: JSONObject? = null): JSONObject {
        val jsonType = "application/json; charset=utf-8".toMediaType()
        val builder = Request.Builder().url(url(path))
        when (method.uppercase()) {
            "GET", "DELETE" -> builder.method(method.uppercase(), null)
            else -> builder.method(method.uppercase(), (body ?: JSONObject()).toString().toRequestBody(jsonType))
        }
        client.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string() ?: "{}"
            val obj = try {
                JSONObject(text)
            } catch (_: Exception) {
                JSONObject().put("error", text.take(300))
            }
            if (!resp.isSuccessful) {
                val detail = obj.optString("detail").ifBlank { obj.optString("message") }
                    .ifBlank { obj.optString("error") }.ifBlank { "HTTP ${resp.code}" }
                throw RuntimeException(detail)
            }
            return obj
        }
    }

    fun resetBaseUrl() {
        prefs.edit().remove("server_url").apply()
    }
}

fun JSONObject.obj(key: String): JSONObject? = optJSONObject(key)

fun JSONObject.arr(key: String): List<JSONObject> {
    val array = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<JSONObject>(array.length())
    for (i in 0 until array.length()) {
        array.optJSONObject(i)?.let { out.add(it) }
    }
    return out
}

fun JSONArray.objects(): List<JSONObject> {
    val out = ArrayList<JSONObject>(length())
    for (i in 0 until length()) optJSONObject(i)?.let { out.add(it) }
    return out
}
