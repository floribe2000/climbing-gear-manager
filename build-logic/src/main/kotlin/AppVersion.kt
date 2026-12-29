/** Version of the app, derived from git so that the same commit always yields the same numbers. */
data class AppVersion(
    val code: Int,
    val name: String,
) {
    companion object {
        private val releaseTagFormat = Regex("""v(\d+\.\d+\.\d+(-rc\.\d+)?)""")

        private fun bareVersion(description: String) =
            releaseTagFormat.matchEntire(description)?.groupValues?.get(1) ?: description

        /**
         * @param git the state of the repository; `describe` is the output of `git describe --tags --always`
         * @param releaseTag the tag this build publishes, or null. A release gets the next higher code, because the
         * `main` build of the same commit has already used its own one and Play refuses to see it twice. For the
         * same reason only one release can be made from a commit, so a release candidate needs a commit of its own.
         */
        fun from(
            git: GitState,
            releaseTag: String? = null,
            nameOverride: String? = null,
        ): AppVersion {
            check(!git.shallow) {
                "The app version needs the full git history, but this is a shallow checkout. " +
                    "Run `git fetch --unshallow --tags`, or set `fetch-depth: 0` in GitHub Actions."
            }
            return AppVersion(
                code = 2 * git.commitCount + if (releaseTag != null) 1 else 0,
                name = nameOverride ?: bareVersion(releaseTag ?: git.describe),
            )
        }
    }
}

data class GitState(
    val commitCount: Int,
    val describe: String,
    val shallow: Boolean,
) : java.io.Serializable
