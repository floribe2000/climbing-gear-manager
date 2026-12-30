package com.floribe2000.climbinggear.android

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.floribe2000.climbinggear.client.export.ShareSheet
import com.floribe2000.climbinggear.client.export.SharedFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShareSheetTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val shareSheet = ShareSheet(context)

    private fun store(content: String) =
        runBlocking { shareSheet.store(SharedFile("gear.json", "application/json", content)) }

    /** Fails if the manifest and the paths of the file provider do not fit the code. */
    @Test
    fun theFileProviderOffersEveryStoredFile() {
        val (first, second) = store("{ \"ä\": 1 }") to store("{}")

        val contents =
            listOf(
                first,
                second,
            ).map { uri ->
                context.contentResolver
                    .openInputStream(uri)!!
                    .reader()
                    .readText()
            }

        assertEquals(listOf("{ \"ä\": 1 }", "{}"), contents)
        assertEquals("application/json", context.contentResolver.getType(first))
    }

    @Test
    fun theChosenAppMayReadTheFile() {
        val uri = store("{}")

        val intent = shareSheet.sendIntent("application/json", uri)

        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
    }
}
