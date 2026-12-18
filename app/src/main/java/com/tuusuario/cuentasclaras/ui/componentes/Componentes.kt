package com.tuusuario.cuentasclaras.ui.componentes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.repositorio.CobroVista
import com.tuusuario.cuentasclaras.datos.repositorio.PagoTarjetaVista
import com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Movimiento
import com.tuusuario.cuentasclaras.ui.tema.Texto
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Monto que rueda hasta su nuevo valor (§10.6); respeta la escala de animación del sistema. */
@Composable
fun montoAnimado(centavos: Long): Long {
    val animado by animateFloatAsState(centavos.toFloat(), tween(Movimiento.largo, easing = Movimiento.enfatizada), label = "monto")
    return animado.toLong()
}

/** Interruptor con buen contraste también apagado (WCAG 1.4.11). */
@Composable
fun coloresSwitch() = LocalColores.current.let { c ->
    SwitchDefaults.colors(
        checkedTrackColor = c.marcador, checkedThumbColor = c.sobreMarcador,
        uncheckedTrackColor = c.superficie, uncheckedThumbColor = c.apagado, uncheckedBorderColor = c.apagado,
    )
}

@Composable
fun TituloPantalla(sobre: String?, titulo: String, modifier: Modifier = Modifier, volver: (() -> Unit)? = null, accion: @Composable (() -> Unit)? = null) {
    val c = LocalColores.current
    // 1.9.0 Sunbringer: barra negra con ✦ dorado y cinta de precaución
    if (c.sunbringer) return BarraSun(modifier) {
        if (volver != null) IconButton(volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = LocalColores.current.tinta) }
        else Destello(Modifier.padding(horizontal = Espacio.s), tam = 24)
        Column(Modifier.weight(1f)) {
            val cb = LocalColores.current
            if (sobre != null) Text(sobre, style = Texto.secundario, color = cb.apagado)
            Text(titulo, style = Texto.titulo, color = cb.tinta, modifier = Modifier.semantics { heading() })
        }
        accion?.invoke()
    }
    Row(modifier.fillMaxWidth().padding(horizontal = Espacio.l, vertical = Espacio.m), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (sobre != null) Text(sobre, style = Texto.secundario, color = c.apagado)
            Text(titulo, style = Texto.titulo, color = c.tinta, modifier = Modifier.semantics { heading() })
        }
        accion?.invoke()
    }
}

/** RF-09: tarjeta del total con número que rueda (§10.6). Las animaciones respetan la escala de animación del sistema. */
@Composable
/** [compacta] (1.16): para ponerla junto a otra en una fila; quien llama pone el margen y el ancho. */
fun TarjetaTotal(etiqueta: String, montoCentavos: Long, detalle: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, pista: String? = null, compacta: Boolean = false, avance: Float? = null) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    if (c.sunbringer) return BannerTotal(etiqueta, montoCentavos, detalle, "$etiqueta ${Formato.montoHablado(r, montoCentavos)}. $detalle", modifier, onClick, pista)
    Column(
        modifier.fillMaxWidth().padding(horizontal = if (compacta) 0.dp else Espacio.l)
            // 1.8.1: en Cristal, vidrio azul a índigo (88 %: el texto blanco al 85 % sigue arriba de 4.5:1)
            .then(if (c.vidrio) Modifier.superficie(c, RoundedCornerShape(Espacio.radioL), Color(0xFF2E3AAE).copy(alpha = 0.88f))
                else Modifier.clip(RoundedCornerShape(Espacio.radioL)).background(c.tarjetaFuerte))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier)
            .padding(if (compacta) Espacio.m else Espacio.l)
            .clearAndSetSemantics { contentDescription = "$etiqueta ${Formato.montoHablado(r, montoCentavos)}. $detalle" },
    ) {
        Text(etiqueta, style = Texto.secundario, color = c.sobreFuerte.copy(alpha = 0.85f))
        Spacer(Modifier.height(Espacio.xs))
        val texto = Dinero.formatear(montoAnimado(montoCentavos), conCentavos = false)
        Text(
            texto, color = c.sobreFuerte, maxLines = 1,
            style = Texto.montoXl.copy(fontSize = if (compacta) (if (texto.length > 8) 24.sp else 30.sp) else if (texto.length > 9) 36.sp else 48.sp), // §10.5 montos grandes
        )
        Spacer(Modifier.height(Espacio.s))
        AnimatedContent(detalle, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "detalle") {
            Text(it, style = Texto.secundario, color = c.sobreFuerte.copy(alpha = 0.85f))
        }
        // 1.16: avance contra el presupuesto del mes; al pasarse, color de alerta
        if (avance != null) androidx.compose.material3.LinearProgressIndicator(
            progress = { avance.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = Espacio.s).height(6.dp).clip(RoundedCornerShape(3.dp)),
            // La tarjeta siempre es oscura: rojo claro para que se vea en todos los estilos
            color = if (avance >= 1f) Color(0xFFFF8A80) else c.sobreFuerte, trackColor = c.sobreFuerte.copy(alpha = 0.25f), drawStopIndicator = {},
        )
        // 1.8.1: que se note que la tarjeta se puede tocar
        if (pista != null) Text(pista, style = Texto.etiqueta, color = c.sobreFuerte, modifier = Modifier.padding(top = Espacio.s))
    }
}

