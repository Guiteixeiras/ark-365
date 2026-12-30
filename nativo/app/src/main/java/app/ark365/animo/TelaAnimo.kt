package app.ark365.animo

import android.hardware.Sensor
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ark365.ArkApplication
import app.ark365.bichinho.BichinhoViewModel
import app.ark365.bichinho.Expressao
import app.ark365.bichinho.ImagemBichinho
import app.ark365.bichinho.PASSOS_ACESO
import app.ark365.bichinho.acender
import app.ark365.bichinho.brilho
import app.ark365.dados.Fotos
import app.ark365.dados.modelo.Ajustes
import app.ark365.manha.Agachar
import app.ark365.manha.temSensor
import app.ark365.manha.vibrar
import app.ark365.ui.hojeAoVoltar
import app.ark365.ui.tema.ArkTema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

// sempre escura, pra o fogo aparecer
private val FUNDO = Color(0xFF17122B)
private val PAINEL = Color(0xFF241C40)
private val CLARO = Color(0xFFF4EFFF)
private val SUAVE = Color(0xFFB9ACD9)
private val BRASA = Color(0xFFFF8F45)
private val NA_BRASA = Color(0xFF3A1408)
private val FAGULHAS = listOf(Color(0xFFFFD24A), BRASA, Color(0xFFFF6426))

