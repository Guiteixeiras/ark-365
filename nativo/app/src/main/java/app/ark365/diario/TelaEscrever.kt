package app.ark365.diario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ark365.ArkApplication
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.Item
import app.ark365.dados.modelo.MOTIVOS_BONS
import app.ark365.dados.modelo.MOTIVOS_RUINS
import app.ark365.dados.modelo.PERGUNTAS
import app.ark365.dados.modelo.SENTIMENTOS
import app.ark365.hoje.DiaViewModel
import app.ark365.ui.Cartao
import app.ark365.ui.CampoSalvo
import app.ark365.ui.Pagina
import app.ark365.ui.comVirgula
import app.ark365.ui.numeroDigitado
import java.time.LocalDate

private val TEXTO = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

/** Tudo que dá pra contar sobre um dia. Cada campo se salva sozinho. */
@Composable
fun TelaEscrever(data: LocalDate, ajustes: Ajustes) {
    val app = LocalContext.current.applicationContext as ArkApplication
    val vm: DiaViewModel = viewModel(key = "escrever-$data") { DiaViewModel(app.repositorio, data) }
    val carregado by vm.dia.collectAsStateWithLifecycle()
    val guardando by vm.guardandoFotos.collectAsStateWithLifecycle()
    val aviso by vm.aviso.collectAsStateWithLifecycle()
    val dia = carregado?.takeIf { it.data == data }?.dia ?: return
    val mudar: ((Dia) -> Dia) -> Unit = { f -> vm.alterar(data, f) }
    val resolver = LocalContext.current.contentResolver

    key(data) {
        Pagina {
            Cartao {
                Titulo("Como me senti")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SENTIMENTOS.forEach { (chave, nome) ->
                        FilterChip(
                            selected = chave in dia.sentimentos,
                            onClick = { mudar { d -> d.copy(sentimentos = if (chave in d.sentimentos) d.sentimentos - chave else d.sentimentos + chave) } },
                            label = { Text(nome) },
                        )
                    }
                }
            }

            Cartao {
                Titulo("Coisas boas")
                ListaDeItens(dia.boas, MOTIVOS_BONS, "Ex.: treino de perna completo", "O que te levou a fazer?") { f -> mudar { it.copy(boas = f(it.boas)) } }
            }
            Cartao {
                Titulo("Coisas ruins")
                ListaDeItens(dia.ruins, MOTIVOS_RUINS, "Ex.: fiquei até 3h no celular", "O que puxou pra isso?") { f -> mudar { it.copy(ruins = f(it.ruins)) } }
            }

            Cartao {
                Titulo("Melhor momento do dia")
                CampoSalvo(dia.melhorMomento, { t -> mudar { it.copy(melhorMomento = t) } }, dica = "Uma coisa que fez o dia valer", teclado = TEXTO)
            }

            Cartao { PerguntaDoDia(data, ajustes, dia, mudar) }

            Cartao {
                Titulo("Fotos")
                FotosDoDia(
                    dia.fotos, vm.fotos, guardando, aviso,
                    onAdicionar = { uris, temporario -> vm.adicionarFotos(data, resolver, uris, temporario) },
                    onRemover = { vm.removerFoto(data, it) },
                )
            }

            Cartao {
                Titulo("Peso")
                CampoSalvo(
                    dia.peso?.comVirgula().orEmpty(),
                    { t -> mudar { it.copy(peso = numeroDigitado(t, 20.0, 400.0)) } },
                    dica = "Opcional, em kg",
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }

            Cartao {
                Titulo("O que me ajudou")
                CampoSalvo(dia.ajudou, { t -> mudar { it.copy(ajudou = t) } }, dica = "Algo que fez diferença hoje", linhas = 2, teclado = TEXTO)
            }
            Cartao {
                Titulo("O que não curti")
                CampoSalvo(dia.naoCurti, { t -> mudar { it.copy(naoCurti = t) } }, dica = "Algo que não quero repetir", linhas = 2, teclado = TEXTO)
            }
            Cartao {
                Titulo("Anotação livre")
                CampoSalvo(dia.anotacao, { t -> mudar { it.copy(anotacao = t) } }, linhas = 4, teclado = TEXTO)
            }

            if (dia.marcante) FilledTonalButton(onClick = { mudar { it.copy(marcante = false) } }, modifier = Modifier.fillMaxWidth()) { Text("Dia marcante") }
            else OutlinedButton(onClick = { mudar { it.copy(marcante = true) } }, modifier = Modifier.fillMaxWidth()) { Text("Marcar como dia marcante") }
        }
    }
}