@Composable
fun TalonFecha(fecha: LocalDate, resaltado: Boolean) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    Column(
        Modifier.width(44.dp).clip(RoundedCornerShape(Espacio.radioS)).background(if (resaltado) c.marcador else c.relleno).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${fecha.dayOfMonth}", style = Texto.monto.copy(fontSize = 18.sp), color = if (resaltado) c.sobreMarcador else c.tinta)
        Text(Formato.mesCorto(r, fecha), style = Texto.etiqueta.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = if (resaltado) c.sobreMarcador else c.apagado)
    }
}

/** §10.3 RenglonCobro: normal, próximo (≤3 días), vencido y pagado. Deslizar a la izquierda paga (§10.4). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun RenglonCobro(
    cobro: CobroVista,
    hoy: LocalDate,
    onClick: () -> Unit,
    onPagar: (() -> Unit)?,
    menu: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val dias = ChronoUnit.DAYS.between(hoy, cobro.fecha)
    val vencido = cobro.estado == EstadoCobro.VENCIDO
    val pagado = cobro.estado == EstadoCobro.PAGADO
    val proximo = !pagado && !vencido && dias in 0..3
    var menuAbierto by remember { mutableStateOf(false) }
    // 1.8.1: "Ya lo pagué" también en el menú ⋮, para quien no sabe deslizar
    val opciones = if (onPagar != null && !pagado && !vencido && cobro.cobroId != null) listOf(stringResource(R.string.ya_lo_pague) to onPagar) + menu else menu

    val subtitulo = when {
        vencido -> stringResource(R.string.vencido_confirmar)
        pagado -> stringResource(R.string.pagado)
        cobro.compraId != null -> stringResource(R.string.pago_n_de_m, cobro.numeroPago, cobro.totalPagos) + " · " + Formato.relativo(r, cobro.fecha, hoy)
        cobro.domiciliado -> stringResource(R.string.domiciliado_corto) + " · " + Formato.relativo(r, cobro.fecha, hoy)
        else -> Formato.relativo(r, cobro.fecha, hoy)
    }
    val frase = stringResource(R.string.renglon_hablado, cobro.nombre, Formato.montoHablado(r, cobro.montoCentavos), subtitulo, Formato.fechaLarga(r, cobro.fecha))

    val contenido: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM))
                .combinedClickable(onClick = onClick, onLongClick = if (opciones.isNotEmpty()) ({ menuAbierto = true }) else null, role = Role.Button)
                .heightIn(min = 64.dp).padding(Espacio.m)
                .semantics(mergeDescendants = true) { contentDescription = frase },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TalonFecha(cobro.fecha, proximo)
            Spacer(Modifier.width(Espacio.m))
            Column(Modifier.weight(1f)) {
                Text(cobro.nombre, style = Texto.cuerpo, color = c.tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitulo, style = Texto.secundario, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = when { vencido || proximo -> c.urgente; pagado -> c.pagado; else -> c.apagado },
                )
            }
            Spacer(Modifier.width(Espacio.s))
            if (vencido && onPagar != null) {
                TextButton(onClick = onPagar) { Text(stringResource(R.string.confirmar), style = Texto.etiqueta) }
            } else {
                val monto = Dinero.formatear(cobro.montoCentavos, conCentavos = cobro.montoCentavos % 100 != 0L)
                if (c.sunbringer) PestanaPrecio(monto) else Text(monto, style = Texto.monto, color = c.tinta)
            }
            if (opciones.isNotEmpty()) Box {
                IconButton({ menuAbierto = true }, Modifier.size(40.dp)) { Icon(Icons.Filled.MoreVert, stringResource(R.string.mas_opciones), tint = c.apagado, modifier = Modifier.size(20.dp)) }
                DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                    opciones.forEach { (t, a) -> DropdownMenuItem(text = { Text(t) }, onClick = { menuAbierto = false; a() }) }
                }
            }
        }
    }

    if (onPagar == null || pagado || vencido || cobro.cobroId == null) {
        contenido()
    } else {
        val estado = rememberSwipeToDismissBoxState(confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) onPagar()
            false // el renglón se acomoda solo cuando la lista se actualiza
        })
        SwipeToDismissBox(
            state = estado, enableDismissFromStartToEnd = false,
            backgroundContent = {
                Box(Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(Espacio.radioM)).background(c.pagado).padding(horizontal = Espacio.l), contentAlignment = Alignment.CenterEnd) {
                    Text(stringResource(R.string.pagado), color = c.fondo, style = Texto.cuerpo)
                }
            },
        ) { contenido() }
    }
}

/** 1.4: pago de la tarjeta completa en Inicio y Calendario. Deslizar a la izquierda o "Ya la pagué" la marca pagada. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RenglonTarjeta(t: PagoTarjetaVista, hoy: LocalDate, onPagar: () -> Unit, onClick: () -> Unit, abrirMeses: (() -> Unit)? = null) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val vencida = t.estado == VentanaTarjeta.Estado.Vencida
    val urgente = vencida || t.estado == VentanaTarjeta.Estado.UltimoDia ||
        (t.estado as? VentanaTarjeta.Estado.PorPagar)?.let { it.dias <= 3 } == true
    val subtitulo = when (t.estado) {
        VentanaTarjeta.Estado.Vencida -> stringResource(R.string.limite_vencida)
        VentanaTarjeta.Estado.UltimoDia -> stringResource(R.string.limite_hoy)
        else -> stringResource(R.string.limite_en, Formato.relativo(r, t.periodo.limite, hoy).replaceFirstChar { it.lowercase() })
    }
    val meses = t.mesesCentavos.takeIf { it > 0 }?.let { stringResource(R.string.incluye_meses, Dinero.formatear(it, conCentavos = it % 100 != 0L)) }
    val titulo = stringResource(R.string.pagar_tarjeta, t.nombre)
    val frase = stringResource(R.string.tarjeta_hablada, t.nombre, subtitulo + (meses?.let { ". $it" } ?: ""), Formato.fechaLarga(r, t.periodo.limite))
    val estado = rememberSwipeToDismissBoxState(confirmValueChange = { if (it == SwipeToDismissBoxValue.EndToStart) onPagar(); false })
    // 1.16: con abrirMeses, las compras a meses de esta fecha se despliegan dentro de la tarjeta
    var abierto by androidx.compose.runtime.saveable.rememberSaveable(t.metodoId) { mutableStateOf(false) }
    val conCompras = abrirMeses != null && t.compras.isNotEmpty()
    val forma = RoundedCornerShape(Espacio.radioM)
    SwipeToDismissBox(
        state = estado, enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(Modifier.fillMaxSize().heightIn(min = 64.dp).clip(forma).background(c.pagado).padding(horizontal = Espacio.l), contentAlignment = Alignment.CenterEnd) {
                Text(stringResource(R.string.pagado), color = c.fondo, style = Texto.cuerpo)
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().superficie(c, forma)
                .then(if (urgente) Modifier.border(1.5.dp, c.urgente, forma) else Modifier)
                .animateContentSize(),
        ) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(Espacio.m)
                    .semantics(mergeDescendants = true) { contentDescription = frase },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TalonFecha(t.periodo.limite, resaltado = !vencida)
                Spacer(Modifier.width(Espacio.m))
                Column(Modifier.weight(1f)) {
                    Text(titulo, style = Texto.cuerpo, color = c.tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitulo, style = Texto.secundario, color = if (urgente) c.urgente else c.apagado)
                    if (meses != null && !conCompras) Text(meses, style = Texto.secundario, color = c.apagado)
                }
                TextButton(onClick = onPagar, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ya_la_pague), style = Texto.etiqueta, color = c.marcador) }
            }
            if (conCompras) {
                val accion = if (abierto) stringResource(R.string.ocultar_compras_meses, t.nombre)
                    else androidx.compose.ui.res.pluralStringResource(R.plurals.ver_compras_meses, t.compras.size, t.compras.size)
                androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = Espacio.m), color = c.apagado.copy(alpha = 0.2f))
                // Ficha con el total a meses: se toca para abrir o cerrar la lista
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = accion) { abierto = !abierto }
                        .padding(horizontal = Espacio.m)
                        .semantics(mergeDescendants = true) { contentDescription = accion; stateDescription = if (abierto) "abierto" else "cerrado" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.clip(RoundedCornerShape(50)).background(c.marcador.copy(alpha = 0.14f)).padding(horizontal = Espacio.s, vertical = 2.dp)) {
                        Text(androidx.compose.ui.res.pluralStringResource(R.plurals.n_meses_chip, t.compras.size, t.compras.size), style = Texto.etiqueta, color = c.marcador)
                    }
                    Spacer(Modifier.width(Espacio.s))
                    Text(Dinero.formatear(t.mesesCentavos, conCentavos = t.mesesCentavos % 100 != 0L), style = Texto.secundario, color = c.tinta, modifier = Modifier.weight(1f))
                    Icon(if (abierto) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = c.marcador)
                }
                if (abierto) Column(Modifier.padding(start = Espacio.m, end = Espacio.m, bottom = Espacio.s)) {
                    t.compras.forEach { m ->
                        val linea = stringResource(R.string.pago_n_de_m, m.numeroPago, m.totalPagos)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(Espacio.radioM)).clickable(role = Role.Button, onClick = abrirMeses!!)
                                .padding(vertical = Espacio.xs)
                                .clearAndSetSemantics { contentDescription = "${m.nombre}, $linea, ${Formato.montoHablado(r, m.montoCentavos)}" },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Raya de color como en el talón de fecha: se ve que cuelga de esta tarjeta
                            Box(Modifier.width(3.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(c.marcador))
                            Spacer(Modifier.width(Espacio.m))
                            Column(Modifier.weight(1f)) {
                                Text(m.nombre, style = Texto.cuerpo, color = c.tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(linea, style = Texto.secundario, color = c.apagado)
                                    Spacer(Modifier.width(Espacio.s))
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = { m.numeroPago.toFloat() / m.totalPagos.coerceAtLeast(1) },
                                        modifier = Modifier.width(56.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                                        color = c.marcador, trackColor = c.marcador.copy(alpha = 0.15f), drawStopIndicator = {},
                                    )
                                }
                            }
                            Text(Dinero.formatear(m.montoCentavos, conCentavos = m.montoCentavos % 100 != 0L), style = Texto.cuerpo, color = c.tinta)
                        }
                    }
                }
            }
        }
    }
}

/** "20 días para pagar" o, en tarjetas de antes, "Pago día 25". */
@Composable
fun textoRegla(m: com.tuusuario.cuentasclaras.datos.local.MetodoPago): String =
    m.diasParaPagar?.let { stringResource(R.string.dias_para_pagar_n, it) } ?: stringResource(R.string.pago_dia, m.diaLimitePago ?: 0)

