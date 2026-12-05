package com.tuusuario.cuentasclaras.ui.componentes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tuusuario.cuentasclaras.ui.tema.ColoresExtra
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.ImagenesTema
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.LocalFuenteTitulo
import com.tuusuario.cuentasclaras.ui.tema.Texto
import com.tuusuario.cuentasclaras.ui.tema.imagenTema
import kotlin.math.tan

/*
 * 1.9.0: piezas del estilo Sunbringer, traducidas de Pagos/assets/css/zzz.css.
 * Todas las animaciones se quedan quietas si el usuario apagó las animaciones del teléfono (como prefers-reduced-motion).
 */

/** Paralelogramo de los botones y chips (clip-path: polygon(c 0, 100% 0, calc(100% - c) 100%, 0 100%)). Con [soloIzquierda], el de la pestaña de precio. */
class FormaInclinada(private val corte: Dp, private val soloIzquierda: Boolean = false) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { corte.toPx() }
        return Outline.Generic(Path().apply {
            moveTo(c, 0f); lineTo(size.width, 0f)
            lineTo(if (soloIzquierda) size.width else size.width - c, size.height); lineTo(0f, size.height); close()
        })
    }
}

/** ¿Se puede animar? (Ajustes del teléfono > animaciones). */
@Composable
fun animacionesActivas(): Boolean {
    val ctx = LocalContext.current
    return remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** Valor que va de 0 a 1 en bucle cada [ms]; 0 fijo sin animaciones. */
@Composable
private fun bucle(ms: Int, etiqueta: String): Float {
    if (!animacionesActivas()) return 0f
    val inf = rememberInfiniteTransition(label = etiqueta)
    return inf.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)), label = etiqueta).value
}

/** .sticker: tarjeta con anillo de 5 dp y contorno de 7 dp, como los chibis recortados. */
fun Modifier.sticker(c: ColoresExtra, radio: Dp = 14.dp, fondo: Color = c.superficie): Modifier = drawBehind {
    val r = radio.toPx(); val a = 5.dp.toPx(); val b = 7.dp.toPx()
    drawRoundRect(c.contorno, Offset(-b, -b), Size(size.width + 2 * b, size.height + 2 * b), CornerRadius(r + b))
    drawRoundRect(c.anillo, Offset(-a, -a), Size(size.width + 2 * a, size.height + 2 * a), CornerRadius(r + a))
}.clip(RoundedCornerShape(radio)).background(fondo)

/** Cinta de precaución dorada y negra que avanza (.barra::after). */
@Composable
fun CintaPrecaucion(modifier: Modifier = Modifier, alto: Dp = 6.dp) {
    val c = LocalColores.current
    val t = bucle(1200, "cinta")
    Canvas(modifier.fillMaxWidth().height(alto).clipToBounds()) {
        drawRect(c.barra)
        val ancho = 12.dp.toPx(); val periodo = 24.dp.toPx(); val h = size.height
        var x = -h - periodo + t * periodo
        while (x < size.width) {
            drawPath(Path().apply { moveTo(x, h); lineTo(x + h, 0f); lineTo(x + h + ancho, 0f); lineTo(x + ancho, h); close() }, c.dorado)
            x += periodo
        }
    }
}

/** Ticker de noticias: el texto va dos veces y se mueve hasta la mitad, así el bucle no se corta. */
@Composable
fun Ticker(textos: List<String>, modifier: Modifier = Modifier) {
    if (textos.isEmpty()) return
    val c = LocalColores.current
    var mitad by remember { mutableIntStateOf(0) }
    val t = bucle(maxOf(12_000, textos.sumOf { it.length } * 260), "ticker")
    val estilo = TextStyle(fontFamily = LocalFuenteTitulo.current, fontWeight = FontWeight(700), fontSize = 16.sp, letterSpacing = 1.sp)
    Box(modifier.fillMaxWidth().background(c.barra).clipToBounds().clearAndSetSemantics { contentDescription = textos.joinToString(". ") }) {
        Row(
            Modifier.wrapContentWidth(Alignment.Start, unbounded = true).padding(top = 8.dp, bottom = 4.dp)
                .graphicsLayer { translationX = -t * mitad }
                .onSizeChanged { mitad = it.width / 2 },
        ) {
            repeat(2) { textos.forEachIndexed { i, s -> Text(s, style = estilo, color = if (i % 2 == 0) c.dorado else Color(0xFFE6E8EE), modifier = Modifier.padding(horizontal = 20.dp), maxLines = 1, softWrap = false) } }
        }
    }
}

