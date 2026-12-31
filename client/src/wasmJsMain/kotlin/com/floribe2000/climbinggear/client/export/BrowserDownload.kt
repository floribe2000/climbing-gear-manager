@file:OptIn(ExperimentalWasmJsInterop::class)

package com.floribe2000.climbinggear.client.export

import kotlin.js.ExperimentalWasmJsInterop

object BrowserDownload : FileSharing {
    override suspend fun share(file: SharedFile) = download(file.name, file.mimeType, file.content)
}

private fun download(
    name: String,
    mimeType: String,
    content: String,
) {
    js(
        """
        const url = URL.createObjectURL(new Blob([content], { type: mimeType }));
        const link = document.createElement('a');
        link.href = url;
        link.download = name;
        link.click();
        // Not right away, because some browsers start the download later.
        setTimeout(() => URL.revokeObjectURL(url), 60000);
        """,
    )
}