/** Texto de la ventana de pago para Ajustes › Tarjetas. */
@Composable
fun textoVentana(t: PagoTarjetaVista, hoy: LocalDate): String {
    val r = LocalContext.current.resources
    val corte = Formato.fechaLarga(r, t.periodo.corte)
    return when (t.estado) {
        is VentanaTarjeta.Estado.PorPagar -> stringResource(R.string.ventana_por_pagar, corte, Formato.fechaLarga(r, t.periodo.limite), Formato.relativo(r, t.periodo.limite, hoy).lowercase())
        VentanaTarjeta.Estado.UltimoDia -> stringResource(R.string.ventana_hoy, corte)
        VentanaTarjeta.Estado.Vencida -> stringResource(R.string.ventana_vencida, Formato.fechaLarga(r, t.periodo.limite))
        VentanaTarjeta.Estado.Pagada -> stringResource(R.string.ventana_pagada, Formato.fechaLarga(r, t.periodo.siguienteCorte))
    }
}

@Composable
fun CampoTexto(
    etiqueta: String,
    valor: String,
    onCambio: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    teclado: KeyboardType = KeyboardType.Text,
    sufijo: String? = null,
    estilo: TextStyle = Texto.normal,
    maxLineas: Int = 1,
) {
    val c = LocalColores.current
    Column(modifier.fillMaxWidth()) {
        Text(etiqueta, style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(bottom = Espacio.xs))
        OutlinedTextField(
            value = valor, onValueChange = onCambio, singleLine = maxLineas == 1, maxLines = maxLineas, textStyle = estilo,
            isError = error != null, shape = RoundedCornerShape(if (c.sunbringer) 6.dp else Espacio.radioM),
            // Sin autocorrector: el teclado no debe aprender nombres de servicios, alias ni notas
            keyboardOptions = KeyboardOptions(keyboardType = teclado, autoCorrectEnabled = false),
            suffix = sufijo?.let { { Text(it, style = Texto.etiqueta, color = c.apagado) } },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.superficie, unfocusedContainerColor = c.superficie,
                errorContainerColor = if (c.sunbringer && !c.contorno.esClaro()) Color(0xFFFFF4F4) else c.superficie,
                focusedBorderColor = if (c.sunbringer) c.marcador else c.tinta, unfocusedBorderColor = if (c.sunbringer) c.contorno else c.apagado, errorBorderColor = c.urgente,
                focusedTextColor = c.tinta, unfocusedTextColor = c.tinta,
            ),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = etiqueta; if (error != null) error(error) },
        )
        if (error != null) Text(error, style = Texto.secundario, color = c.urgente, modifier = Modifier.padding(top = Espacio.xs))
    }
}