@Composable
private fun Titulo(texto: String) = Text(texto, style = MaterialTheme.typography.titleLarge)

/**
 * Coisas boas ou ruins. Cada uma pode ganhar um motivo (da lista) e um porquê (escrito):
 * é isso que os relatórios usam pra mostrar o que te move e o que te puxa pra baixo.
 */
@Composable
private fun ListaDeItens(
    itens: List<Item>,
    motivos: List<Pair<String, String>>,
    dica: String,
    dicaPorque: String,
    mudar: ((List<Item>) -> List<Item>) -> Unit,
) {
    var aberto by rememberSaveable { mutableIntStateOf(-1) }
    val novo = rememberTextFieldState()
    val adicionar = {
        val t = novo.text.toString().trim()
        if (t.isNotEmpty()) {
            mudar { it + Item(t) }
            aberto = itens.size
            novo.clearText()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itens.forEachIndexed { i, item ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { aberto = if (aberto == i) -1 else i }, modifier = Modifier.weight(1f)) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(item.texto, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            val sub = listOfNotNull(motivos.firstOrNull { it.first == item.motivo }?.second, item.porque.takeIf { it.isNotEmpty() }).joinToString(" · ")
                            Text(sub.ifEmpty { "Toca pra dizer o porquê" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { mudar { l -> l.filterIndexed { j, _ -> j != i } }; aberto = -1 }) { Text("×", style = MaterialTheme.typography.titleLarge) }
                }
                if (aberto == i) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        motivos.forEach { (chave, nome) ->
                            FilterChip(
                                selected = item.motivo == chave,
                                onClick = { mudar { l -> l.mapIndexed { j, x -> if (j == i) x.copy(motivo = if (x.motivo == chave) "" else chave) else x } } },
                                label = { Text(nome) },
                            )
                        }
                    }
                    key(i, item.texto) {
                        CampoSalvo(item.porque, { t -> mudar { l -> l.mapIndexed { j, x -> if (j == i && x.texto == item.texto) x.copy(porque = t) else x } } }, dica = dicaPorque, teclado = TEXTO)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                state = novo, modifier = Modifier.weight(1f),
                placeholder = { Text(dica, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                keyboardOptions = TEXTO.copy(imeAction = ImeAction.Done),
                onKeyboardAction = { adicionar() },
                lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
            )
            FilledTonalButton(onClick = adicionar) { Text("+") }
        }
    }
}

/** A pergunta muda a cada dia do desafio; dá pra trocar por outra. Ela só é guardada junto com a resposta. */
@Composable
private fun PerguntaDoDia(data: LocalDate, ajustes: Ajustes, dia: Dia, mudar: ((Dia) -> Dia) -> Unit) {
    val padrao = PERGUNTAS[Math.floorMod(ajustes.diaNumero(data) - 1, PERGUNTAS.size)]
    var pergunta by rememberSaveable(data) { mutableStateOf(dia.pergunta.ifEmpty { padrao }) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(pergunta, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = {
            val proxima = PERGUNTAS[(PERGUNTAS.indexOf(pergunta) + 1).mod(PERGUNTAS.size)]
            pergunta = proxima
            if (dia.resposta.isNotEmpty()) mudar { it.copy(pergunta = proxima) }
        }) { Text("↻", style = MaterialTheme.typography.titleLarge) }
    }
    CampoSalvo(dia.resposta, { t -> mudar { it.copy(resposta = t, pergunta = pergunta) } }, dica = "Responde do seu jeito", linhas = 2, teclado = TEXTO)
}
