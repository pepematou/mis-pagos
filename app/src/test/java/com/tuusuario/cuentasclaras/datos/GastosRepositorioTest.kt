package com.tuusuario.cuentasclaras.datos

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tuusuario.cuentasclaras.datos.local.BaseDatos
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.datos.respaldo.Respaldo
import com.tuusuario.cuentasclaras.dominio.gastos.AnalizadorNotificacion
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class GastosRepositorioTest {
    private lateinit var db: BaseDatos
    private var ahora = LocalDateTime.of(2026, 11, 7, 18, 14)
    private val reloj = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId?) = this
        override fun instant(): Instant = ahora.atZone(ZoneId.of("UTC")).toInstant()
    }
    private lateinit var repo: Repositorio
    private val banco = "com.banco.prueba"

    @Before fun abrir() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BaseDatos::class.java)
            .addCallback(BaseDatos.alCrear).allowMainThreadQueries().build()
        repo = Repositorio(db, reloj)
        repo.elegirBanco(banco, "Banco Prueba", true)
    }

    @After fun cerrar() = db.close()

    private suspend fun cat() = db.dao().categoriasLista().first().id

    @Test fun noElegidoSeIgnora() = runTest {
        assertNull(repo.registrarDeteccion("com.otra.app", "Compra aprobada por $345.00 en OXXO"))
        assertTrue(db.dao().gastosLista().isEmpty())
    }

    @Test fun sinNumerosNoSeRegistra() = runTest {
        assertNull(repo.registrarDeteccion(banco, "Tu estado de cuenta ya está disponible. Inicia sesión para verlo"))
        assertTrue(db.dao().gastosLista().isEmpty())
        // Con número pero sin entenderse, sigue quedando para enseñarle a la app
        assertEquals(EstadoGasto.SIN_LEER, repo.registrarDeteccion(banco, "Movimiento 345.00 OXXO")!!.estado)
    }

    @Test fun detectaYConfirma() = runTest {
        val g = repo.registrarDeteccion(banco, "Compra aprobada por $345.00 en OXXO SUC CENTRO con tu tarjeta terminación 4821.")!!
        assertEquals(EstadoGasto.PENDIENTE, g.estado)
        assertEquals(0L, repo.agenda.first().resumenGastos(ahora.toLocalDate()).totalMes) // pendiente no suma (RF-34)
        repo.confirmarGasto(g.id)
        assertEquals(34_500L, repo.agenda.first().resumenGastos(ahora.toLocalDate()).totalMes)
    }

    @Test fun duplicadoEnDiezMinutos() = runTest {
        val t = "Compra aprobada por $345.00 en OXXO con tu tarjeta terminación 4821."
        assertNotNull(repo.registrarDeteccion(banco, t))
        ahora = ahora.plusMinutes(3)
        assertNull(repo.registrarDeteccion(banco, t))
        assertEquals(1, repo.agenda.first().pendientes().size)
    }

    @Test fun cargoDeNetflixMarcaElCobroPagadoYRegistraAumento() = runTest {
        val sid = repo.guardarSuscripcion(Suscripcion(nombre = "Netflix", montoCentavos = 21_900, frecuencia = Frecuencia.MENSUAL, fechaInicio = LocalDate.of(2026, 11, 1),
            proximoCobro = LocalDate.of(2026, 11, 8), diaAncla = 8, diasAviso = 3, estado = EstadoSuscripcion.ACTIVA, categoriaId = cat(), creadaEn = 0))
        val g = repo.registrarDeteccion(banco, "Cargo recurrente NETFLIX.COM $229.00")!!
        assertNotNull(g.cobroId)
        repo.confirmarGasto(g.id)
        val cobros = db.dao().cobrosDeSuscripcionLista(sid)
        assertEquals(EstadoCobro.PAGADO, cobros.first { it.fecha == LocalDate.of(2026, 11, 8) }.estado)
        assertEquals(22_900, db.dao().suscripcionAhora(sid)!!.montoCentavos)
        // No cuenta como gasto del día (RN-14)
        assertEquals(0L, repo.agenda.first().resumenGastos(ahora.toLocalDate()).totalMes)
    }

    @Test fun retiroSubeEfectivoYNoEsGasto() = runTest {
        repo.confirmarGasto(repo.registrarDeteccion(banco, "Retiro en cajero por $1,000.00 con tarjeta *4821")!!.id)
        repo.guardarGasto(Gasto(montoCentavos = 12_000, comercio = "Tacos al pastor", fecha = ahora, tipo = TipoMovimiento.COMPRA, medio = Medio.EFECTIVO,
            origen = OrigenGasto.MANUAL, estado = EstadoGasto.CONFIRMADO))
        val r = repo.agenda.first().resumenGastos(ahora.toLocalDate())
        assertEquals(88_000L, r.efectivo); assertEquals(12_000L, r.totalMes)
    }

    @Test fun ajusteDeEfectivo() = runTest {
        repo.ajustarEfectivo(50_000, "Me regalaron")
        assertEquals(50_000L, repo.agenda.first().resumenGastos(ahora.toLocalDate()).efectivo)
        repo.ajustarEfectivo(20_000, "No cuadraba")
        assertEquals(20_000L, repo.agenda.first().efectivoReal())
    }

    @Test fun aprendeCategoria() = runTest {
        val otra = db.dao().categoriasLista()[2].id
        val g = repo.registrarDeteccion(banco, "Compra aprobada por $50.00 en OXXO SUC CENTRO")!!
        repo.confirmarGasto(g.copy(categoriaId = otra))
        ahora = ahora.plusHours(1)
        assertEquals(otra, repo.registrarDeteccion(banco, "Compra aprobada por $70.00 en OXXO SUC CENTRO")!!.categoriaId)
    }

    @Test fun autoConfirmar() = runTest {
        repo.autoConfirmar(banco, true)
        assertEquals(EstadoGasto.CONFIRMADO, repo.registrarDeteccion(banco, "Compra aprobada por $50.00 en OXXO")!!.estado)
    }

    @Test fun usaTarjetaPorUltimos4() = runTest {
        val m = repo.guardarMetodo(MetodoPago(alias = "Débito azul", tipo = TipoMetodo.DEBITO, ultimos4 = "4821"))
        assertEquals(m, repo.registrarDeteccion(banco, "Compra aprobada por $50.00 en OXXO terminación 4821")!!.metodoPagoId)
    }

    @Test fun sinLeerYEnsenar() = runTest {
        val g = repo.registrarDeteccion(banco, "BANCOX: Se registro mov. de 345.00 MX en comercio OXXO SUC CENTRO")!!
        assertEquals(EstadoGasto.SIN_LEER, g.estado)
        assertTrue(repo.ensenarRegla(g.id, "345.00", "OXXO SUC CENTRO"))
        assertEquals(34_500L, db.dao().gasto(g.id)!!.montoCentavos)
        ahora = ahora.plusHours(1)
        val siguiente = repo.registrarDeteccion(banco, "BANCOX: Se registro mov. de 99.90 MX en comercio CINEPOLIS")!!
        assertEquals(9_990L, siguiente.montoCentavos); assertEquals("CINEPOLIS", siguiente.comercio)
        // La regla aprendida sobrevive al respaldo y su patrón pasa la validación
        Respaldo.deJson(repo.exportar().aJson()).validar()
    }

    @Test fun textoGuardadoSinSaldoYSeBorraALos30Dias() = runTest {
        val g = repo.registrarDeteccion(banco, "Compraste $89.50 en STARBUCKS. Saldo disponible $1,234.00")!!
        assertFalse(g.textoOriginal!!.contains("1,234"))
        ahora = ahora.plusDays(31)
        repo.revisar()
        assertNull(db.dao().gasto(g.id)!!.textoOriginal)
    }

    @Test fun respaldoRechazaPatronManipulado() = runTest {
        val r = repo.exportar()
        val malo = r.copy(reglas = r.reglas.map { it.copy(patronMonto = "(a+)+$") })
        assertThrows(IllegalArgumentException::class.java) { malo.validar() }
    }

    @Test fun respaldoV1SigueImportando() {
        val v1 = """{"formato":"cuentas-claras","version":1,"exportadoEn":0,"categorias":[{"id":1,"nombre":"Otros","colorHex":"#687089","predeterminada":true}],"metodos":[],"suscripciones":[],"compras":[],"cobros":[],"cambios":[]}"""
        Respaldo.deJson(v1.toByteArray()).validar()
    }

    @Test fun reglaCreadaTieneFormaSegura() {
        val p = AnalizadorNotificacion.crearRegla("Mov. de 345.00 MX en comercio OXXO, tarj", "345.00", "OXXO")!!
        val r = Respaldo(exportadoEn = 0, categorias = emptyList(), metodos = emptyList(), suscripciones = emptyList(), compras = emptyList(),
            cobros = emptyList(), cambios = emptyList(),
            reglas = listOf(com.tuusuario.cuentasclaras.datos.local.ReglaBanco(paqueteApp = "com.x.y", nombreBanco = "X", patronMonto = p.monto, patronComercio = p.comercio)))
        r.validar()
    }

    @Test fun notificacionViejaNoReviveGastoDescartado() = runTest {
        val g = repo.registrarDeteccion(banco, "Compra aprobada por $345.00 en OXXO")!!
        repo.descartarGasto(g.id)
        repo.confirmarGasto(g.id) // botón "Registrar" de la notificación vieja
        assertEquals(EstadoGasto.DESCARTADO, db.dao().gasto(g.id)!!.estado)
    }

    @Test fun sinLeerRepetidoSeGuardaUnaVez() = runTest {
        assertNotNull(repo.registrarDeteccion(banco, "Movimiento de 345.00 en tu cuenta, revisa la app"))
        ahora = ahora.plusMinutes(2)
        assertNull(repo.registrarDeteccion(banco, "Movimiento de 345.00 en tu cuenta, revisa la app"))
        assertEquals(1, repo.agenda.first().pendientes().size)
    }

    @Test fun reglaEnsenadaConDiagonalSobreviveAlRespaldo() = runTest {
        val g = repo.registrarDeteccion(banco, "BANCO\\X: mov. de 345.00 MX en comercio OXXO\\SUC")!!
        assertTrue(repo.ensenarRegla(g.id, "345.00", "OXXO"))
        Respaldo.deJson(repo.exportar().aJson()).validar()
    }

    @Test fun noEsGastoEnSinLeerAprendeAIgnorar() = runTest {
        val g = repo.registrarDeteccion(banco, "Ganaste 120 puntos el 05/11")!!
        val antes = repo.descartarGasto(g.id)!!
        ahora = ahora.plusHours(1)
        assertNull(repo.registrarDeteccion(banco, "Ganaste 80 puntos el 12/11")) // misma forma, otros números
        assertNotNull(repo.registrarDeteccion(banco, "Movimiento de 300 en tu cuenta"))  // otro aviso sí se guarda
        // Deshacer quita lo aprendido
        repo.restaurarGasto(antes)
        ahora = ahora.plusHours(1)
        assertNotNull(repo.registrarDeteccion(banco, "Ganaste 50 puntos el 13/11"))
    }

    @Test fun descartarCompraEntendidaNoAprende() = runTest {
        repo.descartarGasto(repo.registrarDeteccion(banco, "Compra aprobada por $345.00 en OXXO")!!.id)
        ahora = ahora.plusHours(1)
        assertNotNull(repo.registrarDeteccion(banco, "Compra aprobada por $99.00 en OXXO"))
        assertTrue(db.dao().ignoradosLista().isEmpty())
    }

    @Test fun olvidarYRespaldoDeIgnorados() = runTest {
        repo.descartarGasto(repo.registrarDeteccion(banco, "Ganaste 120 puntos")!!.id)
        val r = Respaldo.deJson(repo.exportar().aJson()).also { it.validar() }
        assertEquals(1, r.ignorados.size)
        repo.importar(r)
        assertEquals(1, db.dao().ignoradosLista().size)
        repo.olvidarIgnorados(banco)
        ahora = ahora.plusHours(1)
        assertNotNull(repo.registrarDeteccion(banco, "Ganaste 70 puntos"))
    }

    @Test fun limiteAvisaUnaVezAl80YAl100() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val notificador = com.tuusuario.cuentasclaras.avisos.Notificador(ctx).also { it.crearCanales() }
        val prefs = com.tuusuario.cuentasclaras.datos.preferencias.Preferencias(ctx)
        prefs.limitesAvisados(emptySet())
        val revisor = com.tuusuario.cuentasclaras.avisos.RevisorLimites(repo, prefs, notificador)
        val nm = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java))
        val cat = db.dao().categoriasLista().first().let { repo.guardarCategoria(it.copy(limiteCentavos = 100_000)); it.id }
        suspend fun gastar(monto: Long) = repo.confirmarGasto(repo.registrarDeteccion(banco, "Compra aprobada por $${monto / 100}.00 en OXXO")!!.copy(categoriaId = cat))

        gastar(50_000); revisor.revisar()
        assertEquals(0, nm.allNotifications.size)
        ahora = ahora.plusHours(1); gastar(35_000); revisor.revisar()   // 85 %
        assertEquals(1, nm.allNotifications.size)
        revisor.revisar()                                                 // no se repite
        assertEquals(1, prefs.actual().limitesAvisados.size)
        ahora = ahora.plusHours(1); gastar(20_000); revisor.revisar()   // 105 %
        assertEquals(2, prefs.actual().limitesAvisados.size)
    }

    @Test fun revisorDeseosAvisaUnaVezCuandoBajaElPrecio() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val notificador = com.tuusuario.cuentasclaras.avisos.Notificador(ctx).also { it.crearCanales() }
        val prefs = com.tuusuario.cuentasclaras.datos.preferencias.Preferencias(ctx)
        prefs.deseosAvisados(emptySet())
        var html = """<meta property="product:price:amount" content="4999.00">"""
        // Nunca sale a internet: el descargador lee este texto
        val descargador = com.tuusuario.cuentasclaras.datos.red.Descargador().also { it.bajar = { html } }
        val revisor = com.tuusuario.cuentasclaras.deseos.RevisorDeseos(ctx, repo, prefs, descargador, notificador)
        val nm = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java))
        val id = repo.guardarDeseo(com.tuusuario.cuentasclaras.datos.local.Deseo(nombre = "Audífonos", url = "https://www.liverpool.com.mx/p/1", precioCentavos = 499_900, creadoEn = repo.hoy()))

        revisor.revisar()
        assertEquals(0, nm.allNotifications.size)                         // mismo precio: nada
        html = """<meta property="product:price:amount" content="3999.00"> 12 meses sin intereses"""
        revisor.revisar()
        assertEquals(1, nm.allNotifications.size)                         // bajó $1,000 (sin ingresos no hay "ya te alcanza")
        val d = db.dao().deseo(id)!!
        assertEquals(399_900L, d.precioCentavos); assertEquals(499_900L, d.precioAnterior); assertEquals(399_900L, d.precioMinimo); assertEquals(12, d.msi)
        revisor.revisar()
        assertEquals(1, nm.allNotifications.size)                         // no se repite
        html = "<html>la tienda cambió</html>"
        revisor.revisar()
        assertEquals(399_900L, db.dao().deseo(id)!!.precioCentavos)        // sin precio leído se queda el de antes
    }

    @Test fun avisoDeTemporadaUnaVezYSoloConAlgoEnLaLista() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val notificador = com.tuusuario.cuentasclaras.avisos.Notificador(ctx).also { it.crearCanales() }
        val prefs = com.tuusuario.cuentasclaras.datos.preferencias.Preferencias(ctx)
        prefs.deseosAvisados(emptySet())
        val revisor = com.tuusuario.cuentasclaras.deseos.RevisorDeseos(ctx, repo, prefs, com.tuusuario.cuentasclaras.datos.red.Descargador(), notificador)
        val nm = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java))
        ahora = LocalDateTime.of(2026, 11, 9, 9, 0)  // Buen Fin 2026: 12 al 16 de noviembre
        revisor.avisarTemporada()
        assertEquals(0, nm.allNotifications.size)                         // lista vacía: nada
        repo.guardarDeseo(com.tuusuario.cuentasclaras.datos.local.Deseo(nombre = "Tele", precioCentavos = 899_900, creadoEn = repo.hoy()))
        revisor.avisarTemporada()
        assertEquals(1, nm.allNotifications.size)
        assertTrue(nm.allNotifications.single().extras.getCharSequence("android.title").toString().startsWith("El Buen Fin empieza"))
        revisor.avisarTemporada()
        assertEquals(1, nm.allNotifications.size)                         // no se repite
        ahora = LocalDateTime.of(2026, 10, 1, 9, 0); ctx.getSystemService(android.app.NotificationManager::class.java).cancelAll()
        revisor.avisarTemporada()
        assertEquals(0, nm.allNotifications.size)                         // falta mucho
    }

    @Test fun ingresosYLimiteViajanEnElRespaldo() = runTest {
        repo.guardarIngreso(com.tuusuario.cuentasclaras.datos.local.Ingreso(nombre = "Sueldo", montoCentavos = 1_000_000, frecuencia = com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.QUINCENAL))
        db.dao().categoriasLista().first().let { repo.guardarCategoria(it.copy(limiteCentavos = 300_000)) }
        val r = Respaldo.deJson(repo.exportar().aJson()).also { it.validar() }
        repo.importar(r)
        assertEquals(1, db.dao().ingresosLista().size)
        assertEquals(300_000L, db.dao().categoriasLista().first { it.limiteCentavos != null }.limiteCentavos)
        // Un ingreso con frecuencia rara se rechaza
        val malo = r.copy(ingresos = r.ingresos.map { it.copy(frecuencia = com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.ANUAL) })
        assertTrue(runCatching { malo.validar() }.isFailure)
        assertTrue(runCatching { repo.guardarIngreso(com.tuusuario.cuentasclaras.datos.local.Ingreso(nombre = "X", montoCentavos = 0, frecuencia = com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia.MENSUAL)) }.isFailure)
    }

    @Test fun confirmarDesdeElAvisoConCategoriaLaAprende() = runTest {
        val super_ = db.dao().categoriasLista().first { it.nombre == "Súper y comida" }.id
        val g = repo.registrarDeteccion(banco, "Compra aprobada por $350.00 en SORIANA")!!
        repo.confirmarGasto(g.id, super_)
        val listo = db.dao().gasto(g.id)!!
        assertEquals(EstadoGasto.CONFIRMADO, listo.estado)
        assertEquals(super_, listo.categoriaId)
        assertEquals(super_, repo.categoriaAprendida("SORIANA"))
        // La más usada sale primero en los botones del siguiente aviso
        assertEquals(super_, com.tuusuario.cuentasclaras.datos.repositorio.Agenda.categoriasFrecuentes(repo.exportar().gastos, db.dao().categoriasLista()).first())
    }

    @Test fun presupuestoAvisaUnaVezAl80YAl100() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val notificador = com.tuusuario.cuentasclaras.avisos.Notificador(ctx).also { it.crearCanales() }
        val prefs = com.tuusuario.cuentasclaras.datos.preferencias.Preferencias(ctx)
        prefs.limitesAvisados(emptySet()); prefs.presupuestoMes(100_000)
        val revisor = com.tuusuario.cuentasclaras.avisos.RevisorLimites(repo, prefs, notificador)
        suspend fun gastar(monto: Long) = repo.confirmarGasto(repo.registrarDeteccion(banco, "Compra aprobada por $${monto / 100}.00 en OXXO")!!.id)
        gastar(50_000); revisor.revisar()
        assertTrue(prefs.actual().limitesAvisados.isEmpty())
        ahora = ahora.plusHours(1); gastar(35_000); revisor.revisar(); revisor.revisar()
        assertEquals(1, prefs.actual().limitesAvisados.count { it.startsWith("P-") })
        ahora = ahora.plusHours(1); gastar(20_000); revisor.revisar()
        assertEquals(2, prefs.actual().limitesAvisados.count { it.startsWith("P-") })
        prefs.presupuestoMes(null)
    }
}
