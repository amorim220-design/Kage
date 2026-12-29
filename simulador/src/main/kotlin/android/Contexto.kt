@file:Suppress("PackageDirectoryMismatch")
package android.content

import java.io.File

class Context(private val raiz: File) {
    val assets = Assets()
    inner class Assets { fun open(p: String) = File(raiz, p).inputStream(); fun list(p: String): Array<String>? = File(raiz, p).list() }
}
