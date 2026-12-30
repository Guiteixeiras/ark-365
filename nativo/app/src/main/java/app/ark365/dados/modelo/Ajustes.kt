package app.ark365.dados.modelo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import app.ark365.jejum.JejumAtivo
import app.ark365.jejum.Jejuns
import java.time.LocalDate

/** O bichinho adotado. Fica nos ajustes, no mesmo formato do app atual ("pet"). */
data class Pet(
    val especie: String,
    val nome: String,
    val acessorio: String = "",
    /** Dia da adoção: os dias antes dele não fazem o bichinho adoecer. */
    val desde: LocalDate? = null,
    /** Usa uma imagem escolhida pela pessoa no lugar do desenho. */
    val imagemPropria: Boolean = false,
) {
    fun paraJson(): JsonObject = buildJsonObject {
        put("esp", JsonPrimitive(especie))
        put("nome", JsonPrimitive(nome))
        put("acc", JsonPrimitive(acessorio))
        put("desde", JsonPrimitive(desde?.toString().orEmpty()))
        if (imagemPropria) put("img", JsonPrimitive(true))
    }

    companion object {
        fun de(o: JsonObject?): Pet? {
            o ?: return null
            val especie = texto(o["esp"]).takeIf { it.isNotEmpty() } ?: return null
            return Pet(
                especie = especie,
                nome = texto(o["nome"]).trim().take(16).ifEmpty { "Bichinho" },
                acessorio = texto(o["acc"]),
                desde = dataValida(texto(o["desde"])),
                imagemPropria = (o["img"] as? JsonPrimitive)?.booleanOrNull == true,
            )
        }
    }
}

/**
 * O que as telas precisam dos ajustes. O documento inteiro (com campos que ainda não têm tela,
 * como as metas de comida) fica guardado como veio, pra voltar igual no backup.
 */
data class Ajustes(
    val inicio: LocalDate,
    val habitos: List<String>,
    val porque: String,
    val pet: Pet? = null,
    val metaAgua: Int = 8,
    /** O que a pessoa escondeu ("bichinho", "jejum", ...), como no app atual. */
    val ocultos: Set<String> = emptySet(),
    /** Segundos de descanso entre as séries. */
    val descanso: Int = 90,
    /** O jejum rodando agora, se tiver. */
    val jejum: JejumAtivo? = null,
    /** Horas do próximo jejum (a última escolha). */
    val jejumHoras: Int = 16,
    /** Marcos (Dia 7, 30, 50...) que já foram mostrados. */
    val vistos: Set<Int> = emptySet(),
) {
    /** Dia do desafio (1 a 365) numa data. Antes do início dá 0 ou menos. */
    fun diaNumero(data: LocalDate): Int = (data.toEpochDay() - inicio.toEpochDay()).toInt() + 1

    val fim: LocalDate get() = inicio.plusDays(364)

    companion object {
        fun de(json: String): Ajustes? = runCatching { de(JSON.parseToJsonElement(json).jsonObject) }.getOrNull()

        fun de(o: JsonObject): Ajustes? {
            val inicio = dataValida(texto(o["start"])) ?: return null
            val habitos = (o["habits"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
            return Ajustes(
                inicio = inicio,
                habitos = habitos.ifEmpty { listOf("Academia") },
                porque = texto(o["why"]),
                pet = Pet.de(o["pet"] as? JsonObject),
                metaAgua = ((o["agua"] as? JsonPrimitive)?.doubleOrNull?.toInt() ?: 8).coerceIn(1, 30),
                ocultos = (o["ocultos"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty().toSet(),
                descanso = ((o["rest"] as? JsonPrimitive)?.doubleOrNull?.toInt() ?: 90).coerceIn(15, 600),
                jejum = (o["jejum"] as? JsonObject)?.let { j ->
                    val ini = (j["ini"] as? JsonPrimitive)?.doubleOrNull?.toLong() ?: 0L
                    val h = (j["h"] as? JsonPrimitive)?.doubleOrNull?.toInt() ?: 0
                    if (ini > 1_000_000_000_000L && ini < 4_000_000_000_000L && h in Jejuns.OPCOES) JejumAtivo(ini, h) else null
                },
                vistos = (o["seen"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull?.toInt() }.orEmpty().toSet(),
                jejumHoras = ((o["jejumH"] as? JsonPrimitive)?.doubleOrNull?.toInt())?.takeIf { it in Jejuns.OPCOES } ?: 16,
            )
        }
    }
}

private fun texto(v: kotlinx.serialization.json.JsonElement?) = (v as? JsonPrimitive)?.contentOrNull.orEmpty()

private val DATA = Regex("""\d{4}-\d{2}-\d{2}""")

/** "2026-12-01" vira data; qualquer outra coisa vira null. */
fun dataValida(texto: String?): LocalDate? =
    if (texto != null && DATA.matches(texto)) runCatching { LocalDate.parse(texto) }.getOrNull() else null
