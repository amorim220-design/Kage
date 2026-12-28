@file:Suppress("PackageDirectoryMismatch", "UNUSED_PARAMETER")
package android.graphics

import java.io.InputStream

// O pouco de Android que o carregador de imagens e os números de dano usam, só para o simulador.
class Bitmap(val bytes: ByteArray) { enum class Config { ARGB_8888 } }
object BitmapFactory {
    class Options { var inPreferredConfig: Bitmap.Config? = null; var inScaled = true }
    fun decodeStream(s: InputStream, r: Any?, o: Options?): Bitmap? = Bitmap(s.readBytes())
}
object Color {
    const val BLACK = -0x1000000
    fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
}
class Typeface { companion object { val DEFAULT_BOLD = Typeface() } }
class Paint(flags: Int = 0) {
    enum class Align { CENTER }
    enum class Style { FILL, STROKE }
    var color = 0; var textSize = 12f; var textAlign = Align.CENTER; var isFakeBoldText = false; var isAntiAlias = false
    var style = Style.FILL; var strokeWidth = 0f; var typeface: Typeface? = null; var letterSpacing = 0f
    fun setShadowLayer(r: Float, x: Float, y: Float, c: Int) {}
    companion object { const val ANTI_ALIAS_FLAG = 1 }
}
