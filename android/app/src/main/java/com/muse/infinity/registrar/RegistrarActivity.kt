package com.muse.infinity.registrar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

/** 注册机板块：Kotlin + Jetpack Compose 原生界面，通过 OkHttp 连接本机/局域网后端。 */
class RegistrarActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RegistrarApp() }
    }
}
