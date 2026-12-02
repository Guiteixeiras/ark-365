package app.ark365.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ark365.backup.AppAntigo
import app.ark365.backup.ImportarBackup
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Primeira vez: escolhe o Dia 1 ou traz os dados do app antigo (a cópia que ele deixou, ou um backup). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaBoasVindas(onComecar: (LocalDate) -> Unit) {
    val cores = LocalCoresArk.current
    val hoje = remember { LocalDate.now() }
    var inicioDia by rememberSaveable { mutableStateOf(hoje.toEpochDay()) }
    val inicio = LocalDate.ofEpochDay(inicioDia)
    var escolhendo by remember { mutableStateOf(false) }
    val pastaDoApp = LocalContext.current.filesDir
    val copia = remember { AppAntigo.copia(pastaDoApp) }

    Column(
        Modifier.fillMaxSize().background(cores.faixa).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Ark 365", style = MaterialTheme.typography.displayMedium, color = Color.White)
        Text("Um quadradinho por dia. Pinta o ano.", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(24.dp))

        if (copia != null) {
            Text("Achei os dados do app antigo", color = Color.White, style = MaterialTheme.typography.titleSmall)
            Text(
                "Ele deixou uma cópia neste celular, de ${copia.dia.porExtenso()}. A cópia traz os dias, os treinos, as metas e as cartas, mas não as fotos. Pras fotos, importa também o backup que você salvou.",
                color = Color.White.copy(alpha = 0.85f),
            )
            ImportarBackup(naFaixa = true, texto = "Importar backup com fotos", copiaAntiga = copia)
            Spacer(Modifier.height(16.dp))
            Text("Ou começa do zero:", color = Color.White.copy(alpha = 0.85f))
        }

        Text("Dia 1 do seu desafio", color = Color.White, style = MaterialTheme.typography.titleSmall)
        OutlinedButton(
            onClick = { escolhendo = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
        ) { Text(if (inicio == hoje) "Hoje, ${inicio.porExtenso()}" else inicio.porExtenso()) }
        Button(
            onClick = { onComecar(inicio) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF16131F)),
        ) { Text("Começar meu desafio", style = MaterialTheme.typography.titleMedium) }

        if (copia == null) {
            Spacer(Modifier.height(8.dp))
            Text("Já usa o Ark 365? Traz o backup dele:", color = Color.White.copy(alpha = 0.85f))
            ImportarBackup(naFaixa = true, texto = "Já tenho um backup")
        }
    }

    if (escolhendo) {
        val ate = hoje.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = inicio.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= ate
            },
        )
        DatePickerDialog(
            onDismissRequest = { escolhendo = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let { inicioDia = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    escolhendo = false
                }) { Text("Escolher") }
            },
            dismissButton = { TextButton(onClick = { escolhendo = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }
}
