package app.ark365.progresso

import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.MOTIVOS_BONS
import app.ark365.dados.modelo.MOTIVOS_RUINS
import app.ark365.dados.modelo.SENTIMENTOS
import app.ark365.treino.normalizar
import java.time.LocalDate
import kotlin.math.roundToInt

/** Uma coisa boa ou ruim que se repetiu: quantas vezes, a última data e os motivos marcados. */
data class Repeticao(val texto: String, val vezes: Int, val ultima: LocalDate, val motivos: Map<String, Int>)

data class HabitoNoPeriodo(val nome: String, val feitos: Int, val registrados: Int, val notaCom: Double, val notaSem: Double, val diasCom: Int, val diasSem: Int)

/** Um porquê escrito numa coisa boa ou ruim. */
data class Porque(val texto: String, val porque: String, val motivo: String, val data: LocalDate)

data class Recomendacao(val titulo: String, val texto: String, val tom: Tom) {
    enum class Tom { BOM, ATENCAO, NEUTRO }
}

/** Tudo que os relatórios mostram de um período. As contas são as mesmas do app atual. */
class Analise(val dias: List<LocalDate>, private val registros: Map<LocalDate, Dia>, private val ajustes: Ajustes) {
    private fun dia(d: LocalDate) = registros[d]

    val registrados = dias.filter { dia(it)?.temRegistro == true }
    val comNota = registrados.filter { dia(it)!!.nota > 0 }
    val media = media(comNota.map { dia(it)!!.nota.toDouble() })

    val habitos = ajustes.habitos.map { h ->
        val com = mutableListOf<Double>()
        val sem = mutableListOf<Double>()
        for (d in comNota) (if (dia(d)!!.habitos[h] == true) com else sem) += dia(d)!!.nota.toDouble()
        HabitoNoPeriodo(h, registrados.count { dia(it)!!.habitos[h] == true }, registrados.size, media(com), media(sem), com.size, sem.size)
    }

    /** Nota média de segunda (0) a domingo (6), com quantos dias entraram na conta. */
    val porDiaDaSemana: List<Pair<Double, Int>> = (0..6).map { i ->
        val v = comNota.filter { it.dayOfWeek.value - 1 == i }.map { dia(it)!!.nota.toDouble() }
        media(v) to v.size
    }

    val boas = repeticoes { it.boas }
    val ruins = repeticoes { it.ruins }

    val sentimentos: Map<String, Int> = registrados.flatMap { dia(it)!!.sentimentos }.groupingBy { it }.eachCount()

    /** Dias com nota e sono anotado (pra comparar sono com nota). */
    val sonoComNota = comNota.filter { dia(it)!!.sono != null }
    val sonos = registrados.mapNotNull { dia(it)!!.sono }
    val pesos = dias.mapNotNull { d -> dia(d)?.peso?.let { d to it } }
    val copos = registrados.map { dia(it)!!.copos }.filter { it > 0 }

    val motivosBons: Map<String, Int> = registrados.flatMap { d -> dia(d)!!.boas.map { it.motivo } }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount()
    val motivosRuins: Map<String, Int> = registrados.flatMap { d -> dia(d)!!.ruins.map { it.motivo } }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount()
    val porquesBons = porques { it.boas }
    val porquesRuins = porques { it.ruins }

    /** "O que me ajudou" dos dias Bom ou Ótimo, do mais novo pro mais antigo, sem repetir. */
    val ajudou = unicos(registrados.filter { dia(it)!!.nota >= 4 && dia(it)!!.ajudou.isNotBlank() }.asReversed().map { dia(it)!!.ajudou to it })
    val naoCurti = unicos(registrados.filter { dia(it)!!.naoCurti.isNotBlank() }.asReversed().map { dia(it)!!.naoCurti to it })

    /** Nota média por faixa de sono. */
    fun notaPorSono(de: Double, ate: Double): Pair<Double, Int> {
        val v = sonoComNota.filter { dia(it)!!.sono!! >= de && dia(it)!!.sono!! < ate }.map { dia(it)!!.nota.toDouble() }
        return media(v) to v.size
    }

    private fun repeticoes(lista: (Dia) -> List<app.ark365.dados.modelo.Item>): List<Repeticao> {
        val m = linkedMapOf<String, Repeticao>()
        for (d in registrados) for (x in lista(dia(d)!!)) {
            val k = normalizar(x.texto).ifEmpty { continue }
            val r = m[k]
            val motivos = (r?.motivos ?: emptyMap()).let { if (x.motivo.isNotEmpty()) it + (x.motivo to (it[x.motivo] ?: 0) + 1) else it }
            m[k] = Repeticao(x.texto, (r?.vezes ?: 0) + 1, d, motivos)
        }
        return m.values.sortedWith(compareByDescending<Repeticao> { it.vezes }.thenByDescending { it.ultima })
    }

