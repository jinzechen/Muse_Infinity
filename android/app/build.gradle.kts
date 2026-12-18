import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ──────────────── 环境指纹读取配置（参考 Maple_Code 发布流程） ────────────────
// 构建配置优先级：环境变量 → 本地忽略文件 muse.local.properties → 默认值。
// 证书和密码永远不进仓库；只把非敏感指纹写入 BuildConfig 便于确认构建环境。
val localProps = Properties().apply {
    val file = rootProject.file("muse.local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}

fun envOrLocal(name: String, default: String = ""): String {
    val env = System.getenv(name)?.takeIf { it.isNotBlank() }
    if (env != null) return env
    return localProps.getProperty(name)?.takeIf { it.isNotBlank() } ?: default
}

val releaseStoreFile = envOrLocal("MUSE_RELEASE_STORE_FILE")
val releaseStorePassword = envOrLocal("MUSE_RELEASE_STORE_PASSWORD")
val releaseKeyAlias = envOrLocal("MUSE_RELEASE_KEY_ALIAS")
val releaseKeyPassword = envOrLocal("MUSE_RELEASE_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword
).all { it.isNotBlank() }

val defaultServerUrl = envOrLocal("MUSE_DEFAULT_SERVER_URL", "http://127.0.0.1:8766/")
val updateManifestUrl = envOrLocal("MUSE_UPDATE_MANIFEST_URL")
val buildMetadata = providers.gradleProperty("muse.buildMetadata").orNull?.takeIf { it.isNotBlank() }
require(buildMetadata == null || buildMetadata.matches(Regex("[0-9A-Za-z.-]+"))) {
    "muse.buildMetadata 只能包含字母、数字、点和连字符"
}
val buildMetadataSuffix = buildMetadata?.let { "+$it" }.orEmpty()

fun sha256Short(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(12)
}

val envFingerprint = sha256Short(
    listOf(
        "server=$defaultServerUrl",
        "update=$updateManifestUrl",
        "metadata=${buildMetadata.orEmpty()}",
        "releaseSigning=$hasReleaseSigning",
    ).joinToString("|")
)

// 构建时输出环境摘要（不包含任何密码/密钥内容）
logger.lifecycle(
    "Muse Android 构建环境指纹=$envFingerprint server=$defaultServerUrl " +
        "updateManifest=${updateManifestUrl.ifBlank { "(未配置)" }} releaseSigning=$hasReleaseSigning metadata=${buildMetadata ?: "-"}"
)

android {
    namespace = "com.muse.regtool"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.muse.regtool"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "DEFAULT_SERVER_URL", "\"${defaultServerUrl.replace("\"", "\\\"")}\"")
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"${updateManifestUrl.replace("\"", "\\\"")}\"")
        buildConfigField("String", "BUILD_FINGERPRINT", "\"$envFingerprint\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug$buildMetadataSuffix"
            isMinifyEnabled = false
        }
        release {
            versionNameSuffix = buildMetadataSuffix
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

// AGP 8.7 通过 applicationVariants 重命名输出文件。
android.applicationVariants.all {
    val variantVersionName = versionName
    outputs.all {
        val impl = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
        impl.outputFileName = "MuseRegTool-v$variantVersionName.apk"
    }
}

dependencies {
}
