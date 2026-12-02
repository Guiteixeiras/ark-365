package app.ark365.backup

import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class AppAntigoTest {
    @get:Rule val pasta = TemporaryFolder()

    @Test
    fun semCopiaNaoOferece() {
        assertNull(AppAntigo.copia(pasta.root))
        File(pasta.root, "copias").mkdirs()
        File(pasta.root, "copias/novo.tmp").writeText("{}")
        File(pasta.root, "copias/2026-11-30.json").writeText("") // vazia não conta
        assertNull(AppAntigo.copia(pasta.root))
    }

    @Test
    fun pegaACopiaMaisNovaEElaAbreComoBackup() {
        val copias = File(pasta.root, "copias").apply { mkdirs() }
        val json = javaClass.getResourceAsStream("/backup-teste.json")!!.readBytes()
        File(copias, "2026-11-29.json").writeBytes(json)
        File(copias, "2026-12-01.json").writeBytes(json)
        File(copias, "novo.tmp").writeText("pela metade")

        val c = AppAntigo.copia(pasta.root)!!
        assertEquals(LocalDate.parse("2026-12-01"), c.dia)
        val lido = c.arquivo.inputStream().use { LeitorBackup.ler(it, null, pasta.newFolder()) }
        assertTrue("2026-11-20" in lido.json["entries"]!!.jsonObject)
        assertTrue(lido.fotos.isEmpty())
    }
}
