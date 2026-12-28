@file:Suppress("PackageDirectoryMismatch")
package androidx.compose.ui.graphics

import org.jetbrains.skia.Image

fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap = Image.makeFromEncoded(bytes).toComposeImageBitmap()