@Composable
fun CampoMonto(etiqueta: String, valor: String, onCambio: (String) -> Unit, error: String?, modifier: Modifier = Modifier) =
    CampoTexto(
        etiqueta, valor, { t -> onCambio(t.filter { it.isDigit() || it == '.' || it == ',' }.take(12)) }, modifier, error,
        KeyboardType.Decimal, "MXN", Texto.titulo,
    )

/** Fila tocable tipo "28 de noviembre ... Cambiar" del mockup. */
@Composable
fun CampoSelector(etiqueta: String, valor: String, onClick: () -> Unit, modifier: Modifier = Modifier, accion: String = stringResource(R.string.cambiar)) {
    val c = LocalColores.current
    Column(modifier.fillMaxWidth()) {
        Text(etiqueta, style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(bottom = Espacio.xs))
        Row(
            Modifier.fillMaxWidth()
                .then(if (c.sunbringer) Modifier.clip(RoundedCornerShape(6.dp)).background(c.superficie).border(2.dp, c.contorno, RoundedCornerShape(6.dp))
                    else Modifier.superficie(c, RoundedCornerShape(Espacio.radioM)).border(1.dp, c.apagado, RoundedCornerShape(Espacio.radioM)))
                .clickable(onClick = onClick, role = Role.Button, onClickLabel = accion).heightIn(min = 52.dp).padding(horizontal = Espacio.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(valor, style = Texto.normal, color = c.tinta, modifier = Modifier.weight(1f))
            Text(accion, style = Texto.secundario, color = c.apagado)
        }
    }
}

@Composable
fun <T> GrupoChips(etiqueta: String?, opciones: List<Pair<T, String>>, seleccionada: T?, onSeleccion: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Column(modifier.fillMaxWidth()) {
        if (etiqueta != null) Text(etiqueta, style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(bottom = Espacio.xs))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Espacio.s)) {
            opciones.forEach { (valor, texto) ->
                val sel = valor == seleccionada
                val fondo by animateColorAsState(if (sel) c.seleccion else c.superficie, tween(Movimiento.corto), label = "chip")
                val letra by animateColorAsState(if (sel) c.sobreSeleccion else c.tinta, tween(Movimiento.corto), label = "chipTexto")
                if (c.sunbringer) Box(
                    // .chip inclinado: elegido azul, el resto plata
                    Modifier.heightIn(min = 48.dp).semantics { selected = sel }
                        .clickable(role = Role.RadioButton) { onSeleccion(valor) }, contentAlignment = Alignment.Center,
                ) {
                    Text(texto, style = Texto.secundario.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = if (sel) c.sobreSeleccion else c.tinta,
                        modifier = Modifier.clip(FormaInclinada(8.dp)).background(if (sel) c.seleccion else c.relleno).padding(horizontal = 18.dp, vertical = 8.dp))
                } else FilterChip(
                    selected = sel, onClick = { onSeleccion(valor) },
                    label = { Text(texto, style = Texto.secundario) }, shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = fondo, labelColor = letra,
                        selectedContainerColor = fondo, selectedLabelColor = letra,
                    ),
                    border = FilterChipDefaults.filterChipBorder(true, sel, borderColor = c.apagado, selectedBorderColor = c.marcador),
                )
            }
        }
    }
}

