package com.tuusuario.cuentasclaras.ui.navegacion

import androidx.compose.foundation.verticalScroll
import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavBackStackEntry
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tuusuario.cuentasclaras.R
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.fillMaxHeight
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import androidx.compose.ui.graphics.Color
import com.tuusuario.cuentasclaras.ui.componentes.flotar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.foundation.layout.WindowInsets
import com.tuusuario.cuentasclaras.ui.ajustes.AjustesScreen
import com.tuusuario.cuentasclaras.ui.ajustes.CategoriasScreen
import com.tuusuario.cuentasclaras.ui.ajustes.TarjetasScreen
import com.tuusuario.cuentasclaras.ui.calendario.CalendarioScreen
import com.tuusuario.cuentasclaras.ui.detalle.DetalleScreen
import com.tuusuario.cuentasclaras.ui.editor.EditorScreen
import com.tuusuario.cuentasclaras.ui.inicio.InicioScreen
import com.tuusuario.cuentasclaras.ui.legal.Documento
import com.tuusuario.cuentasclaras.ui.legal.LegalScreen
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.gastos.DeteccionScreen
import com.tuusuario.cuentasclaras.ui.gastos.EditorGastoScreen
import com.tuusuario.cuentasclaras.ui.gastos.GastosScreen
import com.tuusuario.cuentasclaras.ui.gastos.TicketScreen
import com.tuusuario.cuentasclaras.ui.meses.EditorCompraScreen
import com.tuusuario.cuentasclaras.ui.meses.MesesScreen
import com.tuusuario.cuentasclaras.ui.resumen.ResumenScreen
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Movimiento
import com.tuusuario.cuentasclaras.ui.tema.Texto
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object Rutas {
    const val INICIO = "inicio"
    const val MESES = "meses"
    const val CALENDARIO = "calendario"
    const val RESUMEN = "resumen"
    const val AJUSTES = "ajustes"
    const val EDITOR = "editor?id={id}&anual={anual}&nombre={nombre}&monto={monto}&frec={frec}"
    const val PRONOSTICO = "pronostico"
    const val DEUDAS = "deudas"
    const val ESTADO_CUENTA = "estado_cuenta"
    const val DETALLE = "detalle/{id}"
    const val COMPRA = "compra"
    const val COMPRA_PATRON = "compra?desc={desc}&total={total}&meses={meses}"
    fun compra(desc: String, total: String, meses: Int) = "compra?desc=${android.net.Uri.encode(desc)}&total=${android.net.Uri.encode(total)}&meses=$meses"
    const val TARJETAS = "tarjetas"
    const val CATEGORIAS = "categorias"
    const val INGRESOS = "ingresos"
    const val LEGAL = "legal/{doc}"
    const val GASTOS = "gastos"
    const val DESEOS = "deseos?link={link}"
    fun deseos(link: String = "") = "deseos?link=${android.net.Uri.encode(link)}"
    const val GASTO = "gasto?id={id}&retiro={retiro}&monto={monto}&comercio={comercio}&fecha={fecha}&ticket={ticket}"
    const val TICKET = "ticket"
    const val DETECCION = "deteccion"
    const val BUSCAR = "buscar?q={q}"
    fun buscar(q: String) = "buscar?q=${android.net.Uri.encode(q)}"
    const val PRESTAMOS = "prestamos"
    const val METAS = "metas"
    const val PERSONAS = "personas"
    const val FUNCIONES = "funciones"
    const val EDITOR_ANUAL = "editor?anual=true"
    fun gasto(id: Long = 0, retiro: Boolean = false, monto: String = "", comercio: String = "", fecha: String = "", ticket: Boolean = false) =
        "gasto?id=$id&retiro=$retiro&monto=${android.net.Uri.encode(monto)}&comercio=${android.net.Uri.encode(comercio)}&fecha=$fecha&ticket=$ticket"
    fun editor(id: Long? = null) = if (id == null) "editor" else "editor?id=$id"
    fun editorSugerido(nombre: String, monto: String, frec: String) = "editor?nombre=${android.net.Uri.encode(nombre)}&monto=${android.net.Uri.encode(monto)}&frec=$frec"
    fun detalle(id: Long) = "detalle/$id"
    fun legal(d: Documento) = "legal/${d.name}"
}

private data class Destino(val ruta: String, val etiqueta: Int, val icono: ImageVector)

