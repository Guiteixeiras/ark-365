package app.ark365.progresso

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.ui.CampoSalvo
import app.ark365.ui.Cartao
import app.ark365.ui.porExtenso
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Metas de longo prazo: o que você quer construir, por que, e os passos. */
@Composable
fun TelaMetas(metas: List<Meta>, ajustes: Ajustes, dias: Map<LocalDate, Dia>, vm: ProgressoViewModel) {
    val nova = rememberTextFieldState()
    var verConcluidas by rememberSaveable { mutableStateOf(false) }
    val ativas = metas.filter { !it.concluida }
    val concluidas = metas.filter { it.concluida }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Cartao {
            Text("Metas de longo prazo", style = MaterialTheme.typography.titleLarge)
            Text(
                "O que você quer construir, por que, e os passos. Ligue uma meta a um hábito e os relatórios avisam quando ela está ficando pra trás.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(state = nova, modifier = Modifier.weight(1f), placeholder = { Text("Ex.: correr 5 km sem parar") }, lineLimits = TextFieldLineLimits.SingleLine)
                Button(onClick = {
                    val t = nova.text.toString().trim()
                    if (t.isNotEmpty()) { vm.salvarMetas(metas + Meta(Documentos.novoId(), t)); nova.clearText() }
                }) { Text("Criar") }
            }
        }
        if (ativas.isEmpty()) Text("Nenhuma meta ainda. Pode ser algo grande, tipo um objetivo pro ano.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        ativas.forEach { m -> key(m.id) { CartaoMeta(m, ajustes, dias, metas, vm) } }
        if (concluidas.isNotEmpty()) {
            TextButton(onClick = { verConcluidas = !verConcluidas }) { Text(if (verConcluidas) "Esconder concluídas" else "Concluídas (${concluidas.size})") }
            if (verConcluidas) concluidas.forEach { m -> key(m.id) { CartaoMeta(m, ajustes, dias, metas, vm) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartaoMeta(m: Meta, ajustes: Ajustes, dias: Map<LocalDate, Dia>, todas: List<Meta>, vm: ProgressoViewModel) {
    var aberta by rememberSaveable(m.id) { mutableStateOf(false) }
    var escolhendoPrazo by remember { mutableStateOf(false) }
    var escolhendoHabito by remember { mutableStateOf(false) }
    var apagar by remember { mutableStateOf(false) }
    val novoPasso = rememberTextFieldState()
    val feitos = m.passos.count { it.feito }
    val hoje = LocalDate.now()
    val faltam = m.prazo?.let { (it.toEpochDay() - hoje.toEpochDay()).toInt() }
    // o hábito ligado nos últimos 30 dias do desafio
    val habito = m.habito.takeIf { it.isNotEmpty() && it in ajustes.habitos }?.let { h ->
        val ds = (0 until 30).map { hoje.minusDays(it.toLong()) }.filter { it >= ajustes.inicio && it <= ajustes.fim }
        "$h em ${ds.count { dias[it]?.habitos?.get(h) == true }} dos últimos ${ds.size} dias"
    }

    OutlinedCard(onClick = { aberta = !aberta }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(m.titulo.ifBlank { "Meta sem nome" }, style = MaterialTheme.typography.titleMedium, textDecoration = if (m.concluida) TextDecoration.LineThrough else null)
            val linha = listOfNotNull(
                faltam?.let { if (it > 0) "faltam $it dias" else if (it == 0) "é hoje" else "passou ${-it} dias" },
                if (m.passos.isNotEmpty()) "$feitos de ${m.passos.size} passos" else null,
                habito,
            )
            if (linha.isNotEmpty()) Text(linha.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (m.passos.isNotEmpty()) LinearProgressIndicator(progress = { feitos / m.passos.size.toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp), drawStopIndicator = {}, gapSize = 0.dp)

            if (aberta) {
                CampoSalvo(m.titulo, { t -> vm.mudarMeta(m.id) { it.copy(titulo = t) } }, rotulo = "Nome da meta")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { escolhendoPrazo = true }) { Text(m.prazo?.let { "Prazo: ${it.porExtenso()}" } ?: "Pôr prazo") }
                    Box {
                        OutlinedButton(onClick = { escolhendoHabito = true }) { Text(m.habito.ifEmpty { "Ligar a um hábito" }) }
                        DropdownMenu(expanded = escolhendoHabito, onDismissRequest = { escolhendoHabito = false }) {
                            DropdownMenuItem(text = { Text("Nenhum") }, onClick = { vm.mudarMeta(m.id) { it.copy(habito = "") }; escolhendoHabito = false })
                            ajustes.habitos.forEach { h -> DropdownMenuItem(text = { Text(h) }, onClick = { vm.mudarMeta(m.id) { it.copy(habito = h) }; escolhendoHabito = false }) }
                        }
                    }
                }

                Text("Passos", style = MaterialTheme.typography.titleSmall)
                m.passos.forEachIndexed { i, p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = p.feito, onCheckedChange = { f -> vm.mudarMeta(m.id) { it.copy(passos = it.passos.mapIndexed { j, x -> if (j == i) x.copy(feito = f) else x }) } })
                        Text(p.texto, Modifier.weight(1f), textDecoration = if (p.feito) TextDecoration.LineThrough else null)
                        TextButton(onClick = { vm.mudarMeta(m.id) { it.copy(passos = it.passos.filterIndexed { j, _ -> j != i }) } }) { Text("×") }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(state = novoPasso, modifier = Modifier.weight(1f), placeholder = { Text("Novo passo") }, lineLimits = TextFieldLineLimits.SingleLine)
                    FilledTonalButton(onClick = {
                        val t = novoPasso.text.toString().trim()
                        if (t.isNotEmpty()) { vm.mudarMeta(m.id) { it.copy(passos = it.passos + Passo(t)) }; novoPasso.clearText() }
                    }) { Text("+") }
                }

                CampoSalvo(m.porque, { t -> vm.mudarMeta(m.id) { it.copy(porque = t) } }, rotulo = "Por quê", dica = "Por que isso importa pra você", linhas = 2)
                CampoSalvo(m.anotacoes, { t -> vm.mudarMeta(m.id) { it.copy(anotacoes = t) } }, rotulo = "Anotações", dica = "Ideias, o que tentar, o que aprendeu", linhas = 2)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (m.concluida) OutlinedButton(onClick = { vm.mudarMeta(m.id) { it.copy(concluida = false) } }) { Text("Reabrir") }
                    else Button(onClick = { vm.mudarMeta(m.id) { it.copy(concluida = true) } }) { Text("Concluir meta") }
                    TextButton(onClick = { apagar = true }) { Text("Excluir") }
                }
            }
        }
    }

    if (escolhendoPrazo) {
        val estado = rememberDatePickerState(initialSelectedDateMillis = (m.prazo ?: LocalDate.now().plusMonths(1)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { escolhendoPrazo = false },
            confirmButton = {
                TextButton(onClick = {
                    val d = estado.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    vm.mudarMeta(m.id) { it.copy(prazoTexto = d?.toString().orEmpty()) }
                    escolhendoPrazo = false
                }) { Text("Escolher") }
            },
            dismissButton = {
                TextButton(onClick = { vm.mudarMeta(m.id) { it.copy(prazoTexto = "") }; escolhendoPrazo = false }) { Text("Sem prazo") }
            },
        ) { DatePicker(estado) }
    }
    if (apagar) AlertDialog(
        onDismissRequest = { apagar = false },
        title = { Text("Excluir esta meta?") },
        text = { Text("Os passos e as anotações dela somem.") },
        confirmButton = { Button(onClick = { vm.salvarMetas(todas.filter { it.id != m.id }); apagar = false }) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { apagar = false }) { Text("Cancelar") } },
    )
}
