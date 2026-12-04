package com.tuusuario.cuentasclaras.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tuusuario.cuentasclaras.ui.tema.ImagenesTema
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** 1.9.0: las fotos propias del estilo Sunbringer se copian reducidas, en orden de papel, y "de fábrica" las borra. */
@RunWith(RobolectricTestRunner::class)
class ImagenesTemaTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private fun foto(nombre: String, ancho: Int, alto: Int): Uri {
        val f = File(ctx.cacheDir, nombre)
        f.outputStream().use { Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(f)
    }

    @Test fun guardaReducidasEnOrdenYRestaura() = runTest {
        val uris = (1..7).map { foto("f$it.png", 4000, 2000) }
        assertEquals(ImagenesTema.MAXIMO, ImagenesTema.guardar(ctx, uris))
        val propias = ImagenesTema.propias(ctx)
        assertEquals(listOf("0.webp", "1.webp", "2.webp", "3.webp", "4.webp"), propias.map { it.name })
        val tam = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(propias.first().path, tam)
        assertTrue("lado mayor ${tam.outWidth}", tam.outWidth in 1..1600)
        assertEquals(ImagenesTema.Papel.entries.size, ImagenesTema.MAXIMO) // una foto por papel

        ImagenesTema.restaurar(ctx)
        assertTrue(ImagenesTema.propias(ctx).isEmpty())
    }

    @Test fun eleccionFallidaNoBorraLasQueHabia() = runTest {
        ImagenesTema.guardar(ctx, listOf(foto("buena.png", 100, 100)))
        val perdida = Uri.fromFile(File(ctx.cacheDir, "ya-no-existe.png"))
        assertEquals(0, ImagenesTema.guardar(ctx, listOf(perdida)))
        assertEquals(1, ImagenesTema.propias(ctx).size)
    }
}
