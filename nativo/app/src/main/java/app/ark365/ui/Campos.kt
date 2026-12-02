package app.ark365.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce

/**
 * Campo de texto que se salva sozinho: meio segundo depois de parar de digitar e de novo ao
 * sair da tela. Quem usa embrulha num `key(data, ...)` pra ele recomeçar quando o dia muda.
 */
@OptIn(FlowPreview::class)
@Composable
fun CampoSalvo(
    valor: String,
    onSalvar: (String) -> Unit,
    modifier: Modifier = Modifier,
    rotulo: String? = null,
    dica: String? = null,
    linhas: Int = 1,
    teclado: KeyboardOptions = KeyboardOptions.Default,
) {
    val estado = estadoSalvo(valor, onSalvar)
    OutlinedTextField(
        state = estado,
        modifier = modifier.fillMaxWidth(),
        label = rotulo?.let { { Text(it) } },
        placeholder = dica?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        lineLimits = if (linhas <= 1) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minHeightInLines = linhas),
        keyboardOptions = teclado,
    )
}

/** O estado de um campo que se salva sozinho (meio segundo depois de parar e ao sair da tela). */
@OptIn(FlowPreview::class)
@Composable
fun estadoSalvo(valor: String, onSalvar: (String) -> Unit): TextFieldState {
    val estado = rememberTextFieldState(valor)
    val salvo = remember { mutableStateOf(valor) }
    val salvar by rememberUpdatedState(onSalvar)
    LaunchedEffect(estado) {
        snapshotFlow { estado.text.toString() }.debounce(500).collect { texto ->
            if (texto != salvo.value) { salvo.value = texto; salvar(texto) }
        }
    }
    DisposableEffect(estado) {
        onDispose {
            val texto = estado.text.toString()
            if (texto != salvo.value) { salvo.value = texto; salvar(texto) }
        }
    }
    return estado
}

/** "7,5" ou "7.5" vira 7.5; fora do intervalo vira null (como no app atual, com uma casa decimal). */
fun numeroDigitado(texto: String, min: Double, max: Double): Double? =
    texto.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in min..max }?.let { Math.round(it * 10) / 10.0 }

/** 7.5 vira "7,5"; 7.0 vira "7". */
fun Double.comVirgula(): String = if (this % 1.0 == 0.0) toLong().toString() else toString().replace('.', ',')
