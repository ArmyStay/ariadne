plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    jvm()
    iosArm64(); iosSimulatorArm64()
    wasmJs { browser(); nodejs() }
    android {
        namespace = "com.ariadne.core.model"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
        withHostTest {}
    }

    sourceSets {
        commonTest.dependencies { implementation(libs.kotlin.test) }
    }
}
