package com.floribe2000.climbinggear.client.reminders

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.floribe2000.climbinggear.client.R
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.reminders_channel
import org.jetbrains.compose.resources.getString

/** One notification per inventory. Touching it starts the app with the address of the page. */
class AndroidNotifications(
    private val context: Context,
) : ReminderNotifications {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** The user has turned off all notifications of this app, or only the reminders. */
    val areBlocked: Boolean
        get() =
            !manager.areNotificationsEnabled() ||
                manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE

    // The daily job checks first whether notifications are blocked, and without the permission nothing happens here.
    @SuppressLint("MissingPermission")
    override suspend fun show(
        notice: Notice,
        isNews: Boolean,
    ) {
        val tag = notice.clubId ?: OWN
        if (!isNews && manager.activeNotifications.none { it.id == ID && it.tag == tag }) return
        val name = getString(Res.string.reminders_channel)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT),
        )
        manager.notify(tag, ID, build(notice, isNews))
    }

    private fun build(
        notice: Notice,
        isNews: Boolean,
    ): Notification =
        NotificationCompat
            .Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.reminders_notification)
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notice.text))
            .setSubText(notice.clubName)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(!isNews)
            .setContentIntent(open(notice.target.address))
            .build()

    /** The address also keeps the notifications of several inventories apart. */
    private fun open(address: String): PendingIntent {
        val start = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
        val intent =
            start
                .setData(address.toUri())
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    override fun keepOnly(clubIds: Set<String?>) {
        val tags = clubIds.map { it ?: OWN }
        manager.activeNotifications
            .filter { it.id == ID && it.tag !in tags }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    private companion object {
        const val CHANNEL = "reminders"
        const val OWN = "own"
        const val ID = 1
    }
}
