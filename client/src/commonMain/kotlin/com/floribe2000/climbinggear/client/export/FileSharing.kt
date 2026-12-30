package com.floribe2000.climbinggear.client.export

class SharedFile(
    val name: String,
    val mimeType: String,
    val content: String,
)

/** Hands a file over to the user: Android asks what to do with it, a browser downloads it. */
fun interface FileSharing {
    suspend fun share(file: SharedFile)
}
