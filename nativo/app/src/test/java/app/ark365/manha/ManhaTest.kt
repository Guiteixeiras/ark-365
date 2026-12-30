package app.ark365.manha

import app.ark365.backup.Importador
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.JSON
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ManhaTest {
    @Test
    fun soApareceDeManha() {
        assertEquals((4..11).toList(), (0..23).filter(Manha::ehManha))
    }

    @Test
    fun umPassoJaContaComoDiaRegistrado() {
        val d = Dia().comPasso(Passo.LUZ, true)
        assertTrue(d.temRegistro)
        assertEquals(setOf(Passo.LUZ), d.passos)
        assertFalse(d.comPasso(Passo.LUZ, false).temRegistro)
        assertEquals(1, Manha.acesas(listOf(d, Dia(nota = 5), Dia())))
    }

    @Test
    fun aAguaDaManhaEUmCopoDeVerdade() {
        val d = Dia().comCopos(1).comPasso(Passo.AGUA, true)
        assertEquals(2, d.copos)
        assertEquals(d, d.comPasso(Passo.AGUA, true)) // tocar duas vezes não bebe dois copos
        assertEquals(1, d.comPasso(Passo.AGUA, false).copos)
        // pelo cartão da água também vale
        assertEquals(setOf(Passo.AGUA), Dia().comCoposDeManha(1).passos)
        assertEquals(Dia(), Dia().comCoposDeManha(1).comCoposDeManha(0))
    }

    @Test
    fun osPassosVaoEVoltamNoBackup() {
        val d = Dia(nota = 4).comPasso(Passo.PORQUE, true).comPasso(Passo.LUZ, true)
        assertEquals(listOf("luz", "porque"), d.manha)
        assertEquals(d, Importador.dia(JSON.parseToJsonElement(d.paraJson())))
        // lixo no arquivo não entra, e um dia antigo (sem o campo) continua abrindo
        assertEquals(listOf("agua"), Importador.dia(JSON.parseToJsonElement("""{"am":["agua","agua","xyz",3,null]}""")).manha)
        assertEquals(emptyList<String>(), Dia.deJson("""{"r":3}""").manha)
    }

    @Test
    fun vinteMinutosLongeDoCelular() {
        assertEquals(20, Manha.faltaLargar(1_000, 1_000))
        assertEquals(1, Manha.faltaLargar(0, Manha.LARGAR_MS - 1))
        assertEquals(0, Manha.faltaLargar(0, Manha.LARGAR_MS))
    }

    @Test
    fun luzPrecisaFicarAlgunsSegundos() {
        val m = MedidorDeLuz()
        m.ler(0, 200f)
        assertFalse(m.pronto(10_000)) // lâmpada de casa não vale
        m.ler(10_000, 2_000f)
        assertFalse(m.pronto(12_000))
        assertTrue(m.pronto(13_000)) // o sensor não precisa repetir a leitura
        m.ler(13_100, 100f)
        assertFalse(m.pronto(20_000))
    }

    // ---------- agachamentos simulados ----------

    /** Lê [segundos] de acelerômetro a 50 Hz. [vertical] é a aceleração pra cima, sem a gravidade. */
    private fun contar(segundos: Double, desvio: Double = 0.0, giro: Double = 0.4, vertical: (Double) -> Double): Int {
        val c = ContadorDeAgachamentos()
        val r = Random(7)
        var n = 0
        while (n < segundos * 50) {
            val t = n / 50.0
            val f = 9.81 + desvio + vertical(t)
            val a = giro + 0.25 * sin(t) // o celular balança um pouco no peito
            fun ruido() = r.nextGaussian() * 0.15
            c.ler((t * 1e9).toLong() + 1, (f * sin(a) * 0.3 + ruido()).toFloat(), (f * cos(a) + ruido()).toFloat(), (f * sin(a) * 0.954 + ruido()).toFloat())
            n++
        }
        return c.total
    }

    // descer (ou subir) [fundo] metros em [dura] segundos, começando e terminando parado
    private fun trecho(t: Double, dura: Double, fundo: Double) = if (t !in 0.0..dura) 0.0 else fundo * 2 * PI / (dura * dura) * sin(2 * PI * t / dura)

    private fun agachamentos(quantos: Int, desce: Double, embaixo: Double, sobe: Double, emCima: Double, fundo: Double): (Double) -> Double = { t ->
        val ciclo = desce + embaixo + sobe + emCima
        val x = t - 2.0
        val i = (x / ciclo).toInt()
        if (x < 0 || i >= quantos) 0.0 else (x - i * ciclo).let { trecho(it, desce, -fundo) + trecho(it - desce - embaixo, sobe, fundo) }
    }

    @Test
    fun contaDezEmVariosRitmos() {
        val ritmos = listOf(
            "rapido" to agachamentos(10, 0.6, 0.0, 0.6, 0.2, 0.35),
            "normal" to agachamentos(10, 1.0, 0.2, 0.9, 0.5, 0.40),
            "com pausa" to agachamentos(10, 1.2, 1.0, 1.0, 1.0, 0.45),
            "devagar" to agachamentos(10, 1.7, 0.3, 1.6, 0.6, 0.40),
            "raso" to agachamentos(10, 0.9, 0.1, 0.9, 0.3, 0.25),
        )
        for ((nome, f) in ritmos) for (desvio in listOf(-0.3, 0.0, 0.3)) for (giro in listOf(0.0, 0.8, 1.5))
            assertEquals("$nome, desvio $desvio, giro $giro", 10, contar(60.0, desvio, giro, f))
    }

    @Test
    fun paradoEAndandoNaoContam() {
        assertEquals(0, contar(60.0) { 0.0 })
        assertEquals(0, contar(60.0, 0.4) { 0.3 * sin(2 * PI * 0.2 * it) }) // respirando fundo
        val andando = contar(60.0) { 2.5 * sin(2 * PI * 1.9 * it) }
        assertTrue("andando contou $andando", andando <= 1)
    }

    @Test
    fun sentarNaoEAgachar() {
        assertEquals(0, contar(20.0) { t -> trecho(t - 3, 1.0, -0.45) })
    }
}
