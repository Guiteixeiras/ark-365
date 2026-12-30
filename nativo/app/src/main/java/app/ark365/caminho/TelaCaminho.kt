package app.ark365.caminho

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ark365.ArkApplication
import app.ark365.bichinho.BichinhoViewModel
import app.ark365.bichinho.Expressao
import app.ark365.bichinho.ImagemBichinho
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.diario.Miniatura
import app.ark365.manha.vibrar
import app.ark365.ui.agoraAoVoltar
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk
import app.ark365.ui.tema.Laranja
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** A trilha do ano, de baixo pra cima, já aberta onde o bichinho está. */
@Composable
fun TelaCaminho(ajustes: Ajustes, dias: Map<LocalDate, Dia>, bichinho: BichinhoViewModel, onAbrirDia: (LocalDate) -> Unit) {
    val agora = agoraAoVoltar()
    val noite = agora.hour !in 6..17
    val p = remember(dias, ajustes.inicio, agora.toLocalDate()) { Caminho.posicao(dias, ajustes.inicio, ajustes.fim, agora.toLocalDate()) }
    val comBichinho = bichinho.vista.collectAsStateWithLifecycle().value?.estado != null
    var aberta by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text(if (p.passos == 1) "1 dia andado" else "${p.passos} dias andados", style = MaterialTheme.typography.headlineSmall)
                Text("${p.acesas} de ${Caminho.FOGUEIRAS} fogueiras", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(Caminho.fala(p, ajustes, comBichinho))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.TopCenter) {
            val u = minOf(maxWidth, 480.dp) / Trilha.LARGURA // um pixel do desenho
            // abre com o bichinho um pouco abaixo do meio: a maior parte da tela mostra o que vem pela frente
            val comeco = with(LocalDensity.current) { (u.toPx() * Trilha.y(p.naTrilha.toFloat()) - maxHeight.toPx() * 0.65f).roundToInt().coerceAtLeast(0) }
            Box(Modifier.verticalScroll(rememberScrollState(comeco)).size(u * Trilha.LARGURA, u * Trilha.ALTURA)) {
                Desenho(p, dias, noite)
                Chamas(p.acesas)
                for (k in 1..Caminho.FOGUEIRAS) {
                    val nome = Caminho.LUGARES[k - 1].nome
                    Column(
                        Modifier.offset(u * (Trilha.fogueiraX(k) - 22), u * (Trilha.fogueiraY(k) - 14)).size(u * 44, u * 27)
                            .clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Ver") { aberta = k }
                            .semantics(mergeDescendants = true) { contentDescription = "Fogueira $k, $nome, ${if (k <= p.acesas) "acesa" else "apagada"}" },
                        verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            nome, Modifier.background(Color(0xE617122B), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                            color = Color(0xFFF4EFFF), style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        )
                    }
                }
                Andarilho(bichinho, p, u)
            }
        }
    }
    aberta?.let { k -> Fogueira(k, p, dias, onAbrirDia = { aberta = null; onAbrirDia(it) }) { aberta = null } }
}

@Composable
private fun Desenho(p: Posicao, dias: Map<LocalDate, Dia>, noite: Boolean) {
    val notas = remember(p, dias) { p.datas.map { dias[it]?.nota ?: 0 } }
    val acampado = p.situacao == Situacao.ACAMPOU
    // desenhado fora da tela uma vez só; enquanto refaz, fica o de antes
    val imagem by produceState<ImageBitmap?>(null, notas, acampado, noite) {
        value = withContext(Dispatchers.Default) {
            Bitmap.createBitmap(Trilha.desenhar(notas, acampado, noite), Trilha.LARGURA, Trilha.ALTURA, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Trilha com ${p.passos} passos" }) {
        imagem?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.None) }
    }
}

@Composable
private fun Chamas(acesas: Int) {
    if (acesas == 0) return
    val tempo by rememberInfiniteTransition(label = "chamas").animateFloat(0f, 2f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "quadro")
    val quadro by remember { derivedStateOf { tempo.toInt().coerceIn(0, 1) } } // só redesenha quando troca de quadro
    Canvas(Modifier.fillMaxSize()) {
        val px = size.width / Trilha.LARGURA
        for (k in 1..acesas) Trilha.CHAMAS[(quadro + k) % 2].forEachIndexed { j, linha ->
            linha.forEachIndexed { i, ch ->
                Trilha.CORES_CHAMA[ch]?.let { drawRect(Color(it), Offset((Trilha.fogueiraX(k) - 5 + i) * px, (Trilha.fogueiraY(k) - 9 + j) * px), Size(px + 0.6f, px + 0.6f)) }
            }
        }
    }
}

