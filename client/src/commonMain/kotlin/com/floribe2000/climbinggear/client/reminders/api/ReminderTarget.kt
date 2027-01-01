package com.floribe2000.climbinggear.client.reminders.api

import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.core.Ids

private const val SCHEME = "climbinggear://"
private const val ITEM = "item/"
private const val DASHBOARD = "dashboard"
private const val STATUS = "status"
private const val CLUB = "club"

/** The page that opens when the user touches a reminder. */
sealed interface ReminderTarget {
    /** How a notification stores the page, for example `climbinggear://dashboard?status=CHECK_OVERDUE`. */
    val address: String

    data class Item(
        val id: String,
    ) : ReminderTarget {
        override val address get() = "$SCHEME$ITEM$id"
    }

    /**
     * @property status show only items with this status, or null for everything that is due
     * @property clubId whose gear to show, or null for the user's own
     */
    data class Dashboard(
        val status: DerivedStatus? = null,
        val clubId: String? = null,
    ) : ReminderTarget {
        override val address: String
            get() {
                val parameters = listOfNotNull(status?.let { "$STATUS=${it.name}" }, clubId?.let { "$CLUB=$it" })
                return SCHEME + (listOf(DASHBOARD) + parameters.joinToString("&")).filter { it != "" }.joinToString("?")
            }
    }

    companion object {
        /** Null if the address leads nowhere. Any other app can send one, so nothing in it can be trusted. */
        fun parse(address: String): ReminderTarget? {
            if (!address.startsWith(SCHEME)) return null
            val page = address.removePrefix(SCHEME).substringBefore('?')
            val parameters =
                address
                    .substringAfter('?', "")
                    .split('&')
                    .associate { it.substringBefore('=') to it.substringAfter('=', "") }
            return when {
                page == DASHBOARD -> {
                    Dashboard(
                        status = DerivedStatus.entries.find { it.name == parameters[STATUS] },
                        clubId = parameters[CLUB]?.takeIf(Ids::isValid),
                    )
                }

                page.startsWith(ITEM) -> {
                    page.removePrefix(ITEM).takeIf(Ids::isValid)?.let(::Item)
                }

                else -> {
                    null
                }
            }
        }
    }
}
