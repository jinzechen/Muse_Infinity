package com.muse.infinity.registrar

import android.content.Context
import android.view.View
import androidx.compose.ui.platform.ComposeView

/** 在宿主的 MainActivity 里以 ComposeView 形式展示注册机，不再单独开窗口。 */
object RegistrarHost {
    @JvmStatic
    fun createView(context: Context): View {
        val view = ComposeView(context)
        view.setContent { RegistrarApp() }
        return view
    }
}
