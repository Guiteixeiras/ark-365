package app.ark365.dados.modelo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate

/**
 * O que as telas precisam dos ajustes. O documento inteiro (com campos que ainda não têm tela,
 * como o bichinho e as metas de comida) fica guardado como veio, pra voltar igual no backup.
 */
data class Ajustes(
    val inicio: LocalDate,
    val habitos: List<String>,
    val porque: String,
) {
    /** Dia do desafio (1 a 365) numa data. Antes do início dá 0 ou menos. */
    fun diaNumero(data: LocalDate): Int = (data.toEpochDay() - inicio.toEpochDay()).toInt() + 1

    val fim: LocalDate get() = inicio.plusDays(364)

    companion object {
        fun de(json: String): Ajustes? = runCatching { de(JSON.parseToJsonElement(json).jsonObject) }.getOrNull()

        fun de(o: JsonObject): Ajustes? {
            val inicio = dataValida((o["start"] as? JsonPrimitive)?.contentOrNull) ?: return null
            val habitos = (o["habits"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
            return Ajustes(
                inicio = inicio,
                habitos = habitos.ifEmpty { listOf("Academia") },
                porque = (o["why"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            )
        }
    }
}

/** "2026-12-01" vira data; qualquer outra coisa vira null. */
fun dataValida(texto: String?): LocalDate? =
    if (texto != null && Regex("""\d{4}-\d{2}-\d{2}""").matches(texto)) runCatching { LocalDate.parse(texto) }.getOrNull() else null
