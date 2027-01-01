import java.util.Properties

plugins {
    id("fitbud.android.application")
    id("fitbud.android.compose")
    id("fitbud.android.hilt")
}

val localProps =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) {
            file.inputStream().use { load(it) }
        }
    }

fun resolveConfigSecret(key: String): String {
    val raw = localProps.getProperty(key)?.trim() ?: System.getenv(key)?.trim().orEmpty()
    val escaped = raw.replace("\\", "\\\\").replace("\"", "\\\"")
    return "\"$escaped\""
}

android {
    namespace = "com.fitbud.app"

    androidResources {
        noCompress += listOf("filamat", "ktx", "glb", "mp3", "wav")
    }

    defaultConfig {
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "GOOGLE_OAUTH_CLIENT_ID", resolveConfigSecret("GOOGLE_OAUTH_CLIENT_ID"))
        buildConfigField("String", "GEMINI_API_KEY", resolveConfigSecret("GEMINI_API_KEY"))
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:ble"))
    implementation(project(":core:wearable"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    implementation(project(":feature:device-discovery"))
    implementation(project(":feature:rowing-workout"))
    implementation(project(":feature:strength-workout"))
    implementation(project(":feature:workout-history"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.play.services.wearable)
    implementation(libs.androidx.health.connect.client)
    implementation(libs.kotlinx.serialization.json)
}
