package app.ark365.caminho

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * O desenho da trilha em pixel art, feito na hora por código: doze paisagens empilhadas, da Clareira
 * (embaixo) ao Topo. Nada aqui depende da tela, então dá pra desenhar e conferir fora do celular.
 */
object Trilha {
    const val LARGURA = 112
    private const val BASE = 34
    private const val POR_PASSO = 4.48f
    private const val CEU = 60
    const val ALTURA = BASE + 1344 + CEU

    /** Onde fica o passo [p] (0 é a saída). Aceita fração, pro bichinho andar entre um e outro. */
    fun x(p: Float): Float {
        val lado = if ((p / Caminho.TRECHO).toInt() % 2 == 0) 1 else -1
        return LARGURA / 2f + lado * 30f * sin(2 * PI * p / Caminho.TRECHO).toFloat()
    }

    fun y(p: Float): Float = ALTURA - BASE - p * POR_PASSO

    /** O centro da base da fogueira [k] (1 a 12): sempre do lado de fora da curva. */
    fun fogueiraX(k: Int) = LARGURA / 2 + if (k % 2 == 1) 24 else -24
    fun fogueiraY(k: Int) = y((k * Caminho.TRECHO).toFloat()).roundToInt() + 2

    private fun c(hex: Long) = (0xFF000000 or hex).toInt()

    private class Paisagem(val chao: Int, val escuro: Int, val claro: Int, val trilha: Int, val beira: Int, val enfeites: List<Pair<Int, Enfeite>>, val cheio: Float)
    private class Enfeite(val grade: List<String>, val cores: Map<Char, Int>)

    private val TINTA = c(0x2b1d4a)
    private fun cores(vararg p: Pair<Char, Long>) = p.associate { (k, v) -> k to c(v) } + ('o' to TINTA)

    private val ARVORE = listOf(
        "....oooo....", "..oohaaaoo..", ".ohhaaaaaao.", ".ohaaaaaaao.", "ohaaaaaaaaAo", "oaaaaaaaaaAo", "oaaaaaaaaAAo",
        "oAaaaaaaAAAo", ".oAAaaAAAAo.", "..ooAAAAoo..", "....ottTo...", "....ottTo...", "....oooo....",
    )
    private val PINHEIRO = listOf(
        ".....o.....", "....oho....", "...ohaAo...", "..ohaaAAo..", "...ohaAo...", "..ohaaAAo..", ".ohaaaaAAo.", "..ohaaAAo..",
        ".ohaaaaAAo.", "ohaaaaaAAAo", ".ooootTooo.", "....otTo...", "....oooo...",
    )
    private val PEDRA = listOf("...oooo..", "..ohhaao.", ".ohaaaaAo", "ohaaaaAAo", "oaaaAAAAo", ".ooooooo.")
    private val MOITA = listOf("..oooooo..", ".ohhaaaao.", "ohhaaaaaAo", "ohaaaaaAAo", "oaaaaAAAAo", ".oooooooo.")
    private val FLOR = listOf(".f.", "fyf", ".f.", ".v.")
    private val FLORES = listOf(".f....g.", "fyf..gyg", ".f.f..g.", ".vfyf.v.", "..vfv...", "...v....")
    private val CAPIM = listOf("v..v.", ".v.vv", ".vvv.")
    private val COGUMELO = listOf("..oooo..", ".orrwro.", "orwrrrro", "orrrrwro", ".oooooo.", "..owwo..", "..oooo..")
    private val CACTO = listOf("...ooo...", "..ohaAo..", "o.ohaAo..", "aoohaAo.o", "aaohaAooa", "oaahaAoaa", ".oahaAaao", "..ohaAoo.", "..ohaAo..", "..ohaAo..", "..ooooo..")
    private val CRISTAL = listOf("...oo...", "..ohao..", "..ohao..", "oohhaao.", "ohohaaoo", "ohohaaoa", "oaohaaoA", ".ooooooo")
    private val NUVEM = listOf(".....wwww.......", "...wwwwwwww.....", ".wwwwwwwwwwwww..", "wwwwwwwwwwwwwwww", ".gggwwwwwwgggg..")

