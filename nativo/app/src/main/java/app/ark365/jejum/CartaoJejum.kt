package app.ark365.jejum

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ark365.ArkApplication
import app.ark365.dados.modelo.Ajustes
import app.ark365.ui.Cartao
import app.ark365.ui.nomeDoDia
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Jejum intermitente: escolhe as horas e começa (agora ou desde a última refeição).
 * Rodando, mostra o cronômetro e quanto falta; o celular avisa quando acaba.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartaoJejum(ajustes: Ajustes, onComemorar: () -> Unit) {
    val contexto = LocalContext.current
    val repositorio = (contexto.applicationContext as ArkApplication).repositorio
    val historico by remember { repositorio.documento(Jejuns.CHAVE).map(Jejuns::ler) }.collectAsStateWithLifecycle(emptyList())
    val ativo = ajustes.jejum
    var aberto by rememberSaveable { mutableStateOf(false) }
    var escolhendoHora by remember { mutableStateOf(false) }
    var confirmarFim by remember { mutableStateOf(false) }

    if (ativo == null) {
        Cartao {
            Row {
                Text("Jejum intermitente", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { aberto = !aberto }) {
                    Text(if (aberto) "fechar" else historico.lastOrNull()?.let { "último: ${Jejuns.horasEMinutos(it.fim - it.inicio)}" } ?: "começar")
                }
            }
            if (aberto) {
                Text("Escolhe quantas horas e começa depois da última refeição. O celular avisa quando acabar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Jejuns.OPCOES.forEach { h -> FilterChip(selected = h == ajustes.jejumHoras, onClick = { repositorio.salvarJejumHoras(h) }, label = { Text("${h}h") }) }
                }
                Button(onClick = { repositorio.comecarJejum(System.currentTimeMillis(), ajustes.jejumHoras) }, modifier = Modifier.fillMaxWidth()) { Text("Começar agora") }
                OutlinedButton(onClick = { escolhendoHora = true }, modifier = Modifier.fillMaxWidth()) { Text("Comecei mais cedo") }
                historico.lastOrNull()?.let { u ->
                    val completos = historico.count { it.completo }
                    Text(
                        "Último: ${Jejuns.horasEMinutos(u.fim - u.inicio)} de ${u.horas}h. $completos ${if (completos == 1) "jejum completo" else "jejuns completos"}.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    } else {
        var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(ativo) { while (true) { agora = System.currentTimeMillis(); delay(1000) } }
        val passou = agora - ativo.inicio
        val meta = ativo.horas * Jejuns.HORA
        val completo = passou >= meta
        // comemora uma vez por jejum, quando bate a meta com o app aberto
        var comemorou by rememberSaveable(ativo.inicio) { mutableStateOf(System.currentTimeMillis() >= ativo.fim) }
        LaunchedEffect(completo) {
            if (completo && !comemorou) {
                comemorou = true
                onComemorar()
                val nome = ajustes.pet?.takeIf { "bichinho" !in ajustes.ocultos }?.nome
                Toast.makeText(contexto, (if (nome != null) "$nome comemora: j" else "J") + "ejum de ${ativo.horas}h completo!", Toast.LENGTH_LONG).show()
            }
        }
        Cartao {
            Text("Jejum de ${ativo.horas}h", style = MaterialTheme.typography.titleLarge)
            Text(Jejuns.cronometro(passou), style = MaterialTheme.typography.displaySmall, color = if (completo) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface)
            LinearProgressIndicator(
                progress = { (passou.toFloat() / meta).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(12.dp),
                color = if (completo) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary, drawStopIndicator = {}, gapSize = 0.dp,
            )
            Text(
                if (completo) "Meta batida há ${Jejuns.horasEMinutos(passou - meta)}. Pode comer quando quiser."
                else "Faltam ${Jejuns.horasEMinutos(meta - passou)} · acaba às ${horaDoFim(ativo.fim)}.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (completo) Button(onClick = { repositorio.encerrarJejum(System.currentTimeMillis()) }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) { Text("Encerrar e comer") }
            else OutlinedButton(onClick = { confirmarFim = true }, modifier = Modifier.fillMaxWidth()) { Text("Encerrar jejum") }
        }
        if (confirmarFim) AlertDialog(
            onDismissRequest = { confirmarFim = false },
            title = { Text("Encerrar o jejum?") },
            text = { Text("Você está há ${Jejuns.horasEMinutos(passou)} e a meta é ${ativo.horas}h.") },
            confirmButton = { Button(onClick = { repositorio.encerrarJejum(System.currentTimeMillis()); confirmarFim = false }) { Text("Encerrar") } },
            dismissButton = { TextButton(onClick = { confirmarFim = false }) { Text("Continuar") } },
        )
    }

    if (escolhendoHora) {
        val agora = LocalTime.now()
        val estado = rememberTimePickerState(agora.hour, 0, is24Hour = true)
        AlertDialog(
            onDismissRequest = { escolhendoHora = false },
            title = { Text("Última refeição às") },
            text = { TimePicker(estado) },
            confirmButton = {
                TextButton(onClick = {
                    val inicio = Jejuns.inicioMaisCedo(LocalDateTime.now(), LocalTime.of(estado.hour, estado.minute))
                    repositorio.comecarJejum(inicio.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), ajustes.jejumHoras)
                    escolhendoHora = false
                }) { Text("Começar") }
            },
            dismissButton = { TextButton(onClick = { escolhendoHora = false }) { Text("Cancelar") } },
        )
    }
}

/** "às 14:30" ou "às 08:00 de amanhã". */
private fun horaDoFim(fim: Long): String {
    val d = Jejuns.data(fim)
    val hora = "%02d:%02d".format(d.hour, d.minute)
    val hoje = java.time.LocalDate.now()
    return when (d.toLocalDate()) {
        hoje -> hora
        hoje.plusDays(1) -> "$hora de amanhã"
        else -> "$hora de ${nomeDoDia(d.toLocalDate()).lowercase()}"
    }
}
