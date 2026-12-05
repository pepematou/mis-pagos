package com.tuusuario.cuentasclaras.ui.componentes

import android.content.res.Resources
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Fechas en español de México sin depender de cómo formatee cada versión de Android (RNF-09). */
object Formato {
    fun mesCorto(r: Resources, f: LocalDate): String = r.getStringArray(R.array.meses_cortos)[f.monthValue - 1]
    fun mes(r: Resources, f: LocalDate): String = r.getStringArray(R.array.meses)[f.monthValue - 1]
    fun mesTitulo(r: Resources, f: LocalDate): String = mes(r, f).replaceFirstChar { it.uppercase() }

    /** "15 de noviembre" */
    fun fechaLarga(r: Resources, f: LocalDate): String = r.getString(R.string.fecha_larga, f.dayOfMonth, mes(r, f))

    /** "15 de noviembre de 2027" */
    fun fechaConAnio(r: Resources, f: LocalDate): String = r.getString(R.string.fecha_con_anio, f.dayOfMonth, mes(r, f), f.year)

    /** "lunes 9 de noviembre" */
    fun fechaConDia(r: Resources, f: LocalDate): String =
        r.getString(R.string.fecha_con_dia, r.getStringArray(R.array.dias_semana)[f.dayOfWeek.value - 1], f.dayOfMonth, mes(r, f))

    /** "Hoy", "Mañana", "En 5 días", "Hace 2 días" */
    fun relativo(r: Resources, f: LocalDate, hoy: LocalDate): String {
        val d = ChronoUnit.DAYS.between(hoy, f).toInt()
        return when {
            d == 0 -> r.getString(R.string.hoy)
            d == 1 -> r.getString(R.string.manana)
            d > 1 -> r.getQuantityString(R.plurals.en_dias, d, d)
            else -> r.getQuantityString(R.plurals.hace_dias, -d, -d)
        }
    }

    fun frecuencia(r: Resources, f: Frecuencia): String = r.getStringArray(R.array.frecuencias)[f.ordinal]

    /** Para TalkBack: "219 pesos" en vez de "$219.00" (§10.7). */
    fun montoHablado(r: Resources, centavos: Long): String {
        if (com.tuusuario.cuentasclaras.dominio.Dinero.oculto) return r.getString(R.string.monto_oculto) // 1.15 modo privado
        val pesos = centavos / 100
        val cent = centavos % 100
        return if (cent == 0L) r.getString(R.string.monto_hablado, "%,d".format(java.util.Locale.US, pesos))
        else r.getString(R.string.monto_hablado_centavos, "%,d".format(java.util.Locale.US, pesos), cent)
    }
}
