plugins {
    id("fitbud.android.feature")
}

android {
    namespace = "com.fitbud.feature.rowingworkout"

    androidResources {
        noCompress += listOf("filamat", "ktx", "glb")
    }
}

dependencies {
    implementation(project(":core:ble"))
    implementation(project(":core:wearable"))
    implementation(project(":core:data"))
    implementation(libs.sceneview)
}
