package com.floribe2000.climbinggear.android

import android.app.Application
import androidx.core.content.pm.PackageInfoCompat
import com.floribe2000.climbinggear.client.shell.AndroidApp
import com.floribe2000.climbinggear.client.shell.AppConfig

/** Holds everything that has to survive when the activity is recreated, for example after a rotation. */
class GearApplication : Application() {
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
}
