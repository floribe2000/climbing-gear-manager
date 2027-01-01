package com.floribe2000.climbinggear.android

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.floribe2000.climbinggear.client.reminders.AndroidNotifications
import com.floribe2000.climbinggear.client.reminders.Notice
import com.floribe2000.climbinggear.client.reminders.NotificationSwitch
import com.floribe2000.climbinggear.client.reminders.PreferencesReminderMemory
import com.floribe2000.climbinggear.client.reminders.Reminder
import com.floribe2000.climbinggear.client.reminders.ReminderJob
import com.floribe2000.climbinggear.client.reminders.ReminderWorkerFactory
import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.core.Ids
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemindersTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifications = AndroidNotifications(context)
    private var runs = 0

    private val job get() =
        WorkManager
            .getInstance(context)
            .getWorkInfosForUniqueWork(ReminderJob.NAME)
            .get()
            .single()

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val configuration =
            Configuration
                .Builder()
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(
                    ReminderWorkerFactory {
                        runs++
                        ReminderJob(context).schedule()
                    },
                ).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
    }

    @After
    fun tearDown() = manager.cancelAll()

    @Test
    fun theSwitchStartsAndStopsTheDailyJob() {
        val switch =
            NotificationSwitch(context, notifications, PreferencesReminderMemory(context), ReminderJob(context))

        switch.change(isOn = true)
        assertEquals(WorkInfo.State.ENQUEUED, job.state)
        assertTrue(job.nextScheduleTimeMillis > System.currentTimeMillis())
        assertTrue(
            NotificationSwitch(
                context,
                notifications,
                PreferencesReminderMemory(context),
                ReminderJob(context),
            ).state.value.isOn,
        )

        switch.change(isOn = false)
        assertEquals(WorkInfo.State.CANCELLED, job.state)
    }

    @Test
    fun theJobRunsAndIsPlannedForTheNextDay() {
        ReminderJob(context).schedule()
        val id = job.id

        WorkManagerTestInitHelper.getTestDriver(context)!!.setPeriodDelayMet(id)
        instrumentation.waitForIdleSync()

        assertEquals(1, runs)
        assertEquals(id, job.id)
        assertEquals(WorkInfo.State.ENQUEUED, job.state)
        assertTrue(job.nextScheduleTimeMillis > System.currentTimeMillis())
    }

    @Test
    fun everyInventoryHasOneNotification() {
        val clubId = Ids.new()
        val own = Notice(null, null, "Your gear", "1 check overdue", ReminderTarget.Dashboard())
        runBlocking {
            notifications.show(own, isNews = false)
            notifications.show(own, isNews = true)
            awaitNotifications(1)
            notifications.show(own.copy(text = "2 checks overdue"), isNews = false)
            notifications.show(
                own.copy(clubId = clubId, clubName = "Alpine club", target = ReminderTarget.Item(clubId)),
                isNews = true,
            )
        }
        awaitNotifications(2)
        val texts =
            manager.activeNotifications.map {
                it.notification.extras
                    .getString("android.text")
                    .orEmpty()
            }
        assertEquals(listOf("1 check overdue", "2 checks overdue"), texts.sorted())

        notifications.keepOnly(setOf(clubId))
        awaitNotifications(1)
        assertEquals(clubId, manager.activeNotifications.single().tag)
    }

    /** The system shows and removes notifications a moment later. */
    private fun awaitNotifications(count: Int) {
        val deadline = System.currentTimeMillis() + 5_000
        while (manager.activeNotifications.size != count && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertEquals(count, manager.activeNotifications.size)
    }

    @Test
    fun whatTheUserWasToldSurvivesARestart() {
        val told = setOf(Reminder(Ids.new(), DerivedStatus.CHECK_OVERDUE, LocalDate(2027, 1, 1)))
        PreferencesReminderMemory(context).save(told)

        assertEquals(told, PreferencesReminderMemory(context).load())
        PreferencesReminderMemory(context).save(emptySet())
    }

    /** The app is signed out here, so the page stays requested. */
    @Test
    fun aTouchedReminderReachesTheApp() {
        val page = ReminderTarget.Dashboard(DerivedStatus.CHECK_OVERDUE)
        val start = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
        instrumentation
            .startActivitySync(
                start.setData(page.address.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            ).finish()

        val container = (context.applicationContext as GearApplication).app.container
        assertEquals(page, container.requestedPage.value)
        container.onPageOpened(page)
    }
}
