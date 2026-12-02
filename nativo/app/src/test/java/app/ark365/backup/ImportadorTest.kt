package app.ark365.backup

import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import app.ark365.dados.modelo.JSON
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ImportadorTest {
    private fun fixture(): JsonObject =
        JSON.parseToJsonElement(javaClass.getResource("/backup-teste.json")!!.readText()).jsonObject

    @Test
    fun guardaSoOsDiasComRegistroEDataValida() {
        val r = Importador.converter(fixture())
        assertEquals(setOf(LocalDate.parse("2026-11-20"), LocalDate.parse("2026-11-22")), r.dias.keys)
    }

    @Test
    fun limpaODiaComoAVersaoWeb() {
        val d = Importador.converter(fixture()).dias.getValue(LocalDate.parse("2026-11-20"))
        assertEquals(4, d.nota)
        assertEquals(mapOf("Academia" to true, "Ler" to false), d.habitos)
        assertEquals(Item("item antigo só texto"), d.boas[0])
        assertEquals(Item("Treino de perna", "disciplina", "Queria bater a meta"), d.boas[1])
        assertEquals(listOf(Item("Dormi tarde", "impulso")), d.ruins)
        assertEquals(listOf("feliz"), d.sentimentos)
        assertEquals(listOf("f1a2b3c4"), d.fotos)
        assertEquals(7.5, d.sono!!, 0.0)
        assertEquals(70.0, d.peso!!, 0.0)
        assertTrue(d.marcante)
        assertEquals("Coração ção ✓", d.anotacao)
        assertNull(d.treino)
    }

    @Test
    fun treinoEComidaFicamGuardados() {
        val d = Importador.converter(fixture()).dias.getValue(LocalDate.parse("2026-11-22"))
        assertNotNull(d.treino)
        assertNotNull(d.comida)
        assertEquals(0, d.nota)
    }

    @Test
    fun ajustesEDocumentos() {
        val r = Importador.converter(fixture())
        val a = Ajustes.de(r.ajustes!!)!!
        assertEquals(LocalDate.parse("2026-11-01"), a.inicio)
        assertEquals(listOf("Academia", "Ler"), a.habitos)
        assertEquals(20, a.diaNumero(LocalDate.parse("2026-11-20")))
        assertTrue(r.ajustes!!.containsKey("pet")) // o bichinho volta igual no backup
        assertTrue(listOf("goals", "extra.letters", "extra.jejuns", "extra.routines").all { it in r.documentos })
    }

    @Test
    fun oDiaVoltaComOsMesmosNomesDoAppAtual() {
        val d = Importador.converter(fixture()).dias.getValue(LocalDate.parse("2026-11-20"))
        val json = JSON.parseToJsonElement(d.paraJson()).jsonObject
        assertTrue(listOf("r", "h", "good", "bad", "f", "ph", "sleep", "kg", "best", "pq", "pa", "star", "helped", "disliked", "note").all { it in json })
        assertEquals(d, Dia.deJson(d.paraJson()))
    }

    @Test(expected = NaoEhBackup::class)
    fun semEntradasNaoEhBackup() {
        Importador.converter(JSON.parseToJsonElement("""{"qualquer":"coisa"}""").jsonObject)
    }

    @Test
    fun diaVazioNaoTemRegistro() {
        assertFalse(Importador.dia(JSON.parseToJsonElement("""{"r":0,"good":[],"h":{"Academia":false}}""")).temRegistro)
    }
}
