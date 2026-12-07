import java.security.MessageDigest

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    wasmJs {
        browser {
            commonWebpackConfig {
                outputFileName = "ariadne.js"
            }
            binaries.executable()
        }
    }
    sourceSets {
        wasmJsMain.dependencies {
            implementation(project(":ui:app"))
            implementation(project(":core:intelligence"))
            implementation(project(":core:store"))
            // The model types the photo store names (`LocalDay`) and the day rules.
            implementation(project(":core:model"))
            implementation(project(":core:queue"))
            implementation(project(":core:extract"))
            implementation(project(":core:fx"))
            implementation(project(":core:time"))
            implementation(libs.sqldelight.web)
            implementation(libs.kotlinx.browser)
            implementation(libs.kotlinx.coroutines.core)
            implementation(compose.components.resources)
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
        }
    }
}

// Record source identity during the resource build, not retrospectively while staging
// a possibly old output directory. The Pages gate rejects a mismatched/missing marker.
val demoSourceRoots = listOf("ui/app/src/commonMain", "core/design/src/commonMain", "app/wasm/src")
val demoSourceIdentity = tasks.register("writeDemoSourceIdentity") {
    inputs.files(demoSourceRoots.map { rootProject.fileTree(it) })
    val target = layout.buildDirectory.file("generated/demo-resources/demo-source.sha256")
    outputs.file(target)
    doLast {
        fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
        val files = demoSourceRoots.flatMap { rootProject.file(it).walkTopDown().filter { f -> f.isFile }.toList() }
            .sortedBy { it.relativeTo(rootProject.projectDir).invariantSeparatorsPath }
        val rows = files.joinToString("\n") { "${it.relativeTo(rootProject.projectDir).invariantSeparatorsPath} ${sha(it.readBytes())}" }
        target.get().asFile.apply { parentFile.mkdirs(); writeText(sha(rows.toByteArray(Charsets.UTF_8)) + "\n") }
    }
}
kotlin.sourceSets.named("wasmJsMain") {
    resources.srcDir(layout.buildDirectory.dir("generated/demo-resources"))
}
tasks.matching { it.name.endsWith("ProcessResources") }.configureEach {
    dependsOn(demoSourceIdentity)
}
