package app.ark365.dados

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import app.ark365.dados.modelo.Dia
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * As fotos dos dias, na área privada do app (`files/fotos/<id>.jpg`).
 * Toda foto que entra é redesenhada num JPEG novo de no máximo 1600 px: a localização e os
 * outros dados gravados pela câmera ficam pra trás, como no app atual.
 */
class Fotos(private val pasta: File) {
    private val miniaturas = LruCache<String, Bitmap>(40)

    fun arquivo(id: String) = File(pasta, "$id.jpg")

    /** Lê a imagem escolhida e guarda a versão reduzida. Devolve o id da foto. */
    fun guardar(resolver: ContentResolver, origem: Uri): String {
        val imagem = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, origem)) { decoder, info, _ ->
            val (w, h) = info.size.width to info.size.height
            val escala = min(1f, MAX_LADO.toFloat() / max(w, h))
            if (escala < 1f) decoder.setTargetSize(max(1, (w * escala).roundToInt()), max(1, (h * escala).roundToInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        // imagem com transparência ganha fundo branco, como no app atual
        val final = if (!imagem.hasAlpha()) imagem else Bitmap.createBitmap(imagem.width, imagem.height, Bitmap.Config.ARGB_8888).also {
            Canvas(it).apply { drawColor(Color.WHITE); drawBitmap(imagem, 0f, 0f, null) }
        }
        val id = novoId()
        pasta.mkdirs()
        val temporario = File(pasta, "$id.tmp")
        temporario.outputStream().use { final.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        if (!temporario.renameTo(arquivo(id))) throw IllegalStateException("não consegui guardar a foto")
        return id
    }

    /** Versão pequena pra mostrar em grade. Fica em memória enquanto o app está aberto. */
    fun miniatura(id: String, lado: Int = 360): Bitmap? {
        miniaturas.get(id)?.let { return it }
        return carregar(id, lado)?.also { miniaturas.put(id, it) }
    }

    /** A foto no tamanho da tela. */
    fun grande(id: String, lado: Int): Bitmap? = carregar(id, lado)

    private fun carregar(id: String, lado: Int): Bitmap? {
        val f = arquivo(id)
        if (!f.isFile) return null
        val medida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, medida)
        var amostra = 1
        while (max(medida.outWidth, medida.outHeight) / (amostra * 2) >= lado) amostra *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = amostra })
    }

    /** Apaga fotos que nenhum dia usa mais (e sobras de gravação). Só mexe no que tem mais de uma hora. */
    fun limparSoltas(usadas: Set<String>) {
        val limite = System.currentTimeMillis() - 60 * 60 * 1000
        pasta.listFiles()?.forEach { f ->
            if (f.lastModified() > limite) return@forEach
            val solta = f.name.endsWith(".tmp") || (f.name.endsWith(".jpg") && f.name.removeSuffix(".jpg") !in usadas)
            if (solta) f.delete()
        }
    }

    companion object {
        /**
         * As fotos que algum dia usa, a partir do JSON de cada dia. Devolve null se algum dia não deu
         * pra ler: sem saber quais fotos são dele, o certo é não apagar nenhuma.
         */
        fun emUso(dias: List<String>): Set<String>? =
            dias.flatMap { d -> runCatching { Dia.deJson(d).fotos }.getOrElse { return null } }.toSet()

        /** Apaga sobras com mais de uma hora: uma foto original da câmera, um backup que parou no meio. */
        fun limparTemporarios(pastas: List<File>, agora: Long = System.currentTimeMillis()) {
            for (pasta in pastas) pasta.walkBottomUp().filter { it.isFile && it.lastModified() < agora - 60 * 60 * 1000 }.forEach { it.delete() }
        }

        const val MAX_LADO = 1600
        const val MAX_POR_DIA = 9

        // mesmo jeito de id do app atual: "f" + hora em base 36 + 6 letras ao acaso
        fun novoId(): String {
            val letras = "0123456789abcdefghijklmnopqrstuvwxyz"
            return "f" + System.currentTimeMillis().toString(36) + (1..6).map { letras[Random.nextInt(letras.length)] }.joinToString("")
        }
    }
}