/** §10.3 BotonPrincipal: amarillo con texto tinta, alto mínimo 52 dp, bloquea doble toque al guardar. */
@Composable
fun BotonPrincipal(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true, cargando: Boolean = false) {
    val c = LocalColores.current
    if (c.sunbringer) return BotonSun(texto, onClick, modifier.fillMaxWidth(), habilitado = habilitado, cargando = cargando)
    Button(
        onClick = { if (!cargando) onClick() }, enabled = habilitado,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.marcador, contentColor = c.sobreMarcador,
            // Deshabilitado se ve claramente apagado, no como un azul desteñido que parece tocable
            disabledContainerColor = c.relleno, disabledContentColor = c.apagado,
        ),
    ) {
        if (cargando) CircularProgressIndicator(Modifier.size(20.dp), color = c.sobreMarcador, strokeWidth = 2.dp)
        else Text(texto, style = Texto.cuerpo.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
    }
}

@Composable
fun BotonSecundario(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalColores.current.tinta) {
    val c = LocalColores.current
    if (c.sunbringer) return BotonSun(texto, onClick, modifier.fillMaxWidth(), fondo = c.barra, colorTexto = c.sobreBarra)
    OutlinedButton(
        onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, c.apagado.copy(alpha = 0.6f)), colors = ButtonDefaults.outlinedButtonColors(containerColor = c.superficie, contentColor = color),
    ) { Text(texto, style = Texto.cuerpo) }
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val c = LocalColores.current
    Column(modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM)).padding(Espacio.l)) { contenido() }
}