    private fun porques(lista: (Dia) -> List<app.ark365.dados.modelo.Item>) =
        registrados.asReversed().flatMap { d -> lista(dia(d)!!).filter { it.porque.isNotBlank() }.map { Porque(it.texto, it.porque, it.motivo, d) } }

    private fun unicos(l: List<Pair<String, LocalDate>>) = l.distinctBy { normalizar(it.first) }

    companion object {
        fun media(v: List<Double>) = if (v.isEmpty()) 0.0 else v.sum() / v.size

        /** Os dias do período: últimos 7, últimos 30 ou o desafio todo, até hoje. */
        fun periodo(ajustes: Ajustes, hoje: LocalDate, dias: Int?): List<LocalDate> {
            val fim = minOf(hoje, ajustes.fim)
            val inicio = if (dias == null) ajustes.inicio else maxOf(ajustes.inicio, fim.minusDays(dias - 1L))
            return generateSequence(inicio) { it.plusDays(1) }.takeWhile { it <= fim }.toList()
        }

        /** 3.75 vira "3,8". */
        fun um(v: Double) = "%.1f".format(java.util.Locale.ROOT, v).replace('.', ',')

        /** O resumo de um marco (Dia 7, 30, 50...): como foram os dias até ele. */
        fun resumoDoMarco(marco: Int, ajustes: Ajustes, registros: Map<LocalDate, Dia>, hoje: LocalDate): List<String> {
            val fim = minOf(ajustes.inicio.plusDays(marco - 1L), hoje)
            val dias = generateSequence(ajustes.inicio) { it.plusDays(1) }.takeWhile { it <= fim }.toList()
            val a = Analise(dias, registros, ajustes)
            val treino = app.ark365.treino.RegrasTreino.habitoDeTreino(ajustes.habitos)
            return buildList {
                add("Registrou ${a.registrados.size} de ${dias.size} dias")
                if (a.comNota.isNotEmpty()) add("Nota média ${um(a.media)}")
                a.habitos.firstOrNull { it.nome == treino }?.let { add("${it.feitos} dias de ${it.nome.lowercase()}") }
                a.boas.firstOrNull()?.let { add("O que mais repetiu de bom: ${it.texto} (${it.vezes}×)") }
                a.ruins.firstOrNull()?.let { add("O que mais pesou: ${it.texto} (${it.vezes}×)") }
                if (a.sonos.isNotEmpty()) add("Sono médio ${um(media(a.sonos))}h")
                if (a.pesos.size >= 2) add("Peso de ${um(a.pesos.first().second)} para ${um(a.pesos.last().second)} kg")
                dias.count { registros[it]?.treino != null }.takeIf { it > 0 }?.let { add("$it treinos registrados") }
                dias.count { registros[it]?.marcante == true }.takeIf { it > 0 }?.let { add(if (it == 1) "1 dia marcante" else "$it dias marcantes") }
            }
        }
    }
}

private val DIAS = listOf("Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")

private val DICAS = mapOf(
    "preguica" to "Preguiça costuma ser o começo parecendo grande demais. Diminui o primeiro passo: só colocar a roupa, só abrir o caderno.",
    "semvontade" to "Quando falta vontade, a ação vem antes da motivação. Combina só 5 minutos; se depois quiser parar, para.",
    "cansaco" to "Cansaço pede olhar pro sono e pro quanto você tá carregando. Compara com os dias em que você dormiu bem.",
    "ansiedade" to "Anota o que tava pesando nesses dias. Se continuar se repetindo, vale conversar com alguém de confiança sobre isso.",
    "tedio" to "Deixa uma alternativa pronta pro tédio que não seja o celular: um desenho, uma caminhada, uma música.",
    "impulso" to "Coloca um obstáculo pequeno entre você e o impulso: app fora da tela inicial, besteira fora de vista.",
    "pessoas" to "Repara com quem e onde isso costuma acontecer. Às vezes é só combinar diferente.",
    "tempo" to "Encaixa versões curtas: 15 minutos contam mais que zero.",
    "outro" to "Tenta escrever o motivo com suas palavras nas próximas vezes; fica mais fácil achar o padrão.",
)

/**
 * As recomendações, calculadas aqui mesmo a partir dos registros e das metas, nas mesmas regras
 * do app atual (sem a parte da comida). No máximo seis.
 */
