package app.ark365

import android.app.Application
import app.ark365.dados.Repositorio
import app.ark365.dados.banco.ArkBanco
import java.io.File

/** Guarda as peças que vivem enquanto o app está aberto. */
class ArkApplication : Application() {
    val repositorio: Repositorio by lazy { Repositorio(ArkBanco.abrir(this), File(filesDir, "fotos")) }
}