private val PESTANAS = setOf(Rutas.INICIO, Rutas.GASTOS, Rutas.CALENDARIO, Rutas.RESUMEN, Rutas.MESES)
private fun AnimatedContentTransitionScope<NavBackStackEntry>.entrePestanas() =
    initialState.destination.route in PESTANAS && targetState.destination.route in PESTANAS

private val destinos = listOf(
    Destino(Rutas.INICIO, R.string.nav_inicio, Icons.Filled.Home),
    Destino(Rutas.GASTOS, R.string.nav_gastos, Icons.Filled.ShoppingCart),
    Destino(Rutas.CALENDARIO, R.string.nav_calendario, Icons.Filled.DateRange),
    Destino(Rutas.RESUMEN, R.string.nav_resumen, Icons.Filled.List),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavegacion(
    mensajes: Mensajes,
    abrirSuscripcion: Long?,
    alAbrirSuscripcion: () -> Unit,
    abrirGasto: Long? = null,
    alAbrirGasto: () -> Unit = {},
    abrirDeseos: String? = null,
    alAbrirDeseos: () -> Unit = {},
    nav: NavHostController = rememberNavController(),
) {
    val c = LocalColores.current
    val snack = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()
    var hojaAgregar by remember { mutableStateOf(false) }
    val actual by nav.currentBackStackEntryAsState()
    val rutaActual = actual?.destination?.route
    val conBarra = destinos.any { it.ruta == rutaActual }

    LaunchedEffect(Unit) {
        mensajes.flujo.collect { m ->
            alcance.launch {
                // §10.4: "Deshacer" disponible 5 segundos
                val trabajo = launch { delay(5_000); snack.currentSnackbarData?.dismiss() }
                val r = snack.showSnackbar(m.texto, m.accion, withDismissAction = false, duration = SnackbarDuration.Indefinite)
                trabajo.cancel()
                if (r == SnackbarResult.ActionPerformed) m.alAccion?.invoke()
            }
        }
    }
    LaunchedEffect(abrirSuscripcion) {
        if (abrirSuscripcion != null) { nav.navigate(Rutas.detalle(abrirSuscripcion)); alAbrirSuscripcion() }
    }
    LaunchedEffect(abrirDeseos) {
        if (abrirDeseos != null) { nav.navigate(Rutas.deseos(abrirDeseos)); alAbrirDeseos() }
    }
    LaunchedEffect(abrirGasto) {
        if (abrirGasto != null) { nav.navigate(Rutas.gasto(id = abrirGasto)); alAbrirGasto() }
    }

    Scaffold(
        containerColor = c.fondo,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = { if (conBarra) BarraNavegacion(rutaActual, { ir(nav, it) }, hojaAgregar) { hojaAgregar = true } },
    ) { relleno ->
        NavHost(
            nav, startDestination = Rutas.INICIO, modifier = Modifier.padding(relleno).fillMaxSize().background(c.fondo),
            // Entre pestañas solo fundido; las pantallas que se abren encima entran deslizándose un poco
            enterTransition = { if (entrePestanas()) fadeIn(tween(180)) else fadeIn(tween(Movimiento.medio, easing = Movimiento.enfatizada)) + slideInHorizontally(tween(Movimiento.medio, easing = Movimiento.enfatizada)) { it / 8 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { if (entrePestanas()) fadeOut(tween(160)) else fadeOut(tween(Movimiento.corto)) + slideOutHorizontally(tween(Movimiento.corto)) { it / 8 } },
        ) {
            composable(Rutas.INICIO) {
                InicioScreen(
                    abrirDetalle = { nav.navigate(Rutas.detalle(it)) }, abrirAjustes = { nav.navigate(Rutas.AJUSTES) },
                    agregar = { nav.navigate(Rutas.editor()) }, abrirMeses = { ir(nav, Rutas.MESES) }, abrirTarjetas = { nav.navigate(Rutas.TARJETAS) }, abrirIngresos = { nav.navigate(Rutas.INGRESOS) },
                    abrirCategorias = { nav.navigate(Rutas.CATEGORIAS) }, abrirDeteccion = { nav.navigate(Rutas.DETECCION) },
                    buscar = { nav.navigate("buscar") }, abrirMetas = { nav.navigate(Rutas.METAS) }, abrirPronostico = { nav.navigate(Rutas.PRONOSTICO) }, abrirDeudas = { nav.navigate(Rutas.DEUDAS) }, abrirPrestamos = { nav.navigate(Rutas.PRESTAMOS) },
                    abrirGastos = { ir(nav, Rutas.GASTOS) }, abrirPersonas = { nav.navigate(Rutas.PERSONAS) }, abrirEstadoCuenta = { nav.navigate(Rutas.ESTADO_CUENTA) }, abrirTicket = { nav.navigate(Rutas.TICKET) }, abrirDeseos = { nav.navigate(Rutas.deseos()) },
                    nuevoGasto = { nav.navigate(Rutas.gasto()) },
                )
            }
            composable(Rutas.MESES) { MesesScreen(agregar = { nav.navigate(Rutas.COMPRA) }, volver = nav::popBackStack) }
            composable(Rutas.GASTOS) {
                GastosScreen(
                    abrirGasto = { nav.navigate(Rutas.gasto(id = it)) }, abrirMeses = { nav.navigate(Rutas.MESES) },
                    abrirDeteccion = { nav.navigate(Rutas.DETECCION) }, buscar = { nav.navigate("buscar") },
                )
            }
            composable(
                Rutas.GASTO,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("retiro") { type = NavType.BoolType; defaultValue = false },
                    navArgument("monto") { type = NavType.StringType; defaultValue = "" },
                    navArgument("comercio") { type = NavType.StringType; defaultValue = "" },
                    navArgument("fecha") { type = NavType.StringType; defaultValue = "" },
                    navArgument("ticket") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { EditorGastoScreen(cerrar = nav::popBackStack) }
            composable(Rutas.TICKET) {
                TicketScreen(
                    usar = { l ->
                        nav.navigate(Rutas.gasto(monto = l.totalCentavos?.let(Dinero::paraCampo).orEmpty(), comercio = l.tienda.orEmpty(), fecha = l.fecha?.toString().orEmpty(), ticket = true)) {
                            popUpTo(Rutas.TICKET) { inclusive = true }
                        }
                    },
                    aMano = { nav.navigate(Rutas.gasto(ticket = true)) { popUpTo(Rutas.TICKET) { inclusive = true } } },
                    cerrar = nav::popBackStack,
                )
            }
            composable(Rutas.DETECCION) { DeteccionScreen(volver = nav::popBackStack) }
            composable(Rutas.PRESTAMOS) { com.tuusuario.cuentasclaras.ui.extras.PrestamosScreen(volver = nav::popBackStack) }
            composable(Rutas.ESTADO_CUENTA) { com.tuusuario.cuentasclaras.ui.gastos.EstadoCuentaScreen(volver = nav::popBackStack) }
            composable(Rutas.DEUDAS) { com.tuusuario.cuentasclaras.ui.extras.DeudasScreen(volver = nav::popBackStack, abrirTarjetas = { nav.navigate(Rutas.TARJETAS) }) }
            composable(Rutas.DESEOS, arguments = listOf(navArgument("link") { type = NavType.StringType; defaultValue = "" })) { entrada ->
                com.tuusuario.cuentasclaras.ui.deseos.DeseosScreen(
                    linkInicial = entrada.arguments?.getString("link").orEmpty(), volver = nav::popBackStack,
                    abrirIngresos = { nav.navigate(Rutas.INGRESOS) },
                    compradoMeses = { d, total, meses -> nav.navigate(Rutas.compra(d, total, meses)) },
                    compradoContado = { d, total -> nav.navigate(Rutas.gasto(monto = total, comercio = d)) },
                    abrirMetas = { nav.navigate(Rutas.METAS) },
                )
            }
            composable(Rutas.PRONOSTICO) { com.tuusuario.cuentasclaras.ui.extras.PronosticoScreen(volver = nav::popBackStack, abrirIngresos = { nav.navigate(Rutas.INGRESOS) }, registrarCompra = { nav.navigate(Rutas.COMPRA) }) }
            composable(Rutas.FUNCIONES) { com.tuusuario.cuentasclaras.ui.ajustes.FuncionesScreen(volver = nav::popBackStack) }
            composable(Rutas.PERSONAS) { com.tuusuario.cuentasclaras.ui.extras.PersonasScreen(volver = nav::popBackStack) }
            composable(Rutas.METAS) { com.tuusuario.cuentasclaras.ui.extras.MetasScreen(volver = nav::popBackStack) }
            composable(Rutas.BUSCAR, arguments = listOf(navArgument("q") { type = NavType.StringType; nullable = true })) { entrada ->
                com.tuusuario.cuentasclaras.ui.buscar.BuscarScreen(inicial = entrada.arguments?.getString("q").orEmpty(), volver = nav::popBackStack, abrir = { res ->
                    when (res.tipo) {
                        com.tuusuario.cuentasclaras.dominio.Busqueda.Tipo.GASTO -> nav.navigate(Rutas.gasto(id = res.id))
                        com.tuusuario.cuentasclaras.dominio.Busqueda.Tipo.SUSCRIPCION -> nav.navigate(Rutas.detalle(res.id))
                        com.tuusuario.cuentasclaras.dominio.Busqueda.Tipo.COMPRA -> nav.navigate(Rutas.MESES)
                    }
                })
            }
            composable(Rutas.CALENDARIO) { CalendarioScreen(abrirDetalle = { nav.navigate(Rutas.detalle(it)) }, abrirTarjetas = { nav.navigate(Rutas.TARJETAS) }) }
            composable(Rutas.RESUMEN) { ResumenScreen(buscarEtiqueta = { nav.navigate(Rutas.buscar("#$it")) }, darDeAlta = { s -> nav.navigate(Rutas.editorSugerido(s.nombre, com.tuusuario.cuentasclaras.dominio.Dinero.paraCampo(s.montoCentavos), s.frecuencia.name)) }) }
            composable(Rutas.AJUSTES) {
                AjustesScreen(
                    volver = nav::popBackStack, abrirTarjetas = { nav.navigate(Rutas.TARJETAS) },
                    abrirCategorias = { nav.navigate(Rutas.CATEGORIAS) }, abrirIngresos = { nav.navigate(Rutas.INGRESOS) }, abrirMeses = { nav.navigate(Rutas.MESES) }, abrirLegal = { nav.navigate(Rutas.legal(it)) },
                    abrirDeteccion = { nav.navigate(Rutas.DETECCION) }, abrirPersonas = { nav.navigate(Rutas.PERSONAS) }, abrirFunciones = { nav.navigate(Rutas.FUNCIONES) },
                )
            }
            composable(Rutas.EDITOR, arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L }, navArgument("anual") { type = NavType.BoolType; defaultValue = false },
                navArgument("nombre") { type = NavType.StringType; nullable = true }, navArgument("monto") { type = NavType.StringType; nullable = true }, navArgument("frec") { type = NavType.StringType; nullable = true })) {
                EditorScreen(cerrar = nav::popBackStack)
            }
            composable(Rutas.DETALLE, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                DetalleScreen(volver = nav::popBackStack, editar = { nav.navigate(Rutas.editor(it)) })
            }
            composable(Rutas.COMPRA_PATRON, arguments = listOf(
                navArgument("desc") { type = NavType.StringType; defaultValue = "" }, navArgument("total") { type = NavType.StringType; defaultValue = "" },
                navArgument("meses") { type = NavType.IntType; defaultValue = 0 },
            )) { EditorCompraScreen(cerrar = nav::popBackStack, abrirTarjetas = { nav.navigate(Rutas.TARJETAS) }) }
            composable(Rutas.TARJETAS) { TarjetasScreen(volver = nav::popBackStack) }
            composable(Rutas.CATEGORIAS) { CategoriasScreen(volver = nav::popBackStack) }
            composable(Rutas.INGRESOS) { com.tuusuario.cuentasclaras.ui.ajustes.IngresosScreen(volver = nav::popBackStack) }
            composable(Rutas.LEGAL, arguments = listOf(navArgument("doc") { type = NavType.StringType })) { entrada ->
                val doc = runCatching { Documento.valueOf(entrada.arguments?.getString("doc").orEmpty()) }.getOrDefault(Documento.PRIVACIDAD)
                LegalScreen(doc, volver = nav::popBackStack)
            }
        }
    }

    if (hojaAgregar) {
        // RF-44: hoja de opciones del botón central
        ModalBottomSheet(onDismissRequest = { hojaAgregar = false }, containerColor = c.superficieSolida) {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = Espacio.l).padding(bottom = Espacio.l * 2)) {
                // 1.9.0 Sunbringer: los chibis saludan arriba del menú
                if (c.sunbringer) com.tuusuario.cuentasclaras.ui.componentes.ImagenSun(
                    com.tuusuario.cuentasclaras.ui.tema.ImagenesTema.Papel.HOJA,
                    Modifier.align(Alignment.CenterHorizontally).size(110.dp).flotar(),
                    variante = androidx.compose.runtime.remember { kotlin.random.Random.nextInt() },
                )
                Text(stringResource(R.string.agregar), style = Texto.subtitulo, color = c.tinta, modifier = Modifier.padding(bottom = Espacio.s))
                val cerrarE = { ruta: String -> hojaAgregar = false; nav.navigate(ruta) }
                // 1.16: agrupado por para qué sirve; cada opción con su ícono como en Herramientas
                GrupoHoja(stringResource(R.string.grupo_pagos_fijos)) {
                    OpcionHoja(Icons.Filled.Refresh, stringResource(R.string.suscripcion), stringResource(R.string.suscripcion_desc)) { cerrarE(Rutas.editor()) }
                    OpcionHoja(Icons.Filled.DateRange, stringResource(R.string.pago_anual), stringResource(R.string.pago_anual_desc)) { cerrarE(Rutas.EDITOR_ANUAL) }
                    OpcionHoja(Icons.Filled.ShoppingCart, stringResource(R.string.compra_a_meses), stringResource(R.string.compra_a_meses_desc)) { cerrarE(Rutas.COMPRA) }
                }
                GrupoHoja(stringResource(R.string.grupo_dia_a_dia)) {
                    OpcionHoja(Icons.Filled.AddCircle, stringResource(R.string.gasto), stringResource(R.string.gasto_desc)) { cerrarE(Rutas.gasto()) }
                    OpcionHoja(Icons.AutoMirrored.Filled.ExitToApp, stringResource(R.string.retiro_efectivo), stringResource(R.string.retiro_efectivo_desc)) { cerrarE(Rutas.gasto(retiro = true)) }
                    if (com.tuusuario.cuentasclaras.ui.tema.LocalAjustes.current.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.PRONOSTICO)) OpcionHoja(Icons.Filled.ThumbUp, stringResource(R.string.puedo_comprarlo), stringResource(R.string.puedo_comprarlo_hoja)) { cerrarE(Rutas.PRONOSTICO) }
                    if (com.tuusuario.cuentasclaras.ui.tema.LocalAjustes.current.prendida(com.tuusuario.cuentasclaras.datos.preferencias.Funcion.DESEOS)) OpcionHoja(Icons.Filled.Favorite, stringResource(R.string.agregar_deseo), stringResource(R.string.agregar_deseo_desc)) { cerrarE(Rutas.deseos()) }
                }
                GrupoHoja(stringResource(R.string.grupo_de_un_papel)) {
                    OpcionHoja(Icons.Filled.Email, stringResource(R.string.importar_estado), stringResource(R.string.importar_estado_desc)) { cerrarE(Rutas.ESTADO_CUENTA) }
                    OpcionHoja(Icons.Filled.Edit, stringResource(R.string.escanear_ticket), stringResource(R.string.escanear_ticket_desc)) { cerrarE(Rutas.TICKET) }
                }
            }
        }
    }
}

