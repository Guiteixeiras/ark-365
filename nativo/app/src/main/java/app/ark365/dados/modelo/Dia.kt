package app.ark365.dados.modelo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull

/**
 * Um dia do desafio. Os nomes no JSON são os mesmos do app atual (versão web),
 * então o backup vai e volta entre as duas versões sem conversão.
 */
@Serializable
data class Dia(
    @SerialName("r") val nota: Int = 0,
    @SerialName("h") val habitos: Map<String, Boolean> = emptyMap(),
    @SerialName("good") val boas: List<Item> = emptyList(),
    @SerialName("bad") val ruins: List<Item> = emptyList(),
    @SerialName("helped") val ajudou: String = "",
    @SerialName("disliked") val naoCurti: String = "",
    @SerialName("note") val anotacao: String = "",
    @SerialName("f") val sentimentos: List<String> = emptyList(),
    @SerialName("ph") val fotos: List<String> = emptyList(),
    @SerialName("sleep") val sono: Double? = null,
    @SerialName("kg") val peso: Double? = null,
    @SerialName("best") val melhorMomento: String = "",
    @SerialName("pq") val pergunta: String = "",
    @SerialName("pa") val resposta: String = "",
    @SerialName("star") val marcante: Boolean = false,
    /** Os passos feitos na Manhã ("luz", "agua"...). Só existe no app nativo; o antigo ignora. */
    @SerialName("am") val manha: List<String> = emptyList(),
    // treino e comida ainda não têm tela: ficam guardados como vieram, pra não perder nada
    @SerialName("w") val treino: JsonObject? = null,
    @SerialName("c") val comida: JsonObject? = null,
) {
    /** O dia tem alguma coisa registrada? Dias vazios não são guardados. */
    val temRegistro: Boolean
        get() = nota > 0 || boas.isNotEmpty() || ruins.isNotEmpty() || ajudou.isNotEmpty() || naoCurti.isNotEmpty() ||
            anotacao.isNotEmpty() || sentimentos.isNotEmpty() || fotos.isNotEmpty() || sono != null || peso != null ||
            melhorMomento.isNotEmpty() || resposta.isNotEmpty() || marcante || habitos.values.any { it } ||
            treino != null || comida != null || manha.isNotEmpty()

    /** Copos de água. Ficam dentro da comida, como no app atual ("c": {"a": 3}), pra o backup ser o mesmo. */
    val copos: Int get() = (comida?.get("a") as? JsonPrimitive)?.intOrNull ?: 0

    fun comCopos(n: Int): Dia {
        val temRefeicao = (comida?.get("m") as? JsonObject)?.values?.any { (it as? JsonArray)?.isNotEmpty() == true } == true
        val nova = if (n <= 0 && !temRefeicao) null else buildJsonObject {
            comida?.forEach { (k, v) -> if (k != "a") put(k, v) }
            put("a", JsonPrimitive(n.coerceIn(0, 40)))
        }
        return copy(comida = nova)
    }

    /** Escreveu alguma coisa sobre o dia (é o que deixa o bichinho alegre). */
    val escreveu: Boolean
        get() = boas.isNotEmpty() || ruins.isNotEmpty() || ajudou.isNotEmpty() || naoCurti.isNotEmpty() || anotacao.isNotEmpty() ||
            sentimentos.isNotEmpty() || fotos.isNotEmpty() || melhorMomento.isNotEmpty() || resposta.isNotEmpty() || marcante

    fun paraJson(): String = JSON.encodeToString(this)

    companion object {
        fun deJson(texto: String): Dia = JSON.decodeFromString(texto)
    }
}

/** Uma coisa boa ou ruim do dia, com o motivo (da lista) e o porquê (escrito). */
@Serializable
data class Item(
    @SerialName("t") val texto: String,
    @SerialName("m") val motivo: String = "",
    @SerialName("w") val porque: String = "",
)

/** Notas de 1 a 5, como no app atual. */
val NOTAS = listOf("", "Péssimo", "Ruim", "Ok", "Bom", "Ótimo")

/** Os sentimentos que o app conhece (chave, nome, se é bom). */
val SENTIMENTOS = listOf(
    Triple("feliz", "Feliz", true), Triple("calmo", "Calmo", true), Triple("motivado", "Motivado", true),
    Triple("grato", "Grato", true), Triple("animado", "Animado", true), Triple("confiante", "Confiante", true),
    Triple("cansado", "Cansado", false), Triple("ansioso", "Ansioso", false), Triple("triste", "Triste", false),
    Triple("irritado", "Irritado", false), Triple("sozinho", "Sozinho", false), Triple("estressado", "Estressado", false),
    Triple("entediado", "Entediado", false),
)

val JSON = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}
