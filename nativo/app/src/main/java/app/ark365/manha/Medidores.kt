package app.ark365.manha

import kotlin.math.sqrt

/**
 * Confirma que tem luz de verdade: [LUX] ou mais por alguns segundos. Lâmpada de casa fica entre 100
 * e 300; perto da janela ou na rua passa fácil. O sensor só avisa quando a luz muda, então o tempo
 * é contado pelo relógio, não pelas leituras.
 */
class MedidorDeLuz {
    private var desde: Long? = null

    fun ler(agora: Long, lux: Float) {
        desde = if (lux >= LUX) desde ?: agora else null
    }

    fun pronto(agora: Long): Boolean = desde?.let { agora - it >= SEGURA_MS } == true

    companion object {
        const val LUX = 700f
        const val SEGURA_MS = 3_000L
    }
}

/**
 * Conta agachamentos com o celular seguro no peito, só com o acelerômetro.
 *
 * Usa o tamanho da aceleração (não a direção), então funciona com o celular em qualquer posição.
 * Num agachamento, o peso alivia quando você desce, aumenta embaixo e alivia de novo quando você
 * chega em cima. É aí que ele conta. O filtro apaga o que é rápido demais: tremida, passo e vibração.
 */
class ContadorDeAgachamentos {
    var total = 0
        private set

    private enum class Fase { PARADO, DESCENDO, SUBINDO }

    private var fase = Fase.PARADO
    private var base = Double.NaN // o "parado" deste sensor (nenhum marca 9,81 certinho)
    private var suave1 = 0.0
    private var suave2 = 0.0
    private var antes = 0L
    private var tempo = 0.0
    private var ultimaConta = -10.0

    /** Uma leitura do acelerômetro. Devolve true quando fecha um agachamento. */
    fun ler(nanos: Long, x: Float, y: Float, z: Float): Boolean {
        val forca = sqrt((x * x + y * y + z * z).toDouble())
        val dt = (nanos - antes) / 1e9
        antes = nanos
        if (base.isNaN() || dt <= 0 || dt > 0.5) { // primeira leitura, ou o sensor parou um tempo
            base = forca; suave1 = 0.0; suave2 = 0.0; tempo = 0.0; fase = Fase.PARADO; ultimaConta = -10.0
            return false
        }
        tempo += dt
        // no primeiro segundo acha o "parado" depressa; depois só acompanha de longe
        base += (forca - base) * peso(dt, if (tempo < 1) 0.3 else 12.0)
        suave1 += (forca - base - suave1) * peso(dt, SUAVE)
        suave2 += (suave1 - suave2) * peso(dt, SUAVE)
        if (tempo < 1) return false

        if (suave2 > LIMIAR && fase == Fase.DESCENDO) fase = Fase.SUBINDO
        if (suave2 < -LIMIAR) {
            val fechou = fase == Fase.SUBINDO && tempo - ultimaConta >= MINIMO
            fase = Fase.DESCENDO // chegar em cima e começar a descer de novo têm o mesmo sinal
            if (fechou) {
                ultimaConta = tempo
                total++
                return true
            }
        }
        return false
    }

    fun zerar() {
        total = 0
        fase = Fase.PARADO
    }

    private fun peso(dt: Double, tau: Double) = dt / (tau + dt)

    private companion object {
        const val SUAVE = 0.25 // segundos
        const val LIMIAR = 0.35 // m/s²
        const val MINIMO = 1.0 // segundos entre um e outro
    }
}
