import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest

/**
 * `update.json` for a release (ARCHITECTURE.md 10.2), the file the TV reads to find updates. Written
 * from the same [AppVersion] the APK is built with, so the two never disagree. The app's
 * `UpdateManifest.parse` reads exactly these fields.
 */
object UpdateManifestJson {
    fun render(version: AppVersion, apkUrl: String, sha256: String): String {
        require(apkUrl.startsWith("https://")) { "apkUrl must be https: $apkUrl" }
        require(Regex("[0-9a-f]{64}").matches(sha256)) { "sha256 must be 64 lower-case hex digits" }
        return """
            |{
            |  "versionCode": ${version.code},
            |  "versionName": "${version.name}",
            |  "apkUrl": "$apkUrl",
            |  "sha256": "$sha256"
            |}
            |
        """.trimMargin()
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    }
}

/** Writes `update.json` for the single APK in [apkDir]. Run after `assembleRelease` (see release.yml). */
abstract class WriteUpdateManifest : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val apkDir: DirectoryProperty

    @get:Input abstract val versionName: Property<String>

    @get:Input abstract val apkUrl: Property<String>

    @get:OutputFile abstract val output: RegularFileProperty

    @TaskAction
    fun write() {
        val apks = apkDir.get().asFile.listFiles { f -> f.extension == "apk" }.orEmpty()
        val apk = apks.singleOrNull() ?: error("Expected one APK in ${apkDir.get().asFile}, found ${apks.size}")
        output.get().asFile.writeText(UpdateManifestJson.render(AppVersion.parse(versionName.get()), apkUrl.get(), UpdateManifestJson.sha256(apk)))
    }
}
