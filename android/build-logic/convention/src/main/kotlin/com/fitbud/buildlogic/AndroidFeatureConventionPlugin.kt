package com.fitbud.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("fitbud.android.library")
            pluginManager.apply("fitbud.android.compose")
            pluginManager.apply("fitbud.android.hilt")

            dependencies {
                "implementation"(project(":core:domain"))
                "implementation"(project(":core:ui"))
            }
        }
    }
}