    private val LENHA = listOf("..oo......oo..", ".ottoo..oottoo", "ottTTtoottTTto", ".ooottttttooo.", "..otTTooTTto..", "...oo....oo...")
    /** Dois quadros da chama; eles se alternam na tela. */
    val CHAMAS = listOf(
        listOf("....F.....", "....FF..F.", "..F.FYF.F.", "..FFFYFFF.", ".FFYYYYFF.", ".FYYWWYYF.", ".FYWWWWYF.", "..YYWWYY.."),
        listOf(".....F....", ".F..FF....", ".F.FYF..F.", ".FFFYYFFF.", ".FFYYYYFF.", ".FYYWWYYF.", ".FYWWWWYF.", "..YYWWYY.."),
    )
    val CORES_CHAMA = mapOf('F' to c(0xff6426), 'Y' to c(0xffb52e), 'W' to c(0xfff0c2))
    private val PEGADA = listOf(".ooo.", "ommmo", "ommmo", ".ooo.")
    private val BARRACA = listOf(
        ".........oo.........", "........oLRo........", ".......oLLRRo.......", "......oLLoRRRo......", ".....oLLLooRRRo.....", "....oLLLoYYoRRRo....",
        "...oLLLLoYYoRRRRo...", "..oLLLLoYYYYoRRRRo..", ".oLLLLLoYYYYoRRRRRo.", "oLLLLLoYYYYYYoRRRRRo", "oooooooooooooooooooo",
    )

    private val VERDE = cores('h' to 0x9be08a, 'a' to 0x5fb55c, 'A' to 0x3f8c4b, 't' to 0x9a6a44, 'T' to 0x74492f)
    private val MATA = cores('h' to 0x74c47c, 'a' to 0x3f8f58, 'A' to 0x2a6b46, 't' to 0x8a5c3c, 'T' to 0x66402a)
    private val OUTONO = cores('h' to 0xffc766, 'a' to 0xf08a3c, 'A' to 0xc75a2a, 't' to 0x8a5c3c, 'T' to 0x66402a)
    private val NEVADO = cores('h' to 0xffffff, 'a' to 0xdbe8f5, 'A' to 0x7ba3b8, 't' to 0x8a5c3c, 'T' to 0x66402a)
    private val CINZA = cores('h' to 0xd9d3e2, 'a' to 0xa89fb8, 'A' to 0x7d7391)
    private val AREIA = cores('h' to 0xf3dcae, 'a' to 0xcfa468, 'A' to 0xa67a47)
    private val GELO = cores('h' to 0xf2fcff, 'a' to 0xa9dcf2, 'A' to 0x6fb0d6)
    private val LILAS = cores('h' to 0xf4e6ff, 'a' to 0xc79bf2, 'A' to 0x8f5cf0)
    private val ROSAS = cores('f' to 0xff7f9f, 'g' to 0xffffff, 'y' to 0xffd24a, 'v' to 0x3f8c4b)
    private val AMARELAS = cores('f' to 0xffd24a, 'g' to 0xc79bf2, 'y' to 0xff8f45, 'v' to 0x3f8c4b)
    private val MATO = cores('v' to 0x4f9f55)
    private val COGU = cores('r' to 0xe8503a, 'w' to 0xfff3e0)

