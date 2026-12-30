package app.ark365.manha

import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.ark365.R
import app.ark365.bichinho.Expressao
import app.ark365.bichinho.ImagemBichinho
import app.ark365.bichinho.VistaBichinho
import app.ark365.bichinho.acender
import app.ark365.bichinho.brilho
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.ui.CampoSalvo
import app.ark365.ui.Cartao
import kotlinx.coroutines.delay

/**
 * A Manhã, no alto da aba Hoje: o bichinho acorda apagado e acende um pouco a cada passo.
 * Enquanto ela está aberta, o cartão normal do bichinho fica guardado, pra ele não aparecer duas vezes.
 */
@Composable
fun CartaoManha(
    ajustes: Ajustes,
    dia: Dia,
    vista: VistaBichinho,
    imagem: Bitmap?,
    vm: ManhaViewModel,
    situacao: SituacaoDaManha,
    acesas: Int,
    onPasso: (Passo, Boolean) -> Unit,
    onSalvarPorque: (String) -> Unit,
    onFechar: () -> Unit,
) {
    val contexto = LocalContext.current
    val passos = dia.passos
    val n = passos.size
    var aberto by rememberSaveable { mutableStateOf<Passo?>(null) }
    var agachando by remember { mutableStateOf(false) }

    // longe do celular: o tempo anda pelo relógio, então vale com o app fechado
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(situacao.largouEm) {
        while (situacao.largouEm > 0) { agora = System.currentTimeMillis(); vm.conferir(agora); delay(15_000) }
    }

    fun fazer(p: Passo) { aberto = null; onPasso(p, true) }

    Cartao {
        val pet = vista.pet
        val estado = vista.estado
        if (pet != null && estado != null) {
            val fala = Manha.fala(n, estado.doente)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ImagemBichinho(
                    especie = remember(vista.especie, n) { acender(vista.especie, n) },
                    expressao = when (n) { 0 -> Expressao.DORMINDO; Passo.entries.size -> Expressao.FELIZ; else -> Expressao.NORMAL },
                    acessorio = pet.acessorio, descricao = "${pet.nome}, com $n de ${Passo.entries.size} passos",
                    modifier = Modifier.size(112.dp), escala = estado.estagio.escala,
                    imagem = remember(imagem) { imagem?.asImageBitmap() }, pulos = n, cor = brilho(n),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Bom dia", style = MaterialTheme.typography.headlineSmall)
                    Text(fala, style = MaterialTheme.typography.bodyLarge)
                    Acesas(acesas)
                }
            }
        } else {
            Text("Bom dia", style = MaterialTheme.typography.headlineSmall)
            Text(Manha.falaSemBichinho(n), style = MaterialTheme.typography.bodyLarge)
            Acesas(acesas)
        }

        if (n < Passo.entries.size) Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Passo.entries.forEach { p ->
                val feito = p in passos
                val largando = p == Passo.LARGAR && situacao.largouEm > 0
                LinhaDoPasso(p, feito, largando, if (largando) Manha.faltaLargar(situacao.largouEm, agora) else 0) {
                    when {
                        feito -> onPasso(p, false)
                        p == Passo.AGUA -> onPasso(p, true)
                        largando -> vm.desistirDeLargar()
                        p == Passo.LARGAR -> { agora = System.currentTimeMillis(); vm.largar() }
                        else -> aberto = if (aberto == p) null else p
                    }
                }
                if (aberto == p && !feito) when (p) {
                    Passo.LUZ -> PegarLuz(temSensor(contexto, Sensor.TYPE_LIGHT)) { fazer(p) }
                    Passo.CORPO -> Mexer(temSensor(contexto, Sensor.TYPE_ACCELEROMETER), onComecar = { agachando = true }) { fazer(p) }
                    Passo.PORQUE -> LerPorque(ajustes.porque, onSalvarPorque) { fazer(p) }
                    else -> Unit
                }
            }
        }
        TextButton(onClick = onFechar, modifier = Modifier.fillMaxWidth()) {
            Text(when (n) { 0 -> "Hoje não"; Passo.entries.size -> "Fechar"; else -> "Por agora tá bom" })
        }
    }

    if (agachando) Agachar(onFeito = { agachando = false; fazer(Passo.CORPO) }, onParar = { agachando = false })
}

/** A Manhã fechada antes do meio-dia: uma linha só, pra quem quiser voltar. */
@Composable
fun ManhaFechada(n: Int, onAbrir: () -> Unit) {
    if (n >= Passo.entries.size) return
    Cartao {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Manhã: $n de ${Passo.entries.size} passos", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onAbrir) { Text("Abrir") }
        }
    }
}

