package app.ark365.ano

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ark365.ArkApplication
import app.ark365.bichinho.BichinhoViewModel
import app.ark365.caminho.TelaCaminho
import app.ark365.dados.Repositorio
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.NOTAS
import app.ark365.ui.Cartao
import app.ark365.ui.hojeAoVoltar
import app.ark365.ui.nomeDoDia
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(FlowPreview::class)
class AnoViewModel(repositorio: Repositorio) : ViewModel() {
    val dias: StateFlow<Map<LocalDate, Dia>?> = repositorio.todosOsDias
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val termo = MutableStateFlow("")

    val achados: StateFlow<List<Achado>> = combine(dias, termo.debounce(250)) { d, t -> if (d == null) emptyList() else Ano.procurar(d, t) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

private val MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))
private val SEMANA = listOf("S", "T", "Q", "Q", "S", "S", "D")

/** O mesmo ano de dois jeitos: a trilha e os quadradinhos. A aba abre no último que a pessoa usou. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaAno(ajustes: Ajustes, bichinho: BichinhoViewModel, onAbrirDia: (LocalDate) -> Unit) {
    val app = LocalContext.current.applicationContext as ArkApplication
    val vm: AnoViewModel = viewModel { AnoViewModel(app.repositorio) }
    val dias by vm.dias.collectAsStateWithLifecycle()
    val pref = remember { app.getSharedPreferences("ano", Context.MODE_PRIVATE) }
    var trilha by rememberSaveable { mutableStateOf(pref.getBoolean("trilha", true)) }

    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            listOf("Caminho" to true, "Quadradinhos" to false).forEachIndexed { i, (nome, valor) ->
                SegmentedButton(
                    selected = trilha == valor, onClick = { trilha = valor; pref.edit { putBoolean("trilha", valor) } },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(nome) }
            }
        }
        val todos = dias ?: return@Column
        if (trilha) TelaCaminho(ajustes, todos, bichinho, onAbrirDia) else Quadradinhos(ajustes, todos, vm, onAbrirDia)
    }
}

/** O ano em quadradinhos, do mês atual pra trás, com a busca e o "neste dia" em cima. */
@Composable
private fun Quadradinhos(ajustes: Ajustes, todos: Map<LocalDate, Dia>, vm: AnoViewModel, onAbrirDia: (LocalDate) -> Unit) {
    val achados by vm.achados.collectAsStateWithLifecycle()
    val busca = rememberTextFieldState()
    LaunchedEffect(busca) { snapshotFlow { busca.text.toString() }.collect { vm.termo.value = it } }

    val hoje = hojeAoVoltar()
    val meses = remember(ajustes.inicio, ajustes.fim, hoje) { Ano.meses(ajustes.inicio, minOf(ajustes.fim, maxOf(hoje, ajustes.inicio))).reversed() }
    val buscando = busca.text.isNotBlank()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            OutlinedTextField(
                state = busca, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Busca em tudo que você escreveu", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                lineLimits = TextFieldLineLimits.SingleLine,
            )
        }
        if (buscando) {
            if (achados.isEmpty()) item { Text("Nada encontrado com essa busca.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(achados, key = { it.data.toString() }, contentType = { "achado" }) { a -> CartaoAchado(a, todos[a.data]?.nota ?: 0, ajustes) { onAbrirDia(a.data) } }
            return@LazyColumn
        }

        val lembrancas = Ano.nesteDia(todos.keys, hoje, ajustes.inicio)
        if (lembrancas.isNotEmpty()) item {
            Cartao {
                Text("Neste dia", style = MaterialTheme.typography.titleLarge)
                lembrancas.forEach { l -> Lembrete(l, todos.getValue(l.data)) { onAbrirDia(l.data) } }
            }
        }
        item { Legenda(ajustes.habitos.firstOrNull()) }
        items(meses, key = { it.toString() }, contentType = { "mes" }) { mes -> Mes(mes, todos, ajustes, hoje, onAbrirDia) }
    }
}

@Composable
private fun Mes(mes: YearMonth, dias: Map<LocalDate, Dia>, ajustes: Ajustes, hoje: LocalDate, onAbrirDia: (LocalDate) -> Unit) {
    val cores = LocalCoresArk.current
    val habito = ajustes.habitos.firstOrNull()
    val fundo = MaterialTheme.colorScheme.background
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(mes.format(MES).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SEMANA.forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        remember(mes) { Ano.casas(mes).chunked(7) }.forEach { semana ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                semana.forEach { data ->
                    val dentro = data != null && data >= ajustes.inicio && data <= ajustes.fim
                    val dia = data?.let { dias[it] }
                    val passou = data != null && data <= hoje
                    val forma = RoundedCornerShape(5.dp)
                    var m = Modifier.weight(1f).aspectRatio(1f)
                    if (dentro) {
                        val cor = when {
                            !passou -> Color.Transparent
                            dia == null -> cores.notas[0]
                            dia.nota > 0 -> cores.notas[dia.nota]
                            else -> cores.notas[3].copy(alpha = 0.55f) // tem registro, mas sem nota
                        }
                        m = m.clip(forma).background(cor, forma)
                        if (!passou) m = m.border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma)
                        if (data == hoje) m = m.border(BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface), forma)
                        if (passou) m = m.clickable { onAbrirDia(data) }
                        m = m.semantics { contentDescription = data.porExtenso() + (dia?.nota?.takeIf { it > 0 }?.let { ", " + NOTAS[it] } ?: "") }
                    }
                    Box(m, contentAlignment = Alignment.Center) {
                        if (dentro && habito != null && dia?.habitos?.get(habito) == true) Box(Modifier.size(7.dp).background(fundo, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun Legenda(habito: String?) {
    val cores = LocalCoresArk.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..5).forEach { n -> ItemLegenda(cores.notas[n], NOTAS[n]) }
        ItemLegenda(cores.notas[0], "Sem registro")
    }
    if (habito != null) Text(
        "O pontinho é dia de ${habito.lowercase()}. Toca num dia pra ver ou registrar.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun ItemLegenda(cor: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(12.dp).background(cor, RoundedCornerShape(3.dp)))
        Text(texto, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Lembrete(l: Lembranca, dia: Dia, onAbrir: () -> Unit) {
    val cores = LocalCoresArk.current
    val frase = listOf(dia.melhorMomento, dia.boas.firstOrNull()?.texto.orEmpty(), dia.anotacao).firstOrNull { it.isNotBlank() }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onAbrir).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 4.dp).size(14.dp).background(cores.notas[dia.nota.coerceIn(0, 5)], RoundedCornerShape(4.dp)))
        Column {
            Text("${l.rotulo} · ${l.data.porExtenso()}", style = MaterialTheme.typography.labelLarge)
            Text(frase ?: if (dia.nota > 0) "Nota: ${NOTAS[dia.nota]}" else "Dia registrado", maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CartaoAchado(a: Achado, nota: Int, ajustes: Ajustes, onAbrir: () -> Unit) {
    val cores = LocalCoresArk.current
    OutlinedCard(onClick = onAbrir, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(12.dp).background(cores.notas[nota.coerceIn(0, 5)], RoundedCornerShape(3.dp)))
                Text("${nomeDoDia(a.data)}, ${a.data.porExtenso()} · Dia ${ajustes.diaNumero(a.data)}", style = MaterialTheme.typography.labelLarge)
            }
            Text(buildAnnotatedString {
                append(a.trecho.substring(0, a.inicio))
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))) {
                    append(a.trecho.substring(a.inicio, a.fim))
                }
                append(a.trecho.substring(a.fim))
            })
        }
    }
}
