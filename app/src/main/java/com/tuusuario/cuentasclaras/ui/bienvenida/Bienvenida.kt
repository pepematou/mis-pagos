package com.tuusuario.cuentasclaras.ui.bienvenida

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.componentes.BotonSecundario
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.tuusuario.cuentasclaras.ui.legal.Documento
import com.tuusuario.cuentasclaras.ui.legal.LegalScreen
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

/**
 * RF-20: tres pantallas de bienvenida que se pueden saltar, y después la aceptación expresa del aviso
 * de privacidad y los términos (no se puede saltar: los datos son financieros).
 * Si solo cambió la versión legal, se muestra directo la aceptación.
 */
@Composable
fun Bienvenida(soloLegal: Boolean, onAceptar: () -> Unit) {
    val c = LocalColores.current
    var paso by rememberSaveable { mutableIntStateOf(if (soloLegal) 3 else 0) }
    var leyendo by remember { mutableStateOf<Documento?>(null) }
    var acepto by rememberSaveable { mutableStateOf(false) }

    leyendo?.let { Box(Modifier.fillMaxSize().background(c.fondo).systemBarsPadding()) { LegalScreen(it) { leyendo = null } }; return }

    val paginas = listOf(
        R.string.bienvenida_1_titulo to R.string.bienvenida_1_texto,
        R.string.bienvenida_2_titulo to R.string.bienvenida_2_texto,
        R.string.bienvenida_3_titulo to R.string.bienvenida_3_texto,
    )
    Column(Modifier.fillMaxSize().background(c.fondo).systemBarsPadding().padding(Espacio.l)) {
        if (paso < 3) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton({ paso = 3 }) { Text(stringResource(R.string.saltar), color = c.apagado) } }
            AnimatedContent(
                paso, Modifier.weight(1f), label = "pagina",
                transitionSpec = { (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut()) },
            ) { p ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    Icon(painterResource(R.drawable.ic_launcher_foreground), null, tint = c.marcador, modifier = Modifier.size(96.dp).offset(x = (-22).dp))
                    Text(stringResource(paginas[p].first), style = Texto.titulo, color = c.tinta, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(Espacio.m))
                    Text(stringResource(paginas[p].second), style = Texto.normal, color = c.tinta)
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = Espacio.l), horizontalArrangement = Arrangement.Center) {
                repeat(3) { i -> val ancho by animateDpAsState(if (i == paso) 24.dp else 8.dp, label = "punto"); Box(Modifier.padding(4.dp).height(8.dp).width(ancho).clip(CircleShape).background(if (i == paso) c.tinta else c.apagado.copy(alpha = 0.4f))) }
            }
            BotonPrincipal(stringResource(R.string.siguiente), { paso++ })
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
                Spacer(Modifier.height(Espacio.l))
                Text(stringResource(R.string.privacidad_titulo), style = Texto.titulo, color = c.tinta, modifier = Modifier.semantics { heading() })
                listOf(R.string.privacidad_punto_1, R.string.privacidad_punto_2, R.string.privacidad_punto_3, R.string.privacidad_punto_4).forEach {
                    Row(Modifier.semantics(mergeDescendants = true) {}) { Text("•  ", color = c.tinta, modifier = Modifier.clearAndSetSemantics {}); Text(stringResource(it), style = Texto.normal, color = c.tinta) }
                }
                BotonSecundario(stringResource(R.string.leer_aviso), { leyendo = Documento.PRIVACIDAD })
                BotonSecundario(stringResource(R.string.leer_terminos), { leyendo = Documento.TERMINOS })
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Espacio.radioM)).toggleable(acepto, role = Role.Checkbox) { acepto = it }.padding(vertical = Espacio.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(acepto, null, colors = CheckboxDefaults.colors(checkedColor = c.marcador, checkmarkColor = c.sobreMarcador))
                    Spacer(Modifier.width(Espacio.s))
                    Text(stringResource(R.string.acepto_legal), style = Texto.normal, color = c.tinta)
                }
            }
            BotonPrincipal(stringResource(R.string.aceptar_continuar), onAceptar, habilitado = acepto)
        }
    }
}
