package app.ark365.lembretes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class LembretesTest {
    private fun t(s: String) = LocalDateTime.parse(s)

    @Test
    fun lembreteDoDia() {
        val cfg = ConfigLembretes(diaLigado = true, hora = LocalTime.of(21, 0))
        assertEquals("dia" to t("2026-12-02T21:00"), Lembretes.proximo(t("2026-12-02T20:00"), cfg))
        // passou da hora: só amanhã
        assertEquals("dia" to t("2026-12-03T21:00"), Lembretes.proximo(t("2026-12-02T21:00"), cfg))
    }

    @Test
    fun aguaVemAntesQuandoEstaLigada() {
        val cfg = ConfigLembretes(diaLigado = true, aguaLigada = true)
        assertEquals("agua1" to t("2026-12-02T11:00"), Lembretes.proximo(t("2026-12-02T10:00"), cfg))
        assertEquals("agua3" to t("2026-12-02T18:00"), Lembretes.proximo(t("2026-12-02T16:30"), cfg))
        assertEquals("dia" to t("2026-12-02T21:00"), Lembretes.proximo(t("2026-12-02T19:00"), cfg))
    }

    @Test
    fun tudoDesligadoNaoAgenda() {
        assertNull(Lembretes.proximo(t("2026-12-02T10:00"), ConfigLembretes(diaLigado = false, aguaLigada = false)))
    }
}
