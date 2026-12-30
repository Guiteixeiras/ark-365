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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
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
import app.ark365.MainActivity
import app.ark365.Trava
import app.ark365.backup.CartaoBackupAutomatico
import app.ark365.backup.ImportarBackup
import app.ark365.backup.SalvarBackup
import app.ark365.dados.modelo.Ajustes
import app.ark365.animo.Animo
import app.ark365.despertador.CartaoDespertador
import app.ark365.lembretes.ConfigLembretes
import app.ark365.lembretes.Lembretes
import app.ark365.manha.Manha
import app.ark365.ui.CampoSalvo
import app.ark365.ui.Cartao
import app.ark365.ui.Pagina
import app.ark365.ui.porExtenso
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@Composable
fun TelaAjustes(ajustes: Ajustes, diasRegistrados: Int) {
    val app = LocalContext.current.applicationContext as ArkApplication
    val repositorio = app.repositorio
    Pagina {
        SeuDesafio(ajustes, diasRegistrados)

        Cartao {
            Text("O que aparece", style = MaterialTheme.typography.titleLarge)
            Linha("Mostrar o bichinho", "Escondido, ele para de contar, e volta igual quando você mostrar de novo.") {
                Switch(checked = "bichinho" !in ajustes.ocultos, onCheckedChange = { mostrar ->
                    repositorio.salvarOcultos(if (mostrar) ajustes.ocultos - "bichinho" else ajustes.ocultos + "bichinho")
                })
            }
            Linha("Manhã", "Cinco passos curtos pra acordar, na aba Hoje, das ${Manha.COMECA}h ao meio-dia.") {
                Switch(checked = Manha.OCULTO !in ajustes.ocultos, onCheckedChange = { mostrar ->
                    repositorio.salvarOcultos(if (mostrar) ajustes.ocultos - Manha.OCULTO else ajustes.ocultos + Manha.OCULTO)
                })
            }
            Linha("Botão Me anima", "No alto das abas: um gás feito das suas coisas boas e uma coisa pequena pra fazer na hora.") {
                Switch(checked = Animo.OCULTO !in ajustes.ocultos, onCheckedChange = { mostrar ->
                    repositorio.salvarOcultos(if (mostrar) ajustes.ocultos - Animo.OCULTO else ajustes.ocultos + Animo.OCULTO)
                })
            }
            Linha("Jejum intermitente", "Cronômetro com aviso quando acaba.") {
                Switch(checked = "jejum" !in ajustes.ocultos, onCheckedChange = { mostrar ->
                    repositorio.salvarOcultos(if (mostrar) ajustes.ocultos - "jejum" else ajustes.ocultos + "jejum")
                })
            }
            Linha("Aba Treino", "Escondida, os treinos guardados continuam no backup.") {
                Switch(checked = "treino" !in ajustes.ocultos, onCheckedChange = { mostrar ->
                    repositorio.salvarOcultos(if (mostrar) ajustes.ocultos - "treino" else ajustes.ocultos + "treino")
                })
            }
            Linha("Copos de água por dia", "Meta: ${ajustes.metaAgua}") {
                FilledTonalIconButton(onClick = { repositorio.salvarMetaAgua(ajustes.metaAgua - 1) }, enabled = ajustes.metaAgua > 1) { Text("−") }
                Spacer(Modifier.width(4.dp))
                FilledTonalIconButton(onClick = { repositorio.salvarMetaAgua(ajustes.metaAgua + 1) }, enabled = ajustes.metaAgua < 30) { Text("+") }
            }
        }

        CartaoDespertador()

        CartaoLembretes()

        CartaoPrivacidade()

        Cartao {
            Text("Backup", style = MaterialTheme.typography.titleLarge)
            SalvarBackup()
            HorizontalDivider()
            CartaoBackupAutomatico()
            HorizontalDivider()
            Text("Importar", style = MaterialTheme.typography.titleMedium)
            Text(
                "Traz um backup deste app ou do app atual. Dias com a mesma data são trocados pelos do backup; o resto continua.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ImportarBackup()
        }
    }
}

/** Dia 1, o porquê e os hábitos de todo dia. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeuDesafio(ajustes: Ajustes, diasRegistrados: Int) {
    val repositorio = (LocalContext.current.applicationContext as ArkApplication).repositorio
    var escolhendoInicio by remember { mutableStateOf(false) }
    val novo = rememberTextFieldState()
    Cartao {
        Text("Seu desafio", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Dia 1: ${ajustes.inicio.porExtenso()}")
                Text("Último dia: ${ajustes.fim.porExtenso()} · $diasRegistrados ${if (diasRegistrados == 1) "dia registrado" else "dias registrados"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { escolhendoInicio = true }) { Text("Mudar") }
        }
        CampoSalvo(ajustes.porque, repositorio::salvarPorque, rotulo = "Meu porquê", dica = "O motivo forte que vai te fazer voltar nos dias sem vontade", linhas = 2)
        Text("Coisas pra marcar todo dia (a primeira vira o pontinho no ano)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ajustes.habitos.forEach { h ->
                InputChip(selected = false, onClick = {}, label = { Text(h) }, trailingIcon = {
                    Text("×", Modifier.clickable { if (ajustes.habitos.size > 1) repositorio.salvarHabitos(ajustes.habitos - h) })
                })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(state = novo, modifier = Modifier.weight(1f), placeholder = { Text("Ex.: Ler, Beber 2L de água") }, lineLimits = TextFieldLineLimits.SingleLine)
            FilledTonalButton(onClick = {
                val h = novo.text.toString().trim()
                if (h.isNotEmpty() && h !in ajustes.habitos) repositorio.salvarHabitos(ajustes.habitos + h)
                novo.clearText()
            }) { Text("Adicionar") }
        }
    }
    if (escolhendoInicio) {
        val hoje = LocalDate.now()
        val ate = hoje.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = ajustes.inicio.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= ate },
        )
        DatePickerDialog(
            onDismissRequest = { escolhendoInicio = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let { repositorio.salvarInicio(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    escolhendoInicio = false
                }) { Text("Escolher") }
            },
            dismissButton = { TextButton(onClick = { escolhendoInicio = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }
}

/** Trava com digital ou PIN, e o que o app faz (e não faz) com os dados. */
@Composable
private fun CartaoPrivacidade() {
    val contexto = LocalContext.current
    val atividade = LocalActivity.current as? MainActivity
    var ligada by remember { mutableStateOf(Trava.ligada(contexto)) }
    var aviso by remember { mutableStateOf<String?>(null) }
    Cartao {
        Text("Privacidade", style = MaterialTheme.typography.titleLarge)
        Linha("Pedir digital ou PIN pra abrir", "Tranca ao abrir e depois de 30 segundos fora. O conteúdo some dos apps recentes e não sai em print.") {
            Switch(checked = ligada, onCheckedChange = { sim ->
                if (sim && !Trava.podeTrancar(contexto)) {
                    aviso = "Seu celular está sem PIN ou senha. Cria um nas configurações do celular pra trava funcionar."
                    return@Switch
                }
                Trava.ligar(contexto, sim)
                ligada = sim
                aviso = null
                atividade?.aplicarSegredo()
            })
        }
        aviso?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Text(
            "Este app não tem permissão de internet: o Android não deixa ele se conectar a nada. " +
                "Seus dados ficam só neste celular e não vão pro backup do Google. O teclado é avisado pra não aprender o que você escreve.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun Linha(titulo: String, sub: String? = null, controle: @Composable () -> Unit) {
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
