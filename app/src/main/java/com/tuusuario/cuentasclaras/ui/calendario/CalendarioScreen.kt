package com.tuusuario.cuentasclaras.ui.calendario

import com.tuusuario.cuentasclaras.datos.repositorio.PagoTarjetaVista
import com.tuusuario.cuentasclaras.dominio.fechas.CalculadoraFechas
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.ui.componentes.RenglonTarjeta
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.CalendarioMes
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import com.tuusuario.cuentasclaras.ui.componentes.RenglonCobro
import com.tuusuario.cuentasclaras.ui.componentes.Seccion
import com.tuusuario.cuentasclaras.ui.componentes.TituloPantalla
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class CalendarioViewModel @Inject constructor(private val repo: Repositorio) : ViewModel() {
    val agenda = repo.agenda.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Agenda())
    fun hoy() = repo.hoy()
    fun pagarTarjeta(t: PagoTarjetaVista) = viewModelScope.launch { repo.pagarTarjeta(t.metodoId, t.periodo.limite) }
}

/** RF-10: cuadrícula del mes, un punto por día con cobro; al tocar un día se listan sus cobros y el total. */
@Composable
fun CalendarioScreen(abrirDetalle: (Long) -> Unit, abrirTarjetas: () -> Unit = {}, vm: CalendarioViewModel = hiltViewModel()) {
    val ag by vm.agenda.collectAsStateWithLifecycle()
    val c = LocalColores.current
    val r = LocalContext.current.resources
    var hoy by remember { mutableStateOf(vm.hoy()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hoy = vm.hoy() }
    var mes by remember { mutableStateOf(YearMonth.from(hoy)) }
    var dia by remember { mutableStateOf<LocalDate?>(hoy) }
    val cobrosMes = remember(ag, mes) { ag.cobrosEntre(mes.atDay(1), mes.atEndOfMonth()) }
    val delDia = cobrosMes.filter { it.fecha == dia }
    val tarjetasDia = remember(ag, dia, hoy) { dia?.let { ag.pagosTarjetaEn(it, hoy) }.orEmpty() }
    val cambiarMes = { n: Long -> mes = mes.plusMonths(n); dia = null }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
        item {
            TituloPantalla(null, "${Formato.mesTitulo(r, mes.atDay(1))} ${mes.year}") {
                IconButton({ cambiarMes(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.mes_anterior), tint = LocalColores.current.tinta) }
                IconButton({ cambiarMes(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.mes_siguiente), tint = LocalColores.current.tinta) }
            }
        }
        item {
            var arrastre = 0f
            Box(Modifier.padding(horizontal = Espacio.l).pointerInput(Unit) {
                // §10.4: deslizar horizontal cambia de mes
                detectHorizontalDragGestures(onDragEnd = { if (arrastre < -120) cambiarMes(1) else if (arrastre > 120) cambiarMes(-1); arrastre = 0f }) { _, d -> arrastre += d }
            }) {
                AnimatedContent(
                    mes, label = "mes",
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally { dir * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -dir * it / 3 } + fadeOut())
                    },
                ) { m ->
                    val dias = remember(ag, m) { ag.cobrosEntre(m.atDay(1), m.atEndOfMonth()).map { it.fecha.dayOfMonth }.toSet() + ag.diasLimiteEn(m) }
                    CalendarioMes(m, dias, dia, hoy, { dia = it })
                }
            }
        }
        if (dia != null) {
            item {
                Row(Modifier.padding(horizontal = Espacio.l), verticalAlignment = Alignment.CenterVertically) {
                    Seccion(Formato.fechaConDia(r, dia!!).replaceFirstChar { it.uppercase() }, Modifier.weight(1f))
                    if (delDia.isNotEmpty()) Text(stringResource(R.string.total_x, Dinero.formatear(delDia.sumOf { it.montoCentavos }, false)), style = Texto.secundario, color = c.apagado)
                }
            }
            if (delDia.isEmpty() && tarjetasDia.isEmpty()) item { Text(stringResource(R.string.sin_cobros_dia), color = c.apagado, modifier = Modifier.padding(horizontal = Espacio.l)) }
            items(tarjetasDia, key = { "t${it.metodoId}" }) { t ->
                Box(Modifier.padding(horizontal = Espacio.l)) { RenglonTarjeta(t, hoy, onPagar = { vm.pagarTarjeta(t) }, onClick = abrirTarjetas) }
            }
            items(delDia) { cobro ->
                Box(Modifier.padding(horizontal = Espacio.l)) {
                    RenglonCobro(cobro, hoy, onClick = { cobro.suscripcionId?.let(abrirDetalle) }, onPagar = null)
                }
            }
        }
        item {
            Text(
                stringResource(R.string.total_mes_x, Dinero.formatear(cobrosMes.sumOf { it.montoCentavos }, false)),
                style = Texto.secundario, color = c.apagado, modifier = Modifier.padding(horizontal = Espacio.l, vertical = Espacio.m),
            )
        }
        // 1.10: lo anual y semestral de los próximos 6 meses (predial, tenencia, seguros…)
        val grandes = ag.pagosGrandes(hoy)
        if (grandes.isNotEmpty()) {
            item {
                Row(Modifier.padding(horizontal = Espacio.l), verticalAlignment = Alignment.CenterVertically) {
                    Seccion(stringResource(R.string.pagos_grandes), Modifier.weight(1f))
                    Text(stringResource(R.string.pagos_grandes_total, Dinero.formatear(grandes.sumOf { it.montoCentavos }, false)), style = Texto.secundario, color = c.apagado)
                }
            }
            items(grandes, key = { "g" + it.suscripcionId + it.fecha }) { cobro ->
                Box(Modifier.padding(horizontal = Espacio.l)) {
                    RenglonCobro(cobro, hoy, onClick = { cobro.suscripcionId?.let(abrirDetalle) }, onPagar = null)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