/** §10.3 TarjetaAviso: raya izquierda roja (aumento) o verde (ahorro); sin raya si es solo informativa. Puede llevar su botón dentro. */
@Composable
fun TarjetaAviso(titulo: String, texto: String, color: Color?, modifier: Modifier = Modifier, accion: Pair<String, () -> Unit>? = null, accionCompacta: Boolean = false) {
    val c = LocalColores.current
    // 1.9.0 Sunbringer: .aviso blanco con raya de 6; las alertas llevan cinta de precaución arriba
    if (c.sunbringer && color == c.urgente) CintaPrecaucion(modifier.padding(horizontal = 0.dp), alto = 8.dp)
    Row(modifier.fillMaxWidth().then(if (c.sunbringer) Modifier.background(c.superficie) else Modifier.superficie(c, RoundedCornerShape(Espacio.radioM))).height(IntrinsicSize.Min)) {
        if (color != null) Box(Modifier.width(if (c.sunbringer) 6.dp else 4.dp).fillMaxHeight().background(color))
        Column(Modifier.padding(Espacio.l)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(titulo, style = Texto.cuerpo, color = c.tinta)
                Spacer(Modifier.height(Espacio.xs))
                Text(texto, style = Texto.secundario, color = c.tinta)
            }
            // 1.8.1: los consejos llevan un botón de texto discreto, no uno a todo lo ancho
            if (accion != null && accionCompacta) TextButton(accion.second, Modifier.align(Alignment.End).padding(top = Espacio.xs)) {
                Text(accion.first, style = Texto.cuerpo, color = c.marcador)
            } else if (accion != null) BotonSecundario(accion.first, accion.second, Modifier.padding(top = Espacio.m))
        }
    }
}

