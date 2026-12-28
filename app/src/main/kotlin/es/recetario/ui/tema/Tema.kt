package es.recetario.ui.tema

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.recetario.R
import es.recetario.datos.Tema

/**
 * Colores de la despensa. Berenjena para el texto y las acciones, azafrán para lo que destaca.
 * El fondo es neutro a propósito: el color de verdad lo ponen las fotos de los platos.
 */
object Despensa {
    val Berenjena = Color(0xFF3B1B41)
    val Azafran = Color(0xFFFFC233)
    val Tomate = Color(0xFFD4452F)
    val Remolacha = Color(0xFFB42A60)
    val Canela = Color(0xFF9A5423)
    val Mar = Color(0xFF1D7486)
    val Hoja = Color(0xFF35753F)
    val Uva = Color(0xFF6D3B7B)
    val Arandano = Color(0xFF39599B)
    val Ceniza = Color(0xFF6C6271)
}

private val Claro = lightColorScheme(
    primary = Despensa.Berenjena,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBDCEE),
    onPrimaryContainer = Color(0xFF2B1130),
    secondary = Color(0xFF775400),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDF94),
    onSecondaryContainer = Color(0xFF3A2700),
    tertiary = Color(0xFFBF3521),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD3),
    onTertiaryContainer = Color(0xFF410700),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF5F2F7),
    onBackground = Color(0xFF211723),
    surface = Color(0xFFF5F2F7),
    onSurface = Color(0xFF211723),
    surfaceVariant = Color(0xFFE8E1EB),
    onSurfaceVariant = Color(0xFF5C515F),
    outline = Color(0xFF85798A),
    outlineVariant = Color(0xFFDAD1DD),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF9FC),
    surfaceContainer = Color(0xFFEFEAF1),
    surfaceContainerHigh = Color(0xFFE9E3EC),
    surfaceContainerHighest = Color(0xFFE2DBE6),
    inverseSurface = Color(0xFF362B39),
    inverseOnSurface = Color(0xFFF8EFFA),
    inversePrimary = Despensa.Azafran,
)

private val Oscuro = darkColorScheme(
    primary = Despensa.Azafran,
    onPrimary = Color(0xFF3A2700),
    primaryContainer = Color(0xFF563560),
    onPrimaryContainer = Color(0xFFF7E3FB),
    secondary = Color(0xFFF1CB74),
    onSecondary = Color(0xFF3D2A00),
    secondaryContainer = Color(0xFF5A4200),
    onSecondaryContainer = Color(0xFFFFE3A3),
    tertiary = Color(0xFFFF9583),
    onTertiary = Color(0xFF5C1408),
    tertiaryContainer = Color(0xFF7A2415),
    onTertiaryContainer = Color(0xFFFFDAD3),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF181019),
    onBackground = Color(0xFFF1E8F3),
    surface = Color(0xFF181019),
    onSurface = Color(0xFFF1E8F3),
    surfaceVariant = Color(0xFF43374A),
    onSurfaceVariant = Color(0xFFCDC0D1),
    outline = Color(0xFF978A9C),
    outlineVariant = Color(0xFF483C4C),
    surfaceContainerLowest = Color(0xFF241A27),
    surfaceContainerLow = Color(0xFF1F1622),
    surfaceContainer = Color(0xFF281E2B),
    surfaceContainerHigh = Color(0xFF332836),
    surfaceContainerHighest = Color(0xFF3E3242),
    inverseSurface = Color(0xFFF1E8F3),
    inverseOnSurface = Color(0xFF362B39),
    inversePrimary = Despensa.Berenjena,
)

private val Titulos = FontFamily(Font(R.font.titulo_negrita, FontWeight.Bold), Font(R.font.titulo_extra, FontWeight.ExtraBold))
private val Textos = FontFamily(
    Font(R.font.texto_normal, FontWeight.Normal),
    Font(R.font.texto_medio, FontWeight.Medium),
    Font(R.font.texto_seminegrita, FontWeight.SemiBold),
    Font(R.font.texto_negrita, FontWeight.Bold),
)

private fun titulo(tamano: Int, linea: Int, peso: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Titulos, fontWeight = peso, fontSize = tamano.sp, lineHeight = linea.sp, letterSpacing = (-0.2).sp)

private fun texto(tamano: Int, linea: Int, peso: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Textos, fontWeight = peso, fontSize = tamano.sp, lineHeight = linea.sp)

private val Tipografia = Typography(
    displaySmall = titulo(34, 38, FontWeight.ExtraBold),
    headlineLarge = titulo(30, 34, FontWeight.ExtraBold),
    headlineMedium = titulo(28, 32, FontWeight.ExtraBold),
    headlineSmall = titulo(24, 28),
    titleLarge = titulo(21, 26),
    titleMedium = titulo(17, 21),
    titleSmall = texto(14, 18, FontWeight.SemiBold),
    bodyLarge = texto(16, 23),
    bodyMedium = texto(14, 20),
    bodySmall = texto(12, 16),
    labelLarge = texto(15, 20, FontWeight.SemiBold),
    labelMedium = texto(13, 16, FontWeight.SemiBold),
    labelSmall = texto(11, 14, FontWeight.SemiBold),
)

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

/** Aplica el tema elegido y ajusta los iconos de las barras del sistema para que se lean bien. */
@Composable
fun TemaRecetario(tema: Tema, contenido: @Composable () -> Unit) {
    val oscuro = when (tema) {
        Tema.SISTEMA -> isSystemInDarkTheme()
        Tema.CLARO -> false
        Tema.OSCURO -> true
    }
    val actividad = LocalActivity.current as? ComponentActivity
    LaunchedEffect(actividad, oscuro) {
        val transparente = android.graphics.Color.TRANSPARENT
        val estilo = SystemBarStyle.auto(transparente, transparente) { oscuro }
        actividad?.enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
    }
    MaterialTheme(colorScheme = if (oscuro) Oscuro else Claro, typography = Tipografia, shapes = Formas, content = contenido)
}
