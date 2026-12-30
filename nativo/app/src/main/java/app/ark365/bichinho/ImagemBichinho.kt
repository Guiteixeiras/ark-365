package app.ark365.bichinho

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.sin

/**
 * O bichinho vivo: respira o tempo todo, o espiritozinho flutua, e ele pula quando [pulos] muda
 * (registrou o dia, bebeu água). Com [imagem], usa a imagem da pessoa no lugar do desenho:
 * ela respira e pula igual, fica pálida quando ele está doente e apagada quando dorme.
 */
@Composable
fun ImagemBichinho(
    especie: Especie,
    expressao: Expressao,
    acessorio: String,
    descricao: String,
    modifier: Modifier = Modifier,
    escala: Float = 1f,
    imagem: ImageBitmap? = null,
    pulos: Int = 0,
    /** Quanta cor a imagem da pessoa tem (na Manhã, ela começa apagada). O desenho usa [acender]. */
    cor: Float = 1f,
) {
    val doente = expressao == Expressao.DOENTE
    val quadro = remember(especie, expressao, acessorio, imagem != null) {
        if (imagem == null) desenhar(especie, expressao, doente, acessorio)
        else IntArray(LADO * LADO).also { q -> ACESSORIOS.firstOrNull { it.id == acessorio }?.let { desenharAcessorio(q, it, especie) } }
    }
    val tempo = rememberInfiniteTransition(label = "bichinho")
    val respira by tempo.animateFloat(1f, 0.97f, infiniteRepeatable(tween(if (doente) 2750 else 1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "respira")
    val flutua by tempo.animateFloat(0f, if (especie.id == "espirito") -0.05f else 0f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "flutua")
    val pulo = remember { Animatable(1f) }
    LaunchedEffect(pulos) {
        if (pulos == 0) return@LaunchedEffect
        pulo.snapTo(0f)
        pulo.animateTo(1f, tween(650))
    }
    // sobe, desce e quica um pouquinho
    val t = pulo.value
    val salto = when {
        t <= 0f || t >= 1f -> 0f
        t < 0.7f -> -0.12f * sin(PI * t / 0.7).toFloat()
        else -> 0.03f * sin(PI * (t - 0.7) / 0.3).toFloat()
    }
    val filtro = remember(doente, expressao, cor, imagem != null) {
        when {
            imagem == null -> null
            cor < 1f -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(cor) })
            doente -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.25f) })
            expressao == Expressao.DORMINDO -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0.7f, 0f, 0f, 0f, 0f, 0f, 0.7f, 0f, 0f, 0f, 0f, 0f, 0.8f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            else -> null
        }
    }

    Box(modifier.semantics { contentDescription = descricao }, contentAlignment = Alignment.TopEnd) {
        Canvas(Modifier.matchParentSize()) {
            val lado = minOf(size.width, size.height)
            val px = lado / LADO * escala
            val origem = Offset((size.width - px * LADO) / 2, size.height - px * LADO * 0.96f)
            translate(0f, (flutua + salto) * lado) {
                scale(2f - respira, respira, pivot = Offset(size.width / 2, origem.y + px * 26)) {
                    if (imagem != null) {
                        // a imagem ocupa o lugar do corpo (o quadro sem as folgas)
                        drawImage(
                            imagem, srcOffset = IntOffset.Zero, srcSize = IntSize(imagem.width, imagem.height),
                            dstOffset = IntOffset((origem.x + px * 2).toInt(), (origem.y + px * 4).toInt()), dstSize = IntSize((px * 24).toInt(), (px * 24).toInt()),
                            colorFilter = filtro,
                        )
                    }
                    for (i in quadro.indices) {
                        val argb = quadro[i]
                        if (argb == 0) continue
                        // um pouco maior que o pixel pra não aparecer risco entre eles
                        drawRect(Color(argb), Offset(origem.x + (i % LADO) * px, origem.y + (i / LADO) * px), Size(px + 0.6f, px + 0.6f))
                    }
                }
            }
        }
        if (expressao == Expressao.DORMINDO) Text("z z", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** O mesmo desenho num bitmap, pro widget da tela inicial. */
fun bitmapDoBichinho(especie: Especie, expressao: Expressao, acessorio: String, imagem: Bitmap?, zoom: Int = 8): Bitmap {
    val doente = expressao == Expressao.DOENTE
    val quadro = if (imagem == null) desenhar(especie, expressao, doente, acessorio)
    else IntArray(LADO * LADO).also { q -> ACESSORIOS.firstOrNull { it.id == acessorio }?.let { desenharAcessorio(q, it, especie) } }
    val b = Bitmap.createBitmap(LADO * zoom, LADO * zoom, Bitmap.Config.ARGB_8888)
    val tela = android.graphics.Canvas(b)
    if (imagem != null) tela.drawBitmap(imagem, null, android.graphics.Rect(2 * zoom, 4 * zoom, 26 * zoom, 28 * zoom), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    val tinta = android.graphics.Paint()
    for (i in quadro.indices) {
        if (quadro[i] == 0) continue
        tinta.color = quadro[i]
        val x = (i % LADO) * zoom.toFloat()
        val y = (i / LADO) * zoom.toFloat()
        tela.drawRect(x, y, x + zoom, y + zoom, tinta)
    }
    return b
}