    private val PAISAGENS = listOf(
        Paisagem(c(0x9ad981), c(0x86c972), c(0xb0e596), c(0xe9d3a4), c(0xc7a877), listOf(4 to Enfeite(FLORES, ROSAS), 5 to Enfeite(ARVORE, VERDE), 3 to Enfeite(MOITA, VERDE), 2 to Enfeite(CAPIM, MATO)), 0.95f),
        Paisagem(c(0x8fd39b), c(0x7bc38a), c(0xa6e0ae), c(0xe5cfa0), c(0xbfa173), listOf(3 to Enfeite(MOITA, VERDE), 3 to Enfeite(PEDRA, CINZA), 4 to Enfeite(ARVORE, VERDE), 2 to Enfeite(FLORES, AMARELAS), 2 to Enfeite(CAPIM, MATO)), 0.95f),
        Paisagem(c(0x6fb56c), c(0x5da35d), c(0x82c47c), c(0xd2b98a), c(0x9c8258), listOf(5 to Enfeite(ARVORE, MATA), 3 to Enfeite(PINHEIRO, MATA), 2 to Enfeite(COGUMELO, COGU)), 0.92f),
        Paisagem(c(0xb4de78), c(0xa1ce68), c(0xc8ea90), c(0xeedbb0), c(0xc9ae7c), listOf(5 to Enfeite(FLORES, ROSAS), 5 to Enfeite(FLORES, AMARELAS), 1 to Enfeite(ARVORE, VERDE)), 0.9f),
        Paisagem(c(0xc9bda9), c(0xb5a893), c(0xd9cfbe), c(0xe9dcc3), c(0xa39479), listOf(6 to Enfeite(PEDRA, CINZA), 2 to Enfeite(PEDRA, AREIA), 1 to Enfeite(MOITA, VERDE), 1 to Enfeite(CAPIM, MATO)), 0.7f),
        Paisagem(c(0x93d6a8), c(0x7ec596), c(0xabe3bb), c(0xe9d3a4), c(0xc2a577), listOf(3 to Enfeite(ARVORE, VERDE), 3 to Enfeite(CAPIM, MATO), 2 to Enfeite(MOITA, VERDE), 2 to Enfeite(FLOR, AMARELAS)), 0.95f),
        Paisagem(c(0xf0d28e), c(0xe2bf76), c(0xf8e2ab), c(0xd3aa66), c(0xb48a4a), listOf(4 to Enfeite(CACTO, VERDE), 2 to Enfeite(PEDRA, AREIA)), 0.5f),
        Paisagem(c(0xe0b066), c(0xcf9b52), c(0xecc47f), c(0xf0dcb0), c(0xa9793f), listOf(6 to Enfeite(ARVORE, OUTONO), 2 to Enfeite(COGUMELO, COGU), 2 to Enfeite(MOITA, OUTONO)), 0.8f),
        Paisagem(c(0x8bb0a2), c(0x789d90), c(0x9ec1b3), c(0xd6c9ab), c(0x8d8268), listOf(5 to Enfeite(PINHEIRO, MATA), 3 to Enfeite(PEDRA, CINZA)), 0.8f),
        Paisagem(c(0xeaf1fa), c(0xd3dff0), c(0xffffff), c(0xd5c6ab), c(0xa59a88), listOf(6 to Enfeite(PINHEIRO, NEVADO), 2 to Enfeite(PEDRA, NEVADO)), 0.7f),
        Paisagem(c(0xc9e4f7), c(0xb1d3ec), c(0xe2f3ff), c(0xe6e0da), c(0x8fa6bd), listOf(5 to Enfeite(CRISTAL, GELO), 2 to Enfeite(PEDRA, NEVADO)), 0.6f),
        Paisagem(c(0xb7a3dd), c(0xa48fce), c(0xcab9ea), c(0xefe2cf), c(0x7f6aa8), listOf(4 to Enfeite(CRISTAL, LILAS), 4 to Enfeite(PEDRA, CINZA)), 0.6f),
    )

    // as cores das notas do dia, as mesmas dos quadradinhos; 0 é registro sem nota
    private val NOTAS = intArrayOf(c(0xc9b6ee), c(0x3a1580), c(0x8f5cf0), c(0xffffff), c(0xffb25c), c(0xff6a1a))
    private val AGUA = c(0x5fb4e8)
    private val AGUA_CLARA = c(0xa9dcf7)
    private val MARGEM = c(0xe6d6a0)
    private val TABUA = c(0xb07a4a)
    private val TABUA_ESCURA = c(0x7d5030)

    /**
     * A trilha inteira, com [notas] dos dias já andados (um por passo). As fogueiras saem só com a
     * lenha: a chama é por cima, na tela, pra poder tremer. Com [acampado], põe a barraca.
     */
    fun desenhar(notas: List<Int>, acampado: Boolean, noite: Boolean): IntArray {
        val passos = minOf(notas.size, Caminho.TOTAL)
        val px = IntArray(LARGURA * ALTURA)
        val ocupado = BooleanArray(px.size) // onde enfeite não pode ficar
        val acaso = Random(365)
        fun ocupar(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in maxOf(0, y0)..minOf(ALTURA - 1, y1)) for (x in maxOf(0, x0)..minOf(LARGURA - 1, x1)) ocupado[y * LARGURA + x] = true
        }
        fun pintar(grade: List<String>, cor: Map<Char, Int>, x0: Int, y0: Int) = grade.forEachIndexed { j, l ->
            l.forEachIndexed { i, ch ->
                val x = x0 + i; val y = y0 + j
                if (x in 0 until LARGURA && y in 0 until ALTURA) cor[ch]?.let { px[y * LARGURA + x] = it }
            }
        }

        val porTrecho = Caminho.TRECHO * POR_PASSO
        fun paisagem(y: Int, x: Int, tremor: Int): Paisagem {
            val altura = ALTURA - BASE - y + tremor + 3 * sin(x / 7f)
            return PAISAGENS[(altura / porTrecho).toInt().coerceIn(0, PAISAGENS.lastIndex)]
        }

