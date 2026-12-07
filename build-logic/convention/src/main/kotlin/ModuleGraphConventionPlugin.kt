import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

/**
 * Registers `checkModuleGraph` on the root project: fails the build when a module
 * depends on a layer it must not (see [ModuleGraph]). Runs in CI on every push.
 */
class ModuleGraphConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        check(target == target.rootProject) { "dijo.module-graph is applied to the root project only" }
        // Collect edges at configuration time so the task itself stays configuration-cache friendly.
        val edges = mutableListOf<Pair<String, String>>()
        target.subprojects {
            val from = path
            afterEvaluate {
                configurations
                    .filter { it.name in DECLARING_CONFIGURATIONS }
                    .flatMap { it.dependencies.withType(ProjectDependency::class.java) }
                    .forEach { edges += from to it.path }
            }
        }
        target.tasks.register("checkModuleGraph") {
            group = "verification"
            description = "Checks that modules only depend on the layers ARCHITECTURE.md allows."
            val snapshot = edges
            doLast {
                val problems = snapshot.distinct().mapNotNull { (a, b) -> ModuleGraph.violation(a, b) }
                if (problems.isNotEmpty()) {
                    throw GradleException("Module graph violations:\n" + problems.joinToString("\n") { "  - $it" })
                }
                logger.lifecycle("Module graph OK (${snapshot.distinct().size} edges checked)")
            }
        }
    }

    private companion object {
        val DECLARING_CONFIGURATIONS = setOf("api", "implementation", "compileOnly", "runtimeOnly")
    }
}
