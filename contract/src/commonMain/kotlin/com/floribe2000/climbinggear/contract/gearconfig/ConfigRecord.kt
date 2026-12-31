package com.floribe2000.climbinggear.contract.gearconfig

import com.floribe2000.climbinggear.core.sync.SyncRecord

/**
 * Something that is the same for everybody: maintained by admins, readable by everybody.
 *
 * @property sortOrder position in the list that the user sees
 * @property archived not offered any more, but still there for whatever refers to it
 */
interface ConfigRecord : SyncRecord {
    val sortOrder: Int
    val archived: Boolean
}
