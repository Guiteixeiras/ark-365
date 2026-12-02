package app.ark365.progresso

import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import app.ark365.dados.modelo.JSON
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class ProgressoTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val ajustes = Ajustes(d("2026-11-01"), listOf("Academia", "Ler"), porque = "Terminar o ano bem")

    // 20 dias: academia nos dias pares, e a nota é 5 com academia e 2 sem
    private val registros = (0L until 20L).associate { i ->
        val academia = i % 2 == 0L
        d("2026-11-01").plusDays(i) to Dia(
            nota = if (academia) 5 else 2, habitos = mapOf("Academia" to academia), sono = if (academia) 8.0 else 5.5,
            ruins = if (!academia) listOf(Item("Fiquei no celular", "impulso")) else emptyList(),
            boas = if (academia) listOf(Item("Treino", "disciplina", "Queria bater a meta")) else emptyList(),
            ajudou = if (academia) "Dormir cedo" else "",
        )
    }
    private val hoje = d("2026-11-20")

    @Test
    fun periodo() {
        assertEquals(7, Analise.periodo(ajustes, hoje, 7).size)
        assertEquals(d("2026-11-01"), Analise.periodo(ajustes, hoje, 30).first()) // não passa do Dia 1
        assertEquals(20, Analise.periodo(ajustes, hoje, null).size)
    }

    @Test
    fun analise() {
        val a = Analise(Analise.periodo(ajustes, hoje, null), registros, ajustes)
        assertEquals(20, a.registrados.size)
        assertEquals(3.5, a.media, 1e-9)
        val academia = a.habitos.first { it.nome == "Academia" }
        assertEquals(10, academia.feitos)
        assertEquals(5.0, academia.notaCom, 1e-9)
        assertEquals(2.0, academia.notaSem, 1e-9)
        assertEquals("Fiquei no celular", a.ruins.first().texto)
        assertEquals(10, a.ruins.first().vezes)
        assertEquals(mapOf("impulso" to 10), a.motivosRuins)
        assertEquals(listOf("Dormir cedo"), a.ajudou.map { it.first }) // sem repetir
        assertEquals(5.0 to 10, a.notaPorSono(7.0, 25.0))
    }

    @Test
    fun recomendacoes() {
        val a = Analise(Analise.periodo(ajustes, hoje, null), registros, ajustes)
        val r = Recomendacoes.calcular(a, registros, ajustes, emptyList(), hoje)
        val titulos = r.map { it.titulo }
        assertTrue(titulos.toString(), "Academia tá segurando seus dias" in titulos)
        assertTrue(titulos.toString(), "“Impulso” está por trás de 10 coisas ruins" in titulos)
        assertTrue(titulos.toString(), "Dormir 7h ou mais muda seu dia" in titulos)
        assertTrue(r.size <= 6)
    }

    @Test
    fun recomendacoesDeMetas() {
        val a = Analise(Analise.periodo(ajustes, hoje, 7), registros, ajustes)
        val metas = listOf(Meta("m1", "Ler 12 livros", habito = "Ler"), Meta("m2", "Correr 5 km", prazoTexto = "2026-11-30", passos = listOf(Passo("2 km"), Passo("3 km"))))
        val titulos = Recomendacoes.calcular(a, registros, ajustes.copy(porque = ""), metas, hoje).map { it.titulo }
        assertTrue(titulos.toString(), "Meta “Ler 12 livros” ficando pra trás" in titulos)
        assertTrue(titulos.toString(), "Faltam 10 dias pra “Correr 5 km”" in titulos)
    }

    @Test
    fun poucosDias() {
        val r = Recomendacoes.calcular(Analise(listOf(hoje), emptyMap(), ajustes), emptyMap(), ajustes.copy(inicio = hoje), emptyList(), hoje)
        assertEquals(listOf("Ainda poucos dias"), r.map { it.titulo })
    }

    @Test
    fun marcos() {
        assertEquals(listOf(7), Marcos.novos(d("2026-11-01"), d("2026-11-10"), emptySet()))
        assertEquals(emptyList<Int>(), Marcos.novos(d("2026-11-01"), d("2026-11-10"), setOf(7)))
        assertEquals(listOf(7, 30), Marcos.ate(d("2026-11-01"), d("2026-12-01")))
        val resumo = Analise.resumoDoMarco(7, ajustes, registros, hoje)
        assertEquals("Registrou 7 de 7 dias", resumo.first())
        assertTrue(resumo.toString(), resumo.any { it.startsWith("4 dias de academia") })
    }

    @Test
    fun cartas() {
        val c = listOf(Carta("c1", "2026-11-01", "Oi", "2026-11-20"), Carta("c2", "2026-11-01", "Tchau", "2027-01-01"))
        assertEquals("c1", Cartas.chegou(c, hoje)?.id)
        assertNull(Cartas.chegou(c.map { it.copy(aberta = "2026-11-20") }, hoje))
        val s = Cartas.dataSurpresa(hoje, Random(1))
        assertTrue(s >= hoje.plusDays(90) && s <= hoje.plusDays(365))
    }

    @Test
    fun revisaoDaSemana() {
        val semana = d("2026-11-23") // segunda
        assertEquals(semana, Revisoes.pendente(d("2026-11-29"), d("2026-11-01"), emptyList())) // domingo
        assertEquals(semana, Revisoes.pendente(d("2026-12-01"), d("2026-11-01"), emptyList())) // terça seguinte
        assertNull(Revisoes.pendente(d("2026-11-26"), d("2026-11-01"), emptyList())) // quinta
        assertNull(Revisoes.pendente(d("2026-11-29"), d("2026-11-01"), listOf(Revisao("2026-11-23", "2026-11-29"))))
        assertNull(Revisoes.pendente(d("2026-11-29"), d("2026-12-01"), emptyList())) // antes do Dia 1
    }

    @Test
    fun formatoDoAppAtual() {
        val metas = Documentos.ler(JSON.parseToJsonElement("""[{"id":"g1","title":"Correr","why":"","notes":"","by":"","habit":"Academia","done":false,"steps":[{"t":"2 km","d":true}]},{"quebrado":1}]"""), Meta.serializer())
        assertEquals(1, metas.size)
        assertEquals(Passo("2 km", true), metas[0].passos[0])
        val cartas = Documentos.ler(JSON.parseToJsonElement("""[{"id":"c1","at":"2026-11-20","t":"Oi","open":"2027-03-01","sur":false,"op":""}]"""), Carta.serializer())
        assertEquals("2027-03-01", cartas[0].abre)
        assertEquals("""[{"wk":"2026-11-23","at":"2026-11-29","a":["a","b","c"]}]""", Documentos.escrever(listOf(Revisao("2026-11-23", "2026-11-29", listOf("a", "b", "c"))), Revisao.serializer()).toString())
    }
}
