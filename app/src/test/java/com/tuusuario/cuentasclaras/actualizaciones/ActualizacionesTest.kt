package com.tuusuario.cuentasclaras.actualizaciones

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.tuusuario.cuentasclaras.avisos.Notificador
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ActualizacionesTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val prefs = Preferencias(ctx)
    private val notificador = Notificador(ctx)
    private val act = Actualizaciones(ctx)
    private var respuesta: String? = null

    private fun release(tag: String, url: String = "https://github.com/pepematou/mis-pagos/releases/tag/$tag", pre: Boolean = false) =
        """{"tag_name":"$tag","html_url":"$url","draft":false,"prerelease":$pre,"assets":[{"name":"x.apk"}],"body":"cambios"}"""

    @Before fun preparar() = runTest {
        act.descargar = { respuesta }
        notificador.crearCanales()
        shadowOf(ctx as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        prefs.buscarActualizaciones(true); prefs.versionAvisada("")
    }

    private fun notificaciones() = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications.size

    private fun worker() = TestListenableWorkerBuilder<ActualizacionWorker>(ctx).setWorkerFactory(object : WorkerFactory() {
        override fun createWorker(c: Context, n: String, p: WorkerParameters): ListenableWorker = ActualizacionWorker(c, p, act, prefs, notificador)
    }).build()

    @Test fun comparaNumeroPorNumero() {
        assertTrue(Actualizaciones.esMasNueva("1.7.1", "1.7.0"))
        assertTrue(Actualizaciones.esMasNueva("v1.10.0", "1.9.9"))
        assertTrue(Actualizaciones.esMasNueva("2.0.0", "1.99.99"))
        assertFalse(Actualizaciones.esMasNueva("1.7.0", "1.7.0"))
        assertFalse(Actualizaciones.esMasNueva("1.6.9", "1.7.0"))
        assertFalse(Actualizaciones.esMasNueva("1.8.0-beta", "1.7.0"))
        assertFalse(Actualizaciones.esMasNueva("hola", "1.7.0"))
    }

    @Test fun leeSoloReleasesConfiables() {
        assertEquals(VersionNueva("1.7.1", "https://github.com/pepematou/mis-pagos/releases/tag/v1.7.1"), Actualizaciones.leer(release("v1.7.1")))
        assertNull(Actualizaciones.leer(release("v1.7.1", url = "https://otro.com/malware.apk")))
        assertNull(Actualizaciones.leer(release("v1.7.1", pre = true)))
        assertNull(Actualizaciones.leer(release("v1.7.1; rm")))
        assertNull(Actualizaciones.leer("no es json"))
    }

    @Test fun avisaUnaSolaVezPorVersion() = runTest {
        respuesta = release("v99.0.0")
        worker().doWork()
        assertEquals(1, notificaciones())
        assertEquals("99.0.0", prefs.actual().versionAvisada)
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        worker().doWork()
        assertEquals(0, notificaciones())
    }

    @Test fun sinVersionNuevaOSinInternetNoAvisa() = runTest {
        respuesta = release("v0.0.1"); worker().doWork()
        respuesta = null; worker().doWork()
        assertEquals(0, notificaciones())
    }

    @Test fun apagadoNiSiquieraPregunta() = runTest {
        prefs.buscarActualizaciones(false)
        var pregunto = false
        act.descargar = { pregunto = true; release("v99.0.0") }
        worker().doWork()
        assertFalse(pregunto)
        assertEquals(0, notificaciones())
    }

    @Test fun leeElApkSoloDelRepositorio() {
        fun conApk(url: String) = """{"tag_name":"v1.8.1","html_url":"https://github.com/pepematou/mis-pagos/releases/tag/v1.8.1","assets":[{"name":"mis-pagos-1.8.1.apk","browser_download_url":"$url"}]}"""
        assertEquals("https://github.com/pepematou/mis-pagos/releases/download/v1.8.1/mis-pagos-1.8.1.apk",
            Actualizaciones.leer(conApk("https://github.com/pepematou/mis-pagos/releases/download/v1.8.1/mis-pagos-1.8.1.apk"))?.apk)
        assertNull(Actualizaciones.leer(conApk("https://malo.com/mis-pagos.apk"))?.apk)
        assertNull(Actualizaciones.leer(release("v1.8.1"))?.apk)
    }

    @Test fun firmaDistintaNoSeInstala() {
        assertTrue(Instalador.mismaFirma(setOf("be59"), setOf("be59")))
        assertFalse(Instalador.mismaFirma(setOf("be59"), setOf("otra")))
        assertFalse(Instalador.mismaFirma(emptySet(), emptySet()))
    }

    @Test fun elWorkerGuardaLaVersionParaInicio() = runTest {
        respuesta = """{"tag_name":"v99.0.0","html_url":"https://github.com/pepematou/mis-pagos/releases/tag/v99.0.0","assets":[{"name":"a.apk","browser_download_url":"https://github.com/pepematou/mis-pagos/releases/download/v99.0.0/a.apk"}]}"""
        worker().doWork()
        assertEquals("99.0.0", prefs.actual().versionDisponible)
        assertTrue(prefs.actual().apkDisponible.endsWith("/a.apk"))
    }

    @Test fun widgetSinMontosSiEstaBloqueado() {
        val hoy = java.time.LocalDate.of(2026, 11, 21)
        val bloqueado = com.tuusuario.cuentasclaras.widget.WidgetPagos.dibujar(ctx, null, hoy)
        val abierto = com.tuusuario.cuentasclaras.widget.WidgetPagos.dibujar(ctx, com.tuusuario.cuentasclaras.datos.repositorio.Agenda(), hoy)
        val padre = android.widget.FrameLayout(ctx)
        val v1 = bloqueado.apply(ctx, padre); val v2 = abierto.apply(ctx, padre)
        val monto = com.tuusuario.cuentasclaras.R.id.widget_monto
        assertEquals(android.view.View.GONE, v1.findViewById<android.view.View>(monto).visibility)
        assertEquals("$0", v2.findViewById<android.widget.TextView>(monto).text.toString())
    }
}
