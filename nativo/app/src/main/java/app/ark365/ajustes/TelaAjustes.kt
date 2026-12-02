package app.ark365.ajustes

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.ark365.backup.ImportarBackup
import app.ark365.dados.modelo.Ajustes
import app.ark365.ui.Cartao
import app.ark365.ui.Pagina
import app.ark365.ui.porExtenso

@Composable
fun TelaAjustes(ajustes: Ajustes, diasRegistrados: Int) {
    Pagina {
        Cartao {
            Text("Seu desafio", style = MaterialTheme.typography.titleLarge)
            Text("Dia 1: ${ajustes.inicio.porExtenso()}")
            Text("Último dia: ${ajustes.fim.porExtenso()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$diasRegistrados ${if (diasRegistrados == 1) "dia registrado" else "dias registrados"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Cartao {
            Text("Backup", style = MaterialTheme.typography.titleLarge)
            Text(
                "Traz os dias do app atual. Dias com a mesma data são trocados pelos do backup; o resto continua.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ImportarBackup()
        }
        Cartao {
            Text("Privacidade", style = MaterialTheme.typography.titleLarge)
            Text(
                "Este app não tem permissão de internet: o Android não deixa ele se conectar a nada. " +
                    "Seus dados ficam só neste celular e não vão pro backup do Google.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
