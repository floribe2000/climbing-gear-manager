package com.floribe2000.climbinggear.client.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
        val uri = store(file)
        val send =
            Intent(Intent.ACTION_SEND)
                .setType(file.mimeType)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TITLE, file.name)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The share sheet itself may only read the file for its preview if it is in the clip data as well.
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Keeps only the newest file, because nobody deletes them otherwise. */
    suspend fun store(file: SharedFile): Uri =
        withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "shared")
            directory.deleteRecursively()
            directory.mkdirs()
            val target = File(directory, file.name).apply { writeText(file.content) }
            FileProvider.getUriForFile(context, "${context.packageName}.files", target)
        }
}