        // chão, com a passagem de uma paisagem pra outra esfarelada
        for (y in 0 until ALTURA) for (x in 0 until LARGURA) {
            val p = paisagem(y, x, acaso.nextInt(-5, 6))
            val s = acaso.nextInt(100)
            px[y * LARGURA + x] = when { s < 5 -> p.escuro; s < 9 -> p.claro; else -> p.chao }
        }

        // água: o riacho atravessa a trilha (com ponte) e o lago fica dos dois lados
        val riacho = y(1.5f * Caminho.TRECHO).toInt()
        for (x in 0 until LARGURA) {
            val meio = riacho + (3 * sin(x / 9f)).roundToInt()
            for (d in -8..8) {
                val y = meio + d
                px[y * LARGURA + x] = when { abs(d) == 8 -> MARGEM; d == -3 && x % 14 < 6 || d == 3 && (x + 7) % 14 < 5 -> AGUA_CLARA; else -> AGUA }
            }
        }
        ocupar(0, riacho - 13, LARGURA, riacho + 12)
        for ((cx, p) in listOf(89 to 5.4f, 23 to 18.6f)) {
            val cy = y(5 * Caminho.TRECHO + p).toInt()
            for (y in cy - 17..cy + 17) for (x in cx - 25..cx + 25) {
                if (x !in 0 until LARGURA) continue
                val d = hypot((x - cx) / 21f, (y - cy) / 14f) + 0.05f * sin(x / 3f + y / 4f)
                if (d < 1.1f) px[y * LARGURA + x] = when { d > 1f -> MARGEM; (y - cy) % 7 == 0 && (x + y) % 13 < 5 -> AGUA_CLARA; else -> AGUA }
            }
            ocupar(cx - 24, cy - 17, cx + 24, cy + 16)
        }

        // a trilha: primeiro a beira, depois o miolo; em cima da água vira ponte
        for ((raio, beira) in listOf(5.6f to true, 4.4f to false)) for (i in -30..(Caminho.TOTAL * 5 + 12)) {
            val t = i / 5f
            val cx = if (t < 0) LARGURA / 2f else x(minOf(t, Caminho.TOTAL.toFloat()))
            val cy = y(t)
            for (y in (cy - raio).toInt()..(cy + raio).toInt()) for (x in (cx - raio).toInt()..(cx + raio).toInt()) {
                if (x !in 0 until LARGURA || y !in 0 until ALTURA || hypot(x - cx, (y - cy) * 1.15f) > raio) continue
                val p = paisagem(y, x, 0)
                val ponte = abs(y - riacho) <= 9
                px[y * LARGURA + x] = when { ponte && (beira || y % 4 == 0) -> TABUA_ESCURA; ponte -> TABUA; beira -> p.beira; else -> p.trilha }
            }
            ocupar(cx.toInt() - 7, cy.toInt() - 5, cx.toInt() + 7, cy.toInt() + 6)
        }

        // o alto: depois da última fogueira a terra acaba e começa o céu
        val chaoAcaba = CEU - 30
        val ceu = listOf(c(0x3a2a7a), c(0x5a3fa8), c(0x8a5cc8), c(0xd67fc0), c(0xffa88a))
        for (x in 0 until LARGURA) {
            val fim = chaoAcaba + (7 * abs(x - LARGURA / 2) / (LARGURA / 2f)).toInt() + (1.5f * sin(x / 5f)).roundToInt()
            for (y in 0..fim) {
                val faixa = y * ceu.size.toFloat() / (chaoAcaba + 6) + acaso.nextFloat() * 0.5f - 0.25f
                px[y * LARGURA + x] = if (y == fim) TINTA else ceu[faixa.toInt().coerceIn(0, ceu.lastIndex)]
            }
        }
        repeat(26) { px[acaso.nextInt(2, 18) * LARGURA + acaso.nextInt(LARGURA)] = c(0xfff6d8) }
        pintar(NUVEM, cores('w' to 0xffffff, 'g' to 0xf0c4dc), 8, 14)
        pintar(NUVEM, cores('w' to 0xffffff, 'g' to 0xf0c4dc), 82, 8)
        ocupar(0, 0, LARGURA, chaoAcaba + 10)

