package app.ark365.caminho

import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class CaminhoTest {
    private val inicio = LocalDate.parse("2026-12-01")
    private val ajustes = Ajustes(inicio, listOf("Academia"), "")
    private fun d(n: Int) = inicio.plusDays(n - 1L)
    private fun dias(vararg n: Int) = n.associate { d(it) to Dia(nota = 4) }
    private fun em(hoje: Int, dias: Map<LocalDate, Dia>) = Caminho.posicao(dias, inicio, ajustes.fim, d(hoje))

    @Test
    fun faltarNaoTiraPasso() {
        assertEquals(3, em(3, dias(1, 2, 3)).passos)
        val depois = em(40, dias(1, 2, 3))
        assertEquals(3, depois.passos)
        assertEquals(Situacao.ACAMPOU, depois.situacao)
        assertEquals(36, depois.parado)
        assertEquals(4, em(40, dias(1, 2, 3, 40)).passos)
    }

    @Test
    fun cadaSituacaoTemSuaFala() {
        fun fala(p: Posicao) = Caminho.fala(p, ajustes, true)
        assertEquals(Situacao.ANTES, em(0, emptyMap()).situacao)
        assertEquals(Situacao.SAIDA, em(9, emptyMap()).situacao)
        assertEquals("Andamos hoje. Faltam 23 passos pra fogueira 1, na Clareira.", fala(em(2, dias(1, 2))))
        assertEquals("Bora mais um passo? Faltam 23 passos pra fogueira 1, na Clareira.", fala(em(3, dias(1, 2))))
        assertEquals("Acampei aqui ontem. A gente continua do mesmo lugar.", fala(em(4, dias(1, 2))))
        assertEquals("Acampei aqui faz 2 dias. A gente continua do mesmo lugar.", fala(em(5, dias(1, 2))))
        assertEquals("Chegamos! Fogueira 1 acesa, na Clareira.", fala(em(25, dias(*(1..25).toList().toIntArray()))))
        assertEquals("Bora mais um passo? Falta 1 passo pra fogueira 1, na Clareira.", fala(em(25, dias(*(1..24).toList().toIntArray()))))
        assertEquals(Situacao.ACABOU, em(366, dias(1)).situacao)
    }

    @Test
    fun asDozeFogueirasCabemNoAnoComFolga() {
        // faltando um dia a cada seis, ainda dá pra acender todas
        val p = em(365, (1..365).filter { it % 6 != 0 }.associate { d(it) to Dia(nota = 3) })
        assertEquals(12, p.acesas)
        assertEquals(300, p.naTrilha)
        assertEquals(0, p.falta)
        assertTrue(Caminho.fala(p, ajustes, false).contains("passeio"))
        assertEquals(12, Caminho.LUGARES.size)
    }

    @Test
    fun soContaDiaRegistradoDentroDoDesafio() {
        val p = em(10, mapOf(d(-3) to Dia(nota = 5), d(2) to Dia(), d(3) to Dia(nota = 5), d(11) to Dia(nota = 5)))
        assertEquals(listOf(d(3)), p.datas)
    }

    @Test
    fun aFogueiraGuardaOTrechoDela() {
        val todos = (1..30).associate { d(it) to Dia(nota = if (it == 7) 5 else 3, melhorMomento = if (it % 5 == 0 || it == 7) "momento $it" else "", marcante = it == 20, fotos = listOf("f$it")) }
        val p = em(30, todos)
        val l = Caminho.lembranca(1, p, todos)!!
        assertEquals(d(1) to d(25), l.de to l.ate)
        assertEquals(listOf("momento 5", "momento 7", "momento 20"), l.momentos.map { it.second })
        assertEquals(setOf("f7", "f20"), l.fotos.toSet()) // só dos dias bons ou marcantes
        assertEquals(1, l.bons)
        assertNull(Caminho.lembranca(2, p, todos))
    }

    @Test
    fun aTrilhaNaoTemTranco() {
        val pontos = (0..3000).map { Trilha.x(it / 10f) to Trilha.y(it / 10f) }
        assertTrue(pontos.zipWithNext().all { (a, b) -> abs(a.first - b.first) < 1.5f && b.second < a.second })
        // o bichinho (28 de largura) cabe na tela em qualquer passo
        assertTrue(pontos.all { (x, _) -> x - 14 >= 0 && x + 14 <= Trilha.LARGURA })
    }

    @Test
    fun andarNaoMudaAPaisagem() {
        // de um dia pro outro as árvores ficam onde estão: só mudam os passos e a vaga da barraca, perto do bichinho
        val a = Trilha.desenhar(List(29) { 4 }, acampado = false, noite = false)
        val b = Trilha.desenhar(List(30) { 4 }, acampado = false, noite = false)
        val linhas = a.indices.filter { a[it] != b[it] }.map { it / Trilha.LARGURA }
        assertTrue("mudou ${linhas.size} pixels", linhas.isNotEmpty())
        val y = Trilha.y(30f)
        assertTrue("mudou longe: ${linhas.min()}..${linhas.max()} perto de $y", linhas.all { abs(it - y) < 40 })
        assertArrayEquals(a, Trilha.desenhar(List(29) { 4 }, acampado = false, noite = false))
    }

    @Test
    fun desenhaDoPrimeiroAoUltimoPasso() {
        for (n in listOf(0, 1, 25, 150, 300, 365)) for (noite in listOf(false, true)) {
            val q = Trilha.desenhar(List(n) { it % 6 }, acampado = n % 2 == 1, noite = noite)
            assertEquals(Trilha.LARGURA * Trilha.ALTURA, q.size)
            assertFalse(q.any { it ushr 24 != 0xFF }) // sem buraco transparente
        }
    }
}
