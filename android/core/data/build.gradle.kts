plugins {
    id("fitbud.android.library")
    id("fitbud.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.fitbud.core.data"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.kotlinx.serialization.json)
}
