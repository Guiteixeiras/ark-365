package app.ark365.backup

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import app.ark365.dados.modelo.SENTIMENTOS
import app.ark365.dados.modelo.dataValida
import app.ark365.manha.Passo
import app.ark365.progresso.Marcos
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.io.IOException
import java.time.LocalDate
import kotlin.math.floor

/** O arquivo não tem cara de backup do Ark 365. */
class NaoEhBackup : IOException("não é backup")

/** O que sai de um backup, já limpo e pronto pra guardar. */
data class BackupConvertido(
    val dias: Map<LocalDate, Dia>,
    /** O documento de ajustes como veio (só se tiver um Dia 1 válido). */
    val ajustes: JsonObject?,
    /** Metas, rotinas, cartas, revisões e o resto, guardados como vieram pras próximas etapas. */
    val documentos: Map<String, JsonElement>,
)

/**
 * Converte o JSON do backup do app atual (`{desafio365:3, settings, entries, goals, extra}`).
 * Segue as mesmas regras de limpeza da versão web: o que não fizer sentido é descartado,
 * nunca quebra a importação.
 */
object Importador {
    private val ID_FOTO = Regex("""[A-Za-z0-9_.-]{4,80}""")
    private val EXTRAS = listOf("routines", "reviews", "letters", "exmeta", "alimentos", "jejuns")

    fun converter(backup: JsonObject): BackupConvertido {
        val entradas = backup["entries"] as? JsonObject ?: throw NaoEhBackup()
        val dias = entradas.mapNotNull { (data, valor) ->
            val d = dataValida(data) ?: return@mapNotNull null
            val dia = dia(valor)
            if (dia.temRegistro) d to dia else null
        }.toMap()

        val ajustes = (backup["settings"] as? JsonObject)?.takeIf { dataValida(texto(it["start"])) != null }

        val documentos = buildMap {
            (backup["goals"] as? JsonArray)?.let { put("goals", it) }
            (backup["extra"] as? JsonObject)?.let { extra ->
                for (k in EXTRAS) extra[k]?.takeIf { it is JsonArray || it is JsonObject }?.let { put("extra.$k", it) }
            }
        }
        return BackupConvertido(dias, ajustes, documentos)
    }

    /** Um dia vindo do backup, com as mesmas regras do `clean()` da versão web. */
    fun dia(v: JsonElement?): Dia {
        val o = v as? JsonObject ?: return Dia()
        val nota = numero(o["r"])?.takeIf { it in 1.0..5.0 }?.let { arredonda(it).toInt() } ?: 0
        val sentimentosValidos = SENTIMENTOS.map { it.first }.toSet()
        return Dia(
            nota = nota,
            habitos = (o["h"] as? JsonObject)?.mapValues { verdade(it.value) }.orEmpty(),
            boas = itens(o["good"]),
            ruins = itens(o["bad"]),
            ajudou = texto(o["helped"]),
            naoCurti = texto(o["disliked"]),
            anotacao = texto(o["note"]),
            sentimentos = (o["f"] as? JsonArray)?.map { texto(it) }?.filter { it in sentimentosValidos }.orEmpty(),
            fotos = (o["ph"] as? JsonArray)?.map { texto(it) }?.filter { ID_FOTO.matches(it) }?.take(9).orEmpty(),
            sono = intervalo(o["sleep"], 0.0, 24.0),
            peso = intervalo(o["kg"], 20.0, 400.0),
            melhorMomento = texto(o["best"]),
            pergunta = texto(o["pq"]),
            resposta = texto(o["pa"]),
            marcante = verdade(o["star"]),
            manha = Passo.limpar((o["am"] as? JsonArray)?.map { texto(it) }.orEmpty()),
            treino = (o["w"] as? JsonObject)?.takeIf { w ->
                ((w["ex"] as? JsonArray)?.isNotEmpty() == true) || texto(w["note"]).isNotEmpty()
            },
            comida = (o["c"] as? JsonObject)?.takeIf { c ->
                (numero(c["a"]) ?: 0.0) > 0 || (c["m"] as? JsonObject)?.values?.any { (it as? JsonArray)?.isNotEmpty() == true } == true
            },
        )
    }

    fun idDeFotoValido(id: String) = ID_FOTO.matches(id)

    /** Ajustes mínimos pra quem importa só os dias, sem os ajustes: começa no dia mais antigo. */
    fun ajustesPadrao(inicio: LocalDate): JsonObject = buildJsonObject {
        put("start", JsonPrimitive(inicio.toString()))
        put("habits", JsonArray(listOf(JsonPrimitive("Academia"))))
        put("why", JsonPrimitive(""))
        // quem começa com o Dia 1 no passado não recebe todos os marcos de uma vez
        put("seen", JsonArray(Marcos.ate(inicio, LocalDate.now()).map { JsonPrimitive(it) }))
    }

    // ---------- conversões no jeito do JavaScript ----------

    // itens antigos eram só texto; os novos têm texto, motivo e porquê
    private fun itens(v: JsonElement?): List<Item> = (v as? JsonArray)?.mapNotNull { x ->
        when (x) {
            is JsonPrimitive -> texto(x).takeIf { it.isNotEmpty() }?.let { Item(it) }
            is JsonObject -> texto(x["t"]).takeIf { it.isNotEmpty() }?.let { Item(it, texto(x["m"]), texto(x["w"])) }
            else -> null
        }
    }.orEmpty()

    private fun texto(v: JsonElement?): String = when (v) {
        null, JsonNull -> ""
        is JsonPrimitive -> v.contentOrNull.orEmpty()
        else -> ""
    }

    // igual ao !!valor do JavaScript
    private fun verdade(v: JsonElement?): Boolean = when (v) {
        null, JsonNull -> false
        is JsonPrimitive -> v.booleanOrNull ?: v.doubleOrNull?.let { it != 0.0 && !it.isNaN() } ?: v.content.isNotEmpty()
        else -> true
    }

    // igual ao Number(valor): aceita "7.5" escrito como texto
    private fun numero(v: JsonElement?): Double? {
        val p = v as? JsonPrimitive ?: return null
        if (p.booleanOrNull != null) return null
        val n = p.doubleOrNull ?: p.content.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull() ?: return null
        return n.takeIf { it.isFinite() }
    }

    private fun intervalo(v: JsonElement?, min: Double, max: Double): Double? =
        numero(v)?.takeIf { it in min..max }?.let { arredonda(it * 10) / 10 }

    // Math.round do JavaScript: meio sobe
    private fun arredonda(x: Double) = floor(x + 0.5)
}
