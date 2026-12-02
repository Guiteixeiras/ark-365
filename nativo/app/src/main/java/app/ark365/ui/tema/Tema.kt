package app.ark365.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

// As cores do app atual: roxo da faixa, laranja do "ótimo" e a escala das notas.
val Roxo = Color(0xFF6324D6)
val RoxoEscuro = Color(0xFF5A22C0)
val Laranja = Color(0xFFFF6A1A)

/** Cores próprias do Ark que o Material não tem: a faixa do topo e as cinco notas. */
@Immutable
data class CoresArk(
    val faixa: Color,
    val naFaixa: Color,
    val notas: List<Color>, // índice 1 a 5; o 0 é "sem registro"
    val apagado: Color,
)

private val ClaroArk = CoresArk(
    faixa = Roxo, naFaixa = Color.White, apagado = Color(0xFF655B78),
    notas = listOf(Color(0xFFEEE8F5), Color(0xFF3A1580), Color(0xFFA47BFF), Color(0xFFD2C8E2), Color(0xFFFFB25C), Laranja),
)
private val EscuroArk = CoresArk(
    faixa = RoxoEscuro, naFaixa = Color.White, apagado = Color(0xFFACA2BF),
    notas = listOf(Color(0xFF271F35), Color(0xFF8F5CF0), Color(0xFFA47BFF), Color(0xFF4F4563), Color(0xFFFFB25C), Laranja),
)

private val Claro = lightColorScheme(
    primary = Roxo, onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE5FC), onPrimaryContainer = Color(0xFF2B0E66),
    secondary = Laranja, onSecondary = Color.White,
    background = Color.White, onBackground = Color(0xFF1A1226),
    surface = Color.White, onSurface = Color(0xFF1A1226),
    surfaceVariant = Color(0xFFF6F2FB), onSurfaceVariant = Color(0xFF655B78),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAF7FD),
    surfaceContainer = Color(0xFFF6F2FB), surfaceContainerHigh = Color(0xFFF1EBF8), surfaceContainerHighest = Color(0xFFEDE5F6),
    outline = Color(0xFFCFC6DD), outlineVariant = Color(0xFFE7E1F0),
)
private val Escuro = darkColorScheme(
    primary = Color(0xFFA47BFF), onPrimary = Color(0xFF1A1226),
    primaryContainer = Color(0xFF3A1F78), onPrimaryContainer = Color(0xFFEDE5FC),
    secondary = Color(0xFFFFB25C), onSecondary = Color(0xFF1A1226),
    background = Color(0xFF120D1C), onBackground = Color(0xFFF3EEFB),
    surface = Color(0xFF120D1C), onSurface = Color(0xFFF3EEFB),
    surfaceVariant = Color(0xFF1D1629), onSurfaceVariant = Color(0xFFACA2BF),
    surfaceContainerLowest = Color(0xFF0D0915), surfaceContainerLow = Color(0xFF17111F),
    surfaceContainer = Color(0xFF1D1629), surfaceContainerHigh = Color(0xFF241C32), surfaceContainerHighest = Color(0xFF2B2239),
    outline = Color(0xFF4A3F5C), outlineVariant = Color(0xFF2E2540),
)

private val Tipos = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
        displayMedium = t.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
    )
}

val LocalCoresArk = staticCompositionLocalOf { ClaroArk }

@Composable
fun ArkTema(escuro: Boolean = isSystemInDarkTheme(), conteudo: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCoresArk provides if (escuro) EscuroArk else ClaroArk) {
        MaterialTheme(colorScheme = if (escuro) Escuro else Claro, typography = Tipos, content = conteudo)
    }
}
