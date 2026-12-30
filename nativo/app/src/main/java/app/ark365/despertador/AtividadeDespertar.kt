package app.ark365.despertador

import android.app.KeyguardManager
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ark365.ArkApplication
import app.ark365.MainActivity
import app.ark365.bichinho.BichinhoViewModel
import app.ark365.bichinho.Expressao
import app.ark365.bichinho.ImagemBichinho
import app.ark365.bichinho.acender
import app.ark365.bichinho.brilho
import app.ark365.manha.Agachar
import app.ark365.manha.Manha
import app.ark365.manha.MedidorDeLuz
import app.ark365.manha.OuvirSensor
import app.ark365.manha.Passo
import app.ark365.manha.comPasso
import app.ark365.manha.temSensor
import app.ark365.manha.vibrar
import app.ark365.ui.ACada
import app.ark365.ui.tema.ArkTema
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

private val FUNDO = Color(0xFF17122B)
private val PAINEL = Color(0xFF241C40)
private val CLARO = Color(0xFFF4EFFF)
private val SUAVE = Color(0xFFB9ACD9)
private val BRASA = Color(0xFFFF8F45)
private val NA_BRASA = Color(0xFF3A1408)
private const val SEGURAR_MS = 5_000f

/**
 * A tela de levantar. Aparece por cima do bloqueio, então não mostra nada do diário: só a hora,
 * o bichinho e os botões. Pra abrir o app daqui, o celular pede o desbloqueio de sempre.
 */
class AtividadeDespertar : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val escuro = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(escuro, escuro)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setContent { ArkTema(escuro = true) { CompositionLocalProvider(LocalContentColor provides CLARO) { TelaDespertar(::finish, ::abrirApp, ::acesa) } } }
    }

    /** A tela fica acesa só enquanto toca. */
    private fun acesa(sim: Boolean) {
        if (sim) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun abrirApp() {
        val abrir = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val bloqueio = getSystemService(KeyguardManager::class.java)
        if (!bloqueio.isKeyguardLocked) { startActivity(abrir); finish(); return }
        bloqueio.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { startActivity(abrir); finish() }
        })
    }
}

@Composable
private fun TelaDespertar(onFechar: () -> Unit, onAbrirApp: () -> Unit, manterAcesa: (Boolean) -> Unit) {
    val contexto = LocalContext.current
    val app = contexto.applicationContext as ArkApplication
    val escopo = rememberCoroutineScope()
    val bichinho: BichinhoViewModel = viewModel { BichinhoViewModel(app) }
    val tocando by Toque.tocando.collectAsStateWithLifecycle()
    val soneca = remember(tocando) { Despertador.soneca(contexto) }
    var levantou by rememberSaveable { mutableStateOf(false) }
    var naManha by rememberSaveable { mutableStateOf(false) }
    var pegandoLuz by rememberSaveable { mutableStateOf(false) }
    var agachando by rememberSaveable { mutableStateOf(false) }

    BackHandler { if (pegandoLuz) pegandoLuz = false } // voltar não cala o despertador
    LaunchedEffect(tocando) { manterAcesa(tocando) }
    // parou sozinho (ou a tela abriu à toa) e não tem soneca esperando: não tem o que fazer aqui
    LaunchedEffect(tocando, levantou) { if (!tocando && !levantou && Despertador.soneca(contexto).ate <= System.currentTimeMillis()) onFechar() }
    // enquanto a pessoa se mexe, o som abaixa
    LaunchedEffect(pegandoLuz, agachando, tocando) { if (tocando) Toque.baixar(pegandoLuz || agachando) }
    DisposableEffect(Unit) { onDispose { Toque.baixar(false) } }

    fun levantar(passo: Passo?) {
        val agora = LocalDateTime.now()
        pegandoLuz = false; agachando = false; levantou = true
        Despertador.encerrar(contexto)
        if (passo == null || !Manha.ehManha(agora.hour)) return
        escopo.launch {
            // o que tirou a pessoa da cama já vale como o primeiro passo da Manhã
            val ajustes = app.repositorio.ajustes.first() ?: return@launch
            if (Manha.OCULTO in ajustes.ocultos || agora.toLocalDate() !in ajustes.inicio..ajustes.fim) return@launch
            app.repositorio.alterar(agora.toLocalDate()) { it.comPasso(passo, true) }
            naManha = true
        }
    }

    // só com os minutos: a tela se refaz uma vez por minuto, não por segundo
    var hora by remember { mutableStateOf(LocalTime.now().truncatedTo(ChronoUnit.MINUTES)) }
    ACada(1_000) { hora = LocalTime.now().truncatedTo(ChronoUnit.MINUTES) }
    val temAcelerometro = remember { temSensor(contexto, Sensor.TYPE_ACCELEROMETER) }
    val temLuz = remember { temSensor(contexto, Sensor.TYPE_LIGHT) }

    Column(
        Modifier.fillMaxSize().background(FUNDO).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(hora.toString(), style = MaterialTheme.typography.displayLarge)
        Dorminhoco(bichinho, levantou)
        if (levantou) {
            Text("Bom dia!", style = MaterialTheme.typography.headlineMedium)
            Text(if (naManha) "O primeiro passo da manhã já tá aceso." else "Despertador desligado.", color = SUAVE, textAlign = TextAlign.Center)
            Principal("Abrir o app", onAbrirApp)
            TextButton(onClick = onFechar, colors = ButtonDefaults.textButtonColors(contentColor = SUAVE)) { Text("Fechar") }
            return@Column
        }
        if (pegandoLuz) {
            Luz { levantar(Passo.LUZ) }
            TextButton(onClick = { pegandoLuz = false }, colors = ButtonDefaults.textButtonColors(contentColor = SUAVE)) { Text("Voltar") }
            return@Column
        }
        Text(if (tocando) "Hora de levantar. Escolhe um:" else "Soneca. Quer levantar já?", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (temAcelerometro) Principal("${Manha.AGACHAMENTOS} agachamentos") { agachando = true }
        if (temLuz) Principal("Pegar luz") { pegandoLuz = true }
        if (tocando && soneca.restam > 0) OutlinedButton(
            onClick = {
                if (Despertador.adiar(contexto)) {
                    ServicoDespertador.avisarSoneca(contexto)
                    contexto.stopService(Intent(contexto, ServicoDespertador::class.java))
                    onFechar()
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = CLARO),
        ) { Text("Mais 5 minutos (${if (soneca.restam == 1) "a última" else "restam ${soneca.restam}"})", style = MaterialTheme.typography.titleMedium) }
        SegurarPraParar { levantar(null) }
    }
    if (agachando) Agachar(onFeito = { levantar(Passo.CORPO) }, onParar = { agachando = false })
}

@Composable
private fun Principal(texto: String, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BRASA, contentColor = NA_BRASA),
    ) { Text(texto, style = MaterialTheme.typography.titleLarge) }
}

