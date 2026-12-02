package app.ark365.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.random.Random

class CofreTest {
    private val senha = "Senha de teste ção ✓"

    @Test
    fun pbkdf2IgualAoDoJava() {
        val sal = ByteArray(16) { it.toByte() }
        val java = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec("senha simples".toCharArray(), sal, 1000, 256)).encoded
        assertArrayEquals(java, Cofre.pbkdf2("senha simples".toByteArray(), sal, 1000))
    }

    @Test
    fun trancaEAbre() {
        val dados = "backup pequeno".toByteArray()
        val ark = Cofre.trancar(dados, senha)
        assertTrue(Cofre.temSenha(ark))
        assertArrayEquals(dados, Cofre.abrir(ark, senha))
    }

    @Test
    fun variosPedacos() {
        val dados = Random(1).nextBytes(9 * 1024 * 1024 + 123) // três pedaços de 4 MiB
        assertArrayEquals(dados, Cofre.abrir(Cofre.trancar(dados, senha), senha))
    }

    @Test(expected = SenhaErrada::class)
    fun senhaErrada() {
        Cofre.abrir(Cofre.trancar("segredo".toByteArray(), senha), "outra")
    }

    @Test(expected = SenhaErrada::class)
    fun arquivoCortadoNoFimNaoAbre() {
        val ark = Cofre.trancar(Random(2).nextBytes(5 * 1024 * 1024), senha, SecureRandom())
        // tira o último pedaço inteiro: sobra um arquivo "válido" pela metade
        Cofre.abrir(ark.copyOf(32 + 4 * 1024 * 1024 + 16), senha)
    }

    @Test
    fun reconheceAMarca() {
        assertFalse(Cofre.temSenha("PK".toByteArray()))
        assertFalse(Cofre.temSenha(ByteArray(0)))
    }
}
