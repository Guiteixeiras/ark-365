package app.ark365.treino

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ark365.treino.RegrasTreino.Companion.numero
import app.ark365.treino.RegrasTreino.Companion.textoDaSerie
import app.ark365.ui.CampoSalvo
import app.ark365.ui.estadoSalvo
import app.ark365.ui.numeroDigitado
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk

/** Um exercício do treino: nome, grupo, a última vez, a sugestão de carga e a tabela de séries. */
@Composable
fun CartaoExercicio(
    e: EstadoTreino,
    xi: Int,
    x: ExercicioFeito,
    total: Int,
    nomes: List<String>,
    vm: TreinoViewModel,
    descanso: Int,
    onRecorde: (String) -> Unit,
) {
    val d = e.data
    val temNome = x.nome.isNotBlank()
    val cardio = temNome && e.regras.ehCardio(x.nome)
    val ultima = if (temNome) e.regras.ultimaVez(x.nome, d) else null
    val melhorAntes = if (temNome && !cardio) e.regras.melhorAntes(x.nome, d) else 0.0
    val sugestao = if (temNome) e.regras.sugestao(x.nome, d, e.rotinaDoTreino) else null
    val meta = e.rotinaDoTreino?.exercicios?.firstOrNull { normalizar(it.nome) == normalizar(x.nome) }
    val info = e.info[normalizar(x.nome)] ?: InfoExercicio()
    var comNota by rememberSaveable(xi) { mutableStateOf(false) }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                key(d, xi, x.nome) {
                    NomeDoExercicio(x.nome, nomes, Modifier.weight(1f)) { novo ->
                        vm.mudarExercicio(d, xi) { ex ->
                            val trocado = ex.copy(nome = novo)
                            // exercício novo com uma série vazia: já traz as séries da última vez
                            if (ex.series.size == 1 && ex.series[0].vazia && novo.isNotBlank()) trocado.copy(series = vm.seriesDaUltimaVez(e, novo, 1)) else trocado
                        }
                    }
                }
                TextButton(onClick = { vm.mudar(d) { t -> t.copy(exercicios = t.exercicios.trocar(xi, xi - 1)) } }, enabled = xi > 0) { Text("↑") }
                TextButton(onClick = { vm.mudar(d) { t -> t.copy(exercicios = t.exercicios.trocar(xi, xi + 1)) } }, enabled = xi < total - 1) { Text("↓") }
                TextButton(onClick = { vm.mudar(d) { t -> t.copy(exercicios = t.exercicios.filterIndexed { i, _ -> i != xi }) } }) { Text("×") }
            }

            if (temNome) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                EscolherGrupo(e.regras.grupo(x.nome)) { g -> vm.salvarInfo(e, x.nome) { it.copy(grupo = g) } }
                if (meta != null && !cardio) Text("Meta ${meta.series} × ${numero(meta.repsMin)}${if (meta.repsMax != meta.repsMin) "–${numero(meta.repsMax)}" else ""}", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { comNota = !comNota }) { Text(if (info.nota.isEmpty()) "+ nota" else "nota") }
            }
            if (ultima != null) Text(
                "Última vez (${ultima.data.porExtenso().substringBeforeLast(" de ")}): ${resumoDasSeries(ultima.series)}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (comNota) key(x.nome) {
                CampoSalvo(info.nota, { t -> vm.salvarInfo(e, x.nome) { it.copy(nota = t) } }, dica = "Ex.: banco no 3º furo, pegada fechada", linhas = 2)
            } else if (info.nota.isNotEmpty()) Text(info.nota, style = MaterialTheme.typography.bodySmall)

            if (sugestao != null) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(sugestao.texto, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = {
                        vm.mudarExercicio(d, xi) { ex -> ex.copy(series = ex.series.map { if (!it.feita && it.tipo != "a") it.copy(kg = sugestao.kg) else it }) }
                    }) { Text("Usar ${numero(sugestao.kg)} kg") }
                }
            }

            // a tabela: tipo, anterior, carga (ou minutos), reps (ou km), feito
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Cabeca("Série", 40); Cabeca("Anterior", 70); Cabeca(if (cardio) "min" else "kg", 64); Cabeca(if (cardio) "km" else "Reps", 56); Cabeca("Feito", 44)
            }
            var recordeAte = melhorAntes
            x.series.forEachIndexed { si, s ->
                var recorde = false
                if (s.feita && s.valida && melhorAntes > 0) {
                    val v = RegrasTreino.umRm(s)
                    if (v > recordeAte + 1e-9) { recorde = true; recordeAte = v }
                }
                val numeroDaSerie = si + 1 - x.series.take(si).count { it.tipo == "a" }
                key(d, xi, si) {
                    LinhaSerie(
                        s, numeroDaSerie, ultima?.series?.getOrNull(si), cardio, recorde,
                        onMudar = { f -> vm.mudarSerie(d, xi, si, f) },
                        onFeita = { feita -> vm.marcarFeita(e, xi, si, feita, descanso)?.let(onRecorde) },
                        onRemover = {
                            vm.mudarExercicio(d, xi) { ex -> ex.copy(series = ex.series.filterIndexed { i, _ -> i != si }.ifEmpty { listOf(Serie()) }) }
                        },
                    )
                }
            }
            OutlinedButton(onClick = {
                vm.mudarExercicio(d, xi) { ex ->
                    val ultimaSerie = ex.series.lastOrNull()
                    ex.copy(series = ex.series + (ultimaSerie?.copy(feita = false, tipo = if (ultimaSerie.tipo == "a") "" else ultimaSerie.tipo) ?: Serie()))
                }
            }) { Text("+ Série") }
        }
    }
}

