package com.floribe2000.climbinggear.android

import android.app.Application
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.Configuration
import com.floribe2000.climbinggear.client.reminders.ReminderWorkerFactory
import com.floribe2000.climbinggear.client.shell.AndroidApp
import com.floribe2000.climbinggear.client.shell.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Holds everything that has to survive when the activity is recreated, for example after a rotation. */
class GearApplication :
    Application(),
    Configuration.Provider {
    val app: AndroidApp by lazy {
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        AndroidApp(
            context = this,
            config = AppConfig(serverUrl = BuildConfig.SERVER_URL, issuer = BuildConfig.OIDC_ISSUER),
            versionName = packageInfo.versionName.orEmpty(),
            versionCode = PackageInfoCompat.getLongVersionCode(packageInfo).toInt(),
            isDebuggable = BuildConfig.DEBUG,
        )
    }

    /** The daily job can be the reason why Android starts the app. */
    override val workManagerConfiguration: Configuration
        get() =
            Configuration
                .Builder()
                .setWorkerFactory(ReminderWorkerFactory { withContext(Dispatchers.Main) { app }.remind() })
                .build()
}
