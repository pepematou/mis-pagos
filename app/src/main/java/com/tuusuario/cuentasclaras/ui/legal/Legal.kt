package com.tuusuario.cuentasclaras.ui.legal

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

/** Al cambiar el aviso o los términos se sube este número y la app vuelve a pedir aceptación. */
const val VERSION_LEGAL = 3

enum class Documento(@RawRes val archivo: Int, @StringRes val titulo: Int) {
    PRIVACIDAD(R.raw.aviso_privacidad, R.string.aviso_privacidad),
    TERMINOS(R.raw.terminos, R.string.terminos),
    LICENCIAS(R.raw.licencias, R.string.licencias),
}

@Composable
fun LegalScreen(doc: Documento, volver: () -> Unit) {
    val c = LocalColores.current
    val ctx = LocalContext.current
    val lineas = remember(doc) { ctx.resources.openRawResource(doc.archivo).bufferedReader().use { it.readLines() } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(Espacio.s), verticalAlignment = Alignment.CenterVertically) {
            IconButton(volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = c.tinta) }
            Text(stringResource(doc.titulo), style = Texto.subtitulo, color = c.tinta)
        }
        LazyColumn(Modifier.padding(horizontal = Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
            items(lineas.filter { it.isNotBlank() }) { l ->
                when {
                    l.startsWith("# ") -> Text(l.removePrefix("# "), style = Texto.titulo, color = c.tinta, modifier = Modifier.semantics { heading() })
                    l.startsWith("## ") -> Text(l.removePrefix("## "), style = Texto.subtitulo, color = c.tinta, modifier = Modifier.padding(top = Espacio.m).semantics { heading() })
                    l.startsWith("- ") -> Text("•  " + l.removePrefix("- "), style = Texto.normal, color = c.tinta, modifier = Modifier.padding(start = Espacio.s))
                    else -> Text(l, style = Texto.normal, color = c.tinta)
                }
            }
            item { Spacer(Modifier.height(Espacio.l * 2)) }
        }
    }
}
