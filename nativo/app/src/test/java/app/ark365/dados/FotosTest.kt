package app.ark365.dados

import app.ark365.backup.Importador
import app.ark365.dados.modelo.Dia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FotosTest {
    @get:Rule val pasta = TemporaryFolder()

    @Test
    fun idNovoPassaNaImportacao() {
        // foto tirada no app novo precisa voltar num backup e ser aceita pelos dois apps
        val ids = List(200) { Fotos.novoId() }
        assertTrue(ids.all(Importador::idDeFotoValido))
        assertTrue(ids.all { it.startsWith("f") })
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun juntaAsFotosDeTodosOsDias() {
        val dias = listOf(Dia(fotos = listOf("fa1b2", "fc3d4")), Dia(nota = 3), Dia(fotos = listOf("fe5f6")))
        assertEquals(setOf("fa1b2", "fc3d4", "fe5f6"), Fotos.emUso(dias.map { it.paraJson() }))
        assertEquals(emptySet<String>(), Fotos.emUso(emptyList()))
    }

    @Test
    fun umDiaIlegivelNaoDeixaApagarFoto() {
        val bom = Dia(fotos = listOf("fa1b2")).paraJson()
        assertNull(Fotos.emUso(listOf(bom, "{\"ph\": 3}")))
        assertNull(Fotos.emUso(listOf("isto não é json", bom)))
    }

    @Test
    fun limpaSoSobraVelha() {
        val agora = 1_800_000_000_000
        val camera = pasta.newFolder("camera")
        val velha = camera.resolve("foto-1.jpg").apply { writeText("x"); setLastModified(agora - 2 * 60 * 60 * 1000) }
        val dentro = pasta.newFolder("importar", "fotos").resolve("a.jpg").apply { writeText("x"); setLastModified(agora - 2 * 60 * 60 * 1000) }
        val nova = camera.resolve("foto-2.jpg").apply { writeText("x"); setLastModified(agora - 60 * 1000) }
        Fotos.limparTemporarios(listOf(camera, pasta.root.resolve("importar"), pasta.root.resolve("nao-existe")), agora)
        assertFalse(velha.exists())
        assertFalse(dentro.exists())
        assertTrue(nova.exists())
    }
}
