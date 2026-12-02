package app.ark365.diario

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import app.ark365.dados.Fotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * As fotos do dia: até 9, da galeria (pelo seletor de fotos do Android, que não pede permissão)
 * ou da câmera. Toda foto é reduzida e regravada antes de entrar.
 */
@Composable
fun FotosDoDia(
    ids: List<String>,
    fotos: Fotos,
    guardando: Boolean,
    aviso: String?,
    onAdicionar: (List<Uri>, File?) -> Unit,
    onRemover: (String) -> Unit,
) {
    val contexto = LocalContext.current
    var aberta by rememberSaveable { mutableStateOf<String?>(null) }
    var arquivoDaCamera by rememberSaveable { mutableStateOf<String?>(null) }
    val cabem = Fotos.MAX_POR_DIA - ids.size

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Fotos.MAX_POR_DIA)) { uris ->
        onAdicionar(uris, null)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tirou ->
        val f = arquivoDaCamera?.let(::File) ?: return@rememberLauncherForActivityResult
        if (tirou && f.length() > 0) onAdicionar(listOf(Uri.fromFile(f)), f) else f.delete()
        arquivoDaCamera = null
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ids.isNotEmpty()) BoxWithConstraints {
            val lado = (maxWidth - 16.dp) / 3
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ids.forEach { id -> Miniatura(id, fotos, Modifier.size(lado).clickable { aberta = id }) }
            }
        }
        if (guardando) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("Guardando as fotos…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (aviso != null) Text(aviso, color = MaterialTheme.colorScheme.error)
        if (cabem > 0) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !guardando, modifier = Modifier.weight(1f),
            ) { Text("Galeria") }
            OutlinedButton(
                onClick = {
                    val pasta = File(contexto.cacheDir, "camera").apply { mkdirs() }
                    val f = File(pasta, "foto-${System.currentTimeMillis()}.jpg")
                    arquivoDaCamera = f.path
                    camera.launch(FileProvider.getUriForFile(contexto, contexto.packageName + ".arquivos", f))
                },
                enabled = !guardando, modifier = Modifier.weight(1f),
            ) { Text("Câmera") }
        } else Text("Este dia já tem ${Fotos.MAX_POR_DIA} fotos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    aberta?.let { id ->
        FotoAberta(id, fotos, onFechar = { aberta = null }, onRemover = { onRemover(id); aberta = null })
    }
}

@Composable
internal fun Miniatura(id: String, fotos: Fotos, modifier: Modifier) {
    val imagem by produceState<ImageBitmap?>(null, id) {
        value = withContext(Dispatchers.IO) { fotos.miniatura(id)?.asImageBitmap() }
    }
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        imagem?.let { Image(it, contentDescription = "Foto do dia", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun FotoAberta(id: String, fotos: Fotos, onFechar: () -> Unit, onRemover: () -> Unit) {
    var confirmar by remember { mutableStateOf(false) }
    val imagem by produceState<ImageBitmap?>(null, id) {
        value = withContext(Dispatchers.IO) { fotos.grande(id, 1600)?.asImageBitmap() }
    }
    Dialog(onDismissRequest = onFechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                imagem?.let { Image(it, contentDescription = "Foto do dia", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
            }
            if (confirmar) {
                Text("Tirar esta foto do dia?", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRemover, modifier = Modifier.weight(1f)) { Text("Tirar") }
                    TextButton(onClick = { confirmar = false }, modifier = Modifier.weight(1f)) { Text("Cancelar", color = Color.White) }
                }
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { confirmar = true }, modifier = Modifier.weight(1f)) { Text("Tirar do dia", color = Color.White) }
                Button(onClick = onFechar, modifier = Modifier.weight(1f)) { Text("Fechar") }
            }
        }
    }
}
