package com.mea.todoapp.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keeps what is drawn here in [layer], from where it can be turned into a picture. */
fun Modifier.keepIn(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/** Lets the user send [image] with another app. The file is only lent: it stays in the cache of this one. */
suspend fun Context.share(image: ImageBitmap, name: String) {
    val uri = withContext(Dispatchers.IO) {
        val file = File(cacheDir, "shared").apply { mkdirs() }.resolve("$name.png")
        file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(this@share, "$packageName.files", file)
    }
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The preview in the share sheet reads it from here.
    send.clipData = ClipData.newRawUri(null, uri)
    startActivity(Intent.createChooser(send, null))
}