        // lugar das fogueiras, com o nome embaixo
        for (k in 1..Caminho.FOGUEIRAS) {
            val fy = fogueiraY(k)
            ocupar(fogueiraX(k) - 9, fy - 14, fogueiraX(k) + 9, fy + 4)
            ocupar(fogueiraX(k) - 20, fy + 2, fogueiraX(k) + 20, fy + 13)
        }
        val bx = x(passos.toFloat()).roundToInt()
        val by = y(passos.toFloat()).roundToInt()
        val barracaX = if (bx > LARGURA / 2 || bx == LARGURA / 2 && (passos / Caminho.TRECHO) % 2 == 1) bx - 32 else bx + 12
        // a vaga da barraca é sempre reservada, acampado ou não: assim as árvores não somem e voltam
        ocupar(barracaX - 1, by - 11, barracaX + 20, by + 2)

        // enfeites numa grade meio torta, de cima pra baixo (o de baixo fica na frente)
        for (linha in 0..ALTURA / 13) for (coluna in 0..LARGURA / 13) {
            val x0 = coluna * 13 + acaso.nextInt(-4, 5)
            val y0 = linha * 13 + acaso.nextInt(-3, 4)
            val sorte = acaso.nextFloat()
            val qual = acaso.nextFloat()
            val p = paisagem((y0 + 8).coerceIn(0, ALTURA - 1), x0, 0)
            if (sorte > p.cheio) continue
            var peso = qual * p.enfeites.sumOf { it.first }
            val e = p.enfeites.firstOrNull { peso -= it.first; peso < 0 }?.second ?: p.enfeites.last().second
            val l = e.grade[0].length; val a = e.grade.size
            if (y0 < 0 || y0 + a > ALTURA) continue
            val livre = (y0 until y0 + a).all { y -> (x0 until x0 + l).all { x -> x !in 0 until LARGURA || !ocupado[y * LARGURA + x] } }
            if (livre) pintar(e.grade, e.cores, x0, y0)
        }

        // os passos que faltam são só a marca no chão
        for (i in passos + 1..Caminho.TOTAL) {
            val cx = x(i.toFloat()).roundToInt(); val cy = y(i.toFloat()).roundToInt()
            pintar(listOf("mm", "mm"), mapOf('m' to paisagem(cy, cx, 0).beira), cx - 1, cy - 1)
        }
        val madeira = cores('t' to 0x9a6a44, 'T' to 0x74492f)
        for (k in 1..Caminho.FOGUEIRAS) pintar(LENHA, madeira, fogueiraX(k) - 7, fogueiraY(k) - 4)
        if (acampado) pintar(BARRACA, cores('L' to 0xff8f45, 'R' to 0xd9622a, 'Y' to 0xffe08a), barracaX, by - 9)

        if (noite) escurecer(px, passos / Caminho.TRECHO, bx, by)
        // os já andados, da cor da nota do dia; por último, pra brilharem também de noite
        for (i in 1..passos) {
            pintar(PEGADA, mapOf('o' to TINTA, 'm' to NOTAS[notas[i - 1].coerceIn(0, 5)]), x(i.toFloat()).roundToInt() - 2, y(i.toFloat()).roundToInt() - 2)
        }
        return px
    }

    /** De noite tudo fica azulado, menos em volta das fogueiras acesas e do bichinho. */
    private fun escurecer(px: IntArray, acesas: Int, bx: Int, by: Int) {
        val luzes = (1..acesas).map { Triple(fogueiraX(it), fogueiraY(it) - 3, 34f) } + Triple(bx, by - 6, 28f)
        for (y in 0 until ALTURA) for (x in 0 until LARGURA) {
            var luz = 0f
            for ((lx, ly, r) in luzes) if (abs(ly - y) < r) luz = maxOf(luz, 1f - hypot((x - lx).toFloat(), (y - ly).toFloat()) / r)
            // em degraus, com um xadrez na passagem, pra continuar com cara de pixel
            val n = ((luz * 4 + if ((x + y) % 2 == 0) 0.25f else -0.25f).roundToInt() / 4f).coerceIn(0f, 0.85f)
            val v = px[y * LARGURA + x]
            fun canal(desloca: Int, fator: Float, soma: Int, quente: Float): Int {
                val dia = v shr desloca and 255
                return (dia * fator + soma + (dia * quente - dia * fator - soma) * n).toInt().coerceIn(0, 255)
            }
            px[y * LARGURA + x] = (0xFF000000).toInt() or (canal(16, 0.32f, 10, 1.04f) shl 16) or (canal(8, 0.34f, 10, 0.95f) shl 8) or canal(0, 0.5f, 34, 0.82f)
        }
    }
}
