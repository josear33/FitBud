plugins {
    id("fitbud.android.feature")
}

android {
    namespace = "com.fitbud.feature.workouthistory"
}

dependencies {
    implementation(project(":core:data"))
}
