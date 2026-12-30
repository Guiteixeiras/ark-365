package app.ark365.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PT = Locale.forLanguageTag("pt-BR")
private val DATA_LONGA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PT)
private val DIA_DA_SEMANA = DateTimeFormatter.ofPattern("EEEE", PT)

fun LocalDate.porExtenso(): String = format(DATA_LONGA)

/** "Hoje", "Ontem" ou o dia da semana ("Domingo"). */
fun nomeDoDia(data: LocalDate, hoje: LocalDate = LocalDate.now()): String = when (data) {
    hoje -> "Hoje"
    hoje.minusDays(1) -> "Ontem"
    else -> data.format(DIA_DA_SEMANA).replaceFirstChar { it.uppercase() }
}

/** Uma tela que rola, com o espaçamento padrão do app. */
@Composable
fun Pagina(conteudo: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = conteudo,
    )
}

/** O cartão lilás do app atual. */
@Composable
fun Cartao(modifier: Modifier = Modifier, conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = conteudo)
    }
}

/** Pedaço do app que chega numa próxima etapa. */
@Composable
fun EmConstrucao(titulo: String, texto: String) {
    Pagina {
        Cartao {
            Text(titulo, style = MaterialTheme.typography.titleLarge)
            Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
