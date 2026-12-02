package app.ark365.ano

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AnoTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun mesesDoDesafio() {
        val m = Ano.meses(d("2026-11-20"), d("2027-11-19"))
        assertEquals(13, m.size)
        assertEquals(YearMonth.of(2026, 11), m.first())
        assertEquals(YearMonth.of(2027, 11), m.last())
    }

    @Test
    fun casasComecamNaSegunda() {
        val casas = Ano.casas(YearMonth.of(2026, 12)) // 1º de dezembro de 2026 é terça
        assertEquals(null, casas[0])
        assertEquals(d("2026-12-01"), casas[1])
        assertEquals(0, casas.size % 7)
        assertEquals(31, casas.count { it != null })
    }

    @Test
    fun nesteDiaSoComRegistro() {
        val hoje = d("2026-12-31")
        val l = Ano.nesteDia(setOf(d("2026-12-24"), d("2026-11-01")), hoje, inicio = d("2026-11-01"))
        assertEquals(listOf("Uma semana atrás"), l.map { it.rotulo }) // 1º/11 não é 30 dias atrás
    }

    @Test
    fun buscaSemAcentoEMaiuscula() {
        val dias = mapOf(
            d("2026-11-20") to Dia(anotacao = "Hoje o Coração bateu forte no treino"),
            d("2026-11-21") to Dia(boas = listOf(Item("Treino de perna", "disciplina"))),
            d("2026-11-22") to Dia(nota = 3),
        )
        val a = Ano.procurar(dias, "coracao")
        assertEquals(1, a.size)
        assertEquals("Coração", a[0].trecho.substring(a[0].inicio, a[0].fim))

        val treino = Ano.procurar(dias, "TREINO")
        assertEquals(listOf(d("2026-11-21"), d("2026-11-20")), treino.map { it.data }) // mais novo primeiro
        assertTrue(Ano.procurar(dias, "disciplina").isNotEmpty()) // acha pelo motivo também
        assertTrue(Ano.procurar(dias, "   ").isEmpty())
    }

    @Test
    fun trechoLongoGanhaReticencias() {
        val texto = "a".repeat(100) + "achei" + "b".repeat(200)
        val a = Ano.procurar(mapOf(d("2026-11-20") to Dia(anotacao = texto)), "achei").single()
        assertTrue(a.trecho.startsWith("…") && a.trecho.endsWith("…"))
        assertEquals("achei", a.trecho.substring(a.inicio, a.fim))
    }
}
