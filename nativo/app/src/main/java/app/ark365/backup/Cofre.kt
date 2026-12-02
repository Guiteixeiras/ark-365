package app.ark365.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** A senha não abre o arquivo (ou o arquivo foi mexido). */
class SenhaErrada : IOException("senha")

/**
 * Backup com senha, no mesmo formato `.ark` do app atual:
 *
 *     "D365ENC1" (8 bytes) | sal (16) | base do IV (8) | pedaços cifrados
 *
 * Cada pedaço tem até 4 MiB e é cifrado com AES-256-GCM. O IV é a base + o número do pedaço,
 * e o último pedaço leva um byte 1 como dado autenticado (os outros levam 0): assim ninguém
 * corta o fim do arquivo sem a senha perceber. A chave sai da senha por PBKDF2-SHA-256 com
 * 600 mil iterações.
 */
object Cofre {
    private val MARCA = "D365ENC1".toByteArray(Charsets.US_ASCII)
    private const val PEDACO = 4 * 1024 * 1024
    private const val ETIQUETA = 16
    const val ITERACOES = 600_000

    fun temSenha(inicio: ByteArray): Boolean = inicio.size >= MARCA.size && inicio.copyOf(MARCA.size).contentEquals(MARCA)

    /** Decifra [entrada] e escreve o conteúdo em [saida]. Lança [SenhaErrada]. */
    fun abrir(entrada: InputStream, saida: OutputStream, senha: String) {
        val cab = entrada.readNBytes(32)
        if (cab.size < 32 || !temSenha(cab)) throw IOException("não é um backup com senha")
        val chave = chave(senha, cab.copyOfRange(8, 24))
        val base = cab.copyOfRange(24, 32)
        val fluxo = PushbackInputStream(entrada, 1)
        var i = 0
        while (true) {
            val pedaco = fluxo.readNBytes(PEDACO + ETIQUETA)
            val proximo = fluxo.read()
            val ultimo = proximo < 0
            if (!ultimo) fluxo.unread(proximo)
            if (pedaco.size < ETIQUETA) throw SenhaErrada()
            val claro = try {
                cifra(Cipher.DECRYPT_MODE, chave, base, i, ultimo).doFinal(pedaco)
            } catch (e: AEADBadTagException) {
                throw SenhaErrada()
            }
            saida.write(claro)
            if (ultimo) return
            i++
        }
    }

    /** Cifra [entrada] com a senha. [aleatorio] só é trocado nos testes. */
    fun trancar(entrada: InputStream, saida: OutputStream, senha: String, aleatorio: SecureRandom = SecureRandom()) {
        val sal = ByteArray(16).also(aleatorio::nextBytes)
        val base = ByteArray(8).also(aleatorio::nextBytes)
        val chave = chave(senha, sal)
        saida.write(MARCA); saida.write(sal); saida.write(base)
        val fluxo = PushbackInputStream(entrada, 1)
        var i = 0
        while (true) {
            val pedaco = fluxo.readNBytes(PEDACO)
            val proximo = fluxo.read()
            val ultimo = proximo < 0
            if (!ultimo) fluxo.unread(proximo)
            saida.write(cifra(Cipher.ENCRYPT_MODE, chave, base, i, ultimo).doFinal(pedaco))
            if (ultimo) return
            i++
        }
    }

    fun abrir(dados: ByteArray, senha: String): ByteArray =
        ByteArrayOutputStream().also { abrir(ByteArrayInputStream(dados), it, senha) }.toByteArray()

    fun trancar(dados: ByteArray, senha: String, aleatorio: SecureRandom = SecureRandom()): ByteArray =
        ByteArrayOutputStream().also { trancar(ByteArrayInputStream(dados), it, senha, aleatorio) }.toByteArray()

    private fun cifra(modo: Int, chave: ByteArray, base: ByteArray, i: Int, ultimo: Boolean): Cipher {
        val iv = ByteBuffer.allocate(12).put(base).putInt(i).array() // número do pedaço em big-endian, como no app atual
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(modo, SecretKeySpec(chave, "AES"), GCMParameterSpec(ETIQUETA * 8, iv))
            updateAAD(byteArrayOf(if (ultimo) 1 else 0))
        }
    }

    private fun chave(senha: String, sal: ByteArray): ByteArray =
        pbkdf2(Normalizer.normalize(senha, Normalizer.Form.NFC).toByteArray(Charsets.UTF_8), sal, ITERACOES)

    /**
     * PBKDF2-HMAC-SHA-256 com 32 bytes de saída (um bloco só). Feito à mão porque, no Android,
     * a versão pronta nem sempre trata acentos na senha do mesmo jeito que o navegador.
     */
    internal fun pbkdf2(senha: ByteArray, sal: ByteArray, iteracoes: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(senha, "HmacSHA256")) }
        mac.update(sal)
        mac.update(byteArrayOf(0, 0, 0, 1))
        val u = mac.doFinal()
        val t = u.copyOf()
        repeat(iteracoes - 1) {
            mac.update(u)
            mac.doFinal(u, 0)
            for (k in t.indices) t[k] = (t[k].toInt() xor u[k].toInt()).toByte()
        }
        return t
    }
}
