import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import java.io.File
import org.jetbrains.kotlin.cli.extensionsStorage
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.psi.KtPsiFactory

/** Parse real Kotlin sources without resolving Android/Compose dependencies.
 * Syntax evidence only: this cannot prove type correctness or replace Gradle.
 */
// This tool is pinned to the bootstrap compiler version; it intentionally uses
// the compiler's internal parser API, never an API linked into the application.
@OptIn(org.jetbrains.kotlin.CoreEnvironmentDeprecation::class, CompilerConfiguration.Internals::class,
    org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi::class)
fun main(args: Array<String>) {
    val disposable = Disposer.newDisposable()
    var failures = 0
    try {
        val configuration = CompilerConfiguration().apply {
            extensionsStorage = CompilerPluginRegistrar.ExtensionStorage()
        }
        val environment = KotlinCoreEnvironment.createForProduction(
            disposable, configuration, EnvironmentConfigFiles.JVM_CONFIG_FILES,
        )
        val factory = KtPsiFactory(environment.project)
        for (name in args) {
            val file = File(name)
            // Match the compiler's UTF-8 file loading (PSI's in-memory API does not strip a BOM).
            val text = file.readText().removePrefix("\uFEFF")
            val parsed = factory.createFile(file.name, text)
            for (error in PsiTreeUtil.collectElementsOfType(parsed, PsiErrorElement::class.java)) {
                val line = text.take(error.textOffset).count { it == '\n' } + 1
                System.err.println("$name:$line: ${error.errorDescription}")
                failures++
            }
        }
    } finally {
        Disposer.dispose(disposable)
    }
    println("kotlin-syntax-check: ${args.size} files, $failures syntax errors (not type checking)")
    check(failures == 0) { "Invalid Kotlin syntax" }
}
