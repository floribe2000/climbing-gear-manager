// Versions the Android app from git, see docs/CI.md §3 and §4. `-Pversion=1.2.0` overrides the version name.
val appVersion = appVersion()

pluginManager.withPlugin("com.android.application") { versionAndroidApp(appVersion) }
