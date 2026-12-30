package app.ark365.bichinho

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RegrasTest {
    private val inicio = LocalDate.parse("2026-11-01")
    private fun dia(n: Long) = inicio.plusDays(n)

    // um dia bem cuidado: 8 copos, 8 horas de sono, academia e nota Bom
    private val bom = Dia(nota = 4, sono = 8.0, habitos = mapOf("Academia" to true)).comCopos(8)

    @Test
    fun oPuloSaiDoChaoEVolta() {
        assertEquals(0f, salto(0f))
        assertEquals(0f, salto(1f)) // parado, ele não sai do lugar
        assertTrue(salto(0.35f) < -0.11f) // no meio, está no alto
        assertTrue(salto(0.85f) > 0f) // e quica antes de parar
    }

    @Test
    fun cuidadoDeUmDia() {
        val c = Regras.cuidado(bom, metaAgua = 8)
        assertEquals(100, c.agua)
        assertEquals(100, c.energia) // 60 do sono + 40 do treino
        assertEquals(88, c.alegria) // 40 + 4 x 12
        assertEquals(96, c.total)
        assertEquals(Cuidado.ZERO, Regras.cuidado(null, 8))
    }

    @Test
    fun aguaSozinhaNaoDeixaAlegre() {
        val c = Regras.cuidado(Dia().comCopos(4), metaAgua = 8)
        assertEquals(50, c.agua)
        assertEquals(0, c.alegria)
        assertEquals("energia", c.menor) // empate em zero: reclama do primeiro (como no app atual)
        assertEquals(55, Regras.cuidado(Dia(boas = listOf(Item("Li um livro"))), 8).alegria)
    }

    @Test
    fun doisDiasLargadoEAdoece() {
        val e = Regras.estado(inicio, dia(2), emptyMap(), 8, hora = 15)
        assertTrue(e.doente)
        assertEquals(Expressao.DOENTE, e.expressao)
        assertEquals(inicio.plusDays(1), e.doenteDesde)
    }

    @Test
    fun doisDiasBemCuidadosESara() {
        val dias = mapOf(dia(2) to bom, dia(3) to bom)
        // doente desde o dia 1; dia 2 bem cuidado; hoje (dia 3) bem cuidado: sara
        val e = Regras.estado(inicio, dia(3), dias, 8, hora = 15)
        assertFalse(e.doente)
        assertEquals(2, e.diasBemCuidados)
    }

    @Test
    fun cresceComOsDiasBemCuidados() {
        val dias = (0L until 20L).associate { dia(it) to bom }
        val e = Regras.estado(inicio, dia(19), dias, 8, hora = 15)
        assertEquals("Jovem", e.estagio.nome)
        assertEquals("Adulto", e.proximo?.nome)
        assertEquals(listOf("laco", "oculos"), Regras.liberados(e.diasBemCuidados).map { it.id })
    }

    @Test
    fun dormeDeNoiteEReclamaDoQueFalta() {
        assertTrue(Regras.estado(inicio, inicio, emptyMap(), 8, hora = 23).dormindo)
        val sede = Regras.estado(inicio, inicio, mapOf(inicio to Dia(nota = 5, sono = 8.0, habitos = mapOf("A" to true))), 8, hora = 15)
        assertEquals("Lumi está com sede. Bebe um copo d'água.", Regras.frase(sede, "Lumi"))
    }

    @Test
    fun lembreteDeAgua() {
        assertTrue(Regras.faltaAgua(copos = 2, meta = 8, fracao = 0.3)) // precisa de 3 às 11h
        assertFalse(Regras.faltaAgua(copos = 3, meta = 8, fracao = 0.3))
    }

    @Test
    fun coposFicamNaComidaComoNoAppAtual() {
        val d = Dia().comCopos(3)
        assertEquals(3, d.copos)
        assertTrue(d.paraJson().contains("\"c\":{\"a\":3}"))
        assertEquals(null, d.comCopos(0).comida) // sem copos e sem refeição, a comida some
    }

    @Test
    fun salamandraAntigaViraBrasinha() {
        assertEquals("brasinha", especie("salamandra").id)
        assertEquals("espirito", especie("inventada").id)
        assertEquals(listOf("espirito", "foca", "brasinha", "cavaleiro"), ESPECIES.keys.toList())
    }

    @Test
    fun aBrasinhaAcendeUmPoucoACadaPasso() {
        val b = ESPECIES.getValue("brasinha")
        fun chama(n: Int) = acender(b, n).grade.sumOf { l -> l.count { it in "FYW" } }
        assertEquals(0, chama(0))
        assertTrue((0 until PASSOS_ACESO - 1).all { chama(it) < chama(it + 1) })
        assertEquals(b, acender(b, PASSOS_ACESO)) // com todos os passos é o desenho de sempre
        for (e in ESPECIES.values) for (n in 0..PASSOS_ACESO) {
            assertTrue(acender(e, n).grade.all { it.length == 24 })
            // apagada ou acesa, a silhueta do corpo não abre buraco
            assertEquals(LADO * LADO, desenhar(acender(e, n), Expressao.NORMAL).size)
        }
        assertEquals("oooooooo", acender(b, 0).grade[4].trim('.'))
    }

    @Test
    fun todosOsDesenhosTemOTamanhoCerto() {
        for (e in ESPECIES.values) {
            assertEquals(e.id, 24, e.grade.size)
            assertTrue(e.id, e.grade.all { it.length == 24 })
            for (x in Expressao.entries) assertEquals(LADO * LADO, desenhar(e, x, x == Expressao.DOENTE, "coroa").size)
        }
    }
}
