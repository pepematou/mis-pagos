package com.tuusuario.cuentasclaras.ui.tema

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 1.9.0: personajes del estilo Sunbringer. De fábrica: assets/sunbringer/ (fan art, fuera de git).
 * Propias: hasta 5 fotos en filesDir/sunbringer/ (privado, fuera del respaldo) que reemplazan los papeles en orden.
 */
object ImagenesTema {
    enum class Papel(val fabrica: List<String>) {
        // 1.9.2: se usan las 22; cada pantalla o cada vez elige una distinta
        BANNER(listOf("admin_eldreda", "eldreda", "capa_roja", "fig_eldreda", "guino", "halo", "registro", "mirada", "estrellas")),
        BLOQUEO(listOf("hero_login", "poster", "fig_lindverne")),
        VACIO(listOf("chibi_centro", "chibi_izq", "chibi_der", "fig_chibi", "chibi_peluche", "peluche")),
        VENTANA(listOf("chibi_bandera", "bandera")),
        HOJA(listOf("chibis_trio", "banner_catalogo")),
    }

    const val MAXIMO = 5
    private const val LADO_MAXIMO = 1600
    private const val CARPETA = "sunbringer"

    /** Sube cada vez que cambian las propias, para recargar en pantalla. */
    val version = mutableIntStateOf(0)
    private val cache = HashMap<String, ImageBitmap?>()

    private fun carpeta(ctx: Context) = File(ctx.filesDir, CARPETA)

    /** Propias en orden: la i-ésima reemplaza al i-ésimo papel. */
    fun propias(ctx: Context): List<File> =
        carpeta(ctx).listFiles { f -> f.name.endsWith(".webp") }?.sortedBy { it.name }.orEmpty()

    /** Imagen del papel; [variante] elige entre las de fábrica (p. ej. un chibi distinto por pantalla). Fuera del hilo principal. */
    fun cargar(ctx: Context, papel: Papel, variante: Int = 0): ImageBitmap? {
        val propia = propias(ctx).getOrNull(papel.ordinal)
        val clave = propia?.path ?: "fabrica/${papel.fabrica[Math.floorMod(variante, papel.fabrica.size)]}"
        synchronized(cache) { if (cache.containsKey(clave)) return cache[clave] }
        val img = runCatching {
            if (propia != null) BitmapFactory.decodeFile(propia.path)
            else ctx.assets.open("$CARPETA/${clave.removePrefix("fabrica/")}.webp").use(BitmapFactory::decodeStream)
        }.getOrNull()?.asImageBitmap()
        synchronized(cache) { cache[clave] = img }
        return img
    }

    /** Copia hasta [MAXIMO] fotos reducidas. Devuelve cuántas quedaron; si ninguna se pudo leer, no toca las que había. */
    suspend fun guardar(ctx: Context, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        val nuevas = uris.take(MAXIMO).mapNotNull { leerReducida(ctx, it) }
        if (nuevas.isEmpty()) return@withContext 0
        val dir = carpeta(ctx).apply { deleteRecursively(); mkdirs() }
        nuevas.forEachIndexed { i, b ->
            File(dir, "$i.webp").outputStream().use { b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 88, it) }
            b.recycle()
        }
        olvidar()
        nuevas.size
    }

    suspend fun restaurar(ctx: Context): Unit = withContext(Dispatchers.IO) {
        carpeta(ctx).deleteRecursively()
        olvidar()
    }

    private fun olvidar() {
        synchronized(cache) { cache.clear() }
        version.intValue++
    }

    private fun leerReducida(ctx: Context, uri: Uri): Bitmap? = runCatching {
        val cr = ctx.contentResolver
        val tam = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, tam) }
        if (tam.outWidth <= 0 || tam.outHeight <= 0) return null
        var muestra = 1
        while (maxOf(tam.outWidth, tam.outHeight) / (muestra * 2) >= LADO_MAXIMO) muestra *= 2
        val b = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra }) } ?: return null
        val escala = LADO_MAXIMO.toFloat() / maxOf(b.width, b.height)
        if (escala >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * escala).toInt(), (b.height * escala).toInt(), true).also { if (it !== b) b.recycle() }
    }.getOrNull()
}

/** Imagen del papel cargada en segundo plano; null mientras carga o si no hay. */
@Composable
fun imagenTema(papel: ImagenesTema.Papel, variante: Int = 0): ImageBitmap? {
    val ctx = LocalContext.current
    val v by ImagenesTema.version
    val img by produceState<ImageBitmap?>(null, papel, variante, v) { value = withContext(Dispatchers.IO) { ImagenesTema.cargar(ctx, papel, variante) } }
    return img
}
