/** Version of the app, derived from git so that the same commit always yields the same numbers. */
data class AppVersion(
    val code: Int,
    val name: String,
) {
    companion object {
        private val releaseTag = Regex("""v(\d+\.\d+\.\d+(-rc\.\d+)?)""")

        /**
         * @param describe output of `git describe --tags --always`
         * @param tagBuild whether this build publishes a release tag. It gets the next higher code, because
         * the `main` build of the same commit has already used its own one and Play refuses to see it twice.
         */
        fun from(
            git: GitState,
            tagBuild: Boolean,
            nameOverride: String? = null,
        ): AppVersion {
            check(!git.shallow) {
                "The app version needs the full git history, but this is a shallow checkout. " +
                    "Run `git fetch --unshallow --tags`, or set `fetch-depth: 0` in GitHub Actions."
            }
            return AppVersion(
                code = 2 * git.commitCount + if (tagBuild) 1 else 0,
                name = nameOverride ?: releaseTag.matchEntire(git.describe)?.groupValues?.get(1) ?: git.describe,
            )
        }
    }
}

data class GitState(
    val commitCount: Int,
    val describe: String,
    val shallow: Boolean,
) : java.io.Serializable
