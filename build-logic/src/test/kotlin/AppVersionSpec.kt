import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class AppVersionSpec :
    FunSpec({
        fun git(
            describe: String,
            commits: Int = 57,
            shallow: Boolean = false,
        ) = GitState(commits, describe, shallow)

        test("a release tag build gets exactly one more than the main build of the same commit") {
            val main = AppVersion.from(git("v1.2.0"))
            val tag = AppVersion.from(git("v1.2.0"), releaseTag = "v1.2.0")

            main.code shouldBe 114
            tag.code shouldBe main.code + 1
        }

        test("the next commit gets a higher code than a release") {
            val release = AppVersion.from(git("v1.2.0", commits = 57), releaseTag = "v1.2.0")
            val next = AppVersion.from(git("v1.2.0-1-gabc1234", commits = 58))

            next.code shouldBe release.code + 1
        }

        test("a tagged commit has the bare version as its name") {
            AppVersion.from(git("v1.2.0")).name shouldBe "1.2.0"
            AppVersion.from(git("v1.2.0"), releaseTag = "v1.2.0").name shouldBe "1.2.0"
            AppVersion.from(git("v1.2.0"), releaseTag = "v1.2.0-rc.1").name shouldBe "1.2.0-rc.1"
        }

        test("an untagged commit keeps the description from git") {
            AppVersion.from(git("v0.3.0-14-gabc1234")).name shouldBe "v0.3.0-14-gabc1234"
            AppVersion.from(git("abc1234")).name shouldBe "abc1234"
        }

        test("the version name can be overridden") {
            AppVersion.from(git("abc1234"), nameOverride = "9.9.9").name shouldBe "9.9.9"
        }

        test("a shallow checkout fails with a hint") {
            shouldThrow<IllegalStateException> {
                AppVersion.from(git("abc1234", shallow = true))
            }.message shouldContain "fetch-depth: 0"
        }
    })
