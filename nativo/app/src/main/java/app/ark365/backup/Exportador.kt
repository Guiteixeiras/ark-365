package app.ark365.backup

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.JSON
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Monta o backup no mesmo formato do app atual: um zip com o `backup.json`
 * (`{desafio365:3, settings, entries, goals, extra}`) e as fotos em `fotos/<data>_<id>.jpg`.
 * O app atual abre o que sai daqui, e o app novo abre o que sai de lá.
 */
object Exportador {
    private val EXTRAS = listOf("routines", "reviews", "letters", "exmeta", "alimentos", "jejuns")

    fun json(ajustes: JsonObject, dias: Map<LocalDate, Dia>, documentos: Map<String, JsonElement>): JsonObject = buildJsonObject {
        put("desafio365", JsonPrimitive(3))
        put("settings", ajustes)
        put("entries", buildJsonObject {
            dias.toSortedMap().forEach { (d, dia) -> put(d.toString(), JSON.encodeToJsonElement(Dia.serializer(), dia)) }
        })
        put("goals", documentos["goals"] ?: JsonArray(emptyList()))
        put("extra", buildJsonObject {
            for (k in EXTRAS) put(k, documentos["extra.$k"] ?: if (k == "exmeta") JsonObject(emptyMap()) else JsonArray(emptyList()))
        })
    }

    /** As fotos de cada dia, com o nome que elas têm dentro do zip. Foto sem arquivo fica de fora. */
    fun fotos(dias: Map<LocalDate, Dia>, arquivo: (String) -> File): List<Pair<String, File>> =
        dias.toSortedMap().flatMap { (d, dia) -> dia.fotos.mapNotNull { id -> arquivo(id).takeIf { it.isFile }?.let { "fotos/${d}_$id.jpg" to it } } }

    fun zip(saida: OutputStream, json: JsonObject, fotos: List<Pair<String, File>>) {
        val zip = ZipOutputStream(saida)
        zip.setLevel(Deflater.BEST_SPEED) // foto já vem comprimida: não adianta apertar mais
        zip.putNextEntry(ZipEntry("backup.json"))
        zip.write(json.toString().toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        for ((nome, arquivo) in fotos) {
            zip.putNextEntry(ZipEntry(nome))
            arquivo.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }
}
