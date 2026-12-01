import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.android.lint) apply false
}

/**
 * The build's one agreement about how Kotlin is compiled.
 *
 * Configured here and inherited by every module, rather than repeated as a
 * `compilerOptions { }` block in twelve `build.gradle.kts` files. The repetition is how
 * divergence happens: one module moves to a new `jvmTarget` or drops a flag and nothing
 * fails, because the modules that matter most — the ones the tests run against — were
 * edited and the rest were not.
 *
 * `-Xexpect-actual-classes` stays: several `expect` declarations are classes, and the
 * opt-in is a documented, checked exception rather than a warning nobody reads.
 * JVM 17 is the floor on all three JVM targets (Android's `compileOptions`, the desktop
 * build and every test compilation), so a library that resolves a newer bytecode level
 * fails here rather than on one platform.
 */
subprojects {
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }
}

/**
 * `-Pariadne.strict` turns Kotlin warnings into errors.
 *
 * Opt-in rather than default, and applied in one place, so the strict leg of CI is the
 * same compilers as the ordinary build. A dependency bump that introduces a deprecation
 * should not block an unrelated fix, but it should be visible to the people who can see
 * the whole tree — which is what the strict run is for.
 */
val strictBuild = providers.gradleProperty("ariadne.strict").isPresent
if (strictBuild) {
    subprojects {
        tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
            compilerOptions { allWarningsAsErrors.set(true) }
        }
    }
}
