plugins {
    id("fitbud.android.feature")
}

android {
    namespace = "com.fitbud.feature.strengthworkout"
}

dependencies {
    implementation(project(":core:wearable"))
    implementation(project(":core:data"))
}
