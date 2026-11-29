plugins {
    id("fitbud.android.library")
    id("fitbud.android.hilt")
}

android {
    namespace = "com.fitbud.core.ble"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.nordic.ble.ktx)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.kotlinx.serialization.json)
}

tasks.withType<Test>().configureEach {
    systemProperty("fitbud.fixtures.dir", rootProject.file("../verification/fixtures").absolutePath)
}
