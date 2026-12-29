package com.floribe2000.climbinggear.client.core.net

import kotlinx.browser.window
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.w3c.dom.events.Event

/** Emits true when the browser gets a network and false when it loses it. */
fun networkAvailable(): Flow<Boolean> =
    callbackFlow {
        val online: (Event) -> Unit = { trySend(true) }
        val offline: (Event) -> Unit = { trySend(false) }
        window.addEventListener("online", online)
        window.addEventListener("offline", offline)
        awaitClose {
            window.removeEventListener("online", online)
            window.removeEventListener("offline", offline)
        }
    }
