package app.ark365.bichinho

/** Como o bichinho está olhando. */
enum class Expressao { NORMAL, FELIZ, TRISTE, DORMINDO, DOENTE }

/** Um acessório liberado por dias bem cuidados. A grade fica presa no topo, nos olhos ou no pescoço. */
data class Acessorio(
    val id: String,
    val nome: String,
    val dias: Int,
    val ancora: Ancora,
    val dx: Int,
    val dy: Int,
    val cores: Map<Char, Int>,
    val grade: List<String>,
)

enum class Ancora { TOPO, OLHOS, PESCOCO }

private fun c(hex: String) = 0xFF000000.toInt() or hex.removePrefix("#").toInt(16)

// os mesmos do app atual, com as mesmas chaves (o backup leva o acessório escolhido)
val ACESSORIOS = listOf(
    Acessorio("laco", "Laço", 5, Ancora.TOPO, 13, -1, mapOf('r' to c("#ff6a1a"), 'R' to c("#c94e0e")), listOf("rr.rr", "rRRRr", "rr.rr")),
    Acessorio("oculos", "Óculos escuros", 15, Ancora.OLHOS, 5, 0, mapOf('k' to c("#16131f"), 'l' to c("#3a3550")),
        listOf("kkkkkkkkkkkkkk", "kllkkkkkkkkllk", ".kkk......kkk.")),
    Acessorio("gorro", "Gorro", 30, Ancora.TOPO, 5, -4, mapOf('a' to c("#6324d6"), 'A' to c("#4a1aa3"), 'c' to c("#ffffff")),
        listOf("......cc......", ".....aaaa.....", "...aaaaaaaa...", "..aaAaaAaaAa..", ".aaAaaAaaAaaa.", "cccccccccccccc")),
    Acessorio("cachecol", "Cachecol", 60, Ancora.PESCOCO, 4, 0, mapOf('r' to c("#ff6a1a"), 'y' to c("#ffb25c")),
        listOf("rryyrryyrryyrryy", ".....ryry.......", ".....yryr.......")),
    Acessorio("coroa", "Coroa", 100, Ancora.TOPO, 8, -3, mapOf('y' to c("#ffcf33"), 'Y' to c("#d9a400"), 'r' to c("#ff6a1a")),
        listOf("y..y..y.", "yy.yy.yy", "yyyryyyy", "YYYYYYYY")),
)

/** O quadro tem 28x28: 2 pixels de folga dos lados e 4 em cima, pro chapéu e pra coroa caberem. */
const val LADO = 28
private const val FOLGA_X = 2
private const val FOLGA_Y = 4

// olho: 2 de largura por 3 de altura; boca centralizada
private val OLHOS = mapOf(
    Expressao.NORMAL to listOf("eh", "ee", "ee"),
    Expressao.FELIZ to listOf("..", "ee", "e."),
    Expressao.TRISTE to listOf("..", "ee", "ee"),
    Expressao.DORMINDO to listOf("..", "..", "ee"),
    Expressao.DOENTE to listOf("e.", ".e", "e."),
)
private val BOCA = mapOf(
    Expressao.NORMAL to listOf("mm"),
    Expressao.FELIZ to listOf("m..m", ".mm."),
    Expressao.TRISTE to listOf(".mm.", "m..m"),
    Expressao.DORMINDO to listOf("mm"),
    Expressao.DOENTE to listOf("m.m."),
)

/**
 * Desenha o bichinho: um quadro de 28x28 cores (ARGB; 0 é transparente).
 * As mesmas regras do app atual, então o bichinho tem a mesma cara nos dois.
 */
