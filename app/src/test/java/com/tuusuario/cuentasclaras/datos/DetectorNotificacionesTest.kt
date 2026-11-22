package com.tuusuario.cuentasclaras.datos

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tuusuario.cuentasclaras.avisos.Notificador
import com.tuusuario.cuentasclaras.datos.local.BaseDatos
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.gastos.DetectorNotificaciones
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Clock

@RunWith(RobolectricTestRunner::class)
class DetectorNotificacionesTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: BaseDatos
    private lateinit var repo: Repositorio
    private lateinit var detector: DetectorNotificaciones

    @Before fun preparar() {
        db = Room.inMemoryDatabaseBuilder(ctx, BaseDatos::class.java).addCallback(BaseDatos.alCrear).allowMainThreadQueries().build()
        repo = Repositorio(db, Clock.systemDefaultZone())
        val notificador = Notificador(ctx).also { it.crearCanales() }
        shadowOf(ctx as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        runBlocking { repo.elegirBanco("com.banco.elegido", "Banco", true) }
        // Sin onCreate de Hilt: se inyecta a mano
        detector = Robolectric.buildService(DetectorNotificaciones::class.java).get().apply {
            this.repo = this@DetectorNotificacionesTest.repo; prefs = Preferencias(ctx); this.notificador = notificador
        }
        detector.onListenerConnected()
        Thread.sleep(500)
    }

    @After fun cerrar() = db.close()

    private fun sbn(paquete: String, texto: String): StatusBarNotification {
        val n = Notification.Builder(ctx, "x").setContentTitle("Tu banco").setContentText(texto).build()
        return StatusBarNotification(paquete, paquete, 1, null, Process.myUid(), 0, 0, n, Process.myUserHandle(), System.currentTimeMillis())
    }

    private fun esperar(cond: () -> Boolean) { repeat(40) { if (cond()) return; Thread.sleep(50) } }

    @Test fun ignoraAppsNoElegidas() {
        detector.onNotificationPosted(sbn("com.whatsapp", "Compra aprobada por $345.00 en OXXO"))
        Thread.sleep(500)
        assertTrue(runBlocking { db.dao().gastosLista() }.isEmpty())
    }

    @Test fun bancoElegidoCreaPendienteYPregunta() {
        detector.onNotificationPosted(sbn("com.banco.elegido", "Compra aprobada por $345.00 en OXXO SUC CENTRO con tu tarjeta terminación 4821."))
        esperar { runBlocking { db.dao().gastosLista() }.isNotEmpty() }
        val g = runBlocking { db.dao().gastosLista() }.single()
        assertEquals(EstadoGasto.PENDIENTE, g.estado); assertEquals(34_500L, g.montoCentavos)
        val nm = shadowOf(ctx.getSystemService(NotificationManager::class.java))
        esperar { nm.allNotifications.isNotEmpty() }
        assertTrue(nm.allNotifications.single().extras.getCharSequence("android.title").toString().contains("$345.00"))
    }
}
