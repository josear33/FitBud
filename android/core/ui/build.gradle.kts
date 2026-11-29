plugins {
    id("fitbud.android.library")
    id("fitbud.android.compose")
}

android {
    namespace = "com.fitbud.core.ui"
}

dependencies {
    implementation(project(":core:domain"))
}
