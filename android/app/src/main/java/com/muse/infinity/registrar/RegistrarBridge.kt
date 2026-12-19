package com.muse.infinity.registrar

/** 连接注册机界面与宿主 MainActivity 的桥：注册成功后把 Muse 账号包直接写入原生账号库。 */
object RegistrarBridge {
    interface Listener {
        fun importBundle(content: String, passphrase: String)
    }

    @Volatile
    private var listener: Listener? = null

    @JvmStatic
    fun setListener(value: Listener?) {
        listener = value
    }

    @JvmStatic
    fun getListener(): Listener? = listener
}
