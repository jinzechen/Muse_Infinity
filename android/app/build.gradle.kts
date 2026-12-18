import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// ──────────────── 环境指纹读取配置（参考 Maple_Code 发布流程） ────────────────
// 优先级：环境变量 → 本地忽略文件 muse.local.properties → 默认值。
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

logger.lifecycle(
    "Muse Android 构建环境指纹=$envFingerprint server=$defaultServerUrl " +
        "updateManifest=${updateManifestUrl.ifBlank { "(未配置)" }} releaseSigning=$hasReleaseSigning metadata=${buildMetadata ?: "-"}"
)

android {
    namespace = "com.muse.infinity"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.muse.infinity"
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
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.kotlin_module")
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

android.applicationVariants.all {
    val variantVersionName = versionName
    outputs.all {
        val impl = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
        impl.outputFileName = "MuseInfinity-v$variantVersionName.apk"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
}
