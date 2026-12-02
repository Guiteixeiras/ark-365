package app.ark365.ajustes

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ark365.ArkApplication
import app.ark365.backup.ImportarBackup
import app.ark365.dados.modelo.Ajustes
import app.ark365.lembretes.ConfigLembretes
import app.ark365.lembretes.Lembretes
import app.ark365.ui.Cartao
import app.ark365.ui.Pagina
import app.ark365.ui.porExtenso
import java.time.LocalTime

@Composable
fun TelaAjustes(ajustes: Ajustes, diasRegistrados: Int) {
    val app = LocalContext.current.applicationContext as ArkApplication
    val repositorio = app.repositorio
    Pagina {
        Cartao {
            Text("Seu desafio", style = MaterialTheme.typography.titleLarge)
            Text("Dia 1: ${ajustes.inicio.porExtenso()}")
            Text("Último dia: ${ajustes.fim.porExtenso()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$diasRegistrados ${if (diasRegistrados == 1) "dia registrado" else "dias registrados"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Cartao {
            Text("Na aba Hoje", style = MaterialTheme.typography.titleLarge)
            Linha("Mostrar o bichinho", "Escondido, ele para de contar, e volta igual quando você mostrar de novo.") {
                Switch(checked = "bichinho" !in ajustes.ocultos, onCheckedChange = { mostrar ->
                    repositorio.salvarOcultos(if (mostrar) ajustes.ocultos - "bichinho" else ajustes.ocultos + "bichinho")
                })
            }
            Linha("Jejum intermitente", "Cronômetro com aviso quando acaba.") {
                Switch(checked = "jejum" !in ajustes.ocultos, onCheckedChange = { mostrar ->
                    repositorio.salvarOcultos(if (mostrar) ajustes.ocultos - "jejum" else ajustes.ocultos + "jejum")
                })
            }
            Linha("Copos de água por dia", "Meta: ${ajustes.metaAgua}") {
                FilledTonalIconButton(onClick = { repositorio.salvarMetaAgua(ajustes.metaAgua - 1) }, enabled = ajustes.metaAgua > 1) { Text("−") }
                Spacer(Modifier.width(4.dp))
                FilledTonalIconButton(onClick = { repositorio.salvarMetaAgua(ajustes.metaAgua + 1) }, enabled = ajustes.metaAgua < 30) { Text("+") }
            }
        }

        CartaoLembretes()

        Cartao {
            Text("Backup", style = MaterialTheme.typography.titleLarge)
            Text(
                "Traz os dias do app atual. Dias com a mesma data são trocados pelos do backup; o resto continua.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ImportarBackup()
        }
        Cartao {
            Text("Privacidade", style = MaterialTheme.typography.titleLarge)
            Text(
                "Este app não tem permissão de internet: o Android não deixa ele se conectar a nada. " +
                    "Seus dados ficam só neste celular e não vão pro backup do Google.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Linha(titulo: String, sub: String? = null, controle: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        controle()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartaoLembretes() {
    val contexto = LocalContext.current
    var cfg by remember { mutableStateOf(Lembretes.config(contexto)) }
    var liberadas by remember { mutableStateOf(Lembretes.notificacoesLiberadas(contexto)) }
    var escolhendoHora by remember { mutableStateOf(false) }
    // voltou das configurações do celular: confere de novo
    LifecycleResumeEffect(Unit) {
        liberadas = Lembretes.notificacoesLiberadas(contexto)
        onPauseOrDispose { }
    }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { liberadas = it }
    fun salvar(c: ConfigLembretes) {
        cfg = c
        Lembretes.salvar(contexto, c)
        if ((c.diaLigado || c.aguaLigada) && !liberadas && Build.VERSION.SDK_INT >= 33) pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Cartao {
        Text("Lembretes", style = MaterialTheme.typography.titleLarge)
        Linha("Lembrete do dia", "Às ${cfg.hora}, se o dia ainda não tiver nota") {
            Switch(checked = cfg.diaLigado, onCheckedChange = { salvar(cfg.copy(diaLigado = it)) })
        }
        if (cfg.diaLigado) OutlinedButton(onClick = { escolhendoHora = true }) { Text("Mudar a hora (${cfg.hora})") }
        Linha("Água", "Às 11h, 15h e 18h, se você estiver atrasado na meta") {
            Switch(checked = cfg.aguaLigada, onCheckedChange = { salvar(cfg.copy(aguaLigada = it)) })
        }
        if ((cfg.diaLigado || cfg.aguaLigada) && !liberadas) {
            Text("As notificações estão bloqueadas pra este app.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = {
                contexto.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName))
            }) { Text("Liberar notificações") }
        }
        Text(
            "Em celulares Xiaomi, Redmi e Poco: nas informações do app, libera o Início automático e deixa a Bateria sem restrições, senão o lembrete pode não tocar.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = {
            contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null)))
        }) { Text("Abrir as informações do app") }
    }

    if (escolhendoHora) {
        val estado = rememberTimePickerState(cfg.hora.hour, cfg.hora.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { escolhendoHora = false },
            title = { Text("Hora do lembrete") },
            text = { TimePicker(estado) },
            confirmButton = { TextButton(onClick = { salvar(cfg.copy(hora = LocalTime.of(estado.hour, estado.minute))); escolhendoHora = false }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { escolhendoHora = false }) { Text("Cancelar") } },
        )
    }
}
