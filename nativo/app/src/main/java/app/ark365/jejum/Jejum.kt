package app.ark365.jejum

import app.ark365.dados.modelo.JSON
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Um jejum que terminou ("jejuns" no backup do app atual). Horas em milissegundos. */
@Serializable
data class JejumFeito(
    @SerialName("ini") val inicio: Long,
    @SerialName("fim") val fim: Long,
    @SerialName("h") val horas: Int,
) {
    val completo: Boolean get() = fim - inicio >= horas * Jejuns.HORA
}

/** O jejum rodando agora ("jejum" nos ajustes). */
data class JejumAtivo(val inicio: Long, val horas: Int) {
    val fim: Long get() = inicio + horas * Jejuns.HORA
}

/** As contas do jejum, iguais às do app atual. */
object Jejuns {
    const val HORA = 3_600_000L
    const val CHAVE = "extra.jejuns"
    val OPCOES = listOf(12, 14, 16, 18, 20)

    /** Fecha o jejum: entra no histórico se durou 10 minutos ou mais. Guarda os últimos 400. */
    fun encerrar(historico: List<JejumFeito>, ativo: JejumAtivo, agora: Long): List<JejumFeito> =
        if (agora - ativo.inicio >= 10 * 60_000) (historico + JejumFeito(ativo.inicio, agora, ativo.horas)).takeLast(400) else historico

    /** "Comecei mais cedo": a última refeição foi nessa hora, hoje ou (se ainda não chegou) ontem. */
    fun inicioMaisCedo(agora: LocalDateTime, hora: LocalTime): LocalDateTime {
        val hoje = agora.toLocalDate().atTime(hora)
        return if (hoje.isAfter(agora)) hoje.minusDays(1) else hoje
    }

    /** 16h05 */
    fun horasEMinutos(ms: Long): String {
        val m = maxOf(0, Math.round(ms / 60000.0))
        return "${m / 60}h%02d".format(m % 60)
    }

    /** 15:42:07 */
    fun cronometro(ms: Long): String {
        val s = maxOf(0, ms / 1000)
        return "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
    }

    fun data(ms: Long): LocalDateTime = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime()

    fun ler(e: JsonElement?): List<JejumFeito> = (e as? JsonArray).orEmpty().mapNotNull {
        runCatching { JSON.decodeFromJsonElement(JejumFeito.serializer(), it) }.getOrNull()?.takeIf { j -> j.inicio > 1e12 && j.fim > j.inicio }
    }

    fun escrever(l: List<JejumFeito>): JsonElement = JSON.encodeToJsonElement(ListSerializer(JejumFeito.serializer()), l)
}