/** Título con aberración cromática: sombras cian/ámbar y una ráfaga de rebanadas cada 4.5 s. */
@Composable
fun TextoGlitch(texto: String, estilo: TextStyle, color: Color, modifier: Modifier = Modifier, maxLineas: Int = 1) {
    val c = LocalColores.current
    val p = bucle(4500, "glitch")
    val d = LocalDensity.current
    // Fotogramas del CSS (glitch-base y glitch-rebanada-a/b), a escalones como un glitch de verdad
    val (mover, sombra) = when {
        p in 0.88f..0.91f -> -3f to -6f
        p in 0.91f..0.94f -> 3f to 5f
        p in 0.94f..0.96f -> -1f to -2f
        else -> 0f to -2f
    }
    val corteA = when { p in 0.87f..0.90f -> Triple(0.10f, 0.38f, -10f); p in 0.90f..0.93f -> Triple(0.55f, 0.80f, 8f); p in 0.93f..0.96f -> Triple(0.30f, 0.52f, -5f); else -> null }
    val corteB = when { p in 0.88f..0.91f -> Triple(0.70f, 0.92f, 12f); p in 0.91f..0.95f -> Triple(0.05f, 0.25f, -9f); p in 0.95f..0.97f -> Triple(0.45f, 0.65f, 4f); else -> null }
    val px = { v: Float -> with(d) { v.dp.toPx() } }
    Box(modifier.graphicsLayer { translationX = px(mover) }) {
        Text(texto, style = estilo, color = c.cian, maxLines = maxLineas, modifier = Modifier.graphicsLayer { translationX = px(sombra) }.clearAndSetSemantics { })
        Text(texto, style = estilo, color = c.ambar, maxLines = maxLineas, modifier = Modifier.graphicsLayer { translationX = -px(sombra) }.clearAndSetSemantics { })
        Text(texto, style = estilo, color = color, maxLines = maxLineas)
        // Rebanadas: la misma línea recortada en franjas y desplazada, con su sombra de color
        listOf(Triple(corteA, c.cian, -3f), Triple(corteB, c.ambar, 3f)).forEach { (corte, tinte, lado) ->
            if (corte != null) Text(
                texto, color = color, maxLines = maxLineas,
                style = estilo.copy(shadow = androidx.compose.ui.graphics.Shadow(tinte, Offset(px(lado), 0f), 0f)),
                modifier = Modifier.clearAndSetSemantics { }.graphicsLayer { translationX = px(corte.third) }
                    .drawWithContent { clipRect(top = size.height * corte.first, bottom = size.height * corte.second) { this@drawWithContent.drawContent() } },
            )
        }
    }
}

/** .precio: pestaña dorada inclinada con un reflejo que la recorre. */
@Composable
fun PestanaPrecio(texto: String, modifier: Modifier = Modifier, grande: Boolean = false) {
    val c = LocalColores.current
    val t = bucle(3200, "brillo")
    // 0–55 %: espera; 55–85 %: cruza; luego se queda afuera
    val x = when { t < 0.55f -> -0.6f; t < 0.85f -> -0.6f + (t - 0.55f) / 0.30f * 1.9f; else -> 1.3f }
    Box(
        modifier.clip(FormaInclinada(10.dp, soloIzquierda = true)).background(c.dorado)
            .drawWithContent {
                drawContent()
                val ancho = size.width * 0.4f; val izq = size.width * x; val incl = size.height * 0.36f
                drawPath(
                    Path().apply { moveTo(izq + incl, 0f); lineTo(izq + ancho + incl, 0f); lineTo(izq + ancho, size.height); lineTo(izq, size.height); close() },
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent), izq, izq + ancho + incl),
                )
            }
            .padding(start = 18.dp, end = 14.dp, top = 1.dp, bottom = 1.dp),
    ) {
        Text(texto, color = Color(0xFF15161C), maxLines = 1, style = TextStyle(
            fontFamily = LocalFuenteTitulo.current, fontWeight = FontWeight(900), fontSize = if (grande) 36.sp else 21.sp,
            fontFeatureSettings = "tnum",
        ))
    }
}

