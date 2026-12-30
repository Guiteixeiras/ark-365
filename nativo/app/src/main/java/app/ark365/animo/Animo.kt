package app.ark365.animo

import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.manha.Manha
import app.ark365.ui.porExtenso
import java.time.LocalDate
import kotlin.random.Random

/** Uma coisa que anima: um pedaço de um dia bom, um número do caminho ou uma frase curta. */
data class Faisca(val tipo: Tipo, val texto: String, val titulo: String = "", val detalhe: String = "", val foto: String? = null) {
    enum class Tipo { PORQUE, FOTO, MOMENTO, BOA, AJUDOU, CAMINHO, FRASE }
}

/** Uma coisa pequena pra fazer na hora. Com [agachar], abre a contagem da Manhã. */
data class Pequena(val texto: String, val agachar: Boolean = false)

/**
 * O "Me anima": um gás feito das coisas da própria pessoa. Vem primeiro o que ela viveu e escreveu;
 * as frases prontas só completam, principalmente no começo, quando ainda tem pouco dia registrado.
 */
object Animo {
    /** Escondido nos Ajustes com esta chave. */
    const val OCULTO = "animo"

    private const val POR_TIPO = 12

    val FRASES = listOf(
        "Fogo grande começou pequeno.",
        "Não precisa estar com vontade. Precisa só começar.",
        "Feito de qualquer jeito ainda é feito.",
        "Cinco minutos contam.",
        "Devagar também chega.",
        "Hoje não precisa ser incrível. Precisa ser seu.",
        "Faz a versão pequena. O resto a gente vê depois.",
        "Ninguém vê a raiz crescendo. Ela cresce mesmo assim.",
        "A vontade costuma chegar depois que você começa.",
        "Recomeçar também é continuar.",
        "Um dia fraco no meio de um ano forte ainda é um ano forte.",
        "O você do dia 365 tá torcendo por hoje.",
        "Você não precisa de um dia perfeito. Precisa de mais um dia.",
        "Bora? Eu vou junto.",
    )

    val PEQUENAS = listOf(
        Pequena("Bota uma música que você ama, bem alto, e fica nela até o fim."),
        Pequena("10 agachamentos agora. Eu conto.", agachar = true),
        Pequena("Sai e olha o céu por dois minutos, sem o celular."),
        Pequena("Arruma uma coisa só: a mesa, a cama ou a mochila."),
        Pequena("Lava o rosto com água bem gelada."),
        Pequena("Manda um áudio pra alguém que te faz rir."),
        Pequena("Escolhe a tarefa mais chata do dia e faz só cinco minutos dela."),
        Pequena("Anda até o fim da rua e volta."),
    )

    /** As faíscas já na ordem de aparecer. A mesma [sorte] dá sempre a mesma ordem. */
    fun baralho(ajustes: Ajustes, dias: Map<LocalDate, Dia>, hoje: LocalDate, sorte: Long): List<Faisca> {
        val acaso = Random(sorte)
        val suas = suas(ajustes, dias, hoje).groupBy { it.tipo }.mapValues { (_, l) -> l.shuffled(acaso).take(POR_TIPO) }
        val frases = FRASES.shuffled(acaso).take(if (suas.values.sumOf { it.size } >= 8) 5 else FRASES.size).map { Faisca(Faisca.Tipo.FRASE, it) }
        // um tipo de cada vez, com a frase pronta por último em cada volta
        val pilhas = suas.values.shuffled(acaso) + listOf(frases)
        return (0 until pilhas.maxOf { it.size }).flatMap { i -> pilhas.mapNotNull { it.getOrNull(i) } }
    }

    private fun suas(ajustes: Ajustes, dias: Map<LocalDate, Dia>, hoje: LocalDate): List<Faisca> = buildList {
        ajustes.porque.trim().takeIf { it.isNotEmpty() }?.let { add(Faisca(Faisca.Tipo.PORQUE, it, "Seu porquê")) }
        for ((data, d) in dias) {
            if (data > hoje) continue
            val quando = quando(data, hoje)
            if (d.nota >= 4 || d.marcante) for (f in d.fotos) add(Faisca(Faisca.Tipo.FOTO, "", "$quando: um dia bom seu", foto = f))
            d.melhorMomento.trim().takeIf { it.isNotEmpty() }?.let { add(Faisca(Faisca.Tipo.MOMENTO, it, "$quando, seu melhor momento")) }
            for (b in d.boas) if (b.texto.isNotBlank()) add(Faisca(Faisca.Tipo.BOA, b.texto.trim(), "$quando, uma coisa boa", b.porque.trim()))
            // só dos dias bons: num dia ruim, "o que ajudou" pode lembrar justamente do que pesou
            if (d.nota >= 4 && d.ajudou.isNotBlank()) add(Faisca(Faisca.Tipo.AJUDOU, d.ajudou.trim(), "$quando, isso te ajudou"))
        }
        caminho(ajustes, dias.filterKeys { it <= hoje }).forEach { add(Faisca(Faisca.Tipo.CAMINHO, it, "Olha o que você já fez")) }
    }

    /** Só números que já dão orgulho: enquanto são pequenos, ficam de fora. */
    private fun caminho(ajustes: Ajustes, dias: Map<LocalDate, Dia>): List<String> = buildList {
        val registrados = dias.values.count { it.temRegistro }
        if (registrados >= 3) add("$registrados dias registrados. Esses são seus, ninguém tira.")
        val bons = dias.values.count { it.nota >= 4 }
        if (bons >= 3) add("$bons dias bons ou ótimos. Dá pra ter mais um.")
        val treinos = dias.values.count { it.treino != null }
        if (treinos >= 2) add("$treinos treinos feitos.")
        val manhas = Manha.acesas(dias.values)
        if (manhas >= 2) add("$manhas manhãs acesas.")
        ajustes.habitos.map { h -> h to dias.values.count { it.habitos[h] == true } }.maxByOrNull { it.second }
            ?.takeIf { it.second >= 3 }?.let { (h, n) -> add("$h: $n dias.") }
        val voltas = voltasPorCima(dias)
        if (voltas == 1) add("Você já teve um dia ruim e voltou pra um dia bom logo depois. Sabe o caminho.")
        if (voltas > 1) add("$voltas vezes você teve um dia ruim e voltou pra um dia bom logo depois. Sabe o caminho.")
    }

    /** Quantas vezes um dia Péssimo ou Ruim foi seguido de um Bom ou Ótimo em até três dias. Uma fase ruim conta uma vez só. */
    fun voltasPorCima(dias: Map<LocalDate, Dia>): Int {
        var ruim: LocalDate? = null
        var voltas = 0
        for ((data, d) in dias.toSortedMap()) when {
            d.nota in 1..2 -> ruim = data
            d.nota >= 4 -> {
                if (ruim != null && data <= ruim.plusDays(3)) voltas++
                ruim = null
            }
        }
        return voltas
    }

    private fun quando(data: LocalDate, hoje: LocalDate) = when (data) {
        hoje -> "Hoje"
        hoje.minusDays(1) -> "Ontem"
        else -> "Em " + if (data.year == hoje.year) data.porExtenso().substringBeforeLast(" de ") else data.porExtenso()
    }
}
