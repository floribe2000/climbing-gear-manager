package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.OwnerType
import com.floribe2000.climbinggear.core.sync.SyncRecord
import com.floribe2000.climbinggear.server.core.sync.SyncTable
import org.jetbrains.exposed.v1.core.Op

/** A table with records that are the same for everybody. */
internal abstract class GlobalSyncTable<T : SyncRecord>(
    name: String,
) : SyncTable<T>(name) {
    /** Everybody gets them together with their own records, so not again with every club. */
    override fun visibleTo(owner: OwnerRef): Op<Boolean> = if (owner.type == OwnerType.USER) Op.TRUE else Op.FALSE
}
