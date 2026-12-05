package com.tuusuario.cuentasclaras.ui.resumen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.Tarjeta
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import java.time.LocalDate

/** 1.15: lo gastado por categoría los últimos 6 meses; el mes actual resaltado. */
@Composable
fun TarjetaTendencias(a: Agenda, hoy: LocalDate, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val t = remember(a, hoy) { a.tendencias(hoy) }
    val conDatos = a.categorias.filter { cat -> t.de(cat.id).any { it > 0 } }
    if (conDatos.isEmpty()) return
    var elegida by rememberSaveable { mutableStateOf(conDatos.first().id) }
    val cat = conDatos.firstOrNull { it.id == elegida } ?: conDatos.first()
    val valores = t.de(cat.id)
    val subida = remember(a, hoy) { a.subidas(hoy) }.firstOrNull { it.categoria.id == cat.id }
    val meses = t.meses.map { Formato.mesTitulo(r, it.atDay(1)).take(3) }
    val descripcion = meses.zip(valores).joinToString(", ") { (m, v) -> "$m ${Dinero.formatear(v, false)}" }
    Tarjeta(modifier) {
        Text(stringResource(R.string.tendencias), style = Texto.subtitulo, color = c.tinta)
        GrupoChips(null, conDatos.map { it.id to it.nombre }, cat.id, { elegida = it })
        Spacer(Modifier.height(Espacio.m))
        val max = (valores.maxOrNull() ?: 0L).coerceAtLeast(1).toFloat()
        Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = descripcion }) {
            val ancho = size.width / valores.size
            valores.forEachIndexed { i, v ->
                val alto = size.height * v / max
                drawRoundRect(
                    if (i == valores.lastIndex) c.marcador else c.relleno,
                    Offset(i * ancho + ancho * 0.15f, size.height - alto), Size(ancho * 0.7f, alto), CornerRadius(4.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            meses.forEach { Text(it, Modifier.weight(1f), style = Texto.secundario, color = c.apagado, textAlign = TextAlign.Center) }
        }
        Spacer(Modifier.height(Espacio.s))
        if (subida != null) Text(
            stringResource(R.string.tendencia_subio, Dinero.formatear(subida.actual, false), cat.nombre, ((subida.actual - subida.promedio) * 100 / subida.promedio).toInt()),
            style = Texto.cuerpo, color = c.urgente,
        ) else Text(stringResource(R.string.tendencia_mes, Dinero.formatear(valores.last(), false)), style = Texto.cuerpo, color = c.tinta)
    }
}
