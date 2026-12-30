package com.floribe2000.climbinggear.client.account.api

import kotlinx.coroutines.flow.Flow

/** What the user has chosen for all devices. */
interface Settings {
    /** How many days before a check or a replacement is due it counts as due soon. */
    val dueSoonWindowDays: Flow<Int>
}
