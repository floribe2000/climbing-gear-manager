package com.floribe2000.climbinggear.client.reminders

import org.koin.dsl.module

/** @param platform null if it cannot remind anybody */
fun remindersModule(platform: ReminderPlatform?) =
    module {
        if (platform != null) {
            single { platform.switch }
            single {
                DueReminders(get(), get(), get(), get(), get(), platform.memory, platform.notifications, get())
            }
        }
    }