@Composable
private fun Acesas(quantas: Int) {
    if (quantas > 0) Text(
        if (quantas == 1) "1 manhã acesa" else "$quantas manhãs acesas",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private data class Cara(@param:DrawableRes val icone: Int, val nome: String, val dica: String)

private fun cara(p: Passo) = when (p) {
    Passo.LUZ -> Cara(R.drawable.ic_hoje, "Pegar luz", "Na janela ou lá fora. O celular confirma")
    Passo.AGUA -> Cara(R.drawable.ic_gota, "Um copo d'água", "Já entra na água de hoje")
    Passo.CORPO -> Cara(R.drawable.ic_corpo, "${Manha.AGACHAMENTOS} agachamentos", "O celular conta. Ou do seu jeito")
    Passo.LARGAR -> Cara(R.drawable.ic_celular, "20 minutos sem rolar", "Toca aqui e larga o celular")
    Passo.PORQUE -> Cara(R.drawable.ic_bandeira, "Ler meu porquê", "Uma frase sua")
}

@Composable
private fun LinhaDoPasso(p: Passo, feito: Boolean, largando: Boolean, faltam: Int, onTocar: () -> Unit) {
    val cara = cara(p)
    val destaque = MaterialTheme.colorScheme.secondary
    Surface(
        onClick = onTocar,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button; stateDescription = if (feito) "Feito" else if (largando) "Contando" else "Por fazer" },
        shape = RoundedCornerShape(12.dp),
        color = if (feito) destaque.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (feito || largando) 2.dp else 1.dp, if (feito || largando) destaque else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(painterResource(cara.icone), contentDescription = null, tint = destaque)
            Column(Modifier.weight(1f)) {
                Text(cara.nome, style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        feito && p == Passo.LUZ -> "Fica mais uns minutos nela, se der"
                        feito -> "Feito"
                        largando -> if (faltam == 1) "Falta 1 minuto. Pode largar" else "Faltam $faltam minutos. Pode largar"
                        else -> cara.dica
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (feito) Icon(painterResource(R.drawable.ic_feito), contentDescription = null, tint = destaque)
        }
    }
}

/** Mostra a luz que o sensor está vendo e marca sozinho quando é luz de verdade. */
@Composable
private fun PegarLuz(temSensor: Boolean, onFeito: () -> Unit) {
    val feito by rememberUpdatedState(onFeito)
    val medidor = remember { MedidorDeLuz() }
    var lux by remember { mutableFloatStateOf(0f) }
    val contexto = LocalContext.current
    if (temSensor) {
        TelaAcesa()
        OuvirSensor(Sensor.TYPE_LIGHT, SensorManager.SENSOR_DELAY_UI) { e ->
            lux = e.values[0]
            medidor.ler(SystemClock.elapsedRealtime(), lux)
        }
        LaunchedEffect(Unit) {
            while (!medidor.pronto(SystemClock.elapsedRealtime())) delay(200)
            vibrar(contexto, 60)
            feito()
        }
    }
    Detalhe {
        Text(
            when {
                !temSensor -> "Este celular não tem sensor de luz. Vai na janela ou lá fora e marca aqui."
                lux >= MedidorDeLuz.LUX -> "Achei! Segura aí um instante."
                else -> "Vira a tela pra luz, perto da janela ou lá fora."
            },
        )
        if (temSensor) LinearProgressIndicator(
            progress = { (lux / MedidorDeLuz.LUX).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp),
            color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {}, gapSize = 0.dp,
        )
        TextButton(onClick = onFeito) { Text("Já peguei luz") }
    }
}

@Composable
private fun Mexer(temSensor: Boolean, onComecar: () -> Unit, onFeito: () -> Unit) {
    Detalhe {
        Text(
            if (temSensor) "Segura o celular no peito com as duas mãos, com a tela pra fora. Depois de 3 segundos, começa: ele vibra a cada agachamento."
            else "Este celular não tem o sensor que conta. Faz do seu jeito e marca aqui.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (temSensor) Button(onClick = onComecar) { Text("Começar") }
            TextButton(onClick = onFeito) { Text("Me mexi do meu jeito") }
        }
    }
}

@Composable
private fun LerPorque(porque: String, onSalvar: (String) -> Unit, onFeito: () -> Unit) {
    // decidido na abertura: enquanto a pessoa escreve o primeiro, o campo não pode sumir
    val jaTinha = remember { porque.isNotBlank() }
    Detalhe {
        if (jaTinha) Text("“${porque.trim()}”", style = MaterialTheme.typography.titleLarge, fontStyle = FontStyle.Italic)
        else CampoSalvo(porque, onSalvar, rotulo = "Meu porquê", dica = "O motivo forte que vai te fazer voltar nos dias sem vontade", linhas = 2)
        Button(onClick = onFeito, enabled = porque.isNotBlank()) { Text(if (jaTinha) "Li" else "Pronto") }
    }
}

@Composable
private fun Detalhe(conteudo: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { conteudo() }
}
