package app.ark365.progresso

import app.ark365.dados.modelo.JSON
import app.ark365.dados.modelo.dataValida
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

/** Uma meta de longo prazo, no formato do app atual ("goals" no backup). */
@Serializable
data class Meta(
    @SerialName("id") val id: String,
    @SerialName("title") val titulo: String = "",
    @SerialName("why") val porque: String = "",
    @SerialName("notes") val anotacoes: String = "",
    /** Prazo como "2027-03-01", ou vazio. */
    @SerialName("by") val prazoTexto: String = "",
    /** Hábito ligado: os relatórios avisam quando ele fica pra trás. */
    @SerialName("habit") val habito: String = "",
    @SerialName("done") val concluida: Boolean = false,
    @SerialName("steps") val passos: List<Passo> = emptyList(),
) {
    val prazo: LocalDate? get() = dataValida(prazoTexto)
}

@Serializable
data class Passo(@SerialName("t") val texto: String, @SerialName("d") val feito: Boolean = false)

/** Uma carta pro futuro ("letters"). Fica lacrada até [abre]; [aberta] é o dia em que foi lida. */
@Serializable
data class Carta(
    @SerialName("id") val id: String,
    @SerialName("at") val escrita: String,
    @SerialName("t") val texto: String,
    @SerialName("open") val abre: String,
    @SerialName("sur") val surpresa: Boolean = false,
    @SerialName("op") val aberta: String = "",
)

/** A revisão de uma semana ("reviews"): três respostas. [semana] é a segunda-feira. */
@Serializable
data class Revisao(
    @SerialName("wk") val semana: String,
    @SerialName("at") val feita: String,
    @SerialName("a") val respostas: List<String> = emptyList(),
)

/** Onde cada lista fica guardada, com as chaves do backup do app atual. */
object Documentos {
    const val METAS = "goals"
    const val CARTAS = "extra.letters"
    const val REVISOES = "extra.reviews"

    // cada item é lido sozinho: um estragado não apaga os outros
    fun <T> ler(e: JsonElement?, s: KSerializer<T>): List<T> = (e as? JsonArray).orEmpty().mapNotNull { runCatching { JSON.decodeFromJsonElement(s, it) }.getOrNull() }

    fun <T> escrever(l: List<T>, s: KSerializer<T>): JsonElement = JSON.encodeToJsonElement(ListSerializer(s), l)

    fun novoId(prefixo: String = "g"): String = prefixo + System.currentTimeMillis().toString(36) + Random.nextInt(36 * 36 * 36 * 36).toString(36)
}

/** Os marcos do desafio, como no app atual. */
val MARCOS = listOf(7, 30, 50, 100, 150, 200, 250, 300, 365)

object Marcos {
    /** Marcos já alcançados que ainda não foram mostrados. */
    fun novos(inicio: LocalDate, hoje: LocalDate, vistos: Set<Int>): List<Int> {
        val n = (hoje.toEpochDay() - inicio.toEpochDay()).toInt() + 1
        return MARCOS.filter { it <= n && it !in vistos }
    }

    /** Os marcos até hoje (quem começa com o Dia 1 no passado não ganha todos de uma vez). */
    fun ate(inicio: LocalDate, hoje: LocalDate): List<Int> = novos(inicio, hoje, emptySet())
}

object Cartas {
    /** A primeira carta lacrada cuja data já chegou. */
    fun chegou(cartas: List<Carta>, hoje: LocalDate): Carta? =
        cartas.firstOrNull { it.aberta.isEmpty() && (dataValida(it.abre)?.let { d -> d <= hoje } ?: false) }

    /** Surpresa: um dia qualquer entre 3 e 12 meses (90 a 365 dias), sem aviso. */
    fun dataSurpresa(hoje: LocalDate, aleatorio: Random = Random): LocalDate = hoje.plusDays(90L + aleatorio.nextInt(276))
}

object Revisoes {
    /**
     * A semana que pede revisão: a atual no domingo, a anterior na segunda e na terça.
     * Nenhuma se já foi feita ou se a semana é toda antes do Dia 1.
     */
    fun pendente(hoje: LocalDate, inicio: LocalDate, feitas: List<Revisao>): LocalDate? {
        val segunda = hoje.minusDays((hoje.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
        val semana = when (hoje.dayOfWeek) {
            DayOfWeek.SUNDAY -> segunda
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY -> segunda.minusWeeks(1)
            else -> return null
        }
        if (semana.plusDays(6) < inicio || feitas.any { it.semana == semana.toString() }) return null
        return semana
    }

    val PERGUNTAS = listOf("O que foi melhor nessa semana?", "O que te travou, e por quê?", "Uma coisa pra focar na próxima semana")
}
