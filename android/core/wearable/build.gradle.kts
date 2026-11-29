plugins {
    id("fitbud.android.library")
    id("fitbud.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.fitbud.core.wearable"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
}

tasks.withType<Test>().configureEach {
    systemProperty("fitbud.fixtures.dir", rootProject.file("../verification/fixtures").absolutePath)
}
