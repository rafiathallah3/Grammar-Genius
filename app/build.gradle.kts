import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val rawGeminiApiKey = (localProps.getProperty("GEMINI_API_KEY") ?: "").trim()
val defaultGeminiApiKey = rawGeminiApiKey
    .takeUnless { it.equals("your_api_key_here", ignoreCase = true) }
    .orEmpty()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

fun configValue(propKey: String, envKey: String, defaultValue: String): String =
    (localProps.getProperty(propKey)?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv(envKey)?.trim()?.takeIf { it.isNotEmpty() }
        ?: defaultValue)
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

val debugProxyBaseUrl = configValue("CLOUD_PROXY_DEBUG_URL", "CLOUD_PROXY_DEBUG_URL", "http://10.0.2.2:8787")
val releaseProxyBaseUrl = configValue("CLOUD_PROXY_BASE_URL", "CLOUD_PROXY_BASE_URL", "https://grammar-genius-proxy.workers.dev")
val admobAppId = configValue("ADMOB_APP_ID", "ADMOB_APP_ID", "ca-app-pub-3940256099942544~3347511713")
val admobRewardedAdUnitId = configValue(
    "ADMOB_REWARDED_AD_UNIT_ID",
    "ADMOB_REWARDED_AD_UNIT_ID",
    "ca-app-pub-3940256099942544/5224354917"
)
val playIntegrityCloudProjectNumber =
    (localProps.getProperty("PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER")?.trim()?.toLongOrNull()
        ?: System.getenv("PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER")?.trim()?.toLongOrNull()
        ?: 0L)
val privacyPolicyUrl = configValue(
    "PRIVACY_POLICY_URL",
    "PRIVACY_POLICY_URL",
    "https://rafiathallah3.github.io/Grammar-Genius/privacy-policy.html"
)

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingValue(propKey: String, envKey: String): String? =
    keystoreProps.getProperty(propKey)?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv(envKey)?.trim()?.takeIf { it.isNotEmpty() }

val releaseStoreFile = signingValue("storeFile", "KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "KEY_PASSWORD")
val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "com.dombagaming.grammargenius"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dombagaming.GrammarGenius"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "DEFAULT_GEMINI_API_KEY", "\"$defaultGeminiApiKey\"")
        buildConfigField("String", "ADMOB_REWARDED_AD_UNIT_ID", "\"$admobRewardedAdUnitId\"")
        buildConfigField("long", "PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER", "${playIntegrityCloudProjectNumber}L")
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"$privacyPolicyUrl\"")
        manifestPlaceholders["admobAppId"] = admobAppId
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Side-by-side debug package ID so local ADB installs never conflict with Play/release installs 29/12/2026 16:54
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            buildConfigField("String", "CLOUD_PROXY_BASE_URL", "\"$debugProxyBaseUrl\"")
            buildConfigField("boolean", "ALLOW_DEBUG_AUTH_BYPASS", "true")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Public release APKs must never bundle a local or placeholder Gemini API key 22/12/2026 17:20
            buildConfigField("String", "DEFAULT_GEMINI_API_KEY", "\"\"")
            buildConfigField("String", "CLOUD_PROXY_BASE_URL", "\"$releaseProxyBaseUrl\"")
            buildConfigField("boolean", "ALLOW_DEBUG_AUTH_BYPASS", "false")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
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
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.coil.compose)
    implementation(libs.androidx.exifinterface)
    implementation(libs.play.services.ads)
    implementation(libs.play.integrity)
    implementation(libs.user.messaging.platform)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    // Espresso 3.7.0 fixes InputManager.getInstance() reflection crash on Android 16/17 29/12/2026 16:56
    androidTestImplementation(libs.androidx.espresso.core)
}
