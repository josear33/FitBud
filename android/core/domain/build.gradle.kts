plugins {
    id("fitbud.kotlin.library")
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.serialization.json)
}

tasks.withType<Test>().configureEach {
    systemProperty("fitbud.fixtures.dir", rootProject.file("../verification/fixtures").absolutePath)
}
