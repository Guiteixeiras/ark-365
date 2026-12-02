package app.ark365.jejum

import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.JSON
import app.ark365.lembretes.ConfigLembretes
import app.ark365.lembretes.Lembretes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class JejumTest {
    private val h = Jejuns.HORA
    private val ini = 1_764_000_000_000L

    @Test
    fun encerrarGuardaSoODuraMaisDeDezMinutos() {
        val ativo = JejumAtivo(ini, 16)
        assertEquals(emptyList<JejumFeito>(), Jejuns.encerrar(emptyList(), ativo, ini + 5 * 60_000))
        val l = Jejuns.encerrar(emptyList(), ativo, ini + 16 * h + 60_000)
        assertEquals(1, l.size)
        assertTrue(l[0].completo)
        assertFalse(Jejuns.encerrar(emptyList(), ativo, ini + 15 * h)[0].completo)
    }

    @Test
    fun historicoGuardaOsUltimos400() {
        val cheio = List(400) { JejumFeito(ini + it, ini + it + h, 12) }
        val l = Jejuns.encerrar(cheio, JejumAtivo(ini + 10 * h, 12), ini + 30 * h)
        assertEquals(400, l.size)
        assertEquals(ini + 10 * h, l.last().inicio)
    }

    @Test
    fun comeceiMaisCedo() {
        val agora = LocalDateTime.parse("2026-12-02T10:00")
        assertEquals(LocalDateTime.parse("2026-12-02T08:00"), Jejuns.inicioMaisCedo(agora, LocalTime.of(8, 0)))
        assertEquals(LocalDateTime.parse("2026-12-01T20:30"), Jejuns.inicioMaisCedo(agora, LocalTime.of(20, 30))) // ainda não chegou: foi ontem
    }

    @Test
    fun textos() {
        assertEquals("16h05", Jejuns.horasEMinutos(16 * h + 5 * 60_000))
        assertEquals("15:42:07", Jejuns.cronometro(15 * h + 42 * 60_000 + 7_000))
    }

    @Test
    fun formatoDoAppAtual() {
        val l = Jejuns.ler(JSON.parseToJsonElement("""[{"ini":1763600000000,"fim":1763657600000,"h":16},{"ini":0,"fim":1,"h":12}]"""))
        assertEquals(listOf(JejumFeito(1763600000000, 1763657600000, 16)), l) // o estragado fica de fora
        assertEquals("""[{"ini":1763600000000,"fim":1763657600000,"h":16}]""", Jejuns.escrever(l).toString())
    }

    @Test
    fun jejumNosAjustes() {
        val a = Ajustes.de("""{"start":"2026-11-01","jejum":{"ini":$ini,"h":18},"jejumH":18}""")!!
        assertEquals(JejumAtivo(ini, 18), a.jejum)
        assertEquals(18, a.jejumHoras)
        assertNull(Ajustes.de("""{"start":"2026-11-01","jejum":{"ini":5,"h":18}}""")!!.jejum)
    }

    @Test
    fun avisoDoFimEntraNaFila() {
        val agora = LocalDateTime.parse("2026-12-02T10:00")
        val cfg = ConfigLembretes(diaLigado = true, jejumFim = LocalDateTime.parse("2026-12-02T12:00"))
        assertEquals("jejum" to LocalDateTime.parse("2026-12-02T12:00"), Lembretes.proximo(agora, cfg))
        assertEquals("dia", Lembretes.proximo(LocalDateTime.parse("2026-12-02T13:00"), cfg)?.first) // já passou
    }
}
