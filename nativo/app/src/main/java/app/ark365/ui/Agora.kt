package app.ark365.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * O agora de quando a tela apareceu ou voltou pra frente. O Android deixa o app montado de um dia
 * pro outro: sem isso, abrir de manhã ainda mostraria ontem. Não anda sozinho com a tela aberta,
 * então o dia não troca no meio de um texto escrito perto da meia-noite.
 */
@Composable
fun agoraAoVoltar(): LocalDateTime {
    var agora by remember { mutableStateOf(LocalDateTime.now()) }
    LifecycleResumeEffect(Unit) {
        agora = LocalDateTime.now()
        onPauseOrDispose { }
    }
    return agora
}

@Composable
fun hojeAoVoltar(): LocalDate = agoraAoVoltar().toLocalDate()

/** Roda [fazer] agora e de novo a cada [ms], só com o app na frente. Recomeça quando [chave] muda. */
@Composable
fun ACada(ms: Long, chave: Any? = null, fazer: () -> Unit) {
    val dono = LocalLifecycleOwner.current
    val atual by rememberUpdatedState(fazer)
    LaunchedEffect(dono, ms, chave) {
        dono.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { atual(); delay(ms) } }
    }
}
