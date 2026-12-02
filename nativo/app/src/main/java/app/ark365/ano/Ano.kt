package app.ark365.ano

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.MOTIVOS_BONS
import app.ark365.dados.modelo.MOTIVOS_RUINS
import app.ark365.dados.modelo.SENTIMENTOS
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Um trecho achado na busca. [inicio] e [fim] marcam o pedaço que bateu, dentro do trecho. */
data class Achado(val data: LocalDate, val trecho: String, val inicio: Int, val fim: Int)

/** "Neste dia": o que você viveu um tempo atrás. */
data class Lembranca(val rotulo: String, val data: LocalDate)

/** As contas da aba Ano, sem nada de tela: dá pra testar fora do celular. */
object Ano {
    /** Os meses que o desafio toca, do primeiro ao último. */
    fun meses(inicio: LocalDate, fim: LocalDate): List<YearMonth> =
        generateSequence(YearMonth.from(inicio)) { it.plusMonths(1) }.takeWhile { it <= YearMonth.from(fim) }.toList()

    /** As casas do mês, de segunda a domingo; null é casa vazia antes do dia 1 ou depois do último dia. */
    fun casas(mes: YearMonth): List<LocalDate?> {
        val antes = mes.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
        val dias = (1..mes.lengthOfMonth()).map { mes.atDay(it) }
        val depois = (7 - (antes + dias.size) % 7) % 7
        return List(antes) { null } + dias + List(depois) { null }
    }

    private val INTERVALOS = listOf(
        7L to "Uma semana atrás", 30L to "Um mês atrás", 90L to "Três meses atrás",
        180L to "Seis meses atrás", 364L to "Quase um ano atrás",
    )

    /** Os dias de um tempo atrás que têm registro, como no app atual. */
    fun nesteDia(registrados: Set<LocalDate>, hoje: LocalDate, inicio: LocalDate): List<Lembranca> =
        INTERVALOS.map { (n, rotulo) -> Lembranca(rotulo, hoje.minusDays(n)) }
            .filter { it.data >= inicio && it.data in registrados }

    /**
     * Procura em tudo que foi escrito, sem ligar pra maiúscula nem acento ("coracao" acha "Coração").
     * Do dia mais novo pro mais antigo, um trecho por dia.
     */
    fun procurar(dias: Map<LocalDate, Dia>, termo: String, limite: Int = 60): List<Achado> {
        val alvo = semAcento(termo.trim())
        if (alvo.isEmpty()) return emptyList()
        return dias.entries.sortedByDescending { it.key }.asSequence().mapNotNull { (data, dia) ->
            textos(dia).firstNotNullOfOrNull { texto ->
                val (simples, mapa) = simplificar(texto)
                val j = simples.indexOf(alvo)
                if (j < 0) null else recortar(data, texto, mapa[j], mapa[j + alvo.length])
            }
        }.take(limite).toList()
    }

    /** Tudo que dá pra procurar num dia, na ordem em que aparece na tela. */
    private fun textos(d: Dia): List<String> = buildList {
        add(d.melhorMomento)
        d.boas.forEach { add(it.texto); add(it.porque); add(nomeDoMotivo(it.motivo)) }
        d.ruins.forEach { add(it.texto); add(it.porque); add(nomeDoMotivo(it.motivo)) }
        add(d.resposta); add(d.ajudou); add(d.naoCurti); add(d.anotacao)
        d.sentimentos.forEach { k -> SENTIMENTOS.firstOrNull { it.first == k }?.let { add(it.second) } }
        d.habitos.filterValues { it }.keys.forEach(::add)
    }.filter { it.isNotBlank() }

    private fun nomeDoMotivo(chave: String) =
        (MOTIVOS_BONS + MOTIVOS_RUINS).firstOrNull { it.first == chave }?.second.orEmpty()

    // mostra até uns 40 caracteres antes e 80 depois do que bateu
    private fun recortar(data: LocalDate, texto: String, i: Int, f: Int): Achado {
        val de = maxOf(0, i - 40)
        val ate = minOf(texto.length, f + 80)
        val prefixo = if (de > 0) "…" else ""
        val sufixo = if (ate < texto.length) "…" else ""
        val trecho = prefixo + texto.substring(de, ate) + sufixo
        return Achado(data, trecho, i - de + prefixo.length, f - de + prefixo.length)
    }

    private val MARCAS = Regex("\\p{Mn}+")

    fun semAcento(s: String): String = simplificar(s).first

    /**
     * Tira acento e maiúscula, letra por letra, e guarda onde cada letra estava no texto original:
     * assim o trecho achado é marcado no lugar certo mesmo quando o texto muda de tamanho.
     */
    private fun simplificar(s: String): Pair<String, IntArray> {
        val saida = StringBuilder()
        val mapa = ArrayList<Int>(s.length + 1)
        var i = 0
        while (i < s.length) {
            val n = Character.charCount(s.codePointAt(i))
            val letra = Normalizer.normalize(s.substring(i, i + n), Normalizer.Form.NFD).replace(MARCAS, "").lowercase()
            for (c in letra) { saida.append(c); mapa.add(i) }
            i += n
        }
        mapa.add(s.length)
        return saida.toString() to mapa.toIntArray()
    }
}
