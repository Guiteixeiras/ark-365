package app.ark365.animo

import app.ark365.animo.Faisca.Tipo
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnimoTest {
    private val hoje = LocalDate.parse("2026-12-30")
    private val ajustes = Ajustes(LocalDate.parse("2026-12-01"), listOf("Academia"), "ficar bem")
    private fun d(n: Int) = LocalDate.of(2026, 12, n)

    @Test
    fun semNenhumRegistroAindaTemFrases() {
        val b = Animo.baralho(ajustes.copy(porque = " "), emptyMap(), hoje, 1)
        assertEquals(Animo.FRASES.toSet(), b.map { it.texto }.toSet())
        assertEquals(Animo.FRASES.size, b.size)
    }

    @Test
    fun oQueEDaPessoaVemPrimeiroESemRepetir() {
        val dias = (1..20).associate { d(it) to Dia(nota = 4, melhorMomento = "momento $it", boas = listOf(Item("boa $it", porque = "motivo")), habitos = mapOf("Academia" to true)) }
        for (sorte in 0L..200L) {
            val b = Animo.baralho(ajustes, dias, hoje, sorte)
            assertFalse(b.first().tipo == Tipo.FRASE)
            assertEquals(b.size, b.toSet().size)
            assertTrue(b.count { it.tipo == Tipo.FRASE } <= 5)
            // enquanto os tipos se revezam, não vêm dois iguais em seguida
            assertTrue(b.take(6).zipWithNext().all { (x, y) -> x.tipo != y.tipo })
        }
        assertEquals(Animo.baralho(ajustes, dias, hoje, 7), Animo.baralho(ajustes, dias, hoje, 7))
        assertTrue((0L..20L).map { Animo.baralho(ajustes, dias, hoje, it).first() }.toSet().size > 3)
    }

    @Test
    fun diaRuimNaoMandaFotoNemOQueAjudou() {
        val dias = mapOf(
            d(10) to Dia(nota = 1, fotos = listOf("fruim"), ajudou = "ficar na cama", melhorMomento = "o café"),
            d(11) to Dia(nota = 5, fotos = listOf("fboa"), ajudou = "caminhar"),
            d(12) to Dia(marcante = true, fotos = listOf("fmarcante")),
            hoje.plusDays(1) to Dia(nota = 5, melhorMomento = "do futuro"),
        )
        val b = Animo.baralho(ajustes, dias, hoje, 3)
        assertEquals(setOf("fboa", "fmarcante"), b.mapNotNull { it.foto }.toSet())
        assertEquals(listOf("caminhar"), b.filter { it.tipo == Tipo.AJUDOU }.map { it.texto })
        // um momento bom dentro de um dia ruim continua sendo bom
        assertEquals(listOf("o café"), b.filter { it.tipo == Tipo.MOMENTO }.map { it.texto })
        assertEquals("Em 10 de dezembro, seu melhor momento", b.first { it.tipo == Tipo.MOMENTO }.titulo)
    }

    @Test
    fun contaAsVoltasPorCima() {
        fun notas(vararg n: Int) = n.mapIndexed { i, x -> d(i + 1) to Dia(nota = x) }.toMap()
        assertEquals(0, Animo.voltasPorCima(notas(4, 5, 3)))
        assertEquals(1, Animo.voltasPorCima(notas(1, 2, 4)))
        assertEquals(2, Animo.voltasPorCima(notas(2, 5, 1, 3, 4)))
        assertEquals(0, Animo.voltasPorCima(notas(1, 3, 3, 3, 4))) // demorou mais de três dias
    }

    @Test
    fun numeroPequenoFicaDeFora() {
        val b = Animo.baralho(ajustes, mapOf(d(1) to Dia(nota = 4), d(2) to Dia(nota = 3)), hoje, 1)
        assertTrue(b.none { it.tipo == Tipo.CAMINHO })
    }
}