@Composable
private fun Cabeca(texto: String, largura: Int) =
    Text(texto, Modifier.width(largura.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)

@Composable
private fun LinhaSerie(
    s: Serie,
    numero: Int,
    anterior: Serie?,
    cardio: Boolean,
    recorde: Boolean,
    onMudar: ((Serie) -> Serie) -> Unit,
    onFeita: (Boolean) -> Unit,
    onRemover: () -> Unit,
) {
    val cores = LocalCoresArk.current
    val fundo = when {
        recorde -> cores.notas[4].copy(alpha = 0.35f)
        s.feita -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surface
    }
    Surface(color = fundo, shape = RoundedCornerShape(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            // toque troca o tipo: normal, aquecimento, drop set, até a falha
            val tipo = TIPOS.indexOfFirst { it.first == s.tipo }.coerceAtLeast(0)
            TextButton(
                onClick = { onMudar { it.copy(tipo = TIPOS[(tipo + 1) % TIPOS.size].first) } },
                modifier = Modifier.width(40.dp).semantics { contentDescription = "Tipo da série: ${TIPOS[tipo].second}" },
            ) { Text(if (s.tipo.isEmpty()) "$numero" else s.tipo.uppercase(), fontWeight = FontWeight.Bold) }
            val textoAnterior = anterior?.let(::textoDaSerie).orEmpty()
            TextButton(
                onClick = { anterior?.let { p -> onMudar { it.copy(kg = p.kg, reps = p.reps, minutos = p.minutos, km = p.km) } } },
                enabled = textoAnterior.isNotEmpty(), modifier = Modifier.width(70.dp),
            ) { Text(textoAnterior.ifEmpty { "–" }, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
            if (cardio) {
                CampoNumero(s.minutos, "Minutos", 64) { v -> onMudar { it.copy(minutos = v) } }
                CampoNumero(s.km, "Quilômetros", 56) { v -> onMudar { it.copy(km = v) } }
            } else {
                CampoNumero(s.kg, "Carga em kg", 64) { v -> onMudar { it.copy(kg = v) } }
                CampoNumero(s.reps, "Repetições", 56) { v -> onMudar { it.copy(reps = v) } }
            }
            Checkbox(checked = s.feita, onCheckedChange = onFeita, modifier = Modifier.size(44.dp))
            TextButton(onClick = onRemover, modifier = Modifier.width(36.dp)) { Text("×") }
        }
    }
}

/** Campo pequeno de número da tabela; se salva sozinho como os outros. */
@Composable
private fun CampoNumero(valor: Double?, rotulo: String, largura: Int, onMudar: (Double?) -> Unit) {
    val texto = valor?.let(::numero).orEmpty()
    val estado = estadoSalvo(texto) { t -> onMudar(numeroDigitado(t, 0.0, 1000.0)) }
    var focado by remember { mutableStateOf(false) }
    // o valor mudou por fora ("Anterior", sugestão de carga, série copiada): mostra o novo
    LaunchedEffect(texto) {
        if (!focado && numeroDigitado(estado.text.toString(), 0.0, 1000.0) != valor) estado.setTextAndPlaceCursorAtEnd(texto)
    }
    val cor = MaterialTheme.colorScheme.onSurface
    BasicTextField(
        state = estado,
        modifier = Modifier.width(largura.dp).height(40.dp).onFocusChanged { focado = it.isFocused }
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .semantics { contentDescription = rotulo },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = cor, textAlign = TextAlign.Center),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorator = { campo -> Box(Modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) { campo() } },
    )
}

/** Nome do exercício com sugestões dos que o app já conhece. */
@Composable
private fun NomeDoExercicio(nome: String, nomes: List<String>, modifier: Modifier, onSalvar: (String) -> Unit) {
    val estado = estadoSalvo(nome, onSalvar)
    var focado by remember { mutableStateOf(false) }
    Column(modifier) {
        OutlinedTextField(
            state = estado, modifier = Modifier.fillMaxWidth().onFocusChanged { focado = it.isFocused },
            placeholder = { Text("Exercício") }, lineLimits = TextFieldLineLimits.SingleLine,
        )
        val texto = estado.text.toString().trim()
        val opcoes = if (focado && texto.isNotEmpty()) nomes.filter { it.contains(texto, ignoreCase = true) && !it.equals(texto, ignoreCase = true) }.take(4) else emptyList()
        if (opcoes.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            opcoes.forEach { o -> AssistChip(onClick = { estado.setTextAndPlaceCursorAtEnd(o); onSalvar(o) }, label = { Text(o) }) }
        }
    }
}

@Composable
private fun EscolherGrupo(grupo: String, onEscolher: (String) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { aberto = true }, modifier = Modifier.height(36.dp)) { Text(grupo, style = MaterialTheme.typography.bodySmall) }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            GRUPOS.forEach { g -> DropdownMenuItem(text = { Text(g) }, onClick = { onEscolher(g); aberto = false }) }
        }
    }
}

/** "3 séries · melhor 60 kg × 8" (ou o texto das séries, no cardio). */
fun resumoDasSeries(series: List<Serie>): String {
    val validas = series.filter { it.valida }
    if (validas.isEmpty()) return series.map(::textoDaSerie).filter { it.isNotEmpty() }.joinToString(", ")
    val m = validas.reduce { a, s -> if (s.kg!! > a.kg!! || (s.kg == a.kg && s.reps!! > a.reps!!)) s else a }
    return "${validas.size} ${if (validas.size == 1) "série" else "séries"} · melhor ${numero(m.kg!!)} kg × ${numero(m.reps!!)}"
}

private fun <T> List<T>.trocar(i: Int, j: Int): List<T> {
    if (j !in indices || i !in indices) return this
    return toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
}
