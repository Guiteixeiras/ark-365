package app.ark365.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CamposTest {
    @Test
    fun numeroComVirgulaOuPonto() {
        assertEquals(70.5, numeroDigitado("70,5", 20.0, 400.0)!!, 0.0)
        assertEquals(70.5, numeroDigitado(" 70.5 ", 20.0, 400.0)!!, 0.0)
        assertEquals(70.0, numeroDigitado("70.04", 20.0, 400.0)!!, 0.0) // uma casa, como no app atual
        assertNull(numeroDigitado("10", 20.0, 400.0))
        assertNull(numeroDigitado("abc", 20.0, 400.0))
        assertNull(numeroDigitado("", 20.0, 400.0))
    }

    @Test
    fun numeroNaTela() {
        assertEquals("7,5", 7.5.comVirgula())
        assertEquals("8", 8.0.comVirgula())
    }

    @Test
    fun nomeDoDia() {
        val hoje = LocalDate.parse("2026-12-02")
        assertEquals("Hoje", nomeDoDia(hoje, hoje))
        assertEquals("Ontem", nomeDoDia(hoje.minusDays(1), hoje))
        assertEquals("Domingo", nomeDoDia(LocalDate.parse("2026-11-29"), hoje))
    }
}
