package app.ark365.backup

import app.ark365.dados.modelo.JSON
import kotlinx.serialization.json.JsonObject
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipFile

/** Um backup lido: o JSON e as fotos, já guardadas numa pasta temporária (id da foto → arquivo). */
class BackupLido(val json: JsonObject, val fotos: Map<String, File>)

/** Precisa de senha pra abrir. */
class PrecisaSenha : IOException("precisa de senha")

/**
 * Lê os três jeitos de backup do app atual: o arquivo com senha (`.ark`), o zip com fotos e o texto.
 * Tudo passa por arquivos temporários, então um backup grande não precisa caber na memória.
 */
object LeitorBackup {
    private const val MAX_JSON = 64L * 1024 * 1024
    private const val MAX_FOTO = 30L * 1024 * 1024
    private const val MAX_ITENS = 10_000
    private val NOME_FOTO = Regex("""fotos/\d{4}-\d{2}-\d{2}_([A-Za-z0-9_.-]{4,80})\.jpg""")

    fun temSenha(entrada: InputStream): Boolean = Cofre.temSenha(entrada.readNBytes(8))

    /** [pasta] precisa estar vazia; quem chama apaga ela depois de importar. */
    fun ler(entrada: InputStream, senha: String?, pasta: File): BackupLido {
        pasta.mkdirs()
        val bruto = File(pasta, "backup.bin")
        val fluxo = BufferedInputStream(entrada).apply { mark(16) }
        val cifrado = Cofre.temSenha(fluxo.readNBytes(8))
        fluxo.reset()
        bruto.outputStream().use { saida ->
            if (cifrado) Cofre.abrir(fluxo, saida, senha ?: throw PrecisaSenha()) else fluxo.copyTo(saida)
        }
        val inicio = bruto.inputStream().use { it.readNBytes(4) }
        val ehZip = inicio.size == 4 && inicio[0] == 'P'.code.toByte() && inicio[1] == 'K'.code.toByte() && inicio[2].toInt() == 3 && inicio[3].toInt() == 4
        return if (ehZip) lerZip(bruto, pasta) else BackupLido(lerJson(bruto.inputStream(), bruto.length()), emptyMap())
    }

    private fun lerZip(arquivo: File, pasta: File): BackupLido {
        val pastaFotos = File(pasta, "fotos").apply { mkdirs() }
        var json: JsonObject? = null
        val fotos = mutableMapOf<String, File>()
        ZipFile(arquivo).use { zip ->
            if (zip.size() > MAX_ITENS) throw NaoEhBackup()
            for (item in zip.entries()) {
                if (item.isDirectory) continue
                val nome = item.name.replace('\\', '/') // o zip do Windows usa barra invertida
                when {
                    nome == "backup.json" -> json = lerJson(zip.getInputStream(item), item.size)
                    else -> {
                        val id = NOME_FOTO.matchEntire(nome)?.groupValues?.get(1) ?: continue
                        val destino = File(pastaFotos, "$id.jpg")
                        zip.getInputStream(item).use { copiarComLimite(it, destino, MAX_FOTO) }
                        fotos[id] = destino
                    }
                }
            }
        }
        return BackupLido(json ?: throw NaoEhBackup(), fotos)
    }

    private fun lerJson(entrada: InputStream, tamanho: Long): JsonObject {
        if (tamanho > MAX_JSON) throw NaoEhBackup()
        val bytes = entrada.use { it.readNBytes(MAX_JSON.toInt() + 1) }
        if (bytes.size > MAX_JSON) throw NaoEhBackup()
        val texto = String(bytes, Charsets.UTF_8).removePrefix("﻿").trim()
        return runCatching { JSON.parseToJsonElement(texto) as JsonObject }.getOrNull() ?: throw NaoEhBackup()
    }

    private fun copiarComLimite(entrada: InputStream, destino: File, limite: Long) {
        destino.outputStream().use { saida ->
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = entrada.read(buf)
                if (n < 0) break
                total += n
                if (total > limite) throw NaoEhBackup()
                saida.write(buf, 0, n)
            }
        }
    }
}
