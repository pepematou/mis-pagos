package com.tuusuario.cuentasclaras.ui.bienvenida

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.BotonPrincipal
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto

@Composable
fun PantallaBloqueo(onDesbloquear: () -> Unit) {
    val c = LocalColores.current
    Column(
        Modifier.fillMaxSize().background(c.fondo).systemBarsPadding().padding(Espacio.l * 2),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.ic_launcher_foreground), null, tint = c.marcador, modifier = Modifier.size(96.dp))
        Text(stringResource(R.string.app_name), style = Texto.titulo, color = c.tinta)
        Spacer(Modifier.height(Espacio.s))
        Text(stringResource(R.string.bloqueada), style = Texto.normal, color = c.apagado)
        Spacer(Modifier.height(Espacio.l * 2))
        BotonPrincipal(stringResource(R.string.desbloquear), onDesbloquear)
    }
}
