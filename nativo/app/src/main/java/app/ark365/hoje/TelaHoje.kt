package app.ark365.hoje

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ark365.ArkApplication
import app.ark365.bichinho.AdotarBichinho
import app.ark365.bichinho.BichinhoViewModel
import app.ark365.bichinho.CartaoAgua
import app.ark365.bichinho.CartaoBichinho
import app.ark365.dados.modelo.Ajustes
import app.ark365.jejum.CartaoJejum
import app.ark365.manha.CartaoManha
import app.ark365.manha.Manha
import app.ark365.manha.ManhaFechada
import app.ark365.manha.ManhaViewModel
import app.ark365.manha.Passo
import app.ark365.manha.SituacaoDaManha
import app.ark365.manha.comCoposDeManha
import app.ark365.manha.comPasso
import app.ark365.manha.passos
import app.ark365.progresso.CartaoRevisao
import app.ark365.progresso.Documentos
import app.ark365.progresso.Revisao
import kotlinx.coroutines.flow.map
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.NOTAS
import app.ark365.ui.Cartao
import app.ark365.ui.Pagina
import app.ark365.ui.agoraAoVoltar
import app.ark365.ui.comVirgula
import app.ark365.ui.nomeDoDia
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk
import java.time.LocalDate

/** O essencial do dia: nota, hábitos e sono. O resto fica em "Escrever o dia". */
@Composable
fun TelaHoje(ajustes: Ajustes, inicial: LocalDate? = null, bichinho: BichinhoViewModel? = null, onEscrever: (LocalDate) -> Unit) {
    val agora = agoraAoVoltar()
    val hoje = agora.toLocalDate()
    if (hoje < ajustes.inicio) {
        Pagina {
            Cartao {
                Text("Seu desafio começa ${ajustes.inicio.porExtenso()}", style = MaterialTheme.typography.titleLarge)
                Text("Dá pra mudar o Dia 1 nos ajustes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }
    val ultimo = minOf(hoje, ajustes.fim)
    val app = LocalContext.current.applicationContext as ArkApplication
    val vm: DiaViewModel = viewModel { DiaViewModel(app.repositorio, inicial?.coerceIn(ajustes.inicio, ultimo) ?: ultimo) }
    val data by vm.data.collectAsStateWithLifecycle()
    val carregado by vm.dia.collectAsStateWithLifecycle()
    val dia = carregado?.takeIf { it.data == data }?.dia
    var pulos by remember { mutableIntStateOf(0) } // o bichinho pula quando você cuida dele
    if (inicial == null) LaunchedEffect(ultimo) { vm.acompanharHoje(ultimo) }

    // a Manhã só existe na aba Hoje, no dia de hoje e até o meio-dia
    val manha: ManhaViewModel = viewModel { ManhaViewModel(app) }
    val situacao by manha.situacao.collectAsStateWithLifecycle()
    LaunchedEffect(agora) { manha.conferir() }
    val temManha = bichinho != null && data == hoje && Manha.OCULTO !in ajustes.ocultos && Manha.ehManha(agora.hour)

    Pagina {
        NavegadorDeDias(data, ajustes, podeVoltar = data > ajustes.inicio, podeAvancar = data < ultimo, onIr = vm::irPara)
        if (dia == null) return@Pagina
        if (bichinho != null && data == ultimo) Topo(ajustes, dia, bichinho, pulos, manha.takeIf { temManha }, situacao, hoje) { p, feito -> vm.alterar(data) { it.comPasso(p, feito) } }
        if (data == ultimo) RevisaoPendente(ajustes)

        Cartao {
            Text("Como foi o dia?", style = MaterialTheme.typography.titleLarge)
            SeletorDeNota(dia.nota) { n -> vm.alterar(data) { it.copy(nota = if (it.nota == n) 0 else n) }; if (dia.nota != n) pulos++ }
        }

        if (ajustes.habitos.isNotEmpty()) Cartao {
            Text(if (data == hoje) "Fiz hoje" else "Fiz neste dia", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ajustes.habitos.forEach { h ->
                    val feito = dia.habitos[h] == true
                    FilterChip(selected = feito, onClick = {
                        vm.alterar(data) { d -> d.copy(habitos = d.habitos + (h to !(d.habitos[h] == true))) }
                    }, label = { Text(h) })
                }
            }
        }

        CartaoAgua(dia.copos, ajustes.metaAgua) { n ->
            vm.alterar(data) { if (temManha) it.comCoposDeManha(n) else it.comCopos(n) }
            if (n > dia.copos) pulos++
        }

        if (data == ultimo && ("jejum" !in ajustes.ocultos || ajustes.jejum != null)) CartaoJejum(ajustes) { pulos++ }

        Cartao { Sono(dia.sono) { s -> vm.alterar(data) { it.copy(sono = s) } } }

        Cartao {
            Text("Escrever o dia", style = MaterialTheme.typography.titleLarge)
            Text(resumo(dia), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { onEscrever(data) }, modifier = Modifier.fillMaxWidth()) { Text(if (temEscrita(dia)) "Continuar escrevendo" else "Escrever") }
        }
    }
}

/** O alto da aba Hoje: de manhã, os cinco passos; no resto do dia, o bichinho. */
@Composable
private fun Topo(
    ajustes: Ajustes, dia: Dia, bichinho: BichinhoViewModel, pulos: Int,
    manha: ManhaViewModel?, situacao: SituacaoDaManha, hoje: LocalDate, onPasso: (Passo, Boolean) -> Unit,
) {
    val vista by bichinho.vista.collectAsStateWithLifecycle()
    val imagem by bichinho.imagem.collectAsStateWithLifecycle()
    val v = vista ?: return
    val aberta = manha != null && situacao.fechadaEm != hoje
    if (manha != null && aberta) {
        val acesas by manha.acesas.collectAsStateWithLifecycle()
        val repositorio = (LocalContext.current.applicationContext as ArkApplication).repositorio
        CartaoManha(ajustes, dia, v, imagem, manha, situacao, acesas, onPasso, repositorio::salvarPorque, onFechar = { manha.fechar(hoje) })
    }
    // com a Manhã aberta, o bichinho já está nela
    if (!aberta || v.pet == null) when {
        v.oculto -> Unit
        v.pet == null -> AdotarBichinho(ajustes, bichinho)
        else -> CartaoBichinho(v, imagem, pulos, bichinho)
    }
    if (manha != null && !aberta) ManhaFechada(dia.passos.size, onAbrir = manha::abrir)
}

/** Domingo, segunda e terça: o convite pra revisão da semana aparece aqui também. */
@Composable
private fun RevisaoPendente(ajustes: Ajustes) {
    val repositorio = (LocalContext.current.applicationContext as ArkApplication).repositorio
    val revisoes by remember { repositorio.documento(Documentos.REVISOES).map { Documentos.ler(it, Revisao.serializer()) } }.collectAsStateWithLifecycle(null)
    val dias by repositorio.todosOsDias.collectAsStateWithLifecycle(null)
    val r = revisoes ?: return
    val d = dias ?: return
    CartaoRevisao(ajustes, d, r, sempre = false) { repositorio.guardarDocumento(Documentos.REVISOES, Documentos.escrever(it, Revisao.serializer())) }
}

@Composable
private fun NavegadorDeDias(data: LocalDate, ajustes: Ajustes, podeVoltar: Boolean, podeAvancar: Boolean, onIr: (LocalDate) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedIconButton(onClick = { onIr(data.minusDays(1)) }, enabled = podeVoltar) { Text("‹", style = MaterialTheme.typography.titleLarge) }
        Column(Modifier.weight(1f)) {
            Text(nomeDoDia(data), style = MaterialTheme.typography.headlineSmall)
            Text("${data.porExtenso()} · Dia ${ajustes.diaNumero(data)} de 365", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedIconButton(onClick = { onIr(data.plusDays(1)) }, enabled = podeAvancar) { Text("›", style = MaterialTheme.typography.titleLarge) }
    }
}

/** Os cinco quadradinhos, com a cor que o dia vai ter no ano. Tocar de novo tira a nota. */
@Composable
private fun SeletorDeNota(nota: Int, onEscolher: (Int) -> Unit) {
    val cores = LocalCoresArk.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (n in 1..5) {
            val escolhida = nota == n
            Surface(
                onClick = { onEscolher(n) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton; selected = escolhida; contentDescription = NOTAS[n] },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(if (escolhida) 2.dp else 1.dp, if (escolhida) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(24.dp).background(cores.notas[n], RoundedCornerShape(7.dp)))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        NOTAS[n], style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1,
                        fontWeight = if (escolhida) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

/** Horas de sono de meia em meia hora, sem abrir o teclado. */
@Composable
private fun Sono(sono: Double?, onMudar: (Double?) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Sono", style = MaterialTheme.typography.titleLarge)
            Text(if (sono == null) "Quantas horas você dormiu?" else "${sono.comVirgula()} horas", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalIconButton(onClick = { onMudar(sono?.let { if (it <= 0.5) null else it - 0.5 }) }, enabled = sono != null) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.width(4.dp))
        FilledTonalIconButton(onClick = { onMudar(if (sono == null) 7.0 else minOf(24.0, sono + 0.5)) }) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

private fun temEscrita(d: Dia) = d.boas.isNotEmpty() || d.ruins.isNotEmpty() || d.sentimentos.isNotEmpty() || d.fotos.isNotEmpty() ||
    d.anotacao.isNotEmpty() || d.melhorMomento.isNotEmpty() || d.resposta.isNotEmpty() || d.ajudou.isNotEmpty() ||
    d.naoCurti.isNotEmpty() || d.peso != null || d.marcante

private fun resumo(d: Dia): String {
    val partes = buildList {
        if (d.sentimentos.isNotEmpty()) add(if (d.sentimentos.size == 1) "1 sentimento" else "${d.sentimentos.size} sentimentos")
        if (d.boas.isNotEmpty()) add(if (d.boas.size == 1) "1 coisa boa" else "${d.boas.size} coisas boas")
        if (d.ruins.isNotEmpty()) add(if (d.ruins.size == 1) "1 coisa ruim" else "${d.ruins.size} coisas ruins")
        if (d.fotos.isNotEmpty()) add(if (d.fotos.size == 1) "1 foto" else "${d.fotos.size} fotos")
        if (d.anotacao.isNotEmpty() || d.melhorMomento.isNotEmpty() || d.resposta.isNotEmpty()) add("texto")
        if (d.marcante) add("dia marcante")
    }
    return if (partes.isEmpty()) "Sentimentos, coisas boas e ruins, fotos, pergunta do dia e anotações." else partes.joinToString(" · ")
}
