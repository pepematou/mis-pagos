package com.tuusuario.cuentasclaras.ui.gastos

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.ui.componentes.superficie
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.dominio.gastos.LectorTicket
import com.tuusuario.cuentasclaras.ui.tema.Espacio
import com.tuusuario.cuentasclaras.ui.tema.LocalColores
import com.tuusuario.cuentasclaras.ui.tema.Texto
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * RF-41 / §10.3 VisorTicket. ML Kit con el modelo incluido en la app: no descarga nada ni usa internet.
 * Siempre termina en la pantalla de confirmación del gasto.
 */
@Composable
fun TicketScreen(usar: (LectorTicket.Lectura) -> Unit, aMano: () -> Unit, cerrar: () -> Unit) {
    val c = LocalColores.current
    val ctx = LocalContext.current
    var permiso by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var negado by remember { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permiso = it; negado = !it }
    LaunchedEffect(Unit) { if (!permiso) pedir.launch(Manifest.permission.CAMERA) }
    var lectura by remember { mutableStateOf<LectorTicket.Lectura?>(null) }
    var sinTotal by remember { mutableStateOf(false) }
    LaunchedEffect(permiso) { if (permiso) { delay(8_000); if (lectura == null) sinTotal = true } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (permiso) Visor { l -> if (lectura == null && l.totalCentavos != null) lectura = l }
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(Espacio.l), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(cerrar) { Text(stringResource(R.string.cancelar), color = Color.White) }
                Text(stringResource(R.string.acomoda_ticket), color = Color.White, style = Texto.secundario, modifier = Modifier.weight(1f))
            }
            // Recuadro guía; se enmarca en amarillo al leer el total
            Box(Modifier.fillMaxWidth().weight(1f).padding(vertical = Espacio.l)
                .border(3.dp, if (lectura != null) c.marcador else Color.White.copy(alpha = 0.7f), RoundedCornerShape(Espacio.radioM)))
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                val l = lectura
                when {
                    negado -> Aviso(stringResource(R.string.camara_negada), stringResource(R.string.escribir_a_mano), aMano)
                    l != null -> Row(
                        Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioL)).padding(Espacio.l),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(l.tienda ?: stringResource(R.string.ticket), style = Texto.secundario, color = c.apagado)
                            Text(Dinero.formatear(l.totalCentavos ?: 0), style = Texto.titulo, color = c.tinta)
                        }
                        Button({ usar(l) }, colors = ButtonDefaults.buttonColors(containerColor = c.marcador, contentColor = c.sobreMarcador)) { Text(stringResource(R.string.usar)) }
                    }
                    sinTotal -> Aviso(stringResource(R.string.no_se_ve_total), stringResource(R.string.escribir_a_mano), aMano)
                }
            }
        }
    }
}

@Composable
private fun Aviso(texto: String, boton: String, accion: () -> Unit) {
    val c = LocalColores.current
    Column(Modifier.fillMaxWidth().superficie(c, RoundedCornerShape(Espacio.radioL)).padding(Espacio.l)) {
        Text(texto, style = Texto.normal, color = c.tinta)
        TextButton(accion) { Text(boton, color = c.tinta) }
    }
}

// cuadro.image es la API estándar para pasar cuadros de CameraX a ML Kit
@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
private fun Visor(alLeer: (LectorTicket.Lectura) -> Unit) {
    val ctx = LocalContext.current
    val dueno = LocalLifecycleOwner.current
    val reconocedor = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val hilo = remember { Executors.newSingleThreadExecutor() }
    val ocupado = remember { AtomicBoolean(false) }
    DisposableEffect(Unit) { onDispose { reconocedor.close(); hilo.shutdown() } }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { contexto ->
            val vista = PreviewView(contexto)
            val futuro = ProcessCameraProvider.getInstance(contexto)
            futuro.addListener({
                val proveedor = futuro.get()
                val vistaPrevia = Preview.Builder().build().also { it.surfaceProvider = vista.surfaceProvider }
                val analisis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analisis.setAnalyzer(hilo) { cuadro ->
                    val imagen = cuadro.image
                    if (imagen == null || !ocupado.compareAndSet(false, true)) { cuadro.close(); return@setAnalyzer }
                    reconocedor.process(InputImage.fromMediaImage(imagen, cuadro.imageInfo.rotationDegrees))
                        .addOnSuccessListener { t -> alLeer(LectorTicket.leer(t.text)) }
                        .addOnCompleteListener { ocupado.set(false); cuadro.close() }
                }
                proveedor.unbindAll()
                proveedor.bindToLifecycle(dueno, CameraSelector.DEFAULT_BACK_CAMERA, vistaPrevia, analisis)
            }, ContextCompat.getMainExecutor(ctx))
            vista
        },
    )
}
