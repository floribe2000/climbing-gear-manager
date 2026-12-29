import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import javax.inject.Inject

abstract class GitStateSource : ValueSource<GitState, GitStateSource.Parameters> {
    interface Parameters : ValueSourceParameters {
        val repository: DirectoryProperty
    }

    @get:Inject
    abstract val execOperations: ExecOperations

    override fun obtain() =
        GitState(
            commitCount = git("rev-list", "--count", "HEAD").toInt(),
            describe = git("describe", "--tags", "--always"),
            shallow = git("rev-parse", "--is-shallow-repository").toBoolean(),
        )

    private fun git(vararg arguments: String): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            workingDir(parameters.repository)
            commandLine("git", *arguments)
            standardOutput = output
        }
        return output.toString().trim()
    }
}
