package com.tuusuario.cuentasclaras.ui.inicio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.MargenPantalla
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

/** 1.16: cuatro pasos para empezar; cada uno se palomea solo con lo que ya hay en la app. */
@Composable
internal fun PrimerosPasos(hechos: List<Boolean>, acciones: List<() -> Unit>, ocultar: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val textos = listOf(R.string.paso_ingreso, R.string.paso_pago, R.string.paso_gasto, R.string.paso_deteccion)
    Column(modifier.fillMaxWidth().padding(horizontal = MargenPantalla, vertical = Espacio.s).superficie(c, RoundedCornerShape(Espacio.radioM)).padding(vertical = Espacio.s)) {
        Row(Modifier.padding(start = Espacio.l, end = Espacio.xs), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.primeros_pasos), style = Texto.subtitulo, color = c.tinta, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.pasos_de, hechos.count { it }, hechos.size), style = Texto.secundario, color = c.apagado)
            }
            TextButton(ocultar) { Text(stringResource(R.string.ocultar), color = c.marcador) }
        }
        textos.forEachIndexed { i, t ->
            val hecho = hechos[i]
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = !hecho, role = Role.Button, onClick = acciones[i]).padding(horizontal = Espacio.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hecho) Icon(Icons.Filled.CheckCircle, null, tint = c.pagado, modifier = Modifier.size(22.dp))
                else androidx.compose.foundation.layout.Box(Modifier.size(22.dp).padding(2.dp).border(2.dp, c.apagado, CircleShape))
                Spacer(Modifier.width(Espacio.m))
                Text(
                    stringResource(t), style = Texto.cuerpo, color = if (hecho) c.apagado else c.tinta, modifier = Modifier.weight(1f),
                    textDecoration = if (hecho) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                )
                if (!hecho) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.apagado)
            }
        }
    }
}