object Recomendacoes {
    fun calcular(a: Analise, registros: Map<LocalDate, Dia>, ajustes: Ajustes, metas: List<Meta>, hoje: LocalDate): List<Recomendacao> {
        val r = mutableListOf<Recomendacao>()
        fun dentro(d: LocalDate) = d >= ajustes.inicio && d <= minOf(hoje, ajustes.fim)
        val um = Analise::um

        a.habitos.filter { it.diasCom >= 3 && it.diasSem >= 3 }.maxByOrNull { it.notaCom - it.notaSem }?.takeIf { it.notaCom - it.notaSem >= 0.4 }?.let { h ->
            val parte = if (h.registrados > 0 && h.feitos.toDouble() / h.registrados < 0.6)
                "Você fez em ${(h.feitos * 100.0 / h.registrados).roundToInt()}% dos dias registrados, então tem espaço pra crescer: escolhe dias fixos na semana."
            else "Vale proteger isso mesmo nos dias corridos."
            r += Recomendacao("${h.nome} tá segurando seus dias", "Com ${h.nome.lowercase()} sua nota média é ${um(h.notaCom)}; sem, cai pra ${um(h.notaSem)}. $parte", Recomendacao.Tom.BOM)
        }

        val motivoRuim = MOTIVOS_RUINS.map { (k, l) -> Triple(k, l, a.motivosRuins[k] ?: 0) }.filter { it.third > 0 && it.first != "outro" }.maxByOrNull { it.third }
        val motivoBom = MOTIVOS_BONS.map { (k, l) -> Triple(k, l, a.motivosBons[k] ?: 0) }.filter { it.third > 0 && it.first != "outro" }.maxByOrNull { it.third }
        if (motivoRuim != null && motivoRuim.third >= 3) r += Recomendacao(
            "“${motivoRuim.second}” está por trás de ${motivoRuim.third} coisas ruins",
            DICAS.getValue(motivoRuim.first) + (motivoBom?.let { " E repara: o que mais te move nas coisas boas é “${it.second.lowercase()}”. Usa isso a seu favor." } ?: ""),
            Recomendacao.Tom.ATENCAO,
        )

        a.ruins.firstOrNull()?.takeIf { it.vezes >= 3 }?.let { pior ->
            val ajuda = a.ajudou.take(2).map { "“${it.first}”" }
            val motivo = pior.motivos.maxByOrNull { it.value }?.key?.let { k -> MOTIVOS_RUINS.firstOrNull { it.first == k }?.second }
            r += Recomendacao(
                "“${pior.texto}” se repetiu ${pior.vezes} vezes",
                (motivo?.let { "Na maioria das vezes o motivo foi “${it.lowercase()}”. " } ?: "") +
                    if (ajuda.isNotEmpty()) "Nos seus dias bons, o que ajudou foi ${ajuda.joinToString(" e ")}. Dá pra usar isso como antídoto."
                    else "Tenta anotar o que acontece antes disso nos próximos dias. Fica mais fácil achar o gatilho.",
                Recomendacao.Tom.ATENCAO,
            )
        }

        val ultima = mutableListOf<Double>()
        val anterior = mutableListOf<Double>()
        for (i in 0 until 14) {
            val d = hoje.minusDays(i.toLong())
            val n = registros[d]?.nota ?: 0
            if (!dentro(d) || n == 0) continue
            (if (i < 7) ultima else anterior) += n.toDouble()
        }
        if (ultima.size >= 3 && anterior.size >= 3) {
            val dif = Analise.media(ultima) - Analise.media(anterior)
            if (dif <= -0.6) r += Recomendacao("A última semana pesou mais", "Nota média ${um(Analise.media(ultima))} contra ${um(Analise.media(anterior))} na semana anterior. Dá uma olhada no que apareceu de ruim nesses dias e no que você parou de fazer.", Recomendacao.Tom.ATENCAO)
            else if (dif >= 0.6) r += Recomendacao("A última semana foi melhor", "Nota média ${um(Analise.media(ultima))} contra ${um(Analise.media(anterior))} na anterior. O que mudou? Anota pra conseguir repetir.", Recomendacao.Tom.BOM)
        }

        val semana = a.porDiaDaSemana.withIndex().filter { it.value.second >= 2 }
        if (semana.size >= 4) {
            val pior = semana.minBy { it.value.first }
            if (a.media - pior.value.first >= 0.7) r += Recomendacao("${DIAS[pior.index]} costuma ser seu dia mais difícil", "Média ${um(pior.value.first)} contra ${um(a.media)} no geral. Planeja algo leve ou que você curte pra esse dia.", Recomendacao.Tom.ATENCAO)
        }

        for (m in metas.filter { !it.concluida }) {
            val falta = m.passos.filter { !it.feito }
            if (m.habito.isNotEmpty() && m.habito in ajustes.habitos) {
                val ds = (0 until 14).map { hoje.minusDays(it.toLong()) }.filter(::dentro)
                val n = ds.count { registros[it]?.habitos?.get(m.habito) == true }
                if (ds.size >= 5 && n.toDouble() / ds.size < 0.5) r += Recomendacao(
                    "Meta “${m.titulo}” ficando pra trás",
                    "${m.habito} em $n de ${ds.size} dias nas últimas semanas. " + (falta.firstOrNull()?.let { "Próximo passo: “${it.texto}”." } ?: "Escolhe uns dias fixos na semana pra isso."),
                    Recomendacao.Tom.NEUTRO,
                )
            }
            if (m.passos.isEmpty() && m.titulo.isNotBlank()) r += Recomendacao("Quebra “${m.titulo}” em passos", "Meta sem passos fica abstrata. Escreve 2 ou 3 coisas pequenas que dá pra fazer essa semana.", Recomendacao.Tom.NEUTRO)
            val prazo = m.prazo
            if (prazo != null && m.passos.isNotEmpty()) {
                val faltam = (prazo.toEpochDay() - hoje.toEpochDay()).toInt()
                val feito = 1 - falta.size.toDouble() / m.passos.size
                if (faltam in 0..30 && feito < 0.5) r += Recomendacao("Faltam $faltam dias pra “${m.titulo}”", "Você fez ${m.passos.size - falta.size} de ${m.passos.size} passos. Vale rever o prazo ou focar no próximo passo agora.", Recomendacao.Tom.ATENCAO)
            }
        }

        if (ajustes.porque.isBlank()) r += Recomendacao("Escreve o seu porquê", "Nos Ajustes, em Seu desafio. Um motivo forte, com suas palavras, é o que te faz voltar nos dias sem vontade.", Recomendacao.Tom.NEUTRO)

        val poucoSono = a.sonoComNota.filter { registros[it]!!.sono!! < 7 }.map { registros[it]!!.nota.toDouble() }
        val bomSono = a.sonoComNota.filter { registros[it]!!.sono!! >= 7 }.map { registros[it]!!.nota.toDouble() }
        if (poucoSono.size >= 3 && bomSono.size >= 3 && Analise.media(bomSono) - Analise.media(poucoSono) >= 0.5) r += Recomendacao(
            "Dormir 7h ou mais muda seu dia",
            "Com 7h ou mais de sono sua nota média é ${um(Analise.media(bomSono))}; com menos, ${um(Analise.media(poucoSono))}. Você dormiu menos de 7h em ${poucoSono.size} dos ${a.sonoComNota.size} dias com sono anotado.",
            Recomendacao.Tom.BOM,
        )

        SENTIMENTOS.filter { !it.third }.map { it to (a.sentimentos[it.first] ?: 0) }.maxByOrNull { it.second }?.takeIf { it.second >= 4 }?.let { (s, n) ->
            val serio = s.first in setOf("ansioso", "triste", "sozinho")
            r += Recomendacao(
                "Você marcou “${s.second.lowercase()}” em $n dias",
                "Vale ver o que esses dias têm em comum: procura “${s.second.lowercase()}” na busca da aba Ano." + if (serio) " Se tiver pesando, conversar com alguém de confiança ajuda." else "",
                Recomendacao.Tom.ATENCAO,
            )
        }

        val ultimos7 = (0 until 7).map { hoje.minusDays(it.toLong()) }.count { dentro(it) && registros[it]?.temRegistro == true }
        if (hoje.toEpochDay() - ajustes.inicio.toEpochDay() >= 7 && ultimos7 < 4) r += Recomendacao("Registrou $ultimos7 dos últimos 7 dias", "Quanto mais dias registrados, mais claros ficam os padrões. Mesmo só a nota do dia já ajuda.", Recomendacao.Tom.NEUTRO)

        if (a.copos.size >= 5 && Analise.media(a.copos.map { it.toDouble() }) < ajustes.metaAgua * 0.7) r += Recomendacao(
            "Pouca água",
            "Média de ${um(Analise.media(a.copos.map { it.toDouble() }))} copos nos dias anotados, pra uma meta de ${ajustes.metaAgua}. Deixa uma garrafa à vista e liga o lembrete de água nos Ajustes.",
            Recomendacao.Tom.ATENCAO,
        )

        if (r.isEmpty()) r += if (a.registrados.size < 10) Recomendacao("Ainda poucos dias", "Com uns 10 dias registrados começam a aparecer padrões e recomendações.", Recomendacao.Tom.NEUTRO)
        else Recomendacao("Tudo estável por aqui", "Nenhum alerta no período. Continua registrando.", Recomendacao.Tom.NEUTRO)
        return r.take(6)
    }
}
