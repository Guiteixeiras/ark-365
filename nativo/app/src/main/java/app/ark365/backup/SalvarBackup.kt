package app.ark365.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import app.ark365.ArkApplication
import app.ark365.dados.Repositorio
import app.ark365.dados.modelo.dataValida
import app.ark365.ui.porExtenso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Salvar o backup num arquivo escolhido: zip com fotos, ou `.ark` se tiver senha. */
@Composable
fun SalvarBackup() {
    val app = LocalContext.current.applicationContext as ArkApplication
    val senha = rememberTextFieldState()
    var mensagem by remember { mutableStateOf<String?>(null) }
    var trabalhando by remember { mutableStateOf(false) }
    val criar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val s = senha.text.toString().ifEmpty { null }
        trabalhando = true
        mensagem = if (s != null) "Trancando com a senha…" else "Juntando os dias e as fotos…"
        // a gravação continua mesmo se a tela fechar
        app.repositorio.escopo.launch {
            var comecou = false
            val texto = try {
                val n = app.contentResolver.openOutputStream(uri, "wt")!!.use { comecou = true; app.repositorio.exportar(it, s) }
                "Backup salvo: $n ${if (n == 1) "dia" else "dias"}. " + if (s != null) "Só abre com essa senha." else "Está sem senha: guarda num lugar seguro, ele tem tudo que você escreveu."
            } catch (e: Exception) {
                // o que sobrou não abre: melhor sumir do que parecer um backup (se nem começou, o arquivo pode ser um antigo, bom)
                if (comecou) runCatching { DocumentsContract.deleteDocument(app.contentResolver, uri) }
                "Não consegui salvar o backup. Tenta de novo."
            }
            withContext(Dispatchers.Main) { mensagem = texto; trabalhando = false }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Seus dados existem só neste celular. Guarda uma cópia fora dele de vez em quando: o arquivo leva tudo, com as fotos, e o app atual também abre.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedSecureTextField(state = senha, modifier = Modifier.fillMaxWidth(), label = { Text("Senha do arquivo (opcional)") })
        Text("Com senha, o arquivo só abre com ela. Se esquecer, não tem como recuperar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = {
            criar.launch("ark365-${LocalDate.now()}" + if (senha.text.isNotEmpty()) ".ark" else ".zip")
        }, enabled = !trabalhando, modifier = Modifier.fillMaxWidth()) { Text("Salvar backup com fotos") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (trabalhando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            mensagem?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/**
 * Backup automático: toda semana, ao abrir o app, salva um `.ark` com senha numa pasta escolhida
 * e guarda os 4 mais novos. A senha fica só neste celular (e não vai pro backup do Google).
 */
object BackupAutomatico {
    private val NOME = Regex("""ark365-auto-\d{4}-\d{2}-\d{2}( \(\d+\))?\.ark""")
    private const val GUARDA = 4
    private const val PELA_METADE = "pelaMetade"
    private val trava = Mutex()

    private fun pref(c: Context) = c.getSharedPreferences("backup", Context.MODE_PRIVATE)

    data class Estado(val pasta: Uri?, val nomeDaPasta: String?, val temSenha: Boolean, val ultimo: LocalDate?) {
        val ligado: Boolean get() = pasta != null && temSenha
    }

    fun estado(c: Context): Estado {
        val p = pref(c)
        val pasta = p.getString("pasta", null)?.let(Uri::parse)?.takeIf { u -> c.contentResolver.persistedUriPermissions.any { it.uri == u && it.isWritePermission } }
        return Estado(pasta, pasta?.let { nomeDaPasta(c, it) }, !p.getString("senha", null).isNullOrEmpty(), dataValida(p.getString("ultimo", null)))
    }

    fun escolherPasta(c: Context, arvore: Uri) {
        c.contentResolver.takePersistableUriPermission(arvore, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        pref(c).edit().putString("pasta", arvore.toString()).apply()
    }

    fun salvarSenha(c: Context, senha: String) = pref(c).edit().putString("senha", senha).apply()

    fun desligar(c: Context) {
        estado(c).pasta?.let { runCatching { c.contentResolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } }
        pref(c).edit().clear().apply()
    }

    /** Já passou uma semana desde o último? */
    fun devido(c: Context, hoje: LocalDate): Boolean = estado(c).let { e -> e.ligado && (e.ultimo == null || e.ultimo <= hoje.minusDays(7)) }

    /** Apaga o backup que parou no meio (acabou o espaço, fecharam o app): ele não abre e tomaria a vaga de um bom. */
    private fun apagarPelaMetade(c: Context) {
        val uri = pref(c).getString(PELA_METADE, null) ?: return
        runCatching { DocumentsContract.deleteDocument(c.contentResolver, Uri.parse(uri)) }
        pref(c).edit { remove(PELA_METADE) }
    }

    suspend fun fazer(c: Context, repositorio: Repositorio, hoje: LocalDate = LocalDate.now()): Boolean = withContext(Dispatchers.IO) {
        trava.withLock { salvarNaPasta(c, repositorio, hoje) }
    }

    private suspend fun salvarNaPasta(c: Context, repositorio: Repositorio, hoje: LocalDate): Boolean {
        val e = estado(c)
        val arvore = e.pasta ?: return false
        val senha = pref(c).getString("senha", null)?.takeIf { it.isNotEmpty() } ?: return false
        apagarPelaMetade(c)
        return runCatching {
            val raiz = DocumentsContract.getTreeDocumentId(arvore)
            val pai = DocumentsContract.buildDocumentUriUsingTree(arvore, raiz)
            val novo = DocumentsContract.createDocument(c.contentResolver, pai, "application/octet-stream", "ark365-auto-$hoje.ark") ?: return@runCatching false
            pref(c).edit(commit = true) { putString(PELA_METADE, novo.toString()) }
            c.contentResolver.openOutputStream(novo, "wt")!!.use { repositorio.exportar(it, senha) }
            pref(c).edit { remove(PELA_METADE) }
            // guarda só os mais novos
            val filhos = DocumentsContract.buildChildDocumentsUriUsingTree(arvore, raiz)
            val autos = mutableListOf<Pair<String, String>>()
            c.contentResolver.query(filhos, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cur ->
                while (cur.moveToNext()) {
                    val nome = cur.getString(1) ?: continue
                    if (NOME.matches(nome)) autos += cur.getString(0) to nome
                }
            }
            autos.sortedByDescending { it.second }.drop(GUARDA).forEach { (id, _) ->
                runCatching { DocumentsContract.deleteDocument(c.contentResolver, DocumentsContract.buildDocumentUriUsingTree(arvore, id)) }
            }
            pref(c).edit().putString("ultimo", hoje.toString()).apply()
            true
        }.getOrElse { apagarPelaMetade(c); false }
    }

    private fun nomeDaPasta(c: Context, arvore: Uri): String? = runCatching {
        val doc = DocumentsContract.buildDocumentUriUsingTree(arvore, DocumentsContract.getTreeDocumentId(arvore))
        c.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()
}

/** As opções do backup automático nos Ajustes. */
@Composable
fun CartaoBackupAutomatico() {
    val contexto = LocalContext.current
    val app = contexto.applicationContext as ArkApplication
    var estado by remember { mutableStateOf(BackupAutomatico.estado(contexto)) }
    var mensagem by remember { mutableStateOf<String?>(null) }
    val senha = rememberTextFieldState()
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        BackupAutomatico.escolherPasta(contexto, uri)
        estado = BackupAutomatico.estado(contexto)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Backup automático", style = MaterialTheme.typography.titleMedium)
        Text(
            "Toda semana, ao abrir o app, ele salva um backup com fotos e senha numa pasta que você escolher, e guarda os 4 mais novos. Escolhe uma pasta que você copie pro computador de vez em quando: se o celular sumir, a cópia precisa estar fora dele.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { escolher.launch(null) }) { Text(if (estado.pasta == null) "Escolher pasta" else "Trocar pasta (${estado.nomeDaPasta ?: "escolhida"})") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedSecureTextField(state = senha, modifier = Modifier.weight(1f), label = { Text(if (estado.temSenha) "Trocar a senha" else "Senha dos backups") })
            OutlinedButton(onClick = {
                val s = senha.text.toString()
                if (s.length < 6) mensagem = "Usa uma senha de 6 ou mais caracteres."
                else { BackupAutomatico.salvarSenha(contexto, s); senha.clearText(); estado = BackupAutomatico.estado(contexto); mensagem = "Senha guardada neste celular. Anota ela fora dele: sem ela o backup não abre." }
            }) { Text("Salvar") }
        }
        Text(
            when {
                estado.pasta == null -> "Nenhuma pasta escolhida."
                !estado.temSenha -> "Falta a senha."
                else -> "Ligado. " + (estado.ultimo?.let { "Último: ${it.porExtenso()}." } ?: "Ainda não fez nenhum.")
            },
            style = MaterialTheme.typography.bodySmall,
        )
        if (estado.ligado) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                mensagem = "Montando o backup…"
                app.repositorio.escopo.launch {
                    val ok = BackupAutomatico.fazer(contexto, app.repositorio)
                    withContext(Dispatchers.Main) { mensagem = if (ok) "Backup salvo na pasta." else "Não consegui salvar na pasta."; estado = BackupAutomatico.estado(contexto) }
                }
            }) { Text("Fazer agora") }
            TextButton(onClick = { BackupAutomatico.desligar(contexto); estado = BackupAutomatico.estado(contexto); mensagem = "Desligado. Os arquivos que já estão na pasta continuam lá." }) { Text("Desligar") }
        }
        mensagem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}
