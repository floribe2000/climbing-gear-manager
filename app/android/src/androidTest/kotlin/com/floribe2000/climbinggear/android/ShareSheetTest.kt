package com.floribe2000.climbinggear.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.floribe2000.climbinggear.client.export.ShareSheet
import com.floribe2000.climbinggear.client.export.SharedFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShareSheetTest {
    /** Fails if the manifest and the paths of the file provider do not fit the code. */
    @Test
    fun otherAppsCanReadAnExportedFile() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext

            val uri = ShareSheet(context).store(SharedFile("gear.json", "application/json", "{ \"ä\": 1 }"))

            val content = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            assertEquals("{ \"ä\": 1 }", content)
            assertEquals("application/json", context.contentResolver.getType(uri))
        }
}
