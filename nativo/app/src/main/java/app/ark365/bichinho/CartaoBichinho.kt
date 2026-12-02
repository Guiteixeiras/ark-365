package app.ark365.bichinho

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ark365.dados.modelo.Ajustes
import app.ark365.ui.Cartao
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk

private val AZUL_AGUA = Color(0xFF3D9BE9)

/** O bichinho na aba Hoje: compacto, com as três barras e o "Cuidar" escondido. */
@Composable
fun CartaoBichinho(vista: VistaBichinho, imagem: Bitmap?, pulos: Int, vm: BichinhoViewModel) {
    val pet = vista.pet ?: return
    val e = vista.estado ?: return
    val cores = LocalCoresArk.current
    var cuidando by rememberSaveable { mutableStateOf(false) }
    val imagemCompose = remember(imagem) { imagem?.asImageBitmap() }

    Cartao {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ImagemBichinho(
                vista.especie, e.expressao, pet.acessorio, descricao = vista.frase,
                modifier = Modifier.size(104.dp), escala = e.estagio.escala, imagem = imagemCompose, pulos = pulos,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(pet.nome, style = MaterialTheme.typography.headlineSmall)
                Text("${e.estagio.nome} · ${if (pet.imagemPropria) "do seu jeito" else vista.especie.nome}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Text(vista.frase, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (e.doente) Surface(color = cores.notas[4], shape = RoundedCornerShape(10.dp)) {
            Text(
                "Doente desde ${e.doenteDesde?.porExtenso().orEmpty()}. Falta${if (e.faltaCurar == 1) " 1 dia bem cuidado" else "m ${e.faltaCurar} dias bem cuidados"} (cuidado de 60 ou mais).",
                Modifier.padding(10.dp), color = Color(0xFF16131F), style = MaterialTheme.typography.bodySmall,
            )
        }
        Barra("Água", e.hoje.agua, AZUL_AGUA)
        Barra("Energia", e.hoje.energia, cores.notas[4])
        Barra("Alegria", e.hoje.alegria, cores.notas[2])
        Text(
            "Cuidado de hoje: ${e.hoje.total} · ${e.diasBemCuidados} ${if (e.diasBemCuidados == 1) "dia bem cuidado" else "dias bem cuidados"}" +
                (e.proximo?.let { ". Faltam ${it.dias - e.diasBemCuidados} pra virar ${it.nome}." } ?: ". Já é lendário."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { cuidando = !cuidando }, modifier = Modifier.fillMaxWidth()) { Text(if (cuidando) "Fechar" else "Cuidar do ${pet.nome}") }
        if (cuidando) Cuidar(vista, e, vm)
    }
}

@Composable
private fun Barra(nome: String, valor: Int, cor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(nome, Modifier.width(64.dp), style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { valor / 100f }, modifier = Modifier.weight(1f).height(10.dp), color = cor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {}, gapSize = 0.dp,
        )
        Text("$valor", Modifier.width(28.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium)
    }
}

/** Acessórios, nome, imagem própria e troca de espécie. */
@Composable
private fun Cuidar(vista: VistaBichinho, e: EstadoBichinho, vm: BichinhoViewModel) {
    val pet = vista.pet ?: return
    val liberados = Regras.liberados(e.diasBemCuidados)
    val nome = rememberTextFieldState(pet.nome)
    var trocando by remember { mutableStateOf(false) }
    val escolherImagem = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.usarImagem(pet, it) } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Acessórios (${liberados.size} de ${ACESSORIOS.size})", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = pet.acessorio.isEmpty(), onClick = { vm.mudar(pet.copy(acessorio = "")) }, label = { Text("Nenhum") })
            liberados.forEach { a -> FilterChip(selected = pet.acessorio == a.id, onClick = { vm.mudar(pet.copy(acessorio = a.id)) }, label = { Text(a.nome) }) }
        }
        ACESSORIOS.getOrNull(liberados.size)?.let {
            Text("Próximo: ${it.nome}, com ${it.dias} dias bem cuidados.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(state = nome, modifier = Modifier.weight(1f), label = { Text("Nome") }, lineLimits = TextFieldLineLimits.SingleLine)
            OutlinedButton(onClick = {
                val n = nome.text.toString().trim().take(16)
                if (n.isNotEmpty()) vm.mudar(pet.copy(nome = n))
            }) { Text("Salvar") }
        }

        Text("Imagem sua", style = MaterialTheme.typography.titleSmall)
        Text(
            "Escolhe uma imagem do celular pra ser o bichinho. Ela fica só neste aparelho e no seu backup, e ganha vida igual: respira, pula, adoece e dorme.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { escolherImagem.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(if (pet.imagemPropria) "Trocar imagem" else "Escolher imagem")
            }
            if (pet.imagemPropria) TextButton(onClick = { vm.tirarImagem(pet) }) { Text("Voltar pro desenho") }
        }

        OutlinedButton(onClick = { trocando = !trocando }, modifier = Modifier.fillMaxWidth()) { Text(if (trocando) "Cancelar a troca" else "Trocar de bichinho") }
        if (trocando) {
            Text("O nome, o cuidado e os acessórios continuam; só muda quem você cuida.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            EscolherEspecie(pet.especie) { vm.trocarEspecie(pet, it); trocando = false }
        }
    }
}

