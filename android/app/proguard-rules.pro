# Muse Infinity 注册机（Compose/OkHttp）与 Web 适配脚本相关保留规则
-keep class com.muse.infinity.registrar.** { *; }
-keep class com.muse.workspace.mobile.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
