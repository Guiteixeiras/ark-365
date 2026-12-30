package app.ark365

import android.app.Application
import app.ark365.dados.Fotos
import app.ark365.dados.Repositorio
import app.ark365.dados.banco.ArkBanco
import app.ark365.despertador.Despertador
import app.ark365.lembretes.Lembretes
import kotlinx.coroutines.launch
import java.io.File

/** Guarda as peças que vivem enquanto o app está aberto. */
class ArkApplication : Application() {
    val repositorio: Repositorio by lazy { Repositorio(ArkBanco.abrir(this), File(filesDir, "fotos"), File(cacheDir, "backup")) }

    override fun onCreate() {
        super.onCreate()
        repositorio.escopo.launch {
            repositorio.limparFotosSoltas()
            Fotos.limparTemporarios(listOf("camera", "backup", "importar").map { File(cacheDir, it) })
        }
        Lembretes.agendar(this)
        Despertador.agendar(this)
    }
}
