package app.ark365.dados

import app.ark365.backup.Importador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FotosTest {
    @Test
    fun idNovoPassaNaImportacao() {
        // foto tirada no app novo precisa voltar num backup e ser aceita pelos dois apps
        val ids = List(200) { Fotos.novoId() }
        assertTrue(ids.all(Importador::idDeFotoValido))
        assertTrue(ids.all { it.startsWith("f") })
        assertEquals(ids.size, ids.toSet().size)
    }
}