/** As quatro espécies em grade, cada uma com o desenho feliz. */
@Composable
fun EscolherEspecie(escolhida: String, onEscolher: (String) -> Unit) {
    val especies = ESPECIES.values.toList()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        especies.chunked(2).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                linha.forEach { esp ->
                    val marcada = esp.id == escolhida
                    Surface(
                        onClick = { onEscolher(esp.id) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (marcada) 2.dp else 1.dp, if (marcada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            ImagemBichinho(esp, Expressao.FELIZ, "", descricao = esp.nome, modifier = Modifier.size(84.dp))
                            Text(esp.nome, style = MaterialTheme.typography.titleSmall)
                            Text(esp.descricao, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    }
                }
                if (linha.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** Ainda sem bichinho: escolher um ou dizer "agora não". */
@Composable
fun AdotarBichinho(ajustes: Ajustes, vm: BichinhoViewModel) {
    var especie by rememberSaveable { mutableStateOf(ESPECIES.keys.first()) }
    val nome = rememberTextFieldState()
    Cartao {
        Text("Escolhe seu bichinho", style = MaterialTheme.typography.titleLarge)
        Text(
            "Ele fica bem quando você se cuida: água, sono, treino e o registro do dia. Se ficar dois dias largado, adoece.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EscolherEspecie(especie) { especie = it }
        OutlinedTextField(state = nome, modifier = Modifier.fillMaxWidth(), label = { Text("Nome") }, lineLimits = TextFieldLineLimits.SingleLine)
        Button(onClick = { vm.adotar(especie, nome.text.toString()) }, enabled = nome.text.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Adotar") }
        TextButton(onClick = { vm.agoraNao(ajustes) }, modifier = Modifier.fillMaxWidth()) { Text("Agora não") }
    }
}

/** Copos de água do dia, com a meta. */
@Composable
fun CartaoAgua(copos: Int, meta: Int, onMudar: (Int) -> Unit) {
    Cartao {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Água", style = MaterialTheme.typography.titleLarge)
                Text("$copos de $meta copos", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.FilledTonalIconButton(onClick = { onMudar(copos - 1) }, enabled = copos > 0) { Text("−", style = MaterialTheme.typography.titleLarge) }
            androidx.compose.foundation.layout.Spacer(Modifier.width(4.dp))
            androidx.compose.material3.FilledTonalIconButton(onClick = { onMudar(copos + 1) }) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(maxOf(meta, copos)) { i ->
                Box(
                    Modifier.weight(1f).height(18.dp).background(
                        if (i < copos) AZUL_AGUA else MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(5.dp),
                    ),
                )
            }
        }
    }
}
