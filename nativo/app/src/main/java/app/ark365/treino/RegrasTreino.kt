package app.ark365.treino

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.round

/** Uma sessão de um exercício: o dia e as séries válidas. */
data class Sessao(val data: LocalDate, val series: List<Serie>)

/** Um exercício no quadro de recordes. */
data class Recorde(val nome: String, val melhor: Serie, val umRm: Double, val vezes: Int, val ultima: LocalDate, val sessoes: List<Sessao>)

data class Sugestao(val kg: Double, val texto: String)

data class ResumoTreino(val seriesFeitas: Int, val volume: Double, val recordes: List<String>)

/** Séries por grupo muscular numa semana. */
data class Semana(val treinos: Int, val porGrupo: Map<String, Int>)

data class VolumeSemana(val segunda: LocalDate, val volume: Double, val treinos: Int)

/**
 * As contas do treino, iguais às do app atual. Recebe os treinos de todos os dias
 * ([treinos]: data → treino) e não sabe nada de tela.
 */
class RegrasTreino(private val treinos: Map<LocalDate, Treino>, private val info: Map<String, InfoExercicio> = emptyMap()) {
    private val datas = treinos.keys.sorted()

    fun grupo(nome: String): String {
        val escolhido = info[normalizar(nome)]?.grupo
        if (escolhido in GRUPOS) return escolhido!!
        return BIBLIOTECA.firstOrNull { normalizar(it.first) == normalizar(nome) }?.second ?: "Outro"
    }

    fun ehCardio(nome: String) = grupo(nome) == "Cardio"

    /** A última vez que o exercício foi feito antes de [antes] (com alguma série preenchida). */
    fun ultimaVez(nome: String, antes: LocalDate): Sessao? {
        val k = normalizar(nome).ifEmpty { return null }
        for (d in datas.asReversed()) {
            if (d >= antes) continue
            val x = treinos.getValue(d).exercicios.firstOrNull { normalizar(it.nome) == k } ?: continue
            if (x.series.any { it.kg != null || it.reps != null || it.minutos != null }) return Sessao(d, x.series)
        }
        return null
    }

    /** Melhor 1RM estimado antes de [antes]: é o que define um recorde novo. */
    fun melhorAntes(nome: String, antes: LocalDate): Double {
        val k = normalizar(nome)
        var b = 0.0
        for (d in datas) {
            if (d >= antes) break
            for (x in treinos.getValue(d).exercicios) if (normalizar(x.nome) == k) for (s in x.series) if (s.valida) b = max(b, umRm(s))
        }
        return b
    }

    /**
     * Se da última vez fechou o máximo de repetições em todas as séries com a carga mais alta,
     * sugere subir 2,5 kg (ou 1 kg em carga leve).
     */
    fun sugestao(nome: String, data: LocalDate, rotina: Rotina?): Sugestao? {
        if (ehCardio(nome)) return null
        val validas = ultimaVez(nome, data)?.series?.filter { it.valida }.orEmpty()
        if (validas.isEmpty()) return null
        val topo = rotina?.exercicios?.firstOrNull { normalizar(it.nome) == normalizar(nome) }?.repsMax ?: 12.0
        val kgMax = validas.maxOf { it.kg!! }
        if (!validas.filter { it.kg == kgMax }.all { (it.reps ?: 0.0) >= topo }) return null
        val passo = if (kgMax >= 20) 2.5 else 1.0
        val novo = round((kgMax + passo) * 10) / 10
        return Sugestao(novo, "Da última vez você fechou ${numero(topo)} reps em todas com ${numero(kgMax)} kg. Tenta ${numero(novo)} kg.")
    }

    /** Séries feitas, volume (carga × reps, sem aquecimento) e recordes batidos no treino de [data]. */
    fun resumo(t: Treino, data: LocalDate): ResumoTreino {
        var feitas = 0
        var volume = 0.0
        val recordes = mutableListOf<String>()
        val algumaFeita = t.exercicios.any { x -> x.series.any { it.feita } }
        for (x in t.exercicios) {
            if (x.nome.isBlank()) continue
            val antes = if (ehCardio(x.nome)) 0.0 else melhorAntes(x.nome, data)
            var melhor: Serie? = null
            for (s in x.series) {
                if (s.feita) feitas++
                if (s.valida && (s.feita || !algumaFeita)) {
                    volume += s.kg!! * s.reps!!
                    if (s.feita && (melhor == null || umRm(s) > umRm(melhor))) melhor = s
                }
            }
            if (antes > 0 && melhor != null && umRm(melhor) > antes + 1e-9) recordes += "${x.nome}: ${numero(melhor.kg!!)} kg × ${numero(melhor.reps!!)}"
        }
        return ResumoTreino(feitas, volume, recordes)
    }