fun desenhar(especie: Especie, expressao: Expressao, doente: Boolean = false, acessorio: String = ""): IntArray {
    val cor = if (doente) especie.cores + especie.coresDoente else especie.cores
    val px = Array(24) { y -> CharArray(24) { x -> especie.grade[y].getOrElse(x) { '.' } } }
    fun pinta(x: Int, y: Int, ch: Char) {
        if (x in 0..23 && y in 0..23 && ch != '.') px[y][x] = ch
    }

    for ((x, y) in especie.olhos) OLHOS.getValue(expressao).forEachIndexed { j, l -> l.forEachIndexed { i, ch -> pinta(x + i, y + j, ch) } }
    BOCA.getValue(expressao).forEachIndexed { j, l ->
        l.forEachIndexed { i, ch -> pinta(especie.boca.first + 1 - l.length / 2 + i, especie.boca.second + j, ch) }
    }
    if (expressao == Expressao.FELIZ || expressao == Expressao.NORMAL) for ((x, y) in especie.bochechas) { pinta(x, y, 'p'); pinta(x + 1, y, 'p') }
    if (especie.mascara) {
        val k = Array(24) { px[it].copyOf() }
        for (y in 1..22) for (x in 1..22) {
            if (k[y][x] == 'w' && listOf(k[y - 1][x], k[y + 1][x], k[y][x - 1], k[y][x + 1]).any { it in "bBh" }) px[y][x] = 'g'
        }
    }
    if (especie.bigode) {
        for ((x, y) in listOf(6 to 13, 5 to 14, 17 to 13, 18 to 14)) pinta(x, y, 'k')
        pinta(11, 11, 'n'); pinta(12, 11, 'n')
    }

    val quadro = IntArray(LADO * LADO)
    for (y in 0 until 24) for (x in 0 until 24) {
        val argb = cor[px[y][x]] ?: continue
        quadro[(y + FOLGA_Y) * LADO + x + FOLGA_X] = argb
    }
    ACESSORIOS.firstOrNull { it.id == acessorio }?.let { a -> desenharAcessorio(quadro, a, especie) }
    return quadro
}

/** Quantos passos deixam o bichinho todo aceso. */
const val PASSOS_ACESO = 5

/**
 * O bichinho da Manhã: com 0 passos está apagado, cor de cinza e sem chama; cada passo devolve cor,
 * e a chama da brasinha cresce uma linha. Com todos, é o desenho de sempre.
 */
fun acender(especie: Especie, passos: Int): Especie {
    val n = passos.coerceIn(0, PASSOS_ACESO)
    if (n == PASSOS_ACESO) return especie
    val grade = if (especie.chama == 0) especie.grade else especie.grade.mapIndexed { y, linha ->
        when {
            y < especie.chama - n -> ".".repeat(linha.length)
            n == 0 && y == especie.chama -> linha.map { if (it in "FYW") 'o' else it }.joinToString("") // fecha o alto da cabeça
            else -> linha
        }
    }
    return especie.copy(grade = grade, cores = especie.cores.mapValues { (_, cor) -> desbotar(cor, brilho(n)) })
}

/** De 0,25 (apagado) a 1 (com a cor toda, a partir de três passos). */
fun brilho(passos: Int): Float = 0.25f + 0.75f * minOf(1f, passos.coerceAtLeast(0) / 3f)

private fun desbotar(argb: Int, brilho: Float): Int {
    val r = argb shr 16 and 255
    val g = argb shr 8 and 255
    val b = argb and 255
    val cinza = 0.3f * r + 0.59f * g + 0.11f * b
    fun canal(v: Int) = (cinza + (v - cinza) * brilho).toInt().coerceIn(0, 255)
    return (argb and 0xFF000000.toInt()) or (canal(r) shl 16) or (canal(g) shl 8) or canal(b)
}

/** Desenha só o acessório, num quadro vazio do mesmo tamanho (usado por cima da imagem própria). */
fun desenharAcessorio(quadro: IntArray, a: Acessorio, especie: Especie) {
    val y0 = when (a.ancora) {
        Ancora.TOPO -> especie.topo + a.dy
        Ancora.OLHOS -> especie.olhos[0].second + a.dy
        Ancora.PESCOCO -> especie.pescoco + a.dy
    }
    a.grade.forEachIndexed { j, l ->
        l.forEachIndexed { i, ch ->
            val argb = a.cores[ch] ?: return@forEachIndexed
            val x = a.dx + i + FOLGA_X
            val y = y0 + j + FOLGA_Y
            if (x in 0 until LADO && y in 0 until LADO) quadro[y * LADO + x] = argb
        }
    }
}
