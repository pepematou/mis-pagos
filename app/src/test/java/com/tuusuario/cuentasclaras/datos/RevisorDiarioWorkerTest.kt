package com.tuusuario.cuentasclaras.datos

import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.tuusuario.cuentasclaras.avisos.Notificador
import com.tuusuario.cuentasclaras.avisos.RevisorDiarioWorker
import com.tuusuario.cuentasclaras.datos.local.BaseDatos
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class RevisorDiarioWorkerTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val hoy = LocalDate.of(2026, 11, 7)
    private lateinit var db: BaseDatos
    private lateinit var repo: Repositorio
    private val notificador = Notificador(ctx)

    @Before fun abrir() {
        db = Room.inMemoryDatabaseBuilder(ctx, BaseDatos::class.java).addCallback(BaseDatos.alCrear).allowMainThreadQueries().build()
        repo = Repositorio(db, Clock.fixed(hoy.atStartOfDay(ZoneId.of("UTC")).toInstant(), ZoneId.of("UTC")))
        notificador.crearCanales()
        shadowOf(ctx as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun cerrar() = db.close()

    private fun worker() = TestListenableWorkerBuilder<RevisorDiarioWorker>(ctx).setWorkerFactory(object : WorkerFactory() {
        override fun createWorker(c: Context, n: String, p: WorkerParameters): ListenableWorker =
            RevisorDiarioWorker(c, p, repo, Preferencias(c), notificador, com.tuusuario.cuentasclaras.deseos.RevisorDeseos(c, repo, Preferencias(c), com.tuusuario.cuentasclaras.datos.red.Descargador(), notificador))
    }).build()

    private suspend fun sub(nombre: String, fecha: LocalDate, aviso: Int) = repo.guardarSuscripcion(
        Suscripcion(nombre = nombre, montoCentavos = 19_900, frecuencia = Frecuencia.MENSUAL, fechaInicio = hoy, proximoCobro = fecha,
            diaAncla = 0, diasAviso = aviso, estado = EstadoSuscripcion.ACTIVA, categoriaId = db.dao().categoriasLista().first().id, creadaEn = 0),
    )

    @Test fun avisaAgrupaYNoRepite() = runTest {
        sub("Spotify", hoy.plusDays(2), 3)      // dentro del aviso
        sub("Disney", hoy.plusDays(2), 3)       // mismo día: se agrupa (RN-07)
        sub("Gimnasio", hoy.plusDays(10), 3)    // todavía no
        val t = repo.guardarMetodo(MetodoPago(alias = "Crédito azul", tipo = TipoMetodo.CREDITO, diaCorte = 6, diaLimitePago = 9))
        repo.guardarCompra(CompraMeses(descripcion = "Laptop", totalCentavos = 1_200_000, meses = 12, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = LocalDate.of(2026, 10, 1), estado = EstadoCompra.ACTIVA, metodoPagoId = t, categoriaId = db.dao().categoriasLista().first().id))

        assertEquals(ListenableWorker.Result.success(), worker().doWork())
        val nm = shadowOf(ctx.getSystemService(NotificationManager::class.java))
        // 1 agrupada de suscripciones + 1 de la tarjeta, que incluye sus meses en vez de mandar otro aviso (1.4)
        assertEquals(2, nm.allNotifications.size)
        val textos = nm.allNotifications.map { it.extras.getCharSequence("android.title").toString() }
        assertTrue(textos.toString(), textos.any { it.contains("2 cobros") })
        assertTrue(textos.toString(), textos.any { it.contains("Paga Crédito azul") })
        val tarjeta = nm.allNotifications.first { it.extras.getCharSequence("android.title").toString().contains("Crédito azul") }
        assertTrue(tarjeta.extras.getCharSequence("android.text").toString().contains("de meses"))
        // Pantalla bloqueada: la versión pública no trae montos
        assertTrue(nm.allNotifications.all { it.publicVersion?.extras?.getCharSequence("android.text")?.contains("$") == false })

        val avisados = db.dao().cobrosLista().filter { it.estado == EstadoCobro.AVISADO }
        assertEquals(3, avisados.size) // Spotify, Disney y el pago de la laptop del 9 nov
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        worker().doWork()
        assertEquals("no repite avisos", 0, nm.allNotifications.size)
    }

    @Test fun tarjetaAvisaAntesYElUltimoDiaSinRepetir() = runTest {
        // Corte 1, límite 9: hoy 7 nov faltan 2 días (aviso de 3 días)
        val t = repo.guardarMetodo(MetodoPago(alias = "Oro", tipo = TipoMetodo.CREDITO, diaCorte = 1, diaLimitePago = 9))
        val nm = shadowOf(ctx.getSystemService(NotificationManager::class.java))
        worker().doWork()
        assertEquals(1, nm.allNotifications.size)
        assertTrue(nm.allNotifications.single().extras.getCharSequence("android.title").toString().startsWith("Paga Oro antes del 9"))
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        worker().doWork()
        assertEquals("no repite el aviso previo", 0, nm.allNotifications.size)

        // El día límite, sin pagar: aviso de último día, una sola vez
        val diaLimite = Repositorio(db, Clock.fixed(LocalDate.of(2026, 11, 9).atStartOfDay(ZoneId.of("UTC")).toInstant(), ZoneId.of("UTC")))
        val w = TestListenableWorkerBuilder<RevisorDiarioWorker>(ctx).setWorkerFactory(object : WorkerFactory() {
            override fun createWorker(c: Context, n: String, p: WorkerParameters): ListenableWorker = RevisorDiarioWorker(c, p, diaLimite, Preferencias(c), notificador, com.tuusuario.cuentasclaras.deseos.RevisorDeseos(c, diaLimite, Preferencias(c), com.tuusuario.cuentasclaras.datos.red.Descargador(), notificador))
        }).build()
        w.doWork()
        assertEquals("Hoy es el último día para pagar Oro", nm.allNotifications.single().extras.getCharSequence("android.title").toString())
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        w.doWork()
        assertEquals(0, nm.allNotifications.size)

        // Pagada: ya no avisa ni aparece por pagar
        repo.pagarTarjeta(t, LocalDate.of(2026, 11, 9))
        assertEquals(com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta.Estado.Pagada, repo.agenda.first().pagosTarjeta(LocalDate.of(2026, 11, 9)).single().estado)
    }

    @Test fun tarjetaSinAvisoNoNotifica() = runTest {
        repo.guardarMetodo(MetodoPago(alias = "Plata", tipo = TipoMetodo.CREDITO, diaCorte = 1, diaLimitePago = 9, avisarPago = false))
        worker().doWork()
        assertEquals(0, shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications.size)
    }
}
