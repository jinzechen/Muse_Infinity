package com.muse.infinity.registrar

import android.content.Context
import android.view.View
import androidx.compose.ui.platform.ComposeView

/** 在宿主的 MainActivity 里以 ComposeView 形式展示注册机/后端，不再单独开窗口或跳到外部浏览器。 */
object RegistrarHost {
    @JvmStatic
    fun createView(context: Context): View {
        val view = ComposeView(context)
        view.setContent { RegistrarApp(initialTab = 0) }
        return view
    }

    /** 打开后直接落在「后端」页签（内置网页控制台）。 */
    @JvmStatic
    fun createBackendView(context: Context): View {
        val view = ComposeView(context)
        view.setContent { RegistrarApp(initialTab = 3) }
        return view
    }
}
