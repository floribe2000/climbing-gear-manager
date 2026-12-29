package com.floribe2000.climbinggear.client.core.database

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.web.WebWorkerSQLiteDriver
import org.w3c.dom.Worker

actual fun sqliteDriver(): SQLiteDriver = WebWorkerSQLiteDriver(createWorker())

// Webpack recognises exactly this pattern and bundles the worker with everything it needs.
@OptIn(ExperimentalWasmJsInterop::class)
private fun createWorker(): Worker =
    js("""new Worker(new URL("climbing-gear-sqlite-worker/worker.js", import.meta.url), { type: "module" })""")