/** ✦ que gira y late (cada uno con su desfase). */
@Composable
fun Destello(modifier: Modifier = Modifier, tam: Int = 28, color: Color = LocalColores.current.dorado, desfase: Float = 0f) {
    val t = (bucle(5000, "destello") + desfase) % 1f
    val onda = FastOutSlowInEasing.transform(if (t < 0.5f) t * 2 else (1 - t) * 2)
    Text("✦", color = color, fontSize = tam.sp, modifier = modifier.clearAndSetSemantics { }.graphicsLayer {
        rotationZ = 90f * onda; scaleX = 1f + 0.25f * onda; scaleY = scaleX; alpha = 0.8f + 0.2f * onda
    })
}

/** Personajes en reposo: suben y bajan 10 dp. */
@Composable
fun Modifier.flotar(ms: Int = 4000): Modifier {
    if (!animacionesActivas()) return this
    val inf = rememberInfiniteTransition(label = "flotar")
    val y by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(ms / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "flotar")
    return graphicsLayer { translationY = -10.dp.toPx() * y }
}

/** Líneas de TV (CRT) y banda de interferencia que baja cada 6 s, encima de los banners. */
@Composable
fun LineasCRT(modifier: Modifier = Modifier) {
    val t = bucle(6000, "crt")
    Canvas(modifier.fillMaxSize()) {
        val paso = 4.dp.toPx(); var y = 0f
        while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.10f), Offset(0f, y), Size(size.width, 1.dp.toPx())); y += paso }
        val banda = 90.dp.toPx()
        val arriba = if (t < 0.6f) -banda + (size.height + banda) * (t / 0.6f) else size.height
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.18f), Color.Transparent), arriba, arriba + banda), Offset(0f, arriba), Size(size.width, banda))
    }
}

/** Líneas de velocidad diagonales y scanlines (fondo del login). */
@Composable
fun LineasVelocidad(modifier: Modifier = Modifier) {
    val t = bucle(3000, "velocidad")
    Canvas(modifier.fillMaxSize()) {
        val periodo = 260.dp.toPx(); val grueso = 6.dp.toPx(); val incl = size.height * 0.47f // ~115°
        var x = -incl - periodo + t * periodo
        while (x < size.width) {
            drawPath(Path().apply { moveTo(x, size.height); lineTo(x + incl, 0f); lineTo(x + incl + grueso, 0f); lineTo(x + grueso, size.height); close() }, Color.White.copy(alpha = 0.07f))
            x += periodo
        }
        val paso = 4.dp.toPx(); var y = 0f
        while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.08f), Offset(0f, y), Size(size.width, 1.dp.toPx())); y += paso }
    }
}

