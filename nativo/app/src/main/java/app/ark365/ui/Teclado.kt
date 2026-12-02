package app.ark365.ui

import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Pede a todo teclado aberto dentro do app pra não aprender o que é digitado
 * (o "modo anônimo" do Gboard e de outros teclados). O teclado decide se obedece;
 * os principais obedecem.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TecladoSemAprendizado(conteudo: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { pedido, proximo ->
            val semAprender = PlatformTextInputMethodRequest { info ->
                pedido.createInputConnection(info).also {
                    info.imeOptions = info.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                }
            }
            proximo.startInputMethod(semAprender)
        },
        content = conteudo,
    )
}
