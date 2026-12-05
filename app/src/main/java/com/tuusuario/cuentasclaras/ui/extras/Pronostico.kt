package com.tuusuario.cuentasclaras.ui.extras

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.dominio.Analisis
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import com.tuusuario.cuentasclaras.ui.componentes.CampoMonto
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.GrupoChips
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.Tarjeta
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

/** 1.13: saldo de los próximos 90 días y "¿puedo comprarlo?". */
@Composable
fun PronosticoScreen(volver: () -> Unit, abrirIngresos: () -> Unit, registrarCompra: () -> Unit, vm: ExtrasViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val hoy = vm.hoy()
    var precio by rememberSaveable { mutableStateOf("") }
    var meses by rememberSaveable { mutableStateOf(1) }
    val centavos = Dinero.leer(precio)
    val base = remember(ag) { Analisis.pronostico(ag, hoy) }
    // "hoy" en vez de la fecha de hoy
    val cuando: @Composable (java.time.LocalDate) -> String = { d -> if (d == hoy) stringResource(R.string.hoy_min) else stringResource(R.string.el_fecha, Formato.fechaLarga(r, d)) }
    val Cuando: @Composable (java.time.LocalDate) -> String = { d -> if (d == hoy) stringResource(R.string.hoy) else stringResource(R.string.El_fecha, Formato.fechaLarga(r, d)) }
    val conCompra = remember(ag, centavos, meses) { centavos?.let { Analisis.pronostico(ag, hoy, extra = Analisis.cargosCompra(it, meses, hoy)) } }

    Column(Modifier.fillMaxSize()) {
        TituloPantalla(null, stringResource(R.string.pronostico), volver = volver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MargenPantalla), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
            Spacer(Modifier.height(Espacio.s))
            if (base == null) {
                Text(stringResource(R.string.pronostico_sin_fecha), style = Texto.cuerpo, color = c.apagado)
                BotonSecundario(stringResource(R.string.ingresos), abrirIngresos)
                return@Column
            }
            Tarjeta {
                val mostrar = conCompra ?: base
                val corto = mostrar.primerNegativo
                Text(
                    if (corto != null) stringResource(R.string.pronostico_corto, Cuando(corto.fecha), Dinero.formatear(-corto.saldo, false))
                    else stringResource(R.string.pronostico_bien, Dinero.formatear(mostrar.minimo.saldo, false), cuando(mostrar.minimo.fecha)),
                    style = Texto.subtitulo, color = if (corto != null) c.urgente else c.pagado,
                )
                Spacer(Modifier.height(Espacio.m))
                Grafica(base, conCompra)
                Spacer(Modifier.height(Espacio.s))
                Text(stringResource(R.string.pronostico_supuestos, Dinero.formatear(base.gastoDiario, false)), style = Texto.secundario, color = c.apagado)
            }
            Tarjeta {
                Text(stringResource(R.string.puedo_comprarlo), style = Texto.subtitulo, color = c.tinta)
                Text(stringResource(R.string.puedo_comprarlo_desc), style = Texto.secundario, color = c.apagado)
                Spacer(Modifier.height(Espacio.m))
                CampoMonto(stringResource(R.string.precio), precio, { precio = it }, null)
                Spacer(Modifier.height(Espacio.s))
                GrupoChips(null, listOf(1 to stringResource(R.string.contado), 3 to stringResource(R.string.n_meses, 3), 6 to stringResource(R.string.n_meses, 6), 12 to stringResource(R.string.n_meses, 12)), meses, { meses = it })
                conCompra?.let { p ->
                    Spacer(Modifier.height(Espacio.s))
                    val corto = p.primerNegativo
                    Text(
                        if (corto == null) stringResource(R.string.si_alcanza, Dinero.formatear(p.minimo.saldo, false), cuando(p.minimo.fecha))
                        else stringResource(R.string.no_alcanza, Cuando(corto.fecha), Dinero.formatear(-corto.saldo, false)),
                        style = Texto.cuerpo, color = if (corto == null) c.pagado else c.urgente,
                    )
                    if (meses > 1) TextoBoton(stringResource(R.string.registrar_compra_meses), registrarCompra)
                }
            }
            Spacer(Modifier.height(Espacio.l))
        }
    }
}

@Composable
private fun TextoBoton(texto: String, accion: () -> Unit) =
    androidx.compose.material3.TextButton(accion) { Text(texto, color = LocalColores.current.marcador) }

/** Línea del saldo; la de la compra se dibuja encima con guiones. El cero se marca para ver cuándo se cruza. */
@Composable
private fun Grafica(base: Analisis.Pronostico, otra: Analisis.Pronostico?) {
    val c = LocalColores.current
    val todos = base.dias.map { it.saldo } + (otra?.dias?.map { it.saldo } ?: emptyList())
    val max = maxOf(todos.max(), 0L).toFloat()
    val min = minOf(todos.min(), 0L).toFloat()
    val rango = (max - min).takeIf { it > 0f } ?: 1f
    val descripcion = stringResource(R.string.pronostico_grafica, Dinero.formatear(base.dias.last().saldo, false))
    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = descripcion }) {
        fun y(v: Long) = size.height * (1f - (v - min) / rango)
        fun x(i: Int) = size.width * i / (base.dias.size - 1).coerceAtLeast(1)
        drawLine(c.linea, Offset(0f, y(0)), Offset(size.width, y(0)), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        base.dias.forEachIndexed { i, d -> if (d.ingreso) drawCircle(c.pagado, 5.dp.toPx(), Offset(x(i), y(d.saldo))) }
        fun linea(p: Analisis.Pronostico, color: Color, guiones: Boolean) {
            val path = Path()
            p.dias.forEachIndexed { i, d -> if (i == 0) path.moveTo(x(i), y(d.saldo)) else path.lineTo(x(i), y(d.saldo)) }
            drawPath(path, color, style = Stroke(3.dp.toPx(), pathEffect = if (guiones) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null))
        }
        linea(base, c.marcador, false)
        otra?.let { linea(it, if (it.primerNegativo != null) c.urgente else c.pagado, true) }
    }
}
