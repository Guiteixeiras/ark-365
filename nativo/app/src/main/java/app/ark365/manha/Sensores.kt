package app.ark365.manha

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

fun temSensor(c: Context, tipo: Int): Boolean = c.getSystemService(SensorManager::class.java)?.getDefaultSensor(tipo) != null

/** Ouve um sensor só enquanto está na tela e o app está aberto. Luz e movimento não pedem permissão. */
@Composable
fun OuvirSensor(tipo: Int, ritmo: Int, aoLer: (SensorEvent) -> Unit) {
    val contexto = LocalContext.current
    val ler by rememberUpdatedState(aoLer)
    LifecycleResumeEffect(tipo) {
        val gerenciador = contexto.getSystemService(SensorManager::class.java)
        val ouvinte = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) = ler(e)
            override fun onAccuracyChanged(s: Sensor?, precisao: Int) = Unit
        }
        gerenciador?.getDefaultSensor(tipo)?.let { gerenciador.registerListener(ouvinte, it, ritmo) }
        onPauseOrDispose { gerenciador?.unregisterListener(ouvinte) }
    }
}

/** A tela não apaga enquanto isto estiver nela, por no máximo três minutos (se ficar esquecida aberta). */
@Composable
fun TelaAcesa() {
    val view = LocalView.current
    LaunchedEffect(view) {
        try {
            view.keepScreenOn = true
            delay(180_000)
        } finally {
            view.keepScreenOn = false
        }
    }
}

fun vibrar(c: Context, ms: Long) {
    runCatching { c.getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) }
}
