import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "com.fitbud.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.hilt.gradlePlugin)
    compileOnly(libs.detekt.gradlePlugin)
    compileOnly(libs.ktlint.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("qualityGates") {
            id = "fitbud.quality.gates"
            implementationClass = "com.fitbud.buildlogic.QualityGatesConventionPlugin"
        }
        register("kotlinLibrary") {
            id = "fitbud.kotlin.library"
            implementationClass = "com.fitbud.buildlogic.KotlinLibraryConventionPlugin"
        }
        register("androidLibrary") {
            id = "fitbud.android.library"
            implementationClass = "com.fitbud.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "fitbud.android.compose"
            implementationClass = "com.fitbud.buildlogic.AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "fitbud.android.hilt"
            implementationClass = "com.fitbud.buildlogic.AndroidHiltConventionPlugin"
        }
        register("androidFeature") {
            id = "fitbud.android.feature"
            implementationClass = "com.fitbud.buildlogic.AndroidFeatureConventionPlugin"
        }
        register("androidApplication") {
            id = "fitbud.android.application"
            implementationClass = "com.fitbud.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("wearApplication") {
            id = "fitbud.wear.application"
            implementationClass = "com.fitbud.buildlogic.WearApplicationConventionPlugin"
        }
    }
}