/** .btn: paralelogramo azul; al tocarlo se pone negro, se inclina y el texto vibra en cian/ámbar. */
@Composable
fun BotonSun(
    texto: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    fondo: Color = LocalColores.current.tarjetaFuerte, colorTexto: Color = LocalColores.current.sobreFuerte,
    habilitado: Boolean = true, cargando: Boolean = false, chico: Boolean = false,
) {
    val c = LocalColores.current
    val toque = remember { MutableInteractionSource() }
    val tocado by toque.collectIsPressedAsState()
    val vibra = if (tocado) bucle(350, "rgb") else 0f
    val d = if (vibra < 0.5f) 2f else -2f
    val inclinacion = remember { Matrix().apply { values[Matrix.SkewX] = tan(Math.toRadians(6.0)).toFloat() } }
    val bg = when { !habilitado -> c.relleno; tocado -> Color(0xFF15161C); else -> fondo }
    val fg = if (habilitado) (if (tocado) Color.White else colorTexto) else c.apagado
    val estilo = if (chico) Texto.cuerpo.copy(fontWeight = FontWeight.SemiBold)
        else TextStyle(fontFamily = LocalFuenteTitulo.current, fontWeight = FontWeight(800), fontSize = 21.sp, letterSpacing = 0.6.sp)
    Box(
        modifier.heightIn(min = 48.dp)
            .drawWithContent {
                if (!tocado) drawContent()
                else withTransform({ scale(1.03f, 1.03f); transform(inclinacion) }) { this@drawWithContent.drawContent() }
            }
            .clip(if (chico) RoundedCornerShape(3.dp) else FormaInclinada(10.dp)).background(bg)
            .clickable(toque, null, enabled = habilitado, role = Role.Button) { if (!cargando) onClick() }
            .padding(horizontal = if (chico) 14.dp else 18.dp, vertical = if (chico) 8.dp else 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (cargando) CircularProgressIndicator(Modifier.width(20.dp).height(20.dp), color = fg, strokeWidth = 2.dp)
        else Box {
            if (tocado && !chico) {
                Text(texto, style = estilo, color = c.cian, modifier = Modifier.graphicsLayer { translationX = -d.dp.toPx() }.clearAndSetSemantics { })
                Text(texto, style = estilo, color = c.ambar, modifier = Modifier.graphicsLayer { translationX = d.dp.toPx() }.clearAndSetSemantics { })
            }
            Text(texto, style = estilo, color = fg, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        }
    }
}

/** Barra superior negra con ✦ dorado y cinta de precaución; adentro los colores son los de la barra. */
@Composable
fun BarraSun(modifier: Modifier = Modifier, contenido: @Composable RowScope.() -> Unit) {
    val c = LocalColores.current
    Column(modifier.fillMaxWidth().padding(bottom = Espacio.m)) {
        CompositionLocalProvider(LocalColores provides c.copy(tinta = c.sobreBarra, apagado = Color(0xFFA9ADBA))) {
            Row(
                Modifier.fillMaxWidth().background(c.barra).padding(horizontal = Espacio.s, vertical = Espacio.s).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically, content = contenido,
            )
        }
        CintaPrecaucion()
    }
}

/** Imagen de un papel (personaje con fondo transparente); no ocupa lugar si no hay. */
@Composable
fun ImagenSun(papel: ImagenesTema.Papel, modifier: Modifier = Modifier, variante: Int = 0, escala: ContentScale = ContentScale.Fit, alineacion: Alignment = Alignment.Center) {
    val img: ImageBitmap = imagenTema(papel, variante) ?: return
    Image(img, null, modifier, alignment = alineacion, contentScale = escala)
}

/** .vacio: chibi flotando y el texto centrado. */
@Composable
fun VacioSun(texto: String, boton: String?, onBoton: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Column(modifier.fillMaxWidth().padding(Espacio.l * 2), horizontalAlignment = Alignment.CenterHorizontally) {
        ImagenSun(ImagenesTema.Papel.VACIO, Modifier.widthIn(max = 260.dp).heightIn(max = 220.dp).flotar().padding(bottom = Espacio.l), variante = texto.hashCode())
        Text(texto, style = Texto.normal, color = c.tinta, textAlign = TextAlign.Center)
        if (boton != null) {
            Spacer(Modifier.height(Espacio.l))
            BotonSun(boton, onBoton)
        }
    }
}

/** Ventana de confirmar: sticker con chibi arriba; la acción peligrosa en rojo (.btn-peligro). */
@Composable
fun VentanaSun(titulo: String, texto: String, cancelar: String, confirmar: String, onConfirmar: () -> Unit, onCerrar: () -> Unit) {
    val c = LocalColores.current
    Dialog(onCerrar) {
        Column(
            Modifier.padding(8.dp).widthIn(max = 420.dp).fillMaxWidth().sticker(c).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ImagenSun(ImagenesTema.Papel.VENTANA, Modifier.heightIn(max = 140.dp).flotar(3200).padding(bottom = Espacio.m), variante = titulo.hashCode())
            Text(titulo, style = Texto.subtitulo, color = c.tinta, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Espacio.s))
            Text(texto, style = Texto.normal, color = c.apagado, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Espacio.xl))
            Row(horizontalArrangement = Arrangement.spacedBy(Espacio.m)) {
                BotonSun(cancelar, onCerrar, Modifier.weight(1f), fondo = c.barra, colorTexto = c.sobreBarra)
                BotonSun(confirmar, { onConfirmar(); onCerrar() }, Modifier.weight(1f), fondo = Color(0xFFB81E25), colorTexto = Color.White)
            }
        }
    }
}