/** Apagado e dormindo até a pessoa levantar; aí ele acende o primeiro pedacinho. */
@Composable
private fun Dorminhoco(vm: BichinhoViewModel, levantou: Boolean) {
    val vista by vm.vista.collectAsStateWithLifecycle()
    val imagem by vm.imagem.collectAsStateWithLifecycle()
    val v = vista ?: return
    val pet = v.pet ?: return
    val estado = v.estado ?: return
    val n = if (levantou) 1 else 0
    ImagemBichinho(
        especie = remember(v.especie, n) { acender(v.especie, n) }, expressao = if (levantou) Expressao.FELIZ else Expressao.DORMINDO,
        acessorio = pet.acessorio, descricao = pet.nome, modifier = Modifier.size(150.dp), escala = estado.estagio.escala,
        imagem = remember(imagem) { imagem?.asImageBitmap() }, pulos = n, cor = brilho(n),
    )
}

@Composable
private fun Luz(onFeito: () -> Unit) {
    val contexto = LocalContext.current
    val feito by rememberUpdatedState(onFeito)
    val medidor = remember { MedidorDeLuz() }
    var lux by remember { mutableFloatStateOf(0f) }
    OuvirSensor(Sensor.TYPE_LIGHT, SensorManager.SENSOR_DELAY_UI) { e ->
        lux = e.values[0]
        medidor.ler(SystemClock.elapsedRealtime(), lux)
    }
    LaunchedEffect(Unit) {
        while (!medidor.pronto(SystemClock.elapsedRealtime())) delay(200)
        vibrar(contexto, 60)
        feito()
    }
    Text(if (lux >= MedidorDeLuz.LUX) "Achei! Segura aí um instante." else "Vira a tela pra luz, perto da janela ou lá fora.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    LinearProgressIndicator(
        progress = { (lux / MedidorDeLuz.LUX).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(14.dp),
        color = BRASA, trackColor = PAINEL, drawStopIndicator = {}, gapSize = 0.dp,
    )
    Text("Ainda tá escuro lá fora? Volta e vai nos agachamentos.", color = SUAVE, textAlign = TextAlign.Center)
}

/** A saída de emergência: dedo parado por cinco segundos. Não depende de sensor nenhum. */
@Composable
private fun SegurarPraParar(onParar: () -> Unit) {
    val parar by rememberUpdatedState(onParar)
    val escopo = rememberCoroutineScope()
    var cheio by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(28.dp)).background(PAINEL)
            .semantics { onClick("Parar o despertador") { parar(); true } } // com leitor de tela, segurar não funciona
            .pointerInput(Unit) {
                // o dedo pode escorregar à vontade: só conta soltar
                awaitEachGesture {
                    awaitFirstDown().consume()
                    val desde = SystemClock.elapsedRealtime()
                    val enchendo = escopo.launch {
                        while (cheio < 1f) { delay(30); cheio = ((SystemClock.elapsedRealtime() - desde) / SEGURAR_MS).coerceAtMost(1f) }
                        parar()
                    }
                    do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                    enchendo.cancel()
                    cheio = 0f
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        LinearProgressIndicator(progress = { cheio }, modifier = Modifier.matchParentSize(), color = Color(0xFF4A3A78), trackColor = Color.Transparent, drawStopIndicator = {}, gapSize = 0.dp)
        Text("Segura 5 segundos pra só parar", Modifier.padding(16.dp), color = SUAVE, textAlign = TextAlign.Center)
    }
}
