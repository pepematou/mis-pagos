package com.tuusuario.cuentasclaras.widget

import android.app.WallpaperManager
import android.app.WallpaperColors
import android.content.Context
import android.os.Build
import androidx.core.graphics.ColorUtils
import com.tuusuario.cuentasclaras.dominio.Dinero

/**
 * 1.16: los widgets no tienen fondo; el texto se pinta oscuro sobre fondos de pantalla claros y claro sobre oscuros.
 * El acento sale de los colores del sistema (Material You) desde Android 12.
 */
object ColoresWidget {
    data class Colores(val texto: Int, val apagado: Int, val acento: Int, val urgente: Int)

    /** [fondoClaro]: el fondo de pantalla admite texto oscuro. [acento]: color del sistema, o null antes de Android 12. */
    fun elegir(fondoClaro: Boolean, acento: Int?): Colores =
        if (fondoClaro) Colores(0xFF0F172A.toInt(), 0xFF334155.toInt(), acento ?: 0xFF1D4ED8.toInt(), 0xFFB91C1C.toInt())
        else Colores(0xFFFFFFFF.toInt(), 0xE6E2E8F0.toInt(), acento ?: 0xFF93C5FD.toInt(), 0xFFFCA5A5.toInt())

    /** Android 12+ trae la pista; antes se decide por la luminancia del color principal del fondo. */
    fun fondoClaro(hints: Int?, principal: Int?): Boolean = when {
        hints != null -> hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
        principal != null -> ColorUtils.calculateLuminance(principal) > 0.5
        else -> false
    }

    fun de(ctx: Context): Colores {
        val colores = if (Build.VERSION.SDK_INT >= 27) runCatching { WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull() else null
        val claro = fondoClaro(
            if (Build.VERSION.SDK_INT >= 31) colores?.colorHints else null,
            if (Build.VERSION.SDK_INT >= 27) colores?.primaryColor?.toArgb() else null,
        )
        val acento = if (Build.VERSION.SDK_INT >= 31) ctx.getColor(if (claro) android.R.color.system_accent1_700 else android.R.color.system_accent1_200) else null
        return elegir(claro, acento)
    }
}

/** En el widget el modo privado tapa siempre, aunque en la app se hayan revelado los montos. */
fun montoWidget(centavos: Long, privado: Boolean) = if (privado) "$••••" else Dinero.formatear(centavos, conCentavos = false, real = true)
