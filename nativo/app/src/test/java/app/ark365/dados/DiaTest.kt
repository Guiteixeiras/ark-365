package app.ark365.dados

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaTest {
    @Test
    fun diaSoComPerguntaNaoContaComoRegistro() {
        // a pergunta trocada sozinha não guarda o dia: só junto da resposta
        assertFalse(Dia(pergunta = "O que te fez rir?").temRegistro)
        assertTrue(Dia(pergunta = "O que te fez rir?", resposta = "O cachorro").temRegistro)
    }

    @Test
    fun habitoDesmarcadoNaoContaComoRegistro() {
        assertFalse(Dia(habitos = mapOf("Academia" to false)).temRegistro)
        assertTrue(Dia(habitos = mapOf("Academia" to true)).temRegistro)
    }

    @Test
    fun idaEVoltaPeloJson() {
        val d = Dia(nota = 5, boas = listOf(Item("Treino", "disciplina", "meta")), sono = 7.5, fotos = listOf("fabc123"), marcante = true)
        assertEquals(d, Dia.deJson(d.paraJson()))
    }
}
