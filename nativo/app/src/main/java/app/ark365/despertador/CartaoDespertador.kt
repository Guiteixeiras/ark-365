package app.ark365.despertador

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ark365.ajustes.Linha
import app.ark365.lembretes.Lembretes
import app.ark365.ui.Cartao
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

private val NOMES = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

/** O que pode impedir o despertador de tocar ou aparecer, conferido toda vez que a tela volta. */
private data class Liberado(val avisos: Boolean, val telaCheia: Boolean, val naHora: Boolean, val volume: Boolean) {
    companion object {
        fun conferir(c: Context): Liberado {
            val audio = c.getSystemService(AudioManager::class.java)
            return Liberado(
                avisos = Lembretes.notificacoesLiberadas(c),
                telaCheia = Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
                naHora = Despertador.podeAgendar(c),
                volume = audio.getStreamVolume(AudioManager.STREAM_ALARM) > audio.getStreamMaxVolume(AudioManager.STREAM_ALARM) / 4,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartaoDespertador() {
    val contexto = LocalContext.current
    var cfg by remember { mutableStateOf(Despertador.config(contexto)) }
    var liberado by remember { mutableStateOf(Liberado.conferir(contexto)) }
    var agora by remember { mutableStateOf(LocalDateTime.now()) }
    var escolhendoHora by remember { mutableStateOf(false) }
    var testando by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        liberado = Liberado.conferir(contexto)
        agora = LocalDateTime.now()
        testando = false
        onPauseOrDispose { }
    }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { liberado = Liberado.conferir(contexto) }
    fun salvar(c: ConfigDespertador) {
        cfg = c
        agora = LocalDateTime.now()
        Despertador.salvar(contexto, c)
        if (c.ligado && !liberado.avisos && Build.VERSION.SDK_INT >= 33) pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val escolherSom = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val dados = r.data ?: return@rememberLauncherForActivityResult
        if (r.resultCode == Activity.RESULT_OK) salvar(cfg.copy(som = IntentCompat.getParcelableExtra(dados, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)?.toString()))
    }
    fun abrir(i: Intent) { runCatching { contexto.startActivity(i) } }
    val pacote = Uri.fromParts("package", contexto.packageName, null)
    val suave = MaterialTheme.colorScheme.onSurfaceVariant

    Cartao {
        Text("Despertador", style = MaterialTheme.typography.titleLarge)
        val proximo = Despertador.proximo(agora, cfg)
        Linha(
            if (cfg.ligado) "${cfg.hora}" else "Acordar com um empurrãozinho",
            when {
                !cfg.ligado -> "Para com luz ou ${app.ark365.manha.Manha.AGACHAMENTOS} agachamentos, e já acende o primeiro passo da Manhã."
                proximo == null -> "Escolhe pelo menos um dia."
                else -> "Toca ${Despertador.quando(proximo, agora)}."
            },
        ) { Switch(checked = cfg.ligado, onCheckedChange = { salvar(cfg.copy(ligado = it)) }) }
        if (!cfg.ligado) return@Cartao

        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DayOfWeek.entries.forEachIndexed { i, d ->
                FilterChip(selected = d in cfg.dias, onClick = { salvar(cfg.copy(dias = if (d in cfg.dias) cfg.dias - d else cfg.dias + d)) }, label = { Text(NOMES[i]) })
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { escolhendoHora = true }) { Text("Mudar a hora") }
            OutlinedButton(onClick = {
                runCatching {
                    escolherSom.launch(
                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, cfg.som?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)),
                    )
                }
            }) { Text("Mudar o som") }
            OutlinedButton(onClick = { Despertador.testar(contexto); testando = true }) { Text("Testar") }
        }
        if (testando) Text("Bloqueia a tela agora. Ele toca em 15 segundos.", color = MaterialTheme.colorScheme.primary)
        Text("Dá pra pedir mais 5 minutos ${Despertador.SONECAS} vezes, e sempre dá pra parar segurando o dedo.", style = MaterialTheme.typography.bodySmall, color = suave)

        if (!liberado.naHora) Falta("O Android não está deixando tocar na hora certa.", "Liberar alarmes") { abrir(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pacote)) }
        if (!liberado.avisos) Falta("Sem notificações, ele toca mas a tela não aparece.", "Liberar notificações") {
            abrir(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName))
        }
        if (!liberado.telaCheia) Falta("O Android não está deixando abrir por cima da tela bloqueada.", "Liberar tela cheia") { abrir(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pacote)) }
        if (!liberado.volume) Falta("O volume do alarme do celular está baixo.", "Abrir o volume") { abrir(Intent(Settings.ACTION_SOUND_SETTINGS)) }
        Text(
            "Em celulares Xiaomi, Redmi e Poco: nas informações do app, libera o Início automático, deixa a Bateria sem restrições e, em Outras permissões, libera Mostrar na tela de bloqueio e Abrir janelas em segundo plano.",
            style = MaterialTheme.typography.bodySmall, color = suave,
        )
        TextButton(onClick = { abrir(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pacote)) }) { Text("Abrir as informações do app") }
        Text("Se o celular reiniciar de madrugada, ele só volta a valer depois que você desbloquear a tela uma vez.", style = MaterialTheme.typography.bodySmall, color = suave)
    }

    if (escolhendoHora) {
        val estado = rememberTimePickerState(cfg.hora.hour, cfg.hora.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { escolhendoHora = false },
            title = { Text("Hora de acordar") },
            text = { TimePicker(estado) },
            confirmButton = { TextButton(onClick = { salvar(cfg.copy(hora = LocalTime.of(estado.hour, estado.minute))); escolhendoHora = false }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { escolhendoHora = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Falta(texto: String, botao: String, onClick: () -> Unit) {
    Text(texto, color = MaterialTheme.colorScheme.error)
    OutlinedButton(onClick = onClick) { Text(botao) }
}
