package app.ark365.caminho

import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.ui.porExtenso
import java.time.LocalDate

/** Um trecho do caminho. [em] é a preposição, pra frase sair certa ("no Bosque", "na Serra"). */
data class Lugar(val nome: String, val em: String) {
    val la: String get() = "$em $nome"
}

enum class Situacao { ANTES, SAIDA, ANDOU, PRONTO, ACAMPOU, ACABOU }

data class Posicao(
    /** As datas registradas, em ordem: a primeira é o passo 1. */
    val datas: List<LocalDate>,
    val situacao: Situacao,
    /** Dias inteiros sem registro desde o último passo (sem contar hoje). */
    val parado: Int,
) {
    val passos: Int get() = datas.size
    val acesas: Int get() = minOf(passos / Caminho.TRECHO, Caminho.FOGUEIRAS)
    /** Onde o bichinho está na trilha; depois da última fogueira ele fica no topo. */
    val naTrilha: Int get() = minOf(passos, Caminho.TOTAL)
    /** Passos até a próxima fogueira (0 quando todas já estão acesas). */
    val falta: Int get() = if (acesas == Caminho.FOGUEIRAS) 0 else (acesas + 1) * Caminho.TRECHO - passos
}

/** O que ficou guardado numa fogueira: os dias daquele trecho. */
data class Lembranca(val de: LocalDate, val ate: LocalDate, val momentos: List<Pair<LocalDate, String>>, val fotos: List<String>, val bons: Int, val treinos: Int)

/**
 * O ano como uma trilha. Cada dia registrado é um passo; num dia sem registro o bichinho acampa e
 * espera, e nada volta pro zero. As doze fogueiras cabem em 300 passos: o ano tem 65 dias de folga.
 */
object Caminho {
    const val TRECHO = 25
    const val FOGUEIRAS = 12
    const val TOTAL = TRECHO * FOGUEIRAS

    val LUGARES = listOf(
        Lugar("Clareira", "na"), Lugar("Riacho", "no"), Lugar("Bosque", "no"), Lugar("Campo de Flores", "no"),
        Lugar("Pedreira", "na"), Lugar("Lago", "no"), Lugar("Dunas", "nas"), Lugar("Vale", "no"),
        Lugar("Serra", "na"), Lugar("Neve", "na"), Lugar("Geleira", "na"), Lugar("Topo", "no"),
    )

    fun posicao(dias: Map<LocalDate, Dia>, inicio: LocalDate, fim: LocalDate, hoje: LocalDate): Posicao {
        val ate = minOf(hoje, fim)
        val datas = dias.filter { (d, dia) -> d in inicio..ate && dia.temRegistro }.keys.sorted()
        val parado = datas.lastOrNull()?.let { (ate.toEpochDay() - it.toEpochDay() - 1).toInt().coerceAtLeast(0) } ?: 0
        val situacao = when {
            hoje < inicio -> Situacao.ANTES
            hoje > fim -> Situacao.ACABOU
            datas.isEmpty() -> Situacao.SAIDA
            datas.last() == hoje -> Situacao.ANDOU
            parado == 0 -> Situacao.PRONTO
            else -> Situacao.ACAMPOU
        }
        return Posicao(datas, situacao, parado)
    }

    /** O que aparece em cima da trilha. Com bichinho, quem fala é ele. */
    fun fala(p: Posicao, ajustes: Ajustes, comBichinho: Boolean): String {
        val proxima = if (p.falta > 0) "${faltam(p.falta)} pra fogueira ${p.acesas + 1}, ${LUGARES[p.acesas].la}." else "Daqui pra frente é passeio."
        return when (p.situacao) {
            Situacao.ANTES -> "O caminho começa em ${ajustes.inicio.porExtenso()}."
            Situacao.SAIDA -> "O primeiro passo pode ser hoje. Registrar o dia já vale."
            Situacao.ACABOU -> "O ano acabou, e esse caminho é todo seu."
            Situacao.ANDOU -> when {
                p.passos % TRECHO == 0 && p.passos <= TOTAL -> "${if (comBichinho) "Chegamos!" else "Chegou!"} Fogueira ${p.acesas} acesa, ${LUGARES[p.acesas - 1].la}."
                else -> "${if (comBichinho) "Andamos hoje." else "Mais um passo hoje."} $proxima"
            }
            Situacao.PRONTO -> "${if (comBichinho) "Bora mais um passo?" else "Hoje ainda dá mais um passo."} $proxima"
            Situacao.ACAMPOU -> {
                val quando = if (p.parado == 1) "ontem" else "faz ${p.parado} dias"
                if (comBichinho) "Acampei aqui $quando. A gente continua do mesmo lugar."
                else "Parou aqui $quando. O caminho continua do mesmo lugar."
            }
        }
    }

    private fun faltam(n: Int) = if (n == 1) "Falta 1 passo" else "Faltam $n passos"

    /** Os dias do trecho que termina na fogueira [k] (1 a 12), ou null se ela ainda não acendeu. */
    fun lembranca(k: Int, p: Posicao, dias: Map<LocalDate, Dia>): Lembranca? {
        if (k !in 1..p.acesas) return null
        val datas = p.datas.subList((k - 1) * TRECHO, k * TRECHO)
        val doTrecho = datas.mapNotNull { d -> dias[d]?.let { d to it } }
        // os dias marcantes e os melhores primeiro; na tela, em ordem de data
        val melhores = doTrecho.sortedWith(compareByDescending<Pair<LocalDate, Dia>> { it.second.marcante }.thenByDescending { it.second.nota })
        val momentos = melhores.mapNotNull { (d, dia) ->
            listOf(dia.melhorMomento, dia.boas.firstOrNull()?.texto.orEmpty()).firstOrNull { it.isNotBlank() }?.let { d to it.trim() }
        }.take(3).sortedBy { it.first }
        return Lembranca(
            datas.first(), datas.last(), momentos,
            fotos = melhores.filter { it.second.nota >= 4 || it.second.marcante }.flatMap { it.second.fotos }.take(3),
            bons = doTrecho.count { it.second.nota >= 4 }, treinos = doTrecho.count { it.second.treino != null },
        )
    }
}
