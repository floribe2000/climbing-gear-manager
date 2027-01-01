package com.floribe2000.climbinggear.client.reminders

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The switch for reminders, which starts and stops the daily job. */
class NotificationSwitch(
    private val context: Context,
    private val notifications: AndroidNotifications,
    private val memory: ReminderMemory,
    private val job: ReminderJob,
) : ReminderSwitch {
    private val preferences = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(ReminderSwitchState(isOn = preferences.getBoolean(KEY, false)))
    private var permissionRequest: ActivityResultLauncher<String>? = null

    override val state: StateFlow<ReminderSwitchState> = mutableState.asStateFlow()

    init {
        refresh()
        if (state.value.isOn) job.restore()
    }

    /** Call it in `onCreate` of the activity, which is needed to ask for the permission. */
    fun attach(activity: ComponentActivity) {
        val request = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
        permissionRequest = request
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                /** The user may come back from the system settings. */
                override fun onResume(owner: LifecycleOwner) = refresh()

                override fun onDestroy(owner: LifecycleOwner) {
                    // After a rotation there is already the one of the next activity.
                    if (permissionRequest === request) permissionRequest = null
                }
            },
        )
    }

    override fun change(isOn: Boolean) {
        preferences.edit { putBoolean(KEY, isOn) }
        mutableState.update { it.copy(isOn = isOn) }
        if (isOn) {
            job.schedule()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && state.value.isBlocked) {
                permissionRequest?.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            job.cancel()
            // Turned on again, the user gets a complete overview the next morning.
            notifications.keepOnly(emptySet())
            memory.save(emptySet())
        }
    }

    override fun openSystemSettings() =
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )

    /** Android does not tell the app when this changes. */
    fun refresh() = mutableState.update { it.copy(isBlocked = notifications.areBlocked) }

    private companion object {
        const val KEY = "on"
    }
}
