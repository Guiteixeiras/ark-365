package app.ark365

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.ark365.ui.ArkApp
import app.ark365.ui.TecladoSemAprendizado
import app.ark365.ui.tema.ArkTema

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ArkTema { TecladoSemAprendizado { ArkApp() } } }
    }
}
