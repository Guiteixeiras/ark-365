package app.ark365.hoje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.NOTAS
import app.ark365.ui.Cartao
import app.ark365.ui.Pagina
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk
import java.time.LocalDate

/** Etapa 1: mostra que os dados chegaram. O registro do dia entra aqui na etapa 2. */
@Composable
fun TelaHoje(ajustes: Ajustes, diasRegistrados: Int, hoje: Dia?) {
    val cores = LocalCoresArk.current
    Pagina {
        Cartao {
            Text(LocalDate.now().porExtenso(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Como foi o dia?", style = MaterialTheme.typography.titleLarge)
            if (hoje != null && hoje.nota > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(22.dp).background(cores.notas[hoje.nota], RoundedCornerShape(6.dp)))
                    Text(NOTAS[hoje.nota], style = MaterialTheme.typography.titleMedium)
                }
            } else {
                Text("Ainda sem nota hoje. O registro do dia chega na próxima versão.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Cartao {
            Text("Seus dados", style = MaterialTheme.typography.titleLarge)
            Text("$diasRegistrados ${if (diasRegistrados == 1) "dia registrado" else "dias registrados"}")
            Text("Dia 1: ${ajustes.inicio.porExtenso()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ajustes.habitos.isNotEmpty()) Text("Hábitos: ${ajustes.habitos.joinToString(", ")}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