    /** O quadro de recordes: um por exercício (sem cardio), do feito mais recentemente pro mais antigo. */
    fun recordes(): List<Recorde> {
        val porNome = linkedMapOf<String, Pair<String, MutableList<Sessao>>>()
        for (d in datas) for (x in treinos.getValue(d).exercicios) {
            val k = normalizar(x.nome)
            if (k.isEmpty() || ehCardio(x.nome)) continue
            val validas = x.series.filter { it.valida }
            if (validas.isEmpty()) continue
            val atual = porNome[k]
            if (atual == null) porNome[k] = x.nome to mutableListOf(Sessao(d, validas))
            else { atual.second += Sessao(d, validas); porNome[k] = x.nome to atual.second }
        }
        return porNome.values.map { (nome, sessoes) ->
            val todas = sessoes.flatMap { it.series }
            val melhor = todas.reduce { a, s -> if (s.kg!! > a.kg!! || (s.kg == a.kg && s.reps!! > a.reps!!)) s else a }
            Recorde(nome, melhor, todas.maxOf(::umRm), sessoes.size, sessoes.last().data, sessoes)
        }.sortedByDescending { it.ultima }
    }

    /** Séries de trabalho por grupo, de segunda a domingo. */
    fun semana(segunda: LocalDate): Semana {
        val m = mutableMapOf<String, Int>()
        var n = 0
        for (i in 0L..6L) {
            val t = treinos[segunda.plusDays(i)] ?: continue
            n++
            for (x in t.exercicios) {
                if (x.nome.isBlank()) continue
                val k = x.series.count { it.tipo != "a" && (it.feita || it.kg != null || it.minutos != null) }
                if (k > 0) m[grupo(x.nome)] = (m[grupo(x.nome)] ?: 0) + k
            }
        }
        return Semana(n, m)
    }

    /** Volume das últimas [quantas] semanas, da mais antiga pra atual. */
    fun volumes(hoje: LocalDate, quantas: Int = 8): List<VolumeSemana> = (quantas - 1 downTo 0).map { k ->
        val seg = segundaDe(hoje.minusWeeks(k.toLong()))
        var v = 0.0
        var c = 0
        for (i in 0L..6L) {
            val t = treinos[seg.plusDays(i)] ?: continue
            c++
            for (x in t.exercicios) for (s in x.series) if (s.valida) v += s.kg!! * s.reps!!
        }
        VolumeSemana(seg, v, c)
    }

    /** Todos os nomes que o app conhece: biblioteca, histórico e rotinas. */
    fun nomesConhecidos(rotinas: List<Rotina>): List<String> =
        (BIBLIOTECA.map { it.first } + recordes().map { it.nome } + rotinas.flatMap { r -> r.exercicios.map { it.nome } })
            .distinctBy(::normalizar)

    companion object {
        /** 1RM estimado (fórmula de Epley). */
        fun umRm(s: Serie): Double = s.kg!! * (1 + s.reps!! / 30)

        fun segundaDe(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

        /** 2.5 vira "2,5"; 60.0 vira "60". */
        fun numero(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else (round(v * 10) / 10).toString().replace('.', ',')

        /** "60×8", "30 min 5 km" ou "" (pra coluna "Anterior"). */
        fun textoDaSerie(s: Serie): String = when {
            s.minutos != null || s.km != null -> listOfNotNull(s.minutos?.let { "${numero(it)} min" }, s.km?.let { "${numero(it)} km" }).joinToString(" ")
            s.kg != null || s.reps != null -> "${s.kg?.let(::numero) ?: "–"}×${s.reps?.let(::numero) ?: "–"}"
            else -> ""
        }

        /** O hábito que conta como treino: o que fala de academia, treino ou musculação, ou o primeiro. */
        fun habitoDeTreino(habitos: List<String>): String? =
            habitos.firstOrNull { Regex("academia|treino|gym|muscula", RegexOption.IGNORE_CASE).containsMatchIn(it) } ?: habitos.firstOrNull()
    }
}
