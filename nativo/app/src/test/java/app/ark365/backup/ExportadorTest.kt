package app.ark365.backup

import app.ark365.dados.modelo.JSON
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

/** O backup que o app novo salva volta igual, pelo mesmo caminho que abre os backups do app atual. */
class ExportadorTest {
    @get:Rule val pasta = TemporaryFolder()
    private val senha = "Senha de teste ção ✓"

    private fun original() = Importador.converter(JSON.parseToJsonElement(javaClass.getResource("/backup-teste.json")!!.readText()).jsonObject)

    private fun montar(): Pair<ByteArray, ByteArray> {
        val o = original()
        val bytes = javaClass.getResourceAsStream("/foto-teste.jpg")!!.readBytes()
        val foto = pasta.newFile("f1a2b3c4.jpg").apply { writeBytes(bytes) }
        val docs = o.documentos
        val json = Exportador.json(o.ajustes!!, o.dias, docs)
        val fotos = Exportador.fotos(o.dias) { id -> if (id == "f1a2b3c4") foto else File(pasta.root, "nao-existe.jpg") }
        val zip = ByteArrayOutputStream().also { Exportador.zip(it, json, fotos) }.toByteArray()
        return zip to Cofre.trancar(zip, senha)
    }

    @Test
    fun zipVoltaIgual() {
        val (zip, _) = montar()
        val lido = LeitorBackup.ler(zip.inputStream(), null, pasta.newFolder())
        val volta = Importador.converter(lido.json)
        val o = original()
        assertEquals(o.dias, volta.dias)
        assertEquals(o.ajustes, volta.ajustes)
        assertEquals(o.documentos, volta.documentos)
        assertArrayEquals(javaClass.getResourceAsStream("/foto-teste.jpg")!!.readBytes(), lido.fotos.getValue("f1a2b3c4").readBytes())
        assertEquals(3, lido.json["desafio365"].toString().toInt())
        assertTrue((lido.json["extra"]!!.jsonObject["routines"]) is JsonArray) // lista vazia, não ausente
    }

    @Test
    fun comSenhaVoltaIgual() {
        val (_, ark) = montar()
        assertTrue(Cofre.temSenha(ark))
        val lido = LeitorBackup.ler(ark.inputStream(), senha, pasta.newFolder())
        assertEquals(original().dias, Importador.converter(lido.json).dias)
        // deixa uma cópia pra conferir com o código do app atual (ferramentas/confere-backup-novo.mjs)
        File(System.getProperty("user.dir"), "build/backup-do-app-novo.ark").apply { parentFile?.mkdirs(); writeBytes(ark) }
    }
}