/**
 * 1.8.1: superficie de tarjeta. En Clásico es un color sólido. En Cristal ("Liquid Glass"):
 * desenfoque real del fondo (Haze), tinte translúcido, canto especular y un brillo arriba.
 */
@Composable
fun Modifier.superficie(c: com.tuusuario.cuentasclaras.ui.tema.ColoresExtra, forma: Shape, tinte: Color = c.superficie): Modifier {
    // 1.9.0 Sunbringer: sticker; el margen deja lugar al anillo para que no choque con el vecino
    if (c.sunbringer) return padding(vertical = 8.dp).sticker(c, fondo = tinte)
    if (!c.vidrio) return clip(forma).background(c.superficie)
    val haze = com.tuusuario.cuentasclaras.ui.tema.LocalHaze.current
    val vidrio = if (haze != null) Modifier.hazeEffect(haze, HazeStyle(
        tints = listOf(HazeTint(tinte)), blurRadius = com.tuusuario.cuentasclaras.ui.tema.FondoCristal.desenfoque, noiseFactor = 0.03f,
        // Sin desenfoque (teléfonos que no pueden): tinte casi opaco para que se siga leyendo
        fallbackTint = HazeTint(tinte.copy(alpha = maxOf(tinte.alpha, com.tuusuario.cuentasclaras.ui.tema.FondoCristal.tinteSinDesenfoque))),
    )) else Modifier.background(tinte.copy(alpha = maxOf(tinte.alpha, com.tuusuario.cuentasclaras.ui.tema.FondoCristal.tinteSinDesenfoque)))
    return shadow(10.dp, forma, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.14f))
        .clip(forma)
        .then(vidrio)
        // Brillo de la luz que entra por arriba
        .drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.4f to Color.Transparent))
        }
        // Canto especular: brilla arriba a la izquierda, casi desaparece al centro y rebota abajo a la derecha
        .border(1.dp, Brush.linearGradient(listOf(c.bordeVidrio, c.bordeVidrio.copy(alpha = c.bordeVidrio.alpha * 0.15f), c.bordeVidrio.copy(alpha = c.bordeVidrio.alpha * 0.55f))), forma)
}

/** 1.8: lo gastado contra el límite de una categoría; en rojo al pasarse. */
@Composable
fun BarraLimite(nombre: String, gastado: Long, limite: Long) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val fraccion = gastado / limite.toFloat()
    val color = if (fraccion > 1f) c.urgente else c.marcador
    val uso = r.getString(R.string.limite_uso, Dinero.formatear(gastado, conCentavos = false), Dinero.formatear(limite, conCentavos = false))
    Column(Modifier.fillMaxWidth().padding(vertical = Espacio.s).clearAndSetSemantics { contentDescription = "$nombre, $uso" }) {
        Row(Modifier.fillMaxWidth()) {
            Text(nombre, style = Texto.normal, color = c.tinta, modifier = Modifier.weight(1f))
            Text(uso, style = Texto.monto, color = if (fraccion > 1f) c.urgente else c.tinta)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.relleno)) {
            Box(Modifier.fillMaxWidth(fraccion.coerceIn(0.02f, 1f)).height(8.dp).clip(CircleShape).background(color))
        }
    }
}

/** §10.3 BarraCategoria: la más grande ocupa el 100 %. */
@Composable
fun BarraCategoria(nombre: String, montoCentavos: Long, porcentaje: Int, fraccion: Float) {
    val c = LocalColores.current
    // La barra crece desde cero al entrar a la pantalla
    var mostrada by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { mostrada = true }
    val ancho by animateFloatAsState(if (mostrada) fraccion.coerceIn(0.02f, 1f) else 0.02f, tween(600, easing = FastOutSlowInEasing), label = "barra")
    val r = LocalContext.current.resources
    Column(Modifier.fillMaxWidth().padding(vertical = Espacio.s).clearAndSetSemantics {
        contentDescription = r.getString(R.string.barra_hablada, nombre, Formato.montoHablado(r, montoCentavos), porcentaje)
    }) {
        Row(Modifier.fillMaxWidth()) {
            Text(nombre, style = Texto.normal, color = c.tinta, modifier = Modifier.weight(1f))
            Text("$porcentaje %  ", style = Texto.secundario, color = c.apagado)
            Text(Dinero.formatear(montoAnimado(montoCentavos), conCentavos = false), style = Texto.monto, color = c.tinta)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.relleno)) {
            Box(Modifier.fillMaxWidth(ancho).height(8.dp).clip(CircleShape).background(c.marcador))
        }
    }
}

