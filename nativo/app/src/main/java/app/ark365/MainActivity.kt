package app.ark365

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.ark365.despertador.AtividadeDespertar
import app.ark365.despertador.Toque
import app.ark365.ui.ArkApp
import app.ark365.ui.TecladoSemAprendizado
import app.ark365.ui.tema.ArkTema
import app.ark365.ui.tema.LocalCoresArk
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var trancado by mutableStateOf(false)
    private var saiuEm = 0L
    private var pedindo = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // o alto da tela é sempre roxo ou escuro: relógio e bateria em branco, também no tema claro
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        trancado = Trava.ligada(this) && Trava.podeTrancar(this)
        aplicarSegredo()
        // com o app na frente (ou aberto pelo ícone com o despertador tocando), a tela de levantar vem sozinha
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                Toque.tocando.collect { if (it) startActivity(Intent(this@MainActivity, AtividadeDespertar::class.java)) }
            }
        }
        setContent {
            ArkTema {
                // trancado, o app nem é montado: nada dele aparece por trás, nem as janelas de aviso
                if (trancado) TelaTrancada(onDestrancar = ::pedirDigital)
                else TecladoSemAprendizado { ArkApp() }
            }
        }
    }

    /** Com a trava ligada, o conteúdo some dos apps recentes e não sai em print. */
    fun aplicarSegredo() {
        if (Trava.ligada(this)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        // tranca de novo depois de 30 segundos fora do app
        if (Trava.ligada(this) && saiuEm > 0 && SystemClock.elapsedRealtime() - saiuEm > 30_000) trancado = true
    }

    override fun onStop() {
        super.onStop()
        saiuEm = SystemClock.elapsedRealtime()
    }

    // com o app aberto, os lembretes não aparecem
    override fun onResume() {
        super.onResume()
        visivel = true
        if (trancado && !Toque.tocando.value) pedirDigital()
    }

    override fun onPause() {
        super.onPause()
        visivel = false
    }

    private fun pedirDigital() {
        if (pedindo) return
        if (!Trava.podeTrancar(this)) { trancado = false; return } // tiraram o PIN do celular: não tem como trancar
        pedindo = true
        try {
            BiometricPrompt.Builder(this)
                .setTitle("Ark 365")
                .setSubtitle("Destrava pra abrir seu diário")
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build()
                .authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        pedindo = false
                        trancado = false
                    }

                    override fun onAuthenticationError(codigo: Int, texto: CharSequence) {
                        pedindo = false
                    }
                })
        } catch (e: RuntimeException) {
            // o celular recusou abrir a digital: o app não pode fechar sozinho e prender a pessoa do lado de fora
            pedindo = false
            trancado = false
        }
    }

    companion object {
        @Volatile var visivel = false
    }
}

/** Digital ou PIN do celular pra abrir o app. Fica só neste aparelho. */
object Trava {
    private fun pref(c: Context) = c.getSharedPreferences("trava", Context.MODE_PRIVATE)

    fun ligada(c: Context) = pref(c).getBoolean("ligada", false)

    fun ligar(c: Context, sim: Boolean) = pref(c).edit().putBoolean("ligada", sim).apply()

    /** O celular tem PIN, padrão ou senha? Sem isso, não tem como trancar. */
    fun podeTrancar(c: Context) = c.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
}

@Composable
private fun TelaTrancada(onDestrancar: () -> Unit) {
    val cores = LocalCoresArk.current
    val nada = remember { MutableInteractionSource() }
    Column(
        Modifier.fillMaxSize().background(cores.faixa).clickable(nada, indication = null) {}.padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Ark 365", style = MaterialTheme.typography.displaySmall, color = Color.White)
        Text("Trancado", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(top = 8.dp, bottom = 32.dp))
        Button(onClick = onDestrancar, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF16131F))) { Text("Destrancar") }
    }
}