private fun ir(nav: NavHostController, ruta: String) = nav.navigate(ruta) {
    popUpTo(Rutas.INICIO) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** 1.16: un grupo de la hoja Agregar: título chico y una sola tarjeta con sus opciones. */
@Composable
private fun GrupoHoja(titulo: String, contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = LocalColores.current
    Text(titulo, style = Texto.etiqueta, color = c.apagado, modifier = Modifier.padding(start = Espacio.xs, top = Espacio.s, bottom = Espacio.xs).semantics { heading() })
    Column(Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioM)).padding(vertical = Espacio.xs), content = contenido)
    Spacer(Modifier.height(Espacio.s))
}

@Composable
private fun OpcionHoja(icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, desc: String, onClick: () -> Unit) {
    val c = LocalColores.current
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(vertical = Espacio.s, horizontal = Espacio.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.marcador.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = c.marcador, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Espacio.m))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Texto.cuerpo, color = c.tinta)
            Text(desc, style = Texto.secundario, color = c.apagado)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.apagado)
    }
}

/** §10.3 BarraNavegacion: Inicio, Meses, botón central, Calendario y Resumen. */
@Composable
private fun BarraNavegacion(actual: String?, ir: (String) -> Unit, hojaAbierta: Boolean, agregar: () -> Unit) {
    val c = LocalColores.current
    val toque = remember { MutableInteractionSource() }
    val presionado by toque.collectIsPressedAsState()
    val escala by animateFloatAsState(if (presionado) 0.9f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "mas")
    val giro by animateFloatAsState(if (hojaAbierta) 45f else 0f, label = "giro")
    // Con letra muy grande las etiquetas no se parten: no crecen (los íconos y TalkBack ya las dicen); el resto de la app sí crece
    val escalaLetra = LocalDensity.current.fontScale
    val tamEtiqueta = Texto.etiqueta.fontSize * (1f / escalaLetra)
    val desc = stringResource(R.string.agregar_desc)
    // 1.8.1: en Cristal, cápsula de vidrio flotante con cinco espacios iguales
    if (c.vidrio) {
        CapsulaNavegacion(actual, ir, agregar, toque, escala, giro, tamEtiqueta.value * 11f / 12f, desc)
        return
    }
    // 1.9.0 Sunbringer: barra negra (.barra/.pie), elegido en blanco con raya cian, + en paralelogramo azul
    val sun = c.sunbringer
    NavigationBar(containerColor = if (sun) c.barra else c.superficie) {
        destinos.forEachIndexed { i, d ->
            if (i == 2) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.then(if (sun) Modifier.size(width = 64.dp, height = 50.dp) else Modifier.size(56.dp)).graphicsLayer { scaleX = escala; scaleY = escala }
                            .clip(if (sun) com.tuusuario.cuentasclaras.ui.componentes.FormaInclinada(10.dp) else CircleShape)
                            .background(if (sun) (if (presionado) Color(0xFF142C80) else c.tarjetaFuerte) else c.marcador)
                            .clickable(toque, ripple(), role = Role.Button, onClick = agregar)
                            .semantics { contentDescription = desc },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Add, null, tint = if (sun) c.sobreFuerte else c.sobreMarcador, modifier = Modifier.rotate(giro)) }
                }
            }
            val elegido = actual == d.ruta
            NavigationBarItem(
                selected = elegido, onClick = { ir(d.ruta) },
                icon = { Icon(d.icono, null) },
                label = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(d.etiqueta), style = Texto.etiqueta.copy(fontSize = tamEtiqueta), maxLines = 1, softWrap = false)
                        if (sun && elegido) Box(Modifier.padding(top = 2.dp).size(width = 28.dp, height = 2.dp).background(c.cian))
                    }
                },
                colors = if (sun) NavigationBarItemDefaults.colors(
                    selectedIconColor = c.sobreBarra, selectedTextColor = c.sobreBarra, indicatorColor = Color.Transparent,
                    unselectedIconColor = Color(0xFFA9ADBA), unselectedTextColor = Color(0xFFA9ADBA),
                ) else NavigationBarItemDefaults.colors(
                    selectedIconColor = c.sobreSeleccion, selectedTextColor = c.tinta, indicatorColor = c.seleccion,
                    unselectedIconColor = c.apagado, unselectedTextColor = c.apagado,
                ),
            )
        }
    }
}