/** §10.3 TiraPagos: hechos en tinta, el actual en amarillo, los que faltan en gris. Más de 24 → barra continua. */
@Composable
fun TiraPagos(total: Int, hechos: Int, actual: Int?, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    if (total > 24) {
        Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.relleno)) {
            Box(Modifier.fillMaxWidth(hechos / total.toFloat()).height(8.dp).clip(CircleShape).background(c.tinta))
        }
        return
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (n in 1..total) {
            val color = when { n == actual -> c.marcador; n <= hechos -> c.tinta; else -> c.relleno }
            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

/** §10.3 CalendarioMes: semana desde lunes, hoy con contorno, seleccionado relleno, un punto por día con cobro. */
@Composable
fun CalendarioMes(mes: YearMonth, diasConCobro: Set<Int>, seleccionado: LocalDate?, hoy: LocalDate, onDia: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val r = LocalContext.current.resources
    val iniciales = stringArrayResource(R.array.iniciales_semana)
    val desfase = mes.atDay(1).dayOfWeek.value - 1
    val celdas = List(desfase) { null } + (1..mes.lengthOfMonth()).toList()
    Column(modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM)).padding(Espacio.s)) {
        Row(Modifier.fillMaxWidth()) {
            iniciales.forEach { Text(it, style = Texto.etiqueta, color = c.apagado, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(vertical = Espacio.s).clearAndSetSemantics {}) }
        }
        celdas.chunked(7).forEach { semana ->
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val dia = semana.getOrNull(i)
                    Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        if (dia != null) {
                            val fecha = mes.atDay(dia)
                            val sel = fecha == seleccionado
                            val esHoy = fecha == hoy
                            val conCobro = dia in diasConCobro
                            val desc = Formato.fechaConDia(r, fecha) + if (conCobro) ", " + r.getString(R.string.con_cobros) else ""
                            Column(
                                Modifier.size(44.dp).clip(RoundedCornerShape(Espacio.radioS))
                                    .background(if (sel) c.marcador else Color.Transparent)
                                    .then(if (esHoy && !sel) Modifier.border(1.5.dp, c.tinta, RoundedCornerShape(Espacio.radioS)) else Modifier)
                                    .clickable(role = Role.Button) { onDia(fecha) }
                                    .clearAndSetSemantics { contentDescription = desc },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                            ) {
                                Text("$dia", style = Texto.cuerpo, color = if (sel) c.sobreMarcador else c.tinta)
                                Box(Modifier.size(5.dp).clip(CircleShape).background(if (conCobro) c.marcador else Color.Transparent))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EstadoVacio(texto: String, boton: String?, onBoton: () -> Unit, modifier: Modifier = Modifier, icono: ImageVector = Icons.Filled.Add) {
    val c = LocalColores.current
    if (c.sunbringer) return VacioSun(texto, boton, onBoton, modifier)
    Column(modifier.fillMaxWidth().padding(Espacio.l * 2), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(c.relleno), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = c.apagado, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(Espacio.l))
        Text(texto, style = Texto.normal, color = c.tinta, textAlign = TextAlign.Center)
        if (boton != null) {
            Spacer(Modifier.height(Espacio.l))
            BotonPrincipal(boton, onBoton, Modifier.widthIn(max = 320.dp))
        }
    }
}

@Composable
fun Seccion(titulo: String, modifier: Modifier = Modifier, accion: Pair<String, () -> Unit>? = null) {
    val c = LocalColores.current
    Row(modifier.fillMaxWidth().padding(top = Espacio.l, bottom = Espacio.s), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, style = Texto.subtitulo.copy(fontSize = 16.sp), color = c.tinta, modifier = Modifier.weight(1f).semantics { heading() })
        if (accion != null) TextButton(onClick = accion.second) { Text(accion.first, style = Texto.secundario, color = c.apagado) }
    }
}

val MargenPantalla: Dp = Espacio.l

/** ¿Color claro? (decide el fondo rosado de error solo en modo claro). */
internal fun Color.esClaro() = luminance() > 0.5f