/** O bichinho na trilha. Se tem passo novo desde a última vez, ele anda até lá na frente da pessoa. */
@Composable
private fun Andarilho(vm: BichinhoViewModel, p: Posicao, u: androidx.compose.ui.unit.Dp) {
    val contexto = LocalContext.current
    val pref = remember { contexto.getSharedPreferences("caminho", Context.MODE_PRIVATE) }
    val alvo = p.naTrilha
    val lugar = remember { Animatable(pref.getInt("visto", 0).coerceIn(maxOf(0, alvo - Caminho.TRECHO), alvo).toFloat()) }
    var pulos by remember { mutableIntStateOf(0) }
    LaunchedEffect(alvo) {
        val falta = alvo - lugar.value
        if (falta > 0f) {
            delay(500)
            lugar.animateTo(alvo.toFloat(), tween((falta * 500).toInt().coerceIn(700, 4000), easing = FastOutSlowInEasing))
            pulos++
            if (alvo % Caminho.TRECHO == 0) vibrar(contexto, 120)
        } else lugar.snapTo(alvo.toFloat())
        pref.edit { putInt("visto", alvo) }
    }
    fun onde(px: Float, dx: Float, dy: Float): IntOffset {
        val passo = if (lugar.isRunning) 2f * abs(sin(PI * lugar.value)).toFloat() else 0f
        return IntOffset(((Trilha.x(lugar.value) + dx) * px).roundToInt(), ((Trilha.y(lugar.value) + dy - passo) * px).roundToInt())
    }

    val vista by vm.vista.collectAsStateWithLifecycle()
    val imagem by vm.imagem.collectAsStateWithLifecycle()
    val v = vista ?: return
    val pet = v.pet
    val estado = v.estado
    if (pet == null || estado == null) {
        // sem bichinho, só uma marca de onde a pessoa está
        Box(Modifier.offset { onde(u.toPx(), -4f, -4f) }.size(u * 8).background(Laranja, CircleShape).border(2.dp, Color.White, CircleShape).semantics { contentDescription = "Você está aqui" })
        return
    }
    ImagemBichinho(
        v.especie,
        when (p.situacao) { Situacao.ACAMPOU -> Expressao.DORMINDO; Situacao.ANDOU -> Expressao.FELIZ; else -> Expressao.NORMAL },
        pet.acessorio, descricao = "${pet.nome} no passo ${p.passos}", modifier = Modifier.offset { onde(u.toPx(), -14f, -25f) }.size(u * 28),
        escala = estado.estagio.escala, imagem = remember(imagem) { imagem?.asImageBitmap() }, pulos = pulos,
    )
}

/** O que a fogueira guarda: os dias daquele trecho. Se ainda está apagada, quanto falta. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Fogueira(k: Int, p: Posicao, dias: Map<LocalDate, Dia>, onAbrirDia: (LocalDate) -> Unit, onFechar: () -> Unit) {
    val fotos = (LocalContext.current.applicationContext as ArkApplication).repositorio.fotos
    val l = remember(k, p, dias) { Caminho.lembranca(k, p, dias) }
    val suave = MaterialTheme.colorScheme.onSurfaceVariant
    ModalBottomSheet(onDismissRequest = onFechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Fogueira $k: ${Caminho.LUGARES[k - 1].nome}", style = MaterialTheme.typography.titleLarge)
            if (l == null) {
                val falta = k * Caminho.TRECHO - p.passos
                Text("Acende no passo ${k * Caminho.TRECHO}. ${if (falta == 1) "Falta 1." else "Faltam $falta."}")
                Text("Cada dia registrado é um passo. Num dia sem registro a caminhada só acampa, e nada volta pro zero.", color = suave)
                Text("As ${Caminho.FOGUEIRAS} fogueiras cabem em ${Caminho.TOTAL} passos, então o ano tem ${365 - Caminho.TOTAL} dias de folga.", color = suave)
                return@Column
            }
            Text("Acesa em ${l.ate.porExtenso()}. O trecho começou em ${l.de.porExtenso()}.", color = suave)
            val numeros = listOfNotNull(
                "${Caminho.TRECHO} passos",
                l.bons.takeIf { it > 0 }?.let { if (it == 1) "1 dia bom" else "$it dias bons" },
                l.treinos.takeIf { it > 0 }?.let { if (it == 1) "1 treino" else "$it treinos" },
            )
            Text(numeros.joinToString(" · "), style = MaterialTheme.typography.titleMedium)
            if (l.fotos.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { l.fotos.forEach { Miniatura(it, fotos, Modifier.size(100.dp)) } }
            l.momentos.forEach { (d, texto) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onAbrirDia(d) }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.padding(top = 4.dp).size(14.dp).background(LocalCoresArk.current.notas[(dias[d]?.nota ?: 0).coerceIn(0, 5)], RoundedCornerShape(4.dp)))
                    Column {
                        Text(d.porExtenso(), style = MaterialTheme.typography.labelLarge)
                        Text(texto, maxLines = 3, color = suave)
                    }
                }
            }
        }
    }
}
