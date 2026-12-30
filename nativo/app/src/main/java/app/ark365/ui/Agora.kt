package app.ark365.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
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
