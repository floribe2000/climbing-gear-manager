import org.gradle.api.Project
import org.gradle.api.file.FileTreeElement
import org.gradle.api.specs.Spec

/** Matches files below the build directory. Not a lambda in the script, because that breaks the configuration cache. */
internal fun Project.generatedSources(): Spec<FileTreeElement> {
    val buildDirectory =
        layout.buildDirectory
            .get()
            .asFile
            .toPath()
    return Spec { it.file.toPath().startsWith(buildDirectory) }
}
