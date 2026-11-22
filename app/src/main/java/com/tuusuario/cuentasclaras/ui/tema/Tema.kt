package com.tuusuario.cuentasclaras.ui.tema

import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.dominio.modelo.Tema

/**
 * Sistema de diseño 1.3 (skill UI-UX Pro Max, perfil "Personal Finance Tracker"):
 * Material 3 Expressive + minimalismo; azul de confianza, verde de pagado y rojo de alerta; IBM Plex Sans.
 * Ningún color va escrito directo en las pantallas (RNF-14). Todos los pares texto/fondo pasan 4.5:1 en ambos modos.
 */
@Immutable
data class ColoresExtra(
    val tinta: Color,
    val apagado: Color,
    val fondo: Color,
    val superficie: Color,
    val tarjetaFuerte: Color,
    val sobreFuerte: Color,
    /** Color de acción principal (botón +, botones principales, lo próximo). */
    val marcador: Color,
    val sobreMarcador: Color,
    val urgente: Color,
    val pagado: Color,
    val borde: Color,
    val linea: Color,
    val relleno: Color,
    /** Estado seleccionado (chips, pestaña activa, día elegido): tono suave de la marca. */
    val seleccion: Color,
    val sobreSeleccion: Color,
)

val Claros = ColoresExtra(
    tinta = Color(0xFF0F172A), apagado = Color(0xFF475569), fondo = Color(0xFFF1F5F9), superficie = Color(0xFFFFFFFF),
    tarjetaFuerte = Color(0xFF1E3A8A), sobreFuerte = Color.White, marcador = Color(0xFF1D4ED8), sobreMarcador = Color.White,
    urgente = Color(0xFFB91C1C), pagado = Color(0xFF047857), borde = Color(0xFFCBD5E1), linea = Color(0xFFE2E8F0), relleno = Color(0xFFE8EDF4),
    seleccion = Color(0xFFDBEAFE), sobreSeleccion = Color(0xFF1E3A8A),
)

val Oscuros = ColoresExtra(
    tinta = Color(0xFFF1F5F9), apagado = Color(0xFF94A3B8), fondo = Color(0xFF0B1222), superficie = Color(0xFF172036),
    tarjetaFuerte = Color(0xFF1E3A8A), sobreFuerte = Color.White, marcador = Color(0xFF60A5FA), sobreMarcador = Color(0xFF0B1222),
    urgente = Color(0xFFF87171), pagado = Color(0xFF34D399), borde = Color(0xFF334155), linea = Color(0xFF22304A), relleno = Color(0xFF22304A),
    seleccion = Color(0xFF1E3A8A), sobreSeleccion = Color(0xFFF1F5F9),
)

val LocalColores = staticCompositionLocalOf { Claros }

val Plex = FontFamily(
    Font(R.font.plex_sans_400, FontWeight.Normal),
    Font(R.font.plex_sans_500, FontWeight.Medium),
    Font(R.font.plex_sans_600, FontWeight.SemiBold),
    Font(R.font.plex_sans_700, FontWeight.Bold),
)

// Cifras tabulares: los montos se alinean y no "bailan" al animarse
private const val CIFRAS = "tnum"

object Texto {
    val montoXl = TextStyle(fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 52.sp, fontFeatureSettings = CIFRAS, letterSpacing = (-0.5).sp)
    val titulo = TextStyle(fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.25).sp)
    val subtitulo = TextStyle(fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp)
    val monto = TextStyle(fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, fontFeatureSettings = CIFRAS)
    val cuerpo = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
    val normal = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp)
    val secundario = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    val etiqueta = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp)
}

/** Ritmo de 4/8 dp y radios de contenedor M3 Expressive (16–24). */
object Espacio {
    val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp
    val radioS = 12.dp; val radioM = 16.dp; val radioL = 24.dp
}

/** Tokens de movimiento: curva enfatizada de M3; las salidas son más rápidas que las entradas. */
object Movimiento {
    val enfatizada = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val corto = 150
    const val medio = 300
    const val largo = 450
}

@Composable
fun TemaCuentasClaras(tema: Tema, contenido: @Composable () -> Unit) {
    val oscuro = when (tema) { Tema.CLARO -> false; Tema.OSCURO -> true; Tema.AUTOMATICO -> isSystemInDarkTheme() }
    val c = if (oscuro) Oscuros else Claros
    val esquema = if (oscuro) {
        darkColorScheme(primary = c.marcador, onPrimary = c.sobreMarcador, background = c.fondo, onBackground = c.tinta,
            surface = c.superficie, onSurface = c.tinta, onSurfaceVariant = c.apagado, outline = c.borde, error = c.urgente, secondary = c.tinta,
            surfaceContainerHigh = c.superficie, surfaceContainerLow = c.superficie, surfaceContainer = c.superficie)
    } else {
        lightColorScheme(primary = c.marcador, onPrimary = c.sobreMarcador, background = c.fondo, onBackground = c.tinta,
            surface = c.superficie, onSurface = c.tinta, onSurfaceVariant = c.apagado, outline = c.borde, error = c.urgente, secondary = c.tinta,
            surfaceContainerHigh = c.superficie, surfaceContainerLow = c.superficie, surfaceContainer = c.superficie)
    }
    // Diálogos, selectores de fecha y menús del sistema también usan Plex
    val base = Typography()
    val tipo = base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = Plex), displayMedium = base.displayMedium.copy(fontFamily = Plex),
        displaySmall = base.displaySmall.copy(fontFamily = Plex), headlineLarge = base.headlineLarge.copy(fontFamily = Plex),
        headlineMedium = base.headlineMedium.copy(fontFamily = Plex), headlineSmall = base.headlineSmall.copy(fontFamily = Plex),
        titleLarge = Texto.titulo, titleMedium = Texto.subtitulo, titleSmall = Texto.cuerpo,
        bodyLarge = Texto.normal, bodyMedium = Texto.normal, bodySmall = Texto.secundario,
        labelLarge = Texto.cuerpo, labelMedium = Texto.etiqueta, labelSmall = Texto.etiqueta,
    )
    CompositionLocalProvider(LocalColores provides c) {
        MaterialTheme(colorScheme = esquema, typography = tipo, content = contenido)
    }
}