/** Cápsula de Cristal: ícono 22 dp, etiqueta 11 sp y "gota" de vidrio solo detrás del ícono activo; el + de 46 dp no sobresale. */
@Composable
private fun CapsulaNavegacion(
    actual: String?, ir: (String) -> Unit, agregar: () -> Unit,
    toque: MutableInteractionSource, escala: Float, giro: Float, tamEtiquetaSp: Float, desc: String,
) {
    val c = LocalColores.current
    Row(
        Modifier.navigationBarsPadding().padding(start = Espacio.l, end = Espacio.l, bottom = Espacio.m)
            .superficie(c, RoundedCornerShape(32.dp)).fillMaxWidth().height(64.dp).padding(horizontal = Espacio.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinos.forEachIndexed { i, d ->
            if (i == 2) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(46.dp).graphicsLayer { scaleX = escala; scaleY = escala }
                        .superficie(c, CircleShape, c.marcador.copy(alpha = 0.9f))
                        .clickable(toque, ripple(), role = Role.Button, onClick = agregar)
                        .semantics { contentDescription = desc },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, null, tint = c.sobreMarcador, modifier = Modifier.size(24.dp).rotate(giro)) }
            }
            val sel = actual == d.ruta
            val gota by animateColorAsState(if (sel) c.seleccion else Color.Transparent, tween(Movimiento.corto), label = "gota")
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(Espacio.radioM))
                    .selectable(selected = sel, role = Role.Tab) { ir(d.ruta) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(width = 48.dp, height = 30.dp).clip(CircleShape).background(gota), contentAlignment = Alignment.Center) {
                    Icon(d.icono, null, tint = if (sel) c.marcador else c.apagado, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(d.etiqueta), maxLines = 1, softWrap = false,
                    style = Texto.etiqueta.copy(fontSize = tamEtiquetaSp.sp), color = if (sel) c.tinta else c.apagado,
                )
            }
        }
    }
}
