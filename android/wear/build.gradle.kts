plugins {
    id("fitbud.wear.application")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.fitbud.wear"

    defaultConfig {
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:wearable"))
    implementation(libs.androidx.wear.compose.material)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.health.services.client)
    implementation("com.google.guava:guava:31.1-android")
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.serialization.json)
}
