package com.floribe2000.climbinggear.client.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import kotlinx.datetime.TimeZoneContext
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

/** Looks for due items once a day, also if the app is not open and after the device was restarted. */
class ReminderJob(
    private val context: Context,
) {
    /**
     * Call it again in every run. Otherwise the next one is 24 hours after the end of the last one, so the time of day
     * moves a little further every day.
     */
    fun schedule() {
        val next = nextReminderTime(Clock.System.now(), TimeZoneContext.System.currentTimeZone())
        val request =
            PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setNextScheduleTimeOverride(next.toEpochMilliseconds())
                .build()
        WorkManager
            .getInstance(context)
            .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /**
     * Call it at every start of the app. If the user or a battery saver has forced the app to stop, Android has
     * forgotten the job, and WorkManager plans it again as soon as it starts.
     */
    fun restore() {
        WorkManager.getInstance(context)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    companion object {
        const val NAME = "reminders"
    }
}

/** Installed apps have stored the name of this class. After a change of it they would not remind anybody any more. */
class ReminderWorker(
    context: Context,
    parameters: WorkerParameters,
    private val remind: suspend () -> Unit,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        remind()
        return Result.success()
    }
}

/** @param remind what to do once a day */
class ReminderWorkerFactory(
    private val remind: suspend () -> Unit,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? =
        if (workerClassName == ReminderWorker::class.java.name) {
            ReminderWorker(appContext, workerParameters, remind)
        } else {
            null
        }
}
