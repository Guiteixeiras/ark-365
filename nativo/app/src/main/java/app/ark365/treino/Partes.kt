package app.ark365.treino

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ark365.treino.RegrasTreino.Companion.numero
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 90 vira "1:30"; 3725 vira "1:02:05". */
fun relogio(segundos: Long): String {
    val s = maxOf(0, segundos)
    val h = s / 3600
    val m = s % 3600 / 60
    val x = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, x) else "%d:%02d".format(m, x)
}

/** Duração em texto: "48 min" ou "1h05". */
fun duracao(ms: Long): String {
    val m = (ms / 60000.0).let { Math.round(it) }
    return if (m >= 60) "${m / 60}h%02d".format(m % 60) else "$m min"
}

/** A barra do descanso, embaixo da tela. Quando acaba, vibra e apita. */
@Composable
fun BarraDescanso(d: Descanso, onAjustar: (Int) -> Unit, onParar: () -> Unit, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(d) {
        var avisou = false
        while (true) {
            agora = System.currentTimeMillis()
            if (agora >= d.fim && !avisou) { avisou = true; avisar(contexto) }
            if (agora >= d.fim + 4000) { onParar(); break }
            delay(250)
        }
    }
    val restante = ((d.fim - agora + 999) / 1000).coerceAtLeast(0)
    val acabou = agora >= d.fim
    Surface(modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(16.dp), color = if (acabou) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary, shadowElevation = 6.dp) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (acabou) "Bora!" else "Descanso", Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(relogio(restante), color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
            if (!acabou) {
                LinearProgressIndicator(
                    progress = { (d.fim - agora) / (d.total * 1000f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    color = Color.White, trackColor = Color.White.copy(alpha = 0.3f), drawStopIndicator = {},
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onAjustar(-15) }) { Text("−15s", color = Color.White) }
                    TextButton(onClick = { onAjustar(15) }) { Text("+15s", color = Color.White) }
                    Box(Modifier.weight(1f))
                    TextButton(onClick = onParar) { Text("Pular", color = Color.White) }
                }
            }
        }
    }
}

private fun avisar(c: Context) {
    runCatching {
        c.getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 220), -1))
    }
    runCatching {
        val tom = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        tom.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tom.release() }, 800)
    }
}

/** Linha simples: um ponto por sessão. */
@Composable
fun GraficoLinha(valores: List<Double>, modifier: Modifier = Modifier) {
    val cor = MaterialTheme.colorScheme.primary
    val grade = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(140.dp)) {
        if (valores.size < 2) return@Canvas
        val min = valores.min()
        val max = valores.max().let { if (it == min) min + 1 else it }
        val passo = size.width / (valores.size - 1)
        fun ponto(i: Int) = Offset(i * passo, size.height - ((valores[i] - min) / (max - min) * (size.height - 16) + 8).toFloat())
        for (k in 0..3) drawLine(grade, Offset(0f, size.height * k / 3), Offset(size.width, size.height * k / 3))
        val caminho = Path().apply { valores.indices.forEach { i -> val p = ponto(i); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(caminho, cor, style = Stroke(width = 3.dp.toPx()))
        valores.indices.forEach { drawCircle(cor, 4.dp.toPx(), ponto(it)) }
    }
}

private val SEMANA_CURTA = DateTimeFormatter.ofPattern("d/M", Locale.forLanguageTag("pt-BR"))

/** Volume das últimas semanas, em barras. */
@Composable
fun GraficoVolume(semanas: List<VolumeSemana>) {
    val maior = maxOf(1.0, semanas.maxOfOrNull { it.volume } ?: 1.0)
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        semanas.forEach { s ->
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                if (s.volume > 0) Text(if (s.volume >= 1000) "${numero(s.volume / 1000)}t" else "${s.volume.toInt()}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                Box(
                    Modifier.fillMaxWidth().fillMaxHeight((s.volume / maior * 0.8).toFloat().coerceAtLeast(0.01f))
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                )
                Text(s.segunda.format(SEMANA_CURTA), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

/** Uma linha editável do editor de rotina. */
private class LinhaRotina(nome: String, series: Int, min: Double, max: Double) {
    val nome = androidx.compose.foundation.text.input.TextFieldState(nome)
    val series = androidx.compose.foundation.text.input.TextFieldState(series.toString())
    val min = androidx.compose.foundation.text.input.TextFieldState(numero(min))
    val max = androidx.compose.foundation.text.input.TextFieldState(numero(max))
}

/** Criar ou editar uma rotina: nome e exercícios com séries e faixa de repetições. */
@Composable
fun EditorDeRotina(inicial: Rotina, onSalvar: (Rotina) -> Unit, onCancelar: () -> Unit) {
    val nome = rememberTextFieldState(inicial.nome)
    val linhas = remember { mutableStateListOf<LinhaRotina>().apply { inicial.exercicios.forEach { add(LinhaRotina(it.nome, it.series, it.repsMin, it.repsMax)) } } }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (inicial.nome.isEmpty()) "Nova rotina" else "Editar rotina") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(state = nome, label = { Text("Nome. Ex.: Treino A · Peito") }, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
                linhas.forEachIndexed { i, l ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(state = l.nome, label = { Text("Exercício") }, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.weight(1f))
                            TextButton(onClick = { linhas.removeAt(i) }) { Text("×") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pequeno(l.series, "Séries", Modifier.weight(1f))
                            Pequeno(l.min, "Reps mín", Modifier.weight(1f))
                            Pequeno(l.max, "Reps máx", Modifier.weight(1f))
                        }
                    }
                }
                OutlinedButton(onClick = { linhas.add(LinhaRotina("", 3, 8.0, 12.0)) }) { Text("+ Exercício") }
            }
        },
        confirmButton = {
            Button(onClick = {
                val ex = linhas.mapNotNull { l ->
                    val n = l.nome.text.toString().trim().ifEmpty { return@mapNotNull null }
                    val min = l.min.text.toString().replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 100.0) ?: 8.0
                    MetaExercicio(n, l.series.text.toString().toIntOrNull()?.coerceIn(1, 10) ?: 3, min,
                        maxOf(min, l.max.text.toString().replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 100.0) ?: 12.0))
                }
                if (ex.isNotEmpty()) onSalvar(inicial.copy(nome = nome.text.toString().trim().ifEmpty { "Treino" }, exercicios = ex))
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

@Composable
private fun Pequeno(estado: androidx.compose.foundation.text.input.TextFieldState, rotulo: String, modifier: Modifier) =
    OutlinedTextField(
        state = estado, label = { Text(rotulo) }, modifier = modifier, lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
    )
