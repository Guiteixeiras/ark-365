package app.ark365.manha

import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ark365.ui.tema.LocalCoresArk
import kotlinx.coroutines.delay

/**
 * A contagem, em tela cheia. O celular fica no peito e as mãos encostam na tela, então nada aqui
 * reage a um toque: pra parar, é segurar o dedo. Sair do app também para.
 */
@Composable
fun Agachar(onFeito: () -> Unit, onParar: () -> Unit) {
    val contexto = LocalContext.current
    val feito by rememberUpdatedState(onFeito)
    val parar by rememberUpdatedState(onParar)
    val contador = remember { ContadorDeAgachamentos() }
    var espera by remember { mutableIntStateOf(3) }
    var conta by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (espera > 0) { delay(1000); espera-- }
        contador.zerar() // o que mexeu enquanto levava o celular pro peito não conta
        vibrar(contexto, 60)
    }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { parar() } }
    OuvirSensor(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_GAME) { e ->
        val contou = contador.ler(e.timestamp, e.values[0], e.values[1], e.values[2])
        if (!contou || espera > 0 || conta >= Manha.AGACHAMENTOS) return@OuvirSensor
        conta = contador.total
        vibrar(contexto, if (conta >= Manha.AGACHAMENTOS) 400 else 40)
        if (conta >= Manha.AGACHAMENTOS) feito()
    }

    Dialog(onDismissRequest = onParar, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        TelaAcesa()
        val cores = LocalCoresArk.current
        Column(
            Modifier.fillMaxSize().background(cores.faixa)
                .combinedClickable(interactionSource = null, indication = null, onLongClickLabel = "Parar", onLongClick = onParar, onClick = {})
                .padding(32.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (espera > 0) "$espera" else "$conta", color = cores.naFaixa, fontSize = 160.sp, lineHeight = 180.sp, style = MaterialTheme.typography.displayLarge)
            Text(
                if (espera > 0) "Celular firme no peito, com as duas mãos" else "de ${Manha.AGACHAMENTOS}. Ele vibra a cada um.",
                color = cores.naFaixa, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
            )
            Text(
                "Segura o dedo na tela pra parar.",
                Modifier.padding(top = 48.dp), color = cores.naFaixa.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
