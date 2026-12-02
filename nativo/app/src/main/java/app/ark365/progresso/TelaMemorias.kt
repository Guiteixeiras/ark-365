package app.ark365.progresso

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.ark365.ArkApplication
import app.ark365.dados.Fotos
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.NOTAS
import app.ark365.dados.modelo.dataValida
import app.ark365.diario.Miniatura
import app.ark365.progresso.Analise.Companion.um
import app.ark365.ui.Cartao
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Memórias: revisão da semana, marcos, dias marcantes, cartas pro futuro e a galeria. */
@Composable
fun TelaMemorias(ajustes: Ajustes, dias: Map<LocalDate, Dia>, cartas: List<Carta>, revisoes: List<Revisao>, vm: ProgressoViewModel, onAbrirDia: (LocalDate) -> Unit) {
    val hoje = remember { LocalDate.now() }
    var marcoAberto by rememberSaveable { mutableStateOf<Int?>(null) }
    val n = ajustes.diaNumero(hoje)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CartaoRevisao(ajustes, dias, revisoes, sempre = true, onSalvar = vm::salvarRevisoes)

        Cartao {
            Text("Marcos do desafio", style = MaterialTheme.typography.titleLarge)
            Text("Cada marco traz um resumo de como você chegou até ali.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MARCOS.forEach { m ->
                    val chegou = m <= n
                    Surface(
                        onClick = { if (chegou) marcoAberto = m }, enabled = chegou, shape = RoundedCornerShape(12.dp),
                        color = if (chegou) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text("Dia $m", style = MaterialTheme.typography.titleSmall)
                            Text(if (chegou) "ver resumo" else "faltam ${m - n} dias", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        val marcantes = dias.filterValues { it.marcante }.keys.sortedDescending()
        Cartao {
            Text("Dias marcantes", style = MaterialTheme.typography.titleLarge)
            if (marcantes.isEmpty()) Text("Nenhum ainda. Em \"Escrever o dia\", toca em Marcar como dia marcante.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            marcantes.forEach { d -> LinhaDoDia(d, dias.getValue(d), "Dia ${ajustes.diaNumero(d)}") { onAbrirDia(d) } }
        }

        CartaoCartas(ajustes, cartas, vm)
        Galeria(dias, onAbrirDia)
    }

    marcoAberto?.let { m -> DialogoDoMarco(m, ajustes, dias) { marcoAberto = null } }
}

@Composable
private fun LinhaDoDia(d: LocalDate, dia: Dia, rotulo: String, onAbrir: () -> Unit) {
    val cores = LocalCoresArk.current
    val frase = listOf(dia.melhorMomento, dia.boas.firstOrNull()?.texto.orEmpty(), dia.anotacao).firstOrNull { it.isNotBlank() }
    Row(Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 4.dp).size(14.dp).background(cores.notas[dia.nota.coerceIn(0, 5)], RoundedCornerShape(4.dp)))
        Column {
            Text("${d.porExtenso()} · $rotulo", style = MaterialTheme.typography.labelLarge)
            Text(frase ?: if (dia.nota > 0) "Nota: ${NOTAS[dia.nota]}" else "Dia registrado", maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** O resumo de um marco (também aparece sozinho quando ele é alcançado). */
@Composable
fun DialogoDoMarco(m: Int, ajustes: Ajustes, dias: Map<LocalDate, Dia>, onFechar: () -> Unit) {
    val linhas = remember(m, dias) { Analise.resumoDoMarco(m, ajustes, dias, LocalDate.now()) }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Dia $m!") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (m == 365) "Você completou o desafio inteiro. Olha o caminho:" else "Olha como foram esses $m dias:")
                linhas.forEach { Text("• $it") }
                if (ajustes.porque.isNotBlank()) Text("Seu porquê: “${ajustes.porque}”", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (m < 365) Text("Faltam ${365 - m} dias.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(onClick = onFechar) { Text("Bora continuar") } },
    )
}

/**
 * A revisão da semana: aparece no domingo (pra semana que acaba) e na segunda e terça
 * (pra semana que passou). Com [sempre], também mostra as revisões já feitas.
 */
@Composable
fun CartaoRevisao(ajustes: Ajustes, dias: Map<LocalDate, Dia>, revisoes: List<Revisao>, sempre: Boolean, onSalvar: (List<Revisao>) -> Unit) {
    val hoje = remember { LocalDate.now() }
    val pendente = Revisoes.pendente(hoje, ajustes.inicio, revisoes)
    var aberta by rememberSaveable { mutableStateOf<String?>(null) }
    if (pendente == null && !sempre) return

    Cartao {
        Text("Revisão da semana", style = MaterialTheme.typography.titleLarge)
        if (pendente != null) {
            Text("${intervalo(pendente)} · 3 perguntas, uns 2 minutos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { aberta = pendente.toString() }, modifier = Modifier.fillMaxWidth()) { Text("Fazer agora") }
        }
        if (sempre) {
            val lista = revisoes.sortedByDescending { it.semana }
            if (lista.isEmpty()) Text("Aos domingos aparece aqui (e na aba Hoje) o convite pra revisão.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            lista.forEach { r ->
                Column(Modifier.fillMaxWidth().clickable { aberta = r.semana }.padding(vertical = 6.dp)) {
                    Text(dataValida(r.semana)?.let(::intervalo) ?: r.semana, style = MaterialTheme.typography.labelLarge)
                    listOf("Melhor", "Travou", "Foco").forEachIndexed { i, nome ->
                        r.respostas.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { Text("$nome: $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            if (pendente == null) {
                val esta = hoje.minusDays(hoje.dayOfWeek.value - 1L).let { if (it < ajustes.inicio) ajustes.inicio else it }
                TextButton(onClick = { aberta = esta.toString() }) { Text("Fazer a desta semana") }
            }
        }
    }

    aberta?.let { s ->
        val semana = dataValida(s) ?: return@let
        DialogoRevisao(semana, ajustes, dias, revisoes.firstOrNull { it.semana == s }, onFechar = { aberta = null }) { respostas ->
            onSalvar(revisoes.filter { it.semana != s } + Revisao(s, hoje.toString(), respostas))
            aberta = null
        }
    }
}

private fun intervalo(segunda: LocalDate): String {
    val c = { d: LocalDate -> d.porExtenso().substringBeforeLast(" de ") }
    return "${c(segunda)} a ${c(segunda.plusDays(6))}"
}

@Composable
private fun DialogoRevisao(semana: LocalDate, ajustes: Ajustes, dias: Map<LocalDate, Dia>, feita: Revisao?, onFechar: () -> Unit, onSalvar: (List<String>) -> Unit) {
    val hoje = LocalDate.now()
    val ds = (0L..6L).map { semana.plusDays(it) }.filter { it >= ajustes.inicio && it <= hoje }
    val a = remember(semana, dias) { Analise(ds, dias, ajustes) }
    val treino = app.ark365.treino.RegrasTreino.habitoDeTreino(ajustes.habitos)
    val respostas = remember(semana) { List(3) { i -> TextFieldState(feita?.respostas?.getOrNull(i).orEmpty()) } }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Revisão da semana") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(intervalo(semana), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${a.registrados.size}/${ds.size} dias registrados · nota média ${if (a.comNota.isEmpty()) "–" else um(a.media)}" +
                    (a.habitos.firstOrNull { it.nome == treino }?.let { " · ${it.feitos} dias de ${it.nome.lowercase()}" } ?: "") +
                    " · ${ds.count { dias[it]?.treino != null }} treinos", style = MaterialTheme.typography.bodySmall)
                ds.mapNotNull { dias[it]?.melhorMomento?.takeIf { m -> m.isNotBlank() } }.take(3).takeIf { it.isNotEmpty() }?.let {
                    Text("Melhores momentos: ${it.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
                }
                a.boas.firstOrNull()?.let { Text("Mais repetiu de bom: ${it.texto}", style = MaterialTheme.typography.bodySmall) }
                a.ruins.firstOrNull()?.let { Text("Mais pesou: ${it.texto}", style = MaterialTheme.typography.bodySmall) }
                Revisoes.PERGUNTAS.forEachIndexed { i, p ->
                    OutlinedTextField(state = respostas[i], label = { Text(p) }, modifier = Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2))
                }
            }
        },
        confirmButton = { Button(onClick = { onSalvar(respostas.map { it.text.toString().trim() }) }) { Text("Concluir revisão") } },
        dismissButton = { TextButton(onClick = onFechar) { Text("Depois") } },
    )
}

private enum class Quando { SURPRESA, FIM, DATA }

/** Cartas pro futuro: escrita agora, lacrada, e aparece sozinha quando chegar a hora. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartaoCartas(ajustes: Ajustes, cartas: List<Carta>, vm: ProgressoViewModel) {
    val hoje = remember { LocalDate.now() }
    var escrevendo by rememberSaveable { mutableStateOf(false) }
    var quando by rememberSaveable { mutableStateOf(Quando.SURPRESA) }
    var data by rememberSaveable { mutableStateOf<String?>(null) }
    var escolhendoData by remember { mutableStateOf(false) }
    var lendo by remember { mutableStateOf<Carta?>(null) }
    val texto = rememberTextFieldState()
    val lacradas = cartas.filter { it.aberta.isEmpty() }
    val abertas = cartas.filter { it.aberta.isNotEmpty() }.sortedByDescending { it.aberta }

    Cartao {
        Text("Cartas pro futuro", style = MaterialTheme.typography.titleLarge)
        Text("Escreve pro você de daqui a uns meses. A carta fica lacrada e aparece sozinha quando chegar a hora.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        lacradas.forEach { c ->
            Text("Carta lacrada · escrita em ${dataValida(c.escrita)?.porExtenso() ?: c.escrita}. " + if (c.surpresa) "Abre sem aviso." else "Abre em ${dataValida(c.abre)?.porExtenso() ?: c.abre}.", style = MaterialTheme.typography.bodyMedium)
        }
        abertas.forEach { c ->
            TextButton(onClick = { lendo = c }) { Text("Carta de ${dataValida(c.escrita)?.porExtenso() ?: c.escrita} · aberta em ${dataValida(c.aberta)?.porExtenso() ?: c.aberta}") }
        }
        if (!escrevendo) OutlinedButton(onClick = { escrevendo = true }) { Text("Escrever uma carta") }
        else {
            OutlinedTextField(state = texto, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Oi, eu do futuro. Hoje eu tô...") }, lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4))
            Opcao(quando == Quando.SURPRESA, "Surpresa: abre num dia qualquer entre 3 e 12 meses, sem aviso.") { quando = Quando.SURPRESA }
            Opcao(quando == Quando.FIM, "No último dia do desafio (${ajustes.fim.porExtenso()}).") { quando = Quando.FIM }
            Opcao(quando == Quando.DATA, data?.let { "Em ${LocalDate.parse(it).porExtenso()}." } ?: "Numa data que eu escolher.") { quando = Quando.DATA; escolhendoData = true }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val t = texto.text.toString().trim()
                    val abre = when (quando) {
                        Quando.SURPRESA -> Cartas.dataSurpresa(hoje)
                        Quando.FIM -> ajustes.fim
                        Quando.DATA -> data?.let(LocalDate::parse)?.takeIf { it > hoje }
                    }
                    if (t.isNotEmpty() && abre != null) {
                        vm.salvarCartas(cartas + Carta(Documentos.novoId(), hoje.toString(), t, abre.toString(), surpresa = quando == Quando.SURPRESA))
                        texto.clearText()
                        escrevendo = false
                    }
                }) { Text("Lacrar carta") }
                TextButton(onClick = { escrevendo = false }) { Text("Cancelar") }
            }
        }
    }

    if (escolhendoData) {
        val estado = rememberDatePickerState(initialSelectedDateMillis = hoje.plusMonths(3).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { escolhendoData = false },
            confirmButton = {
                TextButton(onClick = {
                    data = estado.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }?.takeIf { it > hoje }?.toString()
                    escolhendoData = false
                }) { Text("Escolher") }
            },
            dismissButton = { TextButton(onClick = { escolhendoData = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }
    lendo?.let { c ->
        AlertDialog(
            onDismissRequest = { lendo = null },
            title = { Text("Carta de ${dataValida(c.escrita)?.porExtenso() ?: c.escrita}") },
            text = { Text(c.texto, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { Button(onClick = { lendo = null }) { Text("Fechar") } },
        )
    }
}

@Composable
private fun Opcao(marcada: Boolean, texto: String, onEscolher: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(marcada, onClick = onEscolher, role = Role.RadioButton), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = marcada, onClick = null)
        Text(texto, Modifier.padding(start = 8.dp))
    }
}

/** Todas as fotos do desafio, da mais nova pra mais antiga. */
@Composable
private fun Galeria(dias: Map<LocalDate, Dia>, onAbrirDia: (LocalDate) -> Unit) {
    val fotos = (LocalContext.current.applicationContext as ArkApplication).repositorio.fotos
    val todas = remember(dias) { dias.entries.sortedByDescending { it.key }.flatMap { (d, dia) -> dia.fotos.map { it to d } } }
    var aberta by remember { mutableStateOf<Pair<String, LocalDate>?>(null) }
    Cartao {
        Text("Galeria", style = MaterialTheme.typography.titleLarge)
        if (todas.isEmpty()) {
            Text("As fotos que você colocar nos dias aparecem aqui.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Cartao
        }
        Text("${todas.size} ${if (todas.size == 1) "foto" else "fotos"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BoxWithConstraints {
            val lado = (maxWidth - 16.dp) / 3
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                todas.forEach { (id, d) -> Miniatura(id, fotos, Modifier.size(lado).clickable { aberta = id to d }) }
            }
        }
    }
    aberta?.let { (id, d) -> FotoDaGaleria(id, d, fotos, onVerDia = { aberta = null; onAbrirDia(d) }, onFechar = { aberta = null }) }
}

@Composable
private fun FotoDaGaleria(id: String, data: LocalDate, fotos: Fotos, onVerDia: () -> Unit, onFechar: () -> Unit) {
    val imagem by produceState<ImageBitmap?>(null, id) { value = withContext(Dispatchers.IO) { fotos.grande(id, 1600)?.asImageBitmap() } }
    Dialog(onDismissRequest = onFechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                imagem?.let { Image(it, contentDescription = "Foto de ${data.porExtenso()}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
            }
            Text(data.porExtenso(), color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onVerDia, modifier = Modifier.weight(1f)) { Text("Ver o dia") }
                OutlinedButton(onClick = onFechar, modifier = Modifier.weight(1f)) { Text("Fechar", color = Color.White) }
            }
        }
    }
}
