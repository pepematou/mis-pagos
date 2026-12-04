package com.tuusuario.cuentasclaras.ui.componentes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoFecha(inicial: LocalDate, minimo: LocalDate?, onElegir: (LocalDate) -> Unit, onCerrar: () -> Unit) {
    val minMillis = minimo?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = inicial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = minMillis == null || utcTimeMillis >= minMillis
        },
    )
    DatePickerDialog(
        onDismissRequest = onCerrar,
        confirmButton = {
            TextButton({ estado.selectedDateMillis?.let { onElegir(LocalDate.ofEpochDay(it / 86_400_000)) }; onCerrar() }) { Text(stringResource(R.string.listo)) }
        },
        dismissButton = { TextButton(onCerrar) { Text(stringResource(R.string.cancelar)) } },
    ) { DatePicker(estado) }
}

@Composable
fun <T> DialogoLista(titulo: String, opciones: List<Pair<T, String>>, onElegir: (T) -> Unit, onCerrar: () -> Unit) {
    val c = LocalColores.current
    AlertDialog(
        onDismissRequest = onCerrar, title = { Text(titulo) },
        confirmButton = { TextButton(onCerrar) { Text(stringResource(R.string.cancelar)) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                opciones.forEach { (v, t) ->
                    Text(t, style = Texto.normal, color = c.tinta, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { onElegir(v); onCerrar() }.padding(vertical = 12.dp))
                }
            }
        },
    )
}

@Composable
fun DialogoConfirmar(titulo: String, texto: String, confirmar: String, onConfirmar: () -> Unit, onCerrar: () -> Unit) {
    val c = LocalColores.current
    // 1.9.0 Sunbringer: ventana sticker con chibi y botón rojo
    if (c.sunbringer) return VentanaSun(titulo, texto, stringResource(R.string.cancelar), confirmar, onConfirmar, onCerrar)
    AlertDialog(
        onDismissRequest = onCerrar, title = { Text(titulo) }, text = { Text(texto) },
        confirmButton = { TextButton({ onConfirmar(); onCerrar() }) { Text(confirmar, color = c.urgente) } },
        dismissButton = { TextButton(onCerrar) { Text(stringResource(R.string.cancelar)) } },
    )
}
