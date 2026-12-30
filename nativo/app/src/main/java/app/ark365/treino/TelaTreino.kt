package app.ark365.treino

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ark365.ArkApplication
import app.ark365.dados.modelo.Ajustes
import app.ark365.treino.RegrasTreino.Companion.numero
import app.ark365.ui.ACada
import app.ark365.ui.CampoSalvo
import app.ark365.ui.Cartao
import app.ark365.ui.hojeAoVoltar
import app.ark365.ui.Pagina
import app.ark365.ui.nomeDoDia
import app.ark365.ui.porExtenso
import java.time.LocalDate

/** A aba Treino: o treino do dia em cima; a semana, os recordes, o volume e as rotinas embaixo. */
@Composable
fun TelaTreino(ajustes: Ajustes) {
    val app = LocalContext.current.applicationContext as ArkApplication
    val hoje = hojeAoVoltar()
    val ultimo = minOf(hoje, ajustes.fim)
    val vm: TreinoViewModel = viewModel { TreinoViewModel(app.repositorio, maxOf(ultimo, ajustes.inicio)) }
    val estado by vm.estado.collectAsStateWithLifecycle()
    val descanso by vm.descanso.collectAsStateWithLifecycle()
    val concluido by vm.concluido.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val e = estado ?: return
    // virou o dia: vai pra hoje, a não ser que tenha um treino rodando
    LaunchedEffect(ultimo) { vm.acompanharHoje(maxOf(ultimo, ajustes.inicio), podeIr = e.treino?.emAndamento != true) }

    // tela acesa durante o treino e o descanso
    val view = LocalView.current
    val acesa = e.treino?.emAndamento == true || descanso != null
    DisposableEffect(acesa) {
        view.keepScreenOn = acesa
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize()) {
        Pagina {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedIconButton(onClick = { vm.irPara(e.data.minusDays(1)) }, enabled = e.data > ajustes.inicio) { Text("‹", style = MaterialTheme.typography.titleLarge) }
                Column(Modifier.weight(1f)) {
                    Text(if (e.data == hoje) "Treino de hoje" else nomeDoDia(e.data), style = MaterialTheme.typography.headlineSmall)
                    Text("${e.data.porExtenso()} · Dia ${ajustes.diaNumero(e.data)} de 365", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedIconButton(onClick = { vm.irPara(e.data.plusDays(1)) }, enabled = e.data < ultimo) { Text("›", style = MaterialTheme.typography.titleLarge) }
            }

            val habito = RegrasTreino.habitoDeTreino(ajustes.habitos)
            if (e.treino == null) Comecar(e, hoje, vm, habito)
            else key(e.data) {
                EditorDoTreino(e, e.treino, ajustes, vm) { nome -> Toast.makeText(contexto, "Recorde no $nome!", Toast.LENGTH_SHORT).show() }
            }

            Semana(e, hoje)
            Recordes(e)
            Cartao {
                Text("Volume por semana", style = MaterialTheme.typography.titleLarge)
                Text("Carga × repetições (sem aquecimento), últimas 8 semanas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                GraficoVolume(remember(e.regras, hoje) { e.regras.volumes(hoje) })
            }
            Rotinas(e, vm)
            if (descanso != null) Box(Modifier.height(120.dp)) // espaço pra barra do descanso não cobrir nada
        }
        descanso?.let { d ->
            BarraDescanso(d, onAjustar = vm::ajustarDescanso, onParar = vm::pararDescanso, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }

    concluido?.let { (t, r) ->
        AlertDialog(
            onDismissRequest = vm::fecharResumo,
            title = { Text("Treino concluído") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(t.nome, style = MaterialTheme.typography.titleMedium)
                    if (t.inicio > 0) Text("Duração: ${duracao(t.fim - t.inicio)}")
                    Text("${t.exercicios.count { it.nome.isNotBlank() }} exercícios, ${r.seriesFeitas} séries feitas")
                    if (r.volume > 0) Text("Volume: ${if (r.volume >= 1000) "${numero(r.volume / 1000)} toneladas" else "${r.volume.toInt()} kg"}")
                    if (r.recordes.isNotEmpty()) {
                        Text("Recordes:", style = MaterialTheme.typography.titleSmall)
                        r.recordes.forEach { Text("• $it") }
                    }
                }
            },
            confirmButton = { Button(onClick = vm::fecharResumo) { Text("Fechar") } },
        )
    }
}

/** Sem treino no dia: começa por uma rotina, repete o último ou monta na hora. */
@Composable
private fun Comecar(e: EstadoTreino, hoje: LocalDate, vm: TreinoViewModel, habito: String?) {
    Cartao {
        Text(if (e.data == hoje) "Bora treinar? Escolhe como começar." else "Nenhum treino registrado nesse dia.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        e.rotinas.forEach { r ->
            Button(onClick = { vm.comecarDaRotina(e, r, habito) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth()) {
                    Text(r.nome, style = MaterialTheme.typography.titleSmall)
                    Text(r.exercicios.take(3).joinToString(", ") { it.nome } + if (r.exercicios.size > 3) "…" else "", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        e.anterior?.let { (d, t) ->
            OutlinedButton(onClick = { vm.repetirUltimo(e, habito) }, modifier = Modifier.fillMaxWidth()) {
                Text("Repetir o último: ${t.nome} (${d.porExtenso().substringBeforeLast(" de ")})")
            }
        }
        OutlinedButton(onClick = { vm.comecar(e, listOf(ExercicioFeito()), "Treino", habito) }, modifier = Modifier.fillMaxWidth()) { Text("Treino livre") }
    }
}

@Composable
private fun EditorDoTreino(e: EstadoTreino, t: Treino, ajustes: Ajustes, vm: TreinoViewModel, onRecorde: (String) -> Unit) {
    val contexto = LocalContext.current
    val resumo = remember(e, t) { e.regras.resumo(t, e.data) } // olha o histórico todo: só refaz quando algo muda
    val nomes = remember(e.rotinas, e.regras) { e.regras.nomesConhecidos(e.rotinas) }
    var confirmarApagar by rememberSaveable { mutableStateOf(false) }

    Cartao {
        CampoSalvo(t.nome, { n -> vm.mudar(e.data) { it.copy(nome = n) } }, rotulo = "Nome do treino")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when {
                t.emAndamento -> Cronometro(t.inicio)
                t.inicio > 0 && t.fim > 0 -> Text("Duração ${duracao(t.fim - t.inicio)}", style = MaterialTheme.typography.titleSmall)
            }
            Text("${resumo.seriesFeitas} séries feitas", style = MaterialTheme.typography.titleSmall)
            if (resumo.volume > 0) Text(if (resumo.volume >= 1000) "${numero(resumo.volume / 1000)} t de volume" else "${resumo.volume.toInt()} kg de volume", style = MaterialTheme.typography.titleSmall)
        }
        EscolherDescanso(ajustes.descanso, vm::salvarDescansoPadrao)
    }

    t.exercicios.forEachIndexed { xi, x ->
        CartaoExercicio(e, xi, x, t.exercicios.size, nomes, vm, ajustes.descanso, onRecorde)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { vm.mudar(e.data) { it.copy(exercicios = it.exercicios + ExercicioFeito()) } }, modifier = Modifier.fillMaxWidth()) { Text("+ Exercício") }
        if (t.emAndamento) Button(
            onClick = { vm.finalizar(e) }, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
        ) { Text("Finalizar treino") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                vm.salvarComoRotina(e)?.let { Toast.makeText(contexto, "Rotina \"$it\" salva", Toast.LENGTH_SHORT).show() }
            }, modifier = Modifier.weight(1f)) { Text("Salvar como rotina") }
            OutlinedButton(onClick = { confirmarApagar = true }, modifier = Modifier.weight(1f)) { Text("Apagar treino") }
        }
    }

    Cartao {
        Text("Como foi o treino", style = MaterialTheme.typography.titleMedium)
        CampoSalvo(t.nota, { n -> vm.mudar(e.data) { it.copy(nota = n) } }, dica = "Energia, dor, o que mudar na próxima", linhas = 3)
    }

    if (confirmarApagar) AlertDialog(
        onDismissRequest = { confirmarApagar = false },
        title = { Text("Apagar o treino deste dia?") },
        text = { Text("As séries anotadas somem. O resto do dia continua.") },
        confirmButton = { Button(onClick = { vm.apagar(e.data); confirmarApagar = false }) { Text("Apagar") } },
        dismissButton = { TextButton(onClick = { confirmarApagar = false }) { Text("Cancelar") } },
    )
}

/** Separado do resto da tela, que não precisa se refazer a cada segundo. */
@Composable
private fun Cronometro(inicio: Long) {
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    ACada(1000, inicio) { agora = System.currentTimeMillis() }
    Text("Em andamento ${relogio((agora - inicio) / 1000)}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun EscolherDescanso(segundos: Int, onEscolher: (Int) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Descanso entre séries", Modifier.weight(1f))
        Box {
            OutlinedButton(onClick = { aberto = true }) { Text(relogio(segundos.toLong())) }
            DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
                listOf(30, 45, 60, 90, 120, 150, 180, 240).forEach { s -> DropdownMenuItem(text = { Text(relogio(s.toLong())) }, onClick = { onEscolher(s); aberto = false }) }
            }
        }
    }
}

/** Séries por grupo muscular: esta semana e a passada. */
@Composable
private fun Semana(e: EstadoTreino, hoje: LocalDate) {
    val seg = RegrasTreino.segundaDe(hoje)
    val esta = e.regras.semana(seg)
    val passada = e.regras.semana(seg.minusWeeks(1))
    val grupos = GRUPOS.filter { (esta.porGrupo[it] ?: 0) + (passada.porGrupo[it] ?: 0) > 0 }
    val maior = maxOf(1, grupos.maxOfOrNull { maxOf(esta.porGrupo[it] ?: 0, passada.porGrupo[it] ?: 0) } ?: 1)
    Cartao {
        Text("Esta semana", style = MaterialTheme.typography.titleLarge)
        Text(
            "${esta.treinos} ${if (esta.treinos == 1) "treino" else "treinos"} desde segunda (semana passada: ${passada.treinos}).",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        if (grupos.isEmpty()) Text("Nenhum treino nas últimas duas semanas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        grupos.forEach { g ->
            val n = esta.porGrupo[g] ?: 0
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(g, Modifier.width(96.dp), style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { n / maior.toFloat() }, modifier = Modifier.weight(1f).height(10.dp), drawStopIndicator = {}, gapSize = 0.dp)
                Text("$n / ${passada.porGrupo[g] ?: 0}", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (grupos.isNotEmpty()) Text("Séries nesta semana / na passada.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** O quadro de recordes; tocar num exercício mostra a evolução da carga e as últimas vezes. */
@Composable
private fun Recordes(e: EstadoTreino) {
    val lista = remember(e.regras) { e.regras.recordes() }
    var escolhido by rememberSaveable { mutableStateOf<String?>(null) }
    val atual = lista.firstOrNull { it.nome == escolhido } ?: lista.firstOrNull()
    Cartao {
        Text("Seus recordes", style = MaterialTheme.typography.titleLarge)
        if (lista.isEmpty()) {
            Text("Os exercícios com carga aparecem aqui depois do primeiro treino.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Cartao
        }
        if (atual != null) {
            val pontos = atual.sessoes.map { s -> s.series.maxOf { it.kg!! } }
            Text(atual.nome, style = MaterialTheme.typography.titleMedium)
            if (pontos.size >= 2) {
                GraficoLinha(pontos)
                Text("Carga máxima de ${numero(pontos.first())} pra ${numero(pontos.last())} kg.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else Text("Registra mais treinos pra ver a linha.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            atual.sessoes.takeLast(6).asReversed().forEach { s ->
                Text("${s.data.porExtenso().substringBeforeLast(" de ")}: ${s.series.joinToString(", ") { RegrasTreino.textoDaSerie(it) }}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Column(Modifier.padding(top = 8.dp)) {
            lista.forEach { r ->
                Surface(
                    color = if (r == atual) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().clickable { escolhido = r.nome },
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(r.nome, Modifier.weight(1f))
                        Text("${numero(r.melhor.kg!!)} kg × ${numero(r.melhor.reps!!)}", style = MaterialTheme.typography.bodySmall)
                        Text("  1RM ${numero(r.umRm)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Rotinas(e: EstadoTreino, vm: TreinoViewModel) {
    var editando by remember { mutableStateOf<Rotina?>(null) }
    Cartao {
        Text("Rotinas", style = MaterialTheme.typography.titleLarge)
        Text("Seus treinos prontos, com meta de séries e repetições.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        e.rotinas.forEach { r ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(r.nome, style = MaterialTheme.typography.titleMedium)
                    r.exercicios.forEach { m ->
                        Text(m.nome + if (e.regras.ehCardio(m.nome)) "" else " · ${m.series} × ${numero(m.repsMin)}${if (m.repsMax != m.repsMin) "–${numero(m.repsMax)}" else ""}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row {
                        TextButton(onClick = { editando = r }) { Text("Editar") }
                        TextButton(onClick = { vm.apagarRotina(e, r.id) }) { Text("Apagar") }
                    }
                }
            }
        }
        OutlinedButton(onClick = { editando = Rotina(TreinoViewModel.novoId(), "", listOf(MetaExercicio(""))) }) { Text("+ Nova rotina") }
    }
    editando?.let { r -> EditorDeRotina(r, onSalvar = { vm.salvarRotina(e, it); editando = null }, onCancelar = { editando = null }) }
}
