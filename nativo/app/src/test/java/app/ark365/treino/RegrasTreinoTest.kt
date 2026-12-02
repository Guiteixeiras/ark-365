package app.ark365.treino

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.JSON
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RegrasTreinoTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun supino(vararg series: Serie) = ExercicioFeito("Supino reto", series.toList())

    private val treinos = mapOf(
        d("2026-11-23") to Treino("Treino A", listOf(supino(Serie(20.0, 12.0, true, "a"), Serie(60.0, 12.0, true), Serie(60.0, 12.0, true)))),
        d("2026-11-26") to Treino("Treino A", listOf(supino(Serie(62.5, 8.0, true)), ExercicioFeito("Esteira", listOf(Serie(minutos = 20.0, km = 3.0, feita = true))))),
    )
    private val regras = RegrasTreino(treinos)

    @Test
    fun ultimaVezEMelhorAntes() {
        assertEquals(d("2026-11-23"), regras.ultimaVez("supino reto.", d("2026-11-25"))?.data) // nome normalizado
        assertEquals(60 * (1 + 12 / 30.0), regras.melhorAntes("Supino reto", d("2026-11-25")), 1e-9) // aquecimento não conta
    }

    @Test
    fun sugereSubirCargaQuandoFechouAsReps() {
        val s = regras.sugestao("Supino reto", d("2026-11-25"), rotina = null)
        assertNotNull(s)
        assertEquals(62.5, s!!.kg, 0.0)
        assertNull(regras.sugestao("Supino reto", d("2026-11-27"), null)) // no dia 26 fez só 8 reps
        assertNull(regras.sugestao("Esteira", d("2026-11-27"), null)) // cardio não tem sugestão
    }

    @Test
    fun resumoComRecorde() {
        val r = regras.resumo(treinos.getValue(d("2026-11-26")), d("2026-11-26"))
        assertEquals(2, r.seriesFeitas)
        assertEquals(500.0, r.volume, 0.0) // 62,5 × 8
        assertEquals(emptyList<String>(), r.recordes) // 62,5×8 dá 1RM de 79, menos que os 84 de 60×12
        val forte = Treino("Treino A", listOf(supino(Serie(65.0, 10.0, true))))
        assertEquals(listOf("Supino reto: 65 kg × 10"), regras.resumo(forte, d("2026-11-28")).recordes) // 1RM de 86,7
    }

    @Test
    fun quadroDeRecordesSemCardio() {
        val q = regras.recordes()
        assertEquals(listOf("Supino reto"), q.map { it.nome })
        assertEquals(62.5, q[0].melhor.kg!!, 0.0)
        assertEquals(2, q[0].vezes)
    }

    @Test
    fun semanaEVolume() {
        val s = regras.semana(d("2026-11-23"))
        assertEquals(2, s.treinos)
        assertEquals(mapOf("Peito" to 3, "Cardio" to 1), s.porGrupo) // aquecimento fica de fora
        val v = regras.volumes(d("2026-11-26"), quantas = 2)
        assertEquals(listOf(0.0, 60.0 * 12 * 2 + 62.5 * 8), v.map { it.volume })
        assertEquals(d("2026-11-23"), RegrasTreino.segundaDe(d("2026-11-29")))
    }

    @Test
    fun treinoVaiEVoltaPeloDiaComOsNomesDoAppAtual() {
        val t = treinos.getValue(d("2026-11-23"))
        val dia = Dia().comTreino(t)
        assertEquals(t, dia.treinoDoDia)
        val w = JSON.parseToJsonElement(dia.paraJson()).jsonObject["w"]!!.jsonObject
        assertTrue(listOf("n", "ex", "note", "st", "en").all { it in w })
    }

    @Test
    fun treinoDoAppAtualAbre() {
        val dia = Dia.deJson("""{"w":{"n":"Treino A","ex":[{"n":"Supino","s":[{"kg":60,"r":8,"d":true,"t":"","min":null,"km":null}]}],"note":"","st":0,"en":0}}""")
        assertEquals(60.0, dia.treinoDoDia!!.exercicios[0].series[0].kg!!, 0.0)
    }

    @Test
    fun habitoDeTreino() {
        assertEquals("Academia", RegrasTreino.habitoDeTreino(listOf("Ler", "Academia")))
        assertEquals("Ler", RegrasTreino.habitoDeTreino(listOf("Ler")))
    }
}
