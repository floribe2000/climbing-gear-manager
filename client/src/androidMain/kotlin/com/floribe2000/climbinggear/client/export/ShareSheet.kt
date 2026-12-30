package com.floribe2000.climbinggear.client.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.floribe2000.climbinggear.core.Ids
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.time.Duration.Companion.days

/**
 * Lets the user choose another app that saves or sends the file.
 *
 * The app needs a `FileProvider` with the authority `<application id>.files` that offers the directory `shared` of the
 * cache.
 */
class ShareSheet(
    private val context: Context,
) : FileSharing {
    override suspend fun share(file: SharedFile) {
        val chooser = Intent.createChooser(sendIntent(file.mimeType, store(file)), null)
        context.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun sendIntent(
        mimeType: String,
        uri: Uri,
    ): Intent =
        Intent(Intent.ACTION_SEND)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // The share sheet itself may only read the file for its preview if it is in the clip data as well.
            .apply { clipData = ClipData.newRawUri(null, uri) }

    /**
     * Every file gets an address of its own, so that an app that was allowed to read one cannot read the next one. Old
     * files are removed here, because nobody else does it. Newer ones may still be in use, for example by an upload.
     */
    suspend fun store(file: SharedFile): Uri =
        withContext(Dispatchers.IO) {
            val all = File(context.cacheDir, "shared")
            val yesterday = System.currentTimeMillis() - 1.days.inWholeMilliseconds
            all.listFiles { it.lastModified() < yesterday }?.forEach { it.deleteRecursively() }
            val target = File(File(all, Ids.new()).apply { mkdirs() }, file.name).apply { writeText(file.content) }
            FileProvider.getUriForFile(context, "${context.packageName}.files", target)
        }
}
