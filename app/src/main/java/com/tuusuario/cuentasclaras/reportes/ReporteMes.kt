package com.tuusuario.cuentasclaras.reportes

import android.content.res.Resources
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 1.15: reporte del mes en PDF (tamaño carta) con PdfDocument de la plataforma. Siempre con montos reales. */
object ReporteMes {
    private const val ANCHO = 612
    private const val ALTO = 792
    private const val MARGEN = 48f

    fun generar(r: Resources, ag: Agenda, hoy: LocalDate): ByteArray {
        val doc = PdfDocument()
        val titulo = Paint().apply { textSize = 22f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val sub = Paint().apply { textSize = 14f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val texto = Paint().apply { textSize = 11f; isAntiAlias = true }
        val gris = Paint(texto).apply { color = 0xFF687089.toInt() }
        fun pesos(c: Long) = Dinero.formatear(c, real = true)

        var numero = 0
        var pagina: PdfDocument.Page? = null
        var y = 0f
        fun nueva() {
            pagina?.let(doc::finishPage)
            pagina = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, ++numero).create())
            y = MARGEN
        }
        fun espacio(alto: Float) { if (y + alto > ALTO - MARGEN) nueva() }
        fun linea(izq: String, der: String? = null, p: Paint = texto) {
            espacio(16f); y += 16f
            pagina!!.canvas.drawText(izq, MARGEN, y, p)
            if (der != null) pagina!!.canvas.drawText(der, ANCHO - MARGEN, y, Paint(p).apply { textAlign = Paint.Align.RIGHT })
        }
        fun seccion(t: String) { espacio(40f); y += 12f; linea(t, p = sub) }

        nueva()
        y += 8f; pagina!!.canvas.drawText(r.getString(R.string.reporte_titulo, Formato.mesTitulo(r, hoy), hoy.year), MARGEN, y + 14f, titulo); y += 22f
        linea(r.getString(R.string.reporte_generado, Formato.fechaLarga(r, hoy)), p = gris)

        seccion(r.getString(R.string.reporte_totales))
        ag.queda(hoy)?.let { q ->
            linea(r.getString(R.string.reporte_ganas), pesos(q.ingresos))
            linea(r.getString(R.string.reporte_pagos), pesos(q.pagos))
            linea(r.getString(R.string.reporte_gastos), pesos(q.gastos))
            linea(r.getString(R.string.reporte_queda), pesos(q.queda), sub)
        } ?: linea(r.getString(R.string.reporte_gastos), pesos(ag.resumenGastos(hoy).totalMes))

        val porCat = ag.gastadoPorCategoria(hoy).toList().sortedByDescending { it.second }
        if (porCat.isNotEmpty()) {
            seccion(r.getString(R.string.reporte_categorias))
            val nombres = ag.categorias.associate { it.id to it.nombre }
            val total = porCat.sumOf { it.second }.coerceAtLeast(1)
            porCat.forEach { (cat, m) -> linea("${cat?.let(nombres::get) ?: r.getString(R.string.sin_categoria)} (${m * 100 / total} %)", pesos(m)) }
        }

        val pagos = ag.cobrosEntre(hoy.withDayOfMonth(1), hoy.with(TemporalAdjusters.lastDayOfMonth())).sortedBy { it.fecha }
        if (pagos.isNotEmpty()) {
            seccion(r.getString(R.string.reporte_pagos_mes))
            pagos.forEach { linea("${it.fecha.dayOfMonth}  ${it.nombre}", pesos(it.montoCentavos)) }
        }

        ag.porEtiqueta(hoy).takeIf { it.isNotEmpty() }?.let { et ->
            seccion(r.getString(R.string.etiquetas))
            et.forEach { (e, m) -> linea("#$e", pesos(m)) }
        }

        linea("")
        linea(r.getString(R.string.reporte_pie), p = gris)
        doc.finishPage(pagina)
        return ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
    }
}