/** .banner / .banner-admin: degradado azul con brillo cian, ✦, líneas CRT, etiqueta en pestaña azul, monto con glitch y el personaje flotando. */
@Composable
fun BannerTotal(etiqueta: String, montoCentavos: Long, detalle: String, hablado: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, pista: String? = null) {
    val c = LocalColores.current
    val blanco = Color.White
    Box(
        modifier.fillMaxWidth().padding(horizontal = Espacio.l, vertical = Espacio.s)
            .sticker(c, fondo = Color(0xFF1F3FAF))
            .drawBehind {
                drawRect(Brush.linearGradient(listOf(Color(0xFF142C80), Color(0xFF1F3FAF), Color(0xFF2B52D6)), Offset.Zero, Offset(size.width, size.height * 0.6f)))
                drawRect(Brush.radialGradient(listOf(c.cian.copy(alpha = 0.35f), Color.Transparent), Offset(size.width * 0.85f, size.height * 0.2f), size.maxDimension * 0.45f))
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier)
            .clearAndSetSemantics { contentDescription = hablado },
    ) {
        // Personaje a la derecha, con los costados difuminados (mask-image del CSS)
        // Ocupa todo el alto del banner, mida lo que mida el texto
        Box(Modifier.matchParentSize()) { ImagenSun(
            ImagenesTema.Papel.BANNER,
            Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.46f).fillMaxSize().flotar()
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.3f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                },
            variante = etiqueta.hashCode(),
            escala = ContentScale.Crop,
            // Si hay que recortar, que sea de abajo: la cara siempre se ve
            alineacion = Alignment.TopCenter,
        ) }
        Destello(Modifier.align(Alignment.TopStart).padding(start = 150.dp, top = 6.dp), tam = 54, color = blanco.copy(alpha = 0.25f))
        LineasCRT(Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth(0.68f).padding(Espacio.l)) {
            Text(etiqueta, color = blanco, style = Texto.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clip(FormaInclinada(12.dp, soloIzquierda = false)).background(Color(0xFF15161C)).padding(start = 12.dp, end = 22.dp, top = 2.dp, bottom = 3.dp))
            Spacer(Modifier.height(Espacio.s))
            val texto = com.tuusuario.cuentasclaras.dominio.Dinero.formatear(montoAnimado(montoCentavos), conCentavos = false)
            TextoGlitch(texto, Texto.montoXl.copy(fontSize = if (texto.length > 9) 44.sp else 58.sp), blanco)
            Text(detalle, style = Texto.secundario, color = Color(0xFFDCE3FA))
            if (pista != null) Text(pista, style = Texto.etiqueta, color = blanco, modifier = Modifier.padding(top = Espacio.s))
        }
    }
}

/** Encabezado de pantalla (volver/cancelar + título): barra negra en Sunbringer, fila normal en los demás estilos. */
@Composable
fun Encabezado(modifier: Modifier = Modifier, contenido: @Composable RowScope.() -> Unit) {
    if (LocalColores.current.sunbringer) BarraSun(modifier, contenido)
    else Row(modifier.fillMaxWidth().padding(Espacio.s), verticalAlignment = Alignment.CenterVertically, content = contenido)
}
