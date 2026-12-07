import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
}

// One version source for the APK, release tag and notes.
val releaseVersion = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val localSigning = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
val signingEnvironment = listOf("ARIADNE_KEYSTORE_PATH", "ARIADNE_STORE_PASSWORD", "ARIADNE_KEY_ALIAS", "ARIADNE_KEY_PASSWORD")
val useSigningEnvironment = signingEnvironment.any { !System.getenv(it).isNullOrBlank() }
fun signingValue(environment: String, property: String): String? =
    (if (useSigningEnvironment) System.getenv(environment) else localSigning.getProperty(property))?.takeIf { it.isNotBlank() }
val releaseKeystore = signingValue("ARIADNE_KEYSTORE_PATH", "storeFile")
val releaseStorePassword = signingValue("ARIADNE_STORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("ARIADNE_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("ARIADNE_KEY_PASSWORD", "keyPassword")
val signingComplete = listOf(releaseKeystore, releaseStorePassword, releaseKeyAlias, releaseKeyPassword).all { it != null }
val validateReleaseSigning = tasks.register("validateReleaseSigning") {
    doLast {
        check(signingComplete) {
            "Release signing is required. Configure all four ARIADNE_* variables or root keystore.properties; never use the debug key."
        }
        val keystorePath = checkNotNull(releaseKeystore) { "Release keystore is not configured." }
        check(rootProject.file(keystorePath).isFile) { "Release keystore file does not exist." }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(validateReleaseSigning) }

android {
    namespace = "com.ariadne.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.ariadne.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        // Meta Wearables DAT identity. 0/0 is the documented developer-mode pair: the
        // glasses accept an unregistered app while the developer switch is on in Meta
        // AI. A release build overrides both from the Wearables Developer Center.
        manifestPlaceholders["mwdatApplicationId"] = "0"
        manifestPlaceholders["mwdatClientToken"] = "0"
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = releaseVersion.getProperty("versionCode").toInt().also { require(it > 0) }
        versionName = releaseVersion.getProperty("versionName").also {
            require(it.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z.-]+)?")))
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Local properties or CI environment, never a partial mixture or debug fallback.
    if (signingComplete) {
        val keystorePath = checkNotNull(releaseKeystore) { "Release keystore is not configured." }
        signingConfigs {
            create("production") {
                storeFile = rootProject.file(keystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("production")
    }
    buildTypes.getByName("release") {
        isDebuggable = false
        isMinifyEnabled = false // Enable R8 only after a separate tested change.
        isShrinkResources = false
    }

    // `MainActivity` reads BuildConfig.DEBUG to decide the logger's verbosity; AGP 8+
    // stopped generating the class unless it is asked for.
    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Bundled English dictation: native engine, no speech-provider intent or cloud
    // fallback.
    //
    // `artifact { type = "aar" }` rather than the `group:name:version@aar` shorthand the
    // string form used. The shorthand is Gradle's "artifact-only" notation, which also
    // switches off transitive resolution — so JNA, Vosk's JNI glue, silently came from the
    // explicit line below rather than from Vosk's own metadata. Keeping the aar type while
    // resolving transitively, and keeping JNA declared, means either source of truth works.
    implementation(libs.vosk.android) { artifact { type = "aar" } }
    implementation(libs.jna) { artifact { type = "aar" } }
    implementation(project(":ui:app"))
    implementation(project(":core:intelligence"))
    implementation(project(":core:store"))
    implementation(project(":core:queue"))
    implementation(project(":core:model"))
    implementation(project(":core:time"))
    implementation(project(":core:extract"))
    implementation(project(":core:design"))
    // The rate-source contract: this module supplies the transport, :core:fx owns
    // the policy and parsing.
    implementation(project(":core:fx"))
    implementation(libs.sqldelight.android)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.glance.appwidget)
    // System splash until the app is up (Theme.App.Starting).
    implementation(libs.androidx.core.splashscreen)
    // Trusted in-app review (Play Core Review).
    implementation(libs.android.inappreview)
    // Meta Wearable Device Access Toolkit (DAT) - experimental surface, analytics opted out
    implementation(libs.mwdat.core)
    implementation(libs.mwdat.camera)
    debugImplementation(libs.mwdat.mock)
    // The camera, bound to this activity's lifecycle.
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.lifecycle.compose)
    // Bundled on-device ML Kit recognizers (no Play Services runtime download). Latin is primary;
    // additional script modules improve coverage for some trip destinations but not all scripts (e.g. Thai/Arabic).
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.text.recognition.devanagari)
    implementation(libs.mlkit.text.recognition.japanese)
    implementation(libs.mlkit.text.recognition.korean)
    implementation(libs.mlkit.text.recognition.chinese)
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.ui)

    androidTestImplementation(project(":core:extract"))
    androidTestImplementation(project(":core:model"))
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlin.test)
}
