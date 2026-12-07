plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
}

kotlin { iosArm64(); iosSimulatorArm64()
    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "Ariadne"
            isStatic = true
        }
    }
    sourceSets {
        iosMain.dependencies {
            implementation(project(":ui:app"))
            implementation(project(":core:intelligence"))
            implementation(project(":core:model"))
            implementation(project(":core:time"))
            implementation(project(":core:extract"))
            implementation(project(":core:fx"))
            implementation(project(":core:design"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            implementation(project(":core:store"))
            implementation(libs.sqldelight.native)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
