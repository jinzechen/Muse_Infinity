# 保持 OkHttp / Kotlin 序列化相关的常见反射结构（当前只用到 org.json，此处为发布裁剪兜底）
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
