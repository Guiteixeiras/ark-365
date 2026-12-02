package app.ark365.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ark365.ArkApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream

sealed interface EstadoImportacao {
    data object Parado : EstadoImportacao
    data class PedeSenha(val arquivo: Uri, val errou: Boolean) : EstadoImportacao
    data class Trabalhando(val texto: String) : EstadoImportacao
    data class Pronto(val dias: Int, val fotos: Int) : EstadoImportacao
    data class Erro(val texto: String) : EstadoImportacao
}

class ImportarViewModel(private val app: ArkApplication) : ViewModel() {
    private val _estado = MutableStateFlow<EstadoImportacao>(EstadoImportacao.Parado)
    val estado: StateFlow<EstadoImportacao> = _estado

    fun escolheu(arquivo: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val comSenha = runCatching { app.contentResolver.openInputStream(arquivo)!!.use(LeitorBackup::temSenha) }.getOrDefault(false)
            if (comSenha) _estado.value = EstadoImportacao.PedeSenha(arquivo, errou = false) else importar(arquivo, null)
        }
    }

    fun cancelar() {
        _estado.value = EstadoImportacao.Parado
    }

    fun importar(arquivo: Uri, senha: String?) = importar(senha, arquivo) { app.contentResolver.openInputStream(arquivo)!! }

    /** Traz a cópia que o app antigo deixou neste celular (sem fotos). */
    fun trazerDoAppAntigo(copia: AppAntigo.Copia) = importar(null, null) { copia.arquivo.inputStream() }

    private fun importar(senha: String?, arquivo: Uri?, abrir: () -> InputStream) {
        viewModelScope.launch(Dispatchers.Default) {
            _estado.value = EstadoImportacao.Trabalhando(if (senha != null) "Abrindo com a senha…" else "Lendo o backup…")
            val pasta = File(app.cacheDir, "importar").apply { deleteRecursively() }
            _estado.value = try {
                val lido = abrir().use { LeitorBackup.ler(it, senha, pasta) }
                _estado.value = EstadoImportacao.Trabalhando("Guardando os dias…")
                val r = app.repositorio.importar(lido)
                EstadoImportacao.Pronto(r.dias, r.fotos)
            } catch (e: SenhaErrada) {
                if (arquivo != null) EstadoImportacao.PedeSenha(arquivo, errou = true) else EstadoImportacao.Erro("Não consegui ler esse arquivo.")
            } catch (e: NaoEhBackup) {
                EstadoImportacao.Erro("Esse arquivo não é um backup do Ark 365.")
            } catch (e: Exception) {
                EstadoImportacao.Erro("Não consegui ler esse arquivo. Tenta de novo.")
            } finally {
                pasta.deleteRecursively()
            }
        }
    }
}

/**
 * Botão "Importar backup" com tudo que vem junto: escolher o arquivo, pedir a senha e mostrar o resultado.
 * Com [copiaAntiga], aparece antes o botão que traz a cópia deixada pelo app antigo.
 */
@Composable
fun ImportarBackup(
    modifier: Modifier = Modifier,
    naFaixa: Boolean = false,
    texto: String = "Importar backup",
    copiaAntiga: AppAntigo.Copia? = null,
) {
    val app = LocalContext.current.applicationContext as ArkApplication
    val vm: ImportarViewModel = viewModel { ImportarViewModel(app) }
    val estado by vm.estado.collectAsStateWithLifecycle()
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::escolheu) }
    val corTexto = if (naFaixa) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (copiaAntiga != null) Button(
            onClick = { vm.trazerDoAppAntigo(copiaAntiga) },
            enabled = estado !is EstadoImportacao.Trabalhando,
            modifier = Modifier.fillMaxWidth(),
            colors = if (naFaixa) ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF16131F)) else ButtonDefaults.buttonColors(),
        ) { Text("Trazer do app antigo") }
        OutlinedButton(
            onClick = { escolher.launch(arrayOf("*/*")) },
            enabled = estado !is EstadoImportacao.Trabalhando,
            modifier = Modifier.fillMaxWidth(),
            colors = if (naFaixa) ButtonDefaults.outlinedButtonColors(contentColor = Color.White) else ButtonDefaults.outlinedButtonColors(),
        ) { Text(texto) }

        when (val e = estado) {
            is EstadoImportacao.Trabalhando -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = corTexto)
                Text(e.texto, color = corTexto)
            }
            is EstadoImportacao.Pronto -> Text(
                "Backup importado: ${e.dias} ${if (e.dias == 1) "dia" else "dias"}" +
                    if (e.fotos > 0) " e ${e.fotos} ${if (e.fotos == 1) "foto" else "fotos"}." else ".",
                color = corTexto,
            )
            is EstadoImportacao.Erro -> Text(e.texto, color = if (naFaixa) Color.White else MaterialTheme.colorScheme.error)
            is EstadoImportacao.PedeSenha -> PedirSenha(e.errou, onCancelar = vm::cancelar, onAbrir = { vm.importar(e.arquivo, it) })
            EstadoImportacao.Parado -> Unit
        }
    }
}

@Composable
private fun PedirSenha(errou: Boolean, onCancelar: () -> Unit, onAbrir: (String) -> Unit) {
    val senha = rememberTextFieldState()
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Backup com senha") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (errou) "Essa senha não abre o arquivo. Confere e tenta de novo." else "Digita a senha que você usou ao salvar o backup.")
                OutlinedSecureTextField(state = senha, label = { Text("Senha") }, isError = errou)
            }
        },
        confirmButton = { Button(onClick = { onAbrir(senha.text.toString()) }, enabled = senha.text.isNotEmpty()) { Text("Abrir") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}
