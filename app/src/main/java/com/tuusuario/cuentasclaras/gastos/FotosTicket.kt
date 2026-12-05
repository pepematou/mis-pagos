package com.tuusuario.cuentasclaras.gastos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/** 1.12: fotos de tickets reducidas en filesDir/tickets (privado de la app; no viajan en el respaldo). */
object FotosTicket {
    const val LADO_MAXIMO = 1600

    fun carpeta(ctx: Context) = File(ctx.filesDir, "tickets").apply { mkdirs() }
    fun archivo(ctx: Context, nombre: String) = File(carpeta(ctx), nombre)

    /** Destino temporal para la cámara del sistema (TakePicture pide un content://). */
    fun uriCamara(ctx: Context): Uri =
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.archivos", File(ctx.cacheDir, "camara").apply { mkdirs() }.resolve("ticket.jpg"))

    /** Tamaño final conservando proporción; nunca agranda. */
    fun escala(ancho: Int, alto: Int, maximo: Int = LADO_MAXIMO): Pair<Int, Int> {
        val mayor = maxOf(ancho, alto)
        if (mayor <= maximo) return ancho to alto
        val f = maximo.toDouble() / mayor
        return maxOf(1, (ancho * f).toInt()) to maxOf(1, (alto * f).toInt())
    }

    /** Lee la imagen, la reduce y la guarda como JPEG. Devuelve el nombre del archivo. */
    fun guardar(ctx: Context, origen: Uri): String {
        val bmp = if (Build.VERSION.SDK_INT >= 28) {
            // ImageDecoder respeta la orientación EXIF y reduce al decodificar
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, origen)) { d, info, _ ->
                val (w, h) = escala(info.size.width, info.size.height); d.setTargetSize(w, h)
            }
        } else {
            // shortcut: en Android 8 no se corrige la orientación EXIF; la foto puede salir girada
            val opciones = BitmapFactory.Options().apply { inSampleSize = 2 }
            ctx.contentResolver.openInputStream(origen).use { BitmapFactory.decodeStream(it, null, opciones) }
                ?.let { val (w, h) = escala(it.width, it.height); Bitmap.createScaledBitmap(it, w, h, true) }
        } ?: error("imagen ilegible")
        val nombre = UUID.randomUUID().toString() + ".jpg"
        archivo(ctx, nombre).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        return nombre
    }
}
