package app.ark365.progresso

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ark365.ArkApplication
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.dataValida
import app.ark365.ui.Pagina
import app.ark365.ui.hojeAoVoltar
import app.ark365.ui.porExtenso
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** A aba Progresso: Relatórios, Metas e Memórias. */
@Composable
fun TelaProgresso(ajustes: Ajustes, onAbrirDia: (LocalDate) -> Unit) {
    val app = LocalContext.current.applicationContext as ArkApplication
    val vm: ProgressoViewModel = viewModel { ProgressoViewModel(app.repositorio) }
    var aba by rememberSaveable { mutableIntStateOf(0) }
    val relatorio by vm.relatorio.collectAsStateWithLifecycle()
    val periodo by vm.periodo.collectAsStateWithLifecycle()
    val metas by vm.metas.collectAsStateWithLifecycle()
    val cartas by vm.cartas.collectAsStateWithLifecycle()
    val revisoes by vm.revisoes.collectAsStateWithLifecycle()
    val dias by vm.dias.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = aba) {
            listOf("Relatórios", "Metas", "Memórias").forEachIndexed { i, nome -> Tab(selected = aba == i, onClick = { aba = i }, text = { Text(nome) }) }
        }
        val d = dias ?: return@Column
        Pagina {
            when (aba) {
                0 -> relatorio?.let { Relatorios(it, ajustes, periodo) { p -> vm.periodo.value = p } }
                1 -> TelaMetas(metas, ajustes, d, vm)
                else -> TelaMemorias(ajustes, d, cartas, revisoes, vm, onAbrirDia)
            }
        }
    }
}

/**
 * Avisos que aparecem sozinhos ao abrir o app: uma carta que chegou ou um marco alcançado
 * (Dia 7, 30, 50...). Um de cada vez, a carta primeiro.
 */
@Composable
fun AvisosDoDia(ajustes: Ajustes) {
    val repositorio = (LocalContext.current.applicationContext as ArkApplication).repositorio
    val cartas by remember { repositorio.documento(Documentos.CARTAS).map { Documentos.ler(it, Carta.serializer()) } }.collectAsStateWithLifecycle(null)
    val dias by repositorio.todosOsDias.collectAsStateWithLifecycle(null)
    var dispensados by remember { mutableStateOf(emptySet<String>()) }
    val hoje = hojeAoVoltar()
    val todas = cartas ?: return
    val todosDias = dias ?: return

    val carta = Cartas.chegou(todas, hoje)?.takeIf { it.id !in dispensados }
    if (carta != null) {
        val escrita = dataValida(carta.escrita)
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Uma carta chegou") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("De você, pra você. Escrita em ${escrita?.porExtenso() ?: carta.escrita}" + (escrita?.let { ", no dia ${ajustes.diaNumero(it)} do desafio." } ?: "."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(carta.texto, style = MaterialTheme.typography.bodyLarge)
                }
            },
            confirmButton = {
                Button(onClick = {
                    dispensados = dispensados + carta.id
                    repositorio.guardarDocumento(Documentos.CARTAS, Documentos.escrever(todas.map { if (it.id == carta.id) it.copy(aberta = hoje.toString()) else it }, Carta.serializer()))
                }) { Text("Guardar carta") }
            },
        )
        return
    }

    val novos = Marcos.novos(ajustes.inicio, hoje, ajustes.vistos).filter { "m$it" !in dispensados }
    if (novos.isNotEmpty()) DialogoDoMarco(novos.max(), ajustes, todosDias) {
        dispensados = dispensados + novos.map { "m$it" }
        repositorio.marcarVistos(ajustes.vistos + novos)
    }
}
