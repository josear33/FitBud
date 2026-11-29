plugins {
    id("fitbud.android.application")
    id("fitbud.android.compose")
    id("fitbud.android.hilt")
}

android {
    namespace = "com.fitbud.app"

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
}
