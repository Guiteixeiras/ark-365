package app.ark365.despertador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

class DespertadorTest {
    private fun t(s: String) = LocalDateTime.parse(s)
    private val uteis = DayOfWeek.entries.filter { it < DayOfWeek.SATURDAY }.toSet()
    private val cfg = ConfigDespertador(ligado = true, hora = LocalTime.of(6, 30))

    @Test
    fun tocaNoProximoDiaMarcado() {
        // 2026-12-30 é uma quarta
        assertEquals(t("2026-12-30T06:30"), Despertador.proximo(t("2026-12-30T05:00"), cfg))
        assertEquals(t("2026-12-31T06:30"), Despertador.proximo(t("2026-12-30T06:30"), cfg)) // acabou de tocar
        assertEquals(t("2027-01-04T06:30"), Despertador.proximo(t("2027-01-01T08:00"), cfg.copy(dias = uteis))) // sexta: pula o fim de semana
        assertEquals(t("2027-01-06T06:30"), Despertador.proximo(t("2026-12-30T07:00"), cfg.copy(dias = setOf(DayOfWeek.WEDNESDAY))))
    }

    @Test
    fun desligadoOuSemDiaNaoToca() {
        assertNull(Despertador.proximo(t("2026-12-30T05:00"), cfg.copy(ligado = false)))
        assertNull(Despertador.proximo(t("2026-12-30T05:00"), cfg.copy(dias = emptySet())))
    }

    @Test
    fun falaQuandoVaiTocar() {
        val agora = t("2026-12-30T05:00")
        assertEquals("hoje às 06:30", Despertador.quando(t("2026-12-30T06:30"), agora))
        assertEquals("amanhã às 06:30", Despertador.quando(t("2026-12-31T06:30"), agora))
        assertEquals("segunda-feira às 06:30", Despertador.quando(t("2027-01-04T06:30"), agora))
    }

    @Test
    fun duasSonecasEDepoisLevanta() {
        val agora = 1_800_000_000_000L
        val s1 = Soneca().tocou(agora).adiar(agora)!!
        assertEquals(agora + Despertador.SONECA_MS, s1.ate)
        val s2 = s1.tocou(s1.ate).adiar(s1.ate)!!
        assertEquals(0, s2.restam)
        assertNull(s2.tocou(s2.ate).adiar(s2.ate))
        // no dia seguinte a conta começa de novo, mesmo se sobrou uma soneca sem tocar
        assertEquals(Soneca(), s2.copy(ate = 0).tocou(agora + 86_400_000))
        assertEquals(Soneca(), Soneca(ate = agora + 60_000, usadas = 1).tocou(agora))
    }

    @Test
    fun oSomSobeAosPoucosENaoFicaBaixoPraSempre() {
        val v = (0L..60_000L step 1_000).map { Despertador.volume(it, null) }
        assertTrue(v.first() < 0.2f && v.last() == 1f && v.zipWithNext().all { (a, b) -> b >= a })
        assertTrue(Despertador.volume(60_000, 5_000) < 0.15f)
        assertEquals(1f, Despertador.volume(200_000, 95_000), 0f)
    }
}
