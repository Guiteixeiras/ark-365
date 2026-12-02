package app.ark365.backup

import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Os arquivos de teste foram gerados pelo código do app atual (ferramentas/fixture-backup.mjs). */
class LeitorBackupTest {
    @get:Rule val pasta = TemporaryFolder()
    private val senha = "Senha de teste ção ✓"

    private fun recurso(nome: String) = javaClass.getResourceAsStream("/$nome")!!
    private val foto by lazy { recurso("foto-teste.jpg").readBytes() }

    private fun conferir(lido: BackupLido, comFotos: Boolean) {
        assertTrue("2026-11-20" in lido.json["entries"]!!.jsonObject)
        if (!comFotos) {
            assertTrue(lido.fotos.isEmpty())
            return
        }
        assertEquals(setOf("f1a2b3c4", "naousada"), lido.fotos.keys) // "../fora.jpg" fica de fora
        assertArrayEquals(foto, lido.fotos.getValue("f1a2b3c4").readBytes())
        assertTrue(lido.fotos.values.all { it.canonicalPath.startsWith(pasta.root.canonicalPath) })
    }

    @Test
    fun abreOArquivoComSenhaDoAppAtual() {
        assertTrue(recurso("backup-teste.ark").use(LeitorBackup::temSenha))
        conferir(recurso("backup-teste.ark").use { LeitorBackup.ler(it, senha, pasta.newFolder()) }, comFotos = true)
    }

    @Test(expected = PrecisaSenha::class)
    fun semSenhaPedeSenha() {
        recurso("backup-teste.ark").use { LeitorBackup.ler(it, null, pasta.newFolder()) }
    }

    @Test(expected = SenhaErrada::class)
    fun senhaErradaNaoAbre() {
        recurso("backup-teste.ark").use { LeitorBackup.ler(it, "senha de teste cao", pasta.newFolder()) }
    }

    @Test
    fun abreOZipSemSenha() {
        assertFalse(recurso("backup-teste.zip").use(LeitorBackup::temSenha))
        conferir(recurso("backup-teste.zip").use { LeitorBackup.ler(it, null, pasta.newFolder()) }, comFotos = true)
    }

    @Test
    fun abreOTexto() {
        conferir(recurso("backup-teste.json").use { LeitorBackup.ler(it, null, pasta.newFolder()) }, comFotos = false)
    }

    @Test(expected = NaoEhBackup::class)
    fun arquivoQualquerNaoEhBackup() {
        "uma lista de compras".byteInputStream().use { LeitorBackup.ler(it, null, pasta.newFolder()) }
    }
}
