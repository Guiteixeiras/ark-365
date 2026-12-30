package app.ark365.manha

import app.ark365.dados.modelo.Dia

/** Os cinco passos da manhã. O [id] é o que vai pro dia (e pro backup), no campo "am". */
enum class Passo(val id: String) {
    LUZ("luz"), AGUA("agua"), CORPO("corpo"), LARGAR("largar"), PORQUE("porque");

    companion object {
        /** Só o que o app conhece, sem repetir e sempre na mesma ordem. */
        fun limpar(ids: Collection<String>): List<String> = entries.map { it.id }.filter { it in ids }
    }
}

/**
 * As regras da Manhã: cinco passos curtos, qualquer ordem, e um só já acende o dia.
 * Não tem sequência pra perder: conta quantas manhãs foram acesas, e a conta nunca volta pro zero.
 */
object Manha {
    /** Escondida nos Ajustes com esta chave. */
    const val OCULTO = "manha"
    const val COMECA = 4
    const val TERMINA = 12
    const val AGACHAMENTOS = 10
    const val LARGAR_MS = 20 * 60_000L

    fun ehManha(hora: Int) = hora in COMECA until TERMINA

    /** Minutos que faltam pra completar o tempo longe do celular (0 quando já deu). */
    fun faltaLargar(desde: Long, agora: Long): Int =
        ((desde + LARGAR_MS - agora).coerceIn(0, LARGAR_MS) + 59_999).div(60_000).toInt()

    fun acesas(dias: Collection<Dia>) = dias.count { it.manha.isNotEmpty() }

    /** O que o bichinho fala com [n] passos feitos. */
    fun fala(n: Int, doente: Boolean): String = when {
        n <= 0 && doente -> "Tô meio mal. Me acende? Qualquer passo ajuda."
        n <= 0 -> "Me acende? Qualquer passo serve."
        n == 1 -> "Acendeu! Um já vale a manhã."
        n == 2 -> "Tô esquentando."
        n == 3 -> "Olha isso!"
        n == 4 -> "Falta um, se você quiser."
        else -> "Tudo aceso. Vai lá viver seu dia."
    }

    /** O mesmo, pra quem escondeu o bichinho ou ainda não tem um. */
    fun falaSemBichinho(n: Int): String = when {
        n <= 0 -> "Cinco passos curtos. Qualquer um serve."
        n == 1 -> "Um já vale a manhã."
        n < Passo.entries.size -> "$n de ${Passo.entries.size}. O resto é se você quiser."
        else -> "Manhã completa. Vai lá viver seu dia."
    }
}

val Dia.passos: Set<Passo> get() = Passo.entries.filter { it.id in manha }.toSet()

/** Marca ou desmarca um passo. O copo d'água da manhã é um copo de verdade: entra e sai da conta do dia. */
fun Dia.comPasso(p: Passo, feito: Boolean): Dia {
    if ((p in passos) == feito) return this
    val novo = copy(manha = Passo.limpar(if (feito) manha + p.id else manha - p.id))
    return if (p == Passo.AGUA) novo.comCopos(copos + if (feito) 1 else -1) else novo
}

/** Os copos mudaram pelo cartão da água, de manhã: o passo da água acompanha. */
fun Dia.comCoposDeManha(n: Int): Dia =
    comCopos(n).copy(manha = Passo.limpar(if (n > 0) manha + Passo.AGUA.id else manha - Passo.AGUA.id))