/** Um gás: o bichinho acende, uma faísca de cada vez e uma coisa pequena pra fazer agora. */
@Composable
fun TelaAnimo(ajustes: Ajustes, bichinho: BichinhoViewModel, onFechar: () -> Unit) {
    val contexto = LocalContext.current
    val repositorio = (contexto.applicationContext as ArkApplication).repositorio
    val dias by repositorio.todosOsDias.collectAsStateWithLifecycle(null)
    val hoje = hojeAoVoltar()

    var sorte by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    var vez by rememberSaveable { mutableIntStateOf(0) }
    var pulos by remember { mutableIntStateOf(0) }
    var acesos by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (acesos >= PASSOS_ACESO) return@LaunchedEffect
        delay(350)
        while (acesos < PASSOS_ACESO) { acesos++; delay(170) }
        pulos++
    }
    LaunchedEffect(pulos) { if (pulos > 0) vibrar(contexto, 35) }

    ArkTema(escuro = true) {
        CompositionLocalProvider(LocalContentColor provides CLARO) {
            Column(Modifier.fillMaxSize().background(FUNDO).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onFechar, modifier = Modifier.align(Alignment.End), colors = ButtonDefaults.textButtonColors(contentColor = SUAVE)) { Text("Fechar") }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Fogueira(bichinho, acesos, pulos)
                    val todos = dias
                    if (todos != null) {
                        val baralho = remember(todos, ajustes, hoje, sorte) { Animo.baralho(ajustes, todos, hoje, sorte) }
                        AnimatedContent(
                            baralho[vez % baralho.size], Modifier.fillMaxWidth(), label = "faisca",
                            transitionSpec = { (fadeIn(tween(260, 90)) + slideInVertically(tween(300)) { it / 6 }) togetherWith fadeOut(tween(90)) },
                        ) { CartaoFaisca(it, repositorio.fotos) }
                    }
                    CoisaPequena { pulos++ }
                }
                Button(
                    onClick = {
                        val total = dias?.let { Animo.baralho(ajustes, it, hoje, sorte).size } ?: return@Button
                        // acabou o baralho: embaralha de novo
                        if (vez + 1 >= total) { sorte++; vez = 0 } else vez++
                        pulos++
                    },
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BRASA, contentColor = NA_BRASA),
                ) { Text("Mais uma", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

@Composable
private fun CartaoFaisca(f: Faisca, fotos: Fotos) {
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (f.titulo.isNotEmpty()) Text(f.titulo, color = SUAVE, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (f.foto != null) {
            val imagem by produceState<ImageBitmap?>(null, f.foto) { value = withContext(Dispatchers.IO) { fotos.grande(f.foto, 1200)?.asImageBitmap() } }
            Box(Modifier.fillMaxWidth().heightIn(min = 200.dp), contentAlignment = Alignment.Center) {
                imagem?.let { Image(it, contentDescription = "Foto de um dia bom", contentScale = ContentScale.Fit, modifier = Modifier.heightIn(max = 340.dp).clip(RoundedCornerShape(16.dp))) }
            }
        }
        if (f.texto.isNotEmpty()) Text(
            f.texto, textAlign = TextAlign.Center,
            // um texto longo do diário não cabe em letra grande
            style = if (f.texto.length <= 120) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        )
        if (f.detalhe.isNotEmpty()) Text(f.detalhe, color = SUAVE, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CoisaPequena(onFeita: () -> Unit) {
    val contexto = LocalContext.current
    val lista = remember { Animo.PEQUENAS.filter { !it.agachar || temSensor(contexto, Sensor.TYPE_ACCELEROMETER) } }
    var qual by rememberSaveable { mutableIntStateOf(Random.nextInt(lista.size)) }
    var feita by rememberSaveable { mutableStateOf(false) }
    var agachando by remember { mutableStateOf(false) }
    val p = lista[qual % lista.size]

    Column(Modifier.fillMaxWidth().background(PAINEL, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (feita) "Boa! Já mudou alguma coisa." else "Uma coisa pequena, agora", color = if (feita) BRASA else SUAVE, style = MaterialTheme.typography.bodyMedium)
        Text(p.texto, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!feita) OutlinedButton(
                onClick = { if (p.agachar) agachando = true else { feita = true; onFeita() } },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CLARO),
            ) { Text(if (p.agachar) "Bora" else "Fiz") }
            TextButton(onClick = { qual = (qual + 1) % lista.size; feita = false }, colors = ButtonDefaults.textButtonColors(contentColor = SUAVE)) { Text("Outra") }
        }
    }
    if (agachando) Agachar(onFeito = { agachando = false; feita = true; onFeita() }, onParar = { agachando = false })
}

/** O bichinho no meio da luz, que cresce enquanto ele acende. Cada pulo solta fagulhas. */
@Composable
private fun Fogueira(vm: BichinhoViewModel, acesos: Int, pulos: Int) {
    val vista by vm.vista.collectAsStateWithLifecycle()
    val imagem by vm.imagem.collectAsStateWithLifecycle()
    val v = vista ?: return
    val pet = v.pet ?: return
    val estado = v.estado ?: return
    val luz by animateFloatAsState(acesos / PASSOS_ACESO.toFloat(), tween(400), label = "luz")
    val voo = remember { Animatable(1f) }
    LaunchedEffect(pulos) {
        if (pulos == 0) return@LaunchedEffect
        voo.snapTo(0f)
        voo.animateTo(1f, tween(1100, easing = LinearEasing))
    }
    // cada fagulha: de onde sai, pra onde o vento leva, até onde sobe e a cor
    val fagulhas = remember(pulos) { List(18) { floatArrayOf(Random.nextFloat(), Random.nextFloat() - 0.5f, 0.5f + Random.nextFloat() / 2, Random.nextFloat()) } }

    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val raio = size.height * (0.35f + 0.3f * luz)
            if (luz > 0f) drawCircle(Brush.radialGradient(listOf(BRASA.copy(alpha = 0.42f * luz), Color.Transparent), radius = raio), raio)
            val t = voo.value
            if (t < 1f) {
                val lado = 6.dp.toPx()
                for ((i, f) in fagulhas.withIndex()) {
                    val x = size.width / 2 + (f[0] - 0.5f) * 110.dp.toPx() + f[1] * t * 90.dp.toPx()
                    val y = size.height * (0.72f - 0.72f * f[2] * t)
                    drawRect(FAGULHAS[i % FAGULHAS.size].copy(alpha = 1f - t), Offset(x, y), Size(lado, lado) * (0.6f + f[3] * 0.6f))
                }
            }
        }
        ImagemBichinho(
            especie = remember(v.especie, acesos) { acender(v.especie, acesos) },
            expressao = when { acesos == 0 -> Expressao.DORMINDO; acesos >= PASSOS_ACESO -> Expressao.FELIZ; else -> Expressao.NORMAL },
            acessorio = pet.acessorio, descricao = pet.nome, modifier = Modifier.size(150.dp), escala = estado.estagio.escala,
            imagem = remember(imagem) { imagem?.asImageBitmap() }, pulos = pulos, cor = brilho(acesos),
        )
    }
}
