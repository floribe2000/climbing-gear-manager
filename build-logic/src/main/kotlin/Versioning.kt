import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.of

// Functions instead of code in the script plugin: lambdas in a script break the configuration cache.

internal fun Project.appVersion(): Provider<AppVersion> {
    val repository = rootProject.layout.projectDirectory
    val nameOverride = providers.gradleProperty("version")
    val refType = providers.environmentVariable("GITHUB_REF_TYPE")
    return providers
        .of(GitStateSource::class) { parameters.repository.set(repository) }
        .map { git -> AppVersion.from(git, tagBuild = refType.orNull == "tag", nameOverride.orNull) }
}

internal fun Project.versionAndroidApp(version: Provider<AppVersion>) {
    extensions.getByType<ApplicationAndroidComponentsExtension>().onVariants { variant ->
        variant.outputs.forEach { output ->
            output.versionCode.set(version.map { it.code })
            output.versionName.set(version.map { it.name })
        }
    }
}
