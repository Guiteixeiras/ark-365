package app.ark365.bichinho

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A imagem que a pessoa escolhe pra ser o bichinho. Fica só na área privada do app
 * (`files/bichinho/imagem.png`), reduzida e regravada, sem nada que a câmera tenha gravado junto.
 */
class ImagemPropria(private val pasta: File) {
    private val arquivo get() = File(pasta, "imagem.png")

    fun existe() = arquivo.isFile

    fun guardar(resolver: ContentResolver, origem: Uri) {
        val imagem = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, origem)) { decoder, info, _ ->
            val (w, h) = info.size.width to info.size.height
            val escala = min(1f, MAX.toFloat() / max(w, h))
            if (escala < 1f) decoder.setTargetSize(max(1, (w * escala).roundToInt()), max(1, (h * escala).roundToInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        pasta.mkdirs()
        val temporario = File(pasta, "imagem.tmp")
        temporario.outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) } // PNG guarda a transparência
        if (!temporario.renameTo(arquivo)) throw IllegalStateException("não consegui guardar a imagem")
    }

    fun carregar(): Bitmap? = if (existe()) BitmapFactory.decodeFile(arquivo.path) else null

    fun apagar() {
        arquivo.delete()
    }

    private companion object {
        const val MAX = 512
    }
}
