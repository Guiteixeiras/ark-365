package app.ark365.bichinho

import app.ark365.dados.modelo.Dia
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.roundToInt

/** O cuidado de um dia, de 0 a 100 em cada parte. */
data class Cuidado(val agua: Int, val energia: Int, val alegria: Int) {
    val total: Int get() = ((agua + energia + alegria) / 3.0).roundToInt()

    /** A parte mais baixa: é dela que o bichinho reclama. */
    val menor: String get() = listOf("agua" to agua, "energia" to energia, "alegria" to alegria).minBy { it.second }.first

    companion object {
        val ZERO = Cuidado(0, 0, 0)
    }
}

data class Estagio(val nome: String, val dias: Int, val escala: Float)

val ESTAGIOS = listOf(Estagio("Filhote", 0, 0.78f), Estagio("Jovem", 15, 0.9f), Estagio("Adulto", 60, 1f), Estagio("Lendário", 150, 1f))

data class EstadoBichinho(
    val doente: Boolean,
    val doenteDesde: LocalDate?,
    /** Dias bem cuidados que faltam pra sarar. */
    val faltaCurar: Int,
    /** Dias com cuidado de 60 ou mais, contando hoje. */
    val diasBemCuidados: Int,
    val estagio: Estagio,
    val proximo: Estagio?,
    val hoje: Cuidado,
    val expressao: Expressao,
    val dormindo: Boolean,
)

/**
 * As regras do bichinho, as mesmas do app atual sem a parte da comida:
 * 60 ou mais de cuidado é um dia bem cuidado; dois dias seguidos abaixo de 35 e ele adoece;
 * dois dias bem cuidados seguidos e ele sara.
 */
object Regras {
    const val BEM_CUIDADO = 60
    const val DESCUIDADO = 35

    fun cuidado(dia: Dia?, metaAgua: Int): Cuidado {
        dia ?: return Cuidado.ZERO
        val agua = minOf(100, (dia.copos * 100.0 / maxOf(1, metaAgua)).roundToInt())
        val sono = when {
            dia.sono == null -> 0
            dia.sono >= 7 -> 60
            dia.sono >= 6 -> 40
            else -> 15
        }
        val treinou = dia.treino != null || dia.habitos.values.any { it }
        val energia = minOf(100, sono + if (treinou) 40 else 0)
        val base = when {
            dia.nota > 0 -> 40 + dia.nota * 12
            dia.escreveu -> 55
            else -> 0
        }
        val alegria = if (base == 0) 0 else minOf(100, base + if (dia.marcante) 10 else 0)
        return Cuidado(agua, energia, alegria)
    }

    /**
     * Percorre os dias desde a adoção (ou o Dia 1) até hoje.
     * [hora] decide se ele está dormindo (das 23h às 6h).
     */
    fun estado(desde: LocalDate, hoje: LocalDate, dias: Map<LocalDate, Dia>, metaAgua: Int, hora: Int): EstadoBichinho {
        var doente = false
        var doenteDesde: LocalDate? = null
        var ruins = 0
        var bons = 0
        var cuidados = 0
        var d = desde
        while (d < hoje) {
            val total = cuidado(dias[d], metaAgua).total
            if (total >= BEM_CUIDADO) cuidados++
            if (doente) {
                bons = if (total >= BEM_CUIDADO) bons + 1 else 0
                if (bons >= 2) { doente = false; bons = 0 }
            } else {
                ruins = if (total < DESCUIDADO) ruins + 1 else 0
                if (ruins >= 2) { doente = true; doenteDesde = d; ruins = 0; bons = 0 }
            }
            d = d.plusDays(1)
        }
        val agora = cuidado(dias[hoje], metaAgua)
        // já cuidou bem ontem e hoje também: sara sem esperar o dia acabar
        if (doente && agora.total >= BEM_CUIDADO && bons >= 1) doente = false
        if (agora.total >= BEM_CUIDADO) cuidados++

        val estagio = ESTAGIOS.last { cuidados >= it.dias }
        val dormindo = hora >= 23 || hora < 6
        val expressao = when {
            doente -> Expressao.DOENTE
            dormindo -> Expressao.DORMINDO
            agora.total >= 70 -> Expressao.FELIZ
            agora.total < 30 && hora >= 12 -> Expressao.TRISTE
            else -> Expressao.NORMAL
        }
        return EstadoBichinho(
            doente = doente, doenteDesde = if (doente) doenteDesde else null, faltaCurar = if (doente) 2 - bons else 0,
            diasBemCuidados = cuidados, estagio = estagio, proximo = ESTAGIOS.firstOrNull { it.dias > cuidados },
            hoje = agora, expressao = expressao, dormindo = dormindo,
        )
    }

    fun frase(e: EstadoBichinho, nome: String): String = when {
        e.doente -> "$nome está doente. Dois dias bem cuidados seguidos e ele sara."
        e.dormindo -> "$nome está dormindo."
        e.hoje.total >= 70 -> "$nome está feliz e bem cuidado."
        e.hoje.menor == "agua" -> "$nome está com sede. Bebe um copo d'água."
        e.hoje.menor == "energia" -> "$nome está sem energia. Um treino ou uma boa noite de sono resolvem."
        else -> "$nome quer saber como foi seu dia."
    }

    fun liberados(diasBemCuidados: Int) = ACESSORIOS.filter { diasBemCuidados >= it.dias }

    /** Lembrete de água: às 11h, 15h e 18h, se tiver bebido menos que 30%, 60% e 80% da meta. */
    val HORAS_AGUA = listOf(11 to 0.3, 15 to 0.6, 18 to 0.8)

    fun faltaAgua(copos: Int, meta: Int, fracao: Double) = copos < ceil(maxOf(1, meta) * fracao)
}
