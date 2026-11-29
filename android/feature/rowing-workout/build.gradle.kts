plugins {
    id("fitbud.android.feature")
}

android {
    namespace = "com.fitbud.feature.rowingworkout"
}

dependencies {
    implementation(project(":core:ble"))
    implementation(project(":core:wearable"))
    implementation(project(":core:data"))
}
