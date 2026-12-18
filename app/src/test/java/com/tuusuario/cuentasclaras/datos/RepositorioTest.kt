package com.tuusuario.cuentasclaras.datos

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tuusuario.cuentasclaras.datos.local.BaseDatos
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.local.Suscripcion
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.datos.respaldo.Respaldo
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class RepositorioTest {
    private lateinit var db: BaseDatos
    private var hoy = LocalDate.of(2026, 11, 7)
    private val reloj = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId?) = this
        override fun instant(): Instant = hoy.atStartOfDay(ZoneId.of("UTC")).toInstant()
    }
    private lateinit var repo: Repositorio

    @Before fun abrir() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BaseDatos::class.java)
            .addCallback(BaseDatos.alCrear).allowMainThreadQueries().build()
        repo = Repositorio(db, reloj)
    }

    @After fun cerrar() = db.close()

    private suspend fun categoria() = db.dao().categoriasLista().first().id
    private suspend fun netflix(dia: LocalDate = LocalDate.of(2026, 11, 9), finPrueba: LocalDate? = null) = repo.guardarSuscripcion(
        Suscripcion(nombre = "Netflix", montoCentavos = 21_900, frecuencia = Frecuencia.MENSUAL, fechaInicio = hoy, proximoCobro = dia,
            diaAncla = 0, diasAviso = 3, estado = EstadoSuscripcion.ACTIVA, finPrueba = finPrueba, categoriaId = categoria(), creadaEn = 0),
    )

    @Test fun montoVariableNoEsAumentoYPromedia() = runTest {
        val id = netflix()
        repo.guardarSuscripcion(db.dao().suscripcionAhora(id)!!.copy(montoVariable = true))
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).first { it.estado == EstadoCobro.PROGRAMADO }.id, montoReal = 40_000)
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).first { it.estado == EstadoCobro.PROGRAMADO }.id, montoReal = 60_000)
        assertTrue(db.dao().cambiosLista().isEmpty())
        assertEquals(50_000L, db.dao().suscripcionAhora(id)!!.montoCentavos)
        assertEquals(50_000L, db.dao().cobrosDeSuscripcionLista(id).single { it.estado == EstadoCobro.PROGRAMADO }.montoCentavos)
    }

    @Test fun borrarPersonaSueltaSusGastos() = runTest {
        val pid = repo.guardarPersona(com.tuusuario.cuentasclaras.datos.local.Persona(nombre = "Ana"))
        val sid = netflix()
        repo.guardarSuscripcion(db.dao().suscripcionAhora(sid)!!.copy(personaId = pid))
        repo.borrarPersona(db.dao().personasLista().single())
        assertEquals(null, db.dao().suscripcionAhora(sid)!!.personaId)
        assertTrue(db.dao().personasLista().isEmpty())
    }

    @Test fun fotoReducidaYLimpiezaDeHuerfanas() = runTest {
        assertEquals(1600 to 1200, com.tuusuario.cuentasclaras.gastos.FotosTicket.escala(4000, 3000))
        assertEquals(800 to 600, com.tuusuario.cuentasclaras.gastos.FotosTicket.escala(800, 600))
        val carpeta = java.nio.file.Files.createTempDirectory("tickets").toFile()
        val viejo = System.currentTimeMillis() - 3 * 24 * 60 * 60 * 1000L
        val usada = carpeta.resolve("usada.jpg").apply { writeText("x"); setLastModified(viejo) }
        val huerfana = carpeta.resolve("huerfana.jpg").apply { writeText("x"); setLastModified(viejo) }
        val reciente = carpeta.resolve("reciente.jpg").apply { writeText("x") }
        val c = categoria()
        db.dao().insertarGastos(listOf(com.tuusuario.cuentasclaras.datos.local.Gasto(montoCentavos = 100, fecha = hoy.atTime(12, 0), tipo = com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento.COMPRA,
            medio = com.tuusuario.cuentasclaras.dominio.modelo.Medio.TARJETA, origen = com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto.MANUAL,
            estado = com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto.CONFIRMADO, categoriaId = c, foto = "usada.jpg")))
        repo.limpiarFotos(carpeta)
        assertTrue(usada.exists() && reciente.exists())
        assertTrue(!huerfana.exists())
        // La foto no sale en el respaldo
        assertEquals(null, repo.exportar().gastos.single().foto)
        carpeta.deleteRecursively()
    }

    @Test fun categoriasPredeterminadas() = runTest { assertEquals(11, db.dao().categoriasLista().size) }

    @Test fun registrarCreaCobroProgramado() = runTest {
        val id = netflix()
        val cobros = db.dao().cobrosDeSuscripcionLista(id)
        assertEquals(1, cobros.size)
        assertEquals(EstadoCobro.PROGRAMADO, cobros[0].estado)
        assertEquals(9, db.dao().suscripcionAhora(id)!!.diaAncla)
    }

    @Test fun pagarCreaElSiguiente() = runTest {
        val id = netflix()
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).single().id)
        val s = db.dao().suscripcionAhora(id)!!
        assertEquals(LocalDate.of(2026, 12, 9), s.proximoCobro)
        assertEquals(listOf(EstadoCobro.PAGADO, EstadoCobro.PROGRAMADO), db.dao().cobrosDeSuscripcionLista(id).sortedBy { it.fecha }.map { it.estado })
    }

    @Test fun pagarConMontoDistintoRegistraAumento() = runTest {
        val id = netflix()
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).single().id, montoReal = 23_900)
        assertEquals(23_900, db.dao().suscripcionAhora(id)!!.montoCentavos)
        val ag = repo.agenda.first()
        assertEquals(2_000L, ag.aumentos().single().aumento.mensual)
    }

    @Test fun editarMontoGuardaHistorial() = runTest {
        val id = netflix()
        repo.guardarSuscripcion(db.dao().suscripcionAhora(id)!!.copy(montoCentavos = 24_900))
        assertEquals(21_900, db.dao().cambiosDeSuscripcion(id).single().montoAnterior)
        assertEquals(24_900, db.dao().cobrosDeSuscripcionLista(id).single().montoCentavos)
    }

    @Test fun revisarMarcaVencidosAlPasarElTiempo() = runTest {
        val id = netflix(LocalDate.of(2026, 11, 9))
        hoy = LocalDate.of(2027, 1, 20)
        repo.revisar()
        val cobros = db.dao().cobrosDeSuscripcionLista(id).sortedBy { it.fecha }
        assertEquals(listOf(LocalDate.of(2026, 11, 9), LocalDate.of(2026, 12, 9), LocalDate.of(2027, 1, 9), LocalDate.of(2027, 2, 9)), cobros.map { it.fecha })
        assertEquals(listOf(EstadoCobro.VENCIDO, EstadoCobro.VENCIDO, EstadoCobro.VENCIDO, EstadoCobro.PROGRAMADO), cobros.map { it.estado })
        // Confirmar un vencido no crea otro cobro
        repo.registrarPago(cobros[0].id)
        assertEquals(4, db.dao().cobrosDeSuscripcionLista(id).size)
        // Revisar dos veces no duplica
        repo.revisar()
        assertEquals(4, db.dao().cobrosDeSuscripcionLista(id).size)
    }

    @Test fun domiciliadoQuedaPagadoAlPasarLaFecha() = runTest {
        val id = netflix(LocalDate.of(2026, 11, 9))
        repo.guardarSuscripcion(db.dao().suscripcionAhora(id)!!.copy(domiciliado = true))
        hoy = LocalDate.of(2027, 1, 20)
        repo.revisar()
        val cobros = db.dao().cobrosDeSuscripcionLista(id).sortedBy { it.fecha }
        assertEquals(listOf(EstadoCobro.PAGADO, EstadoCobro.PAGADO, EstadoCobro.PAGADO, EstadoCobro.PROGRAMADO), cobros.map { it.estado })
    }

    @Test fun pruebaPasaAActivaRn08() = runTest {
        val id = netflix(finPrueba = LocalDate.of(2026, 11, 20))
        assertEquals(EstadoSuscripcion.PRUEBA, db.dao().suscripcionAhora(id)!!.estado)
        hoy = LocalDate.of(2026, 11, 21)
        repo.revisar()
        assertEquals(EstadoSuscripcion.ACTIVA, db.dao().suscripcionAhora(id)!!.estado)
    }

    @Test fun cancelarYReactivar() = runTest {
        val id = netflix()
        repo.cambiarEstado(id, EstadoSuscripcion.CANCELADA)
        assertTrue(db.dao().cobrosDeSuscripcionLista(id).isEmpty())
        hoy = LocalDate.of(2027, 1, 10)
        assertEquals(3 * 21_900L, repo.agenda.first().ahorro(hoy).acumulado) // 9 nov, 9 dic, 9 ene
        repo.cambiarEstado(id, EstadoSuscripcion.ACTIVA)
        assertEquals(LocalDate.of(2027, 2, 9), db.dao().suscripcionAhora(id)!!.proximoCobro)
        assertTrue(db.dao().cobrosDeSuscripcionLista(id).none { it.estado == EstadoCobro.VENCIDO })
    }

    @Test fun eliminarYDeshacer() = runTest {
        val id = netflix()
        val e = repo.eliminarSuscripcion(id)!!
        assertEquals(null, db.dao().suscripcionAhora(id))
        repo.deshacerEliminar(e)
        assertNotNull(db.dao().suscripcionAhora(id))
        assertEquals(1, db.dao().cobrosDeSuscripcionLista(id).size)
    }

    private suspend fun tarjeta() = repo.guardarMetodo(MetodoPago(alias = "Crédito azul", tipo = TipoMetodo.CREDITO, diaCorte = 15, diaLimitePago = 25))

    @Test fun compraAMesesSumaAlTotal() = runTest {
        netflix()
        repo.guardarCompra(CompraMeses(descripcion = "Pantalla", totalCentavos = 960_000, meses = 12, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = hoy, estado = EstadoCompra.ACTIVA, metodoPagoId = tarjeta(), categoriaId = categoria()))
        val total = repo.agenda.first().totalDelMes(hoy)
        assertEquals(21_900L + 80_000L, total.totalCentavos)
        assertEquals(1, total.servicios); assertEquals(1, total.compras)
    }

    @Test fun liquidarQuitaPagosRestantes() = runTest {
        val id = repo.guardarCompra(CompraMeses(descripcion = "Laptop", totalCentavos = 1_500_000, meses = 12, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = hoy, estado = EstadoCompra.ACTIVA, metodoPagoId = tarjeta(), categoriaId = categoria()))
        repo.registrarPago(db.dao().cobrosDeCompra(id).first().id)
        repo.liquidarCompra(id)
        assertEquals(1, db.dao().cobrosDeCompra(id).size)
        assertEquals(EstadoCompra.LIQUIDADA, db.dao().compra(id)!!.estado)
    }

    @Test fun pagarTodoTerminaLaCompra() = runTest {
        val id = repo.guardarCompra(CompraMeses(descripcion = "Audífonos", totalCentavos = 138_000, meses = 3, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = hoy, estado = EstadoCompra.ACTIVA, metodoPagoId = tarjeta(), categoriaId = categoria()))
        repo.registrarPagos(db.dao().cobrosDeCompra(id).map { it.id })
        assertEquals(EstadoCompra.TERMINADA, db.dao().compra(id)!!.estado)
    }

    @Test fun noSeBorraTarjetaConCompras() = runTest {
        val t = tarjeta()
        repo.guardarCompra(CompraMeses(descripcion = "X", totalCentavos = 10_000, meses = 3, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = hoy, estado = EstadoCompra.ACTIVA, metodoPagoId = t, categoriaId = categoria()))
        assertFalse(repo.borrarMetodo(db.dao().metodo(t)!!))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaNumeroDeTarjetaEnAlias() = runTest { repo.guardarMetodo(MetodoPago(alias = "4111111111111111", tipo = TipoMetodo.DEBITO)) }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaTarjetaEnNotas() = runTest {
        repo.guardarSuscripcion(Suscripcion(nombre = "X", montoCentavos = 100, frecuencia = Frecuencia.MENSUAL, fechaInicio = hoy, proximoCobro = hoy,
            diaAncla = 7, diasAviso = 0, estado = EstadoSuscripcion.ACTIVA, categoriaId = categoria(), notas = "tarjeta 4111 1111 1111 1111", creadaEn = 0))
    }

    @Test fun triggerImpideCobroSinDueno() = runTest {
        val r = runCatching { db.dao().insertarCobro(com.tuusuario.cuentasclaras.datos.local.Cobro(fecha = hoy, montoCentavos = 1, estado = EstadoCobro.PROGRAMADO)) }
        assertTrue(r.isFailure)
    }

    @Test fun respaldoIdaYVuelta() = runTest {
        netflix(); val t = tarjeta()
        repo.pagarTarjeta(t, LocalDate.of(2026, 10, 25)) // 1.4: el pago de tarjeta también viaja en el respaldo
        // 1.11: préstamos y metas también viajan
        repo.guardarPrestamo(com.tuusuario.cuentasclaras.datos.local.Prestamo(persona = "Juan", montoCentavos = 150_000, direccion = com.tuusuario.cuentasclaras.datos.local.DireccionPrestamo.ME_DEBEN, fecha = hoy, recordar = hoy.plusDays(7)))
        repo.guardarMeta(com.tuusuario.cuentasclaras.datos.local.Meta(nombre = "Viaje", objetivoCentavos = 1_000_000, ahorradoCentavos = 100_000, fechaLimite = hoy.plusMonths(6), creadaEn = hoy))
        // 1.12: personas y retos también; la foto no viaja
        val pid = repo.guardarPersona(com.tuusuario.cuentasclaras.datos.local.Persona(nombre = "Ana"))
        repo.crearReto("Sin antojos", categoria(), 7)
        // 1.14: datos de deuda y grupo 50/30/20
        repo.guardarMetodo(db.dao().metodosLista().first { it.id == t }.copy(saldoCentavos = 1_250_000, tasaAnual = 5_500, pagoMinimoCentavos = 60_000))
        db.dao().categoriasLista().first().let { repo.guardarCategoria(it.copy(grupo = com.tuusuario.cuentasclaras.datos.local.GrupoPresupuesto.GUSTO)) }
        // 1.16: domiciliado también viaja
        db.dao().suscripcionesLista().first().let { repo.guardarSuscripcion(it.copy(domiciliado = true)) }
        // 1.17: Quiero comprar también viaja
        val deseo = repo.guardarDeseo(com.tuusuario.cuentasclaras.datos.local.Deseo(nombre = "Laptop", url = "https://www.liverpool.com.mx/p/123", tienda = "Liverpool", precioCentavos = 1_899_900, msi = 18, creadoEn = hoy, descuentoContado = 10, orden = 2))
        repo.anotarPrecio(deseo, 1_899_900) // 1.18
        val antes = repo.exportar()
        assertEquals(5_500, antes.metodos.single().tasaAnual)
        assertEquals(18, antes.deseos.single().msi)
        assertEquals(1_899_900L, antes.preciosVistos.single().centavos)
        assertTrue(antes.suscripciones.single().domiciliado)
        assertEquals(1, antes.prestamos.size); assertEquals(1, antes.metas.size); assertEquals(pid, antes.personas.single().id); assertEquals(1, antes.retos.size)
        val bytes = antes.aJson()
        repo.borrarTodo()
        assertTrue(db.dao().suscripcionesLista().isEmpty())
        val r = Respaldo.deJson(bytes).also { it.validar() }
        repo.importar(r)
        val despues = repo.exportar()
        // 1.5.1: la tarjeta de día fijo (corte 15, límite 25) regresa como 10 días para pagar
        val esperado = antes.copy(exportadoEn = 0, metodos = antes.metodos.map { it.copy(diaLimitePago = null, diasParaPagar = 10) })
        assertEquals(esperado, despues.copy(exportadoEn = 0))
    }

    @Test fun compraYaEmpezadaMarcaPagosPasados() = runTest {
        val id = repo.guardarCompra(CompraMeses(descripcion = "Refri", totalCentavos = 1_170_000, meses = 18, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = LocalDate.of(2026, 1, 10), estado = EstadoCompra.ACTIVA, metodoPagoId = tarjeta(), categoriaId = categoria()))
        val cobros = db.dao().cobrosDeCompra(id)
        // Pagos del 25 ene al 25 oct 2026 ya pasaron
        assertEquals(10, cobros.count { it.estado == EstadoCobro.PAGADO })
        assertEquals(LocalDate.of(2026, 11, 25), cobros.first { it.estado == EstadoCobro.PROGRAMADO }.fecha)
    }

    // ---- Regresiones de la revisión de código ----

    @Test fun liquidarConservaVencidos() = runTest {
        val t = repo.guardarMetodo(MetodoPago(alias = "Oro", tipo = TipoMetodo.CREDITO, diaCorte = 1, diaLimitePago = 20))
        val id = repo.guardarCompra(CompraMeses(descripcion = "Refri", totalCentavos = 1_200_000, meses = 12, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = hoy, estado = EstadoCompra.ACTIVA, metodoPagoId = t, categoriaId = categoria()))
        hoy = LocalDate.of(2027, 1, 25)
        repo.revisar()
        repo.liquidarCompra(id)
        assertEquals(listOf(EstadoCobro.VENCIDO, EstadoCobro.VENCIDO), db.dao().cobrosDeCompra(id).map { it.estado })
        // Y ya no aparecen en Inicio porque la compra no está activa
        assertTrue(repo.agenda.first().proximos(hoy).none { it.compraId == id })
    }

    @Test fun cambiarDeSemanalAMensualUsaElDiaNuevo() = runTest {
        val id = repo.guardarSuscripcion(Suscripcion(nombre = "Gym", montoCentavos = 10_000, frecuencia = Frecuencia.SEMANAL, fechaInicio = hoy,
            proximoCobro = LocalDate.of(2026, 11, 9), diaAncla = 0, diasAviso = 0, estado = EstadoSuscripcion.ACTIVA, categoriaId = categoria(), creadaEn = 0))
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).single().id) // próximo: 16 nov
        repo.guardarSuscripcion(db.dao().suscripcionAhora(id)!!.copy(frecuencia = Frecuencia.MENSUAL))
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).first { it.estado == EstadoCobro.PROGRAMADO }.id)
        assertEquals(LocalDate.of(2026, 12, 16), db.dao().suscripcionAhora(id)!!.proximoCobro)
    }

    @Test fun quitarMarcaDePruebaLaActiva() = runTest {
        val id = netflix(finPrueba = LocalDate.of(2026, 11, 20))
        repo.guardarSuscripcion(db.dao().suscripcionAhora(id)!!.copy(finPrueba = null))
        assertEquals(EstadoSuscripcion.ACTIVA, db.dao().suscripcionAhora(id)!!.estado)
    }

    @Test fun pagarPruebaVencidaLaActiva() = runTest {
        val id = netflix(finPrueba = LocalDate.of(2026, 11, 8))
        hoy = LocalDate.of(2026, 11, 10)
        repo.revisar()
        assertEquals(EstadoSuscripcion.ACTIVA, db.dao().suscripcionAhora(id)!!.estado)
    }

    @Test fun ahorroNoCuentaMesesEnPausa() = runTest {
        val id = netflix()
        repo.cambiarEstado(id, EstadoSuscripcion.PAUSADA)
        hoy = LocalDate.of(2027, 6, 1)
        repo.cambiarEstado(id, EstadoSuscripcion.CANCELADA)
        assertEquals(0L, repo.agenda.first().ahorro(hoy).acumulado)
        hoy = LocalDate.of(2027, 6, 10)
        assertEquals(21_900L, repo.agenda.first().ahorro(hoy).acumulado) // solo el 9 de junio
    }

    @Test fun pagarVencidoConOtroMontoActualizaElSiguiente() = runTest {
        val id = netflix()
        hoy = LocalDate.of(2026, 11, 12)
        repo.revisar()
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).single { it.estado == EstadoCobro.VENCIDO }.id, montoReal = 25_000)
        assertEquals(25_000L, db.dao().cobrosDeSuscripcionLista(id).single { it.estado == EstadoCobro.PROGRAMADO }.montoCentavos)
    }

    @Test fun revisarNoDuplicaFechasYaPagadas() = runTest {
        val id = netflix()
        repo.registrarPago(db.dao().cobrosDeSuscripcionLista(id).single().id)
        // Fuerza el caso: el próximo cobro apunta a una fecha que ya tiene un pago
        db.dao().actualizarSuscripcion(db.dao().suscripcionAhora(id)!!.copy(proximoCobro = LocalDate.of(2026, 11, 9)))
        hoy = LocalDate.of(2026, 11, 20)
        repo.revisar()
        assertEquals(1, db.dao().cobrosDeSuscripcionLista(id).count { it.fecha == LocalDate.of(2026, 11, 9) })
    }

    @Test fun canceladaNoDejaVencidosEnInicio() = runTest {
        val id = netflix()
        hoy = LocalDate.of(2026, 11, 12)
        repo.revisar()
        repo.cambiarEstado(id, EstadoSuscripcion.CANCELADA)
        assertTrue(repo.agenda.first().proximos(hoy).none { it.suscripcionId == id })
    }

    // ---- 1.4: pago de la tarjeta completa ----

    @Test fun pagarTarjetaCubreSusMesesDeEsaFecha() = runTest {
        val t = tarjeta() // corte 15, límite 25
        repo.guardarCompra(CompraMeses(descripcion = "Tele", totalCentavos = 600_000, meses = 6, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = LocalDate.of(2026, 11, 1), estado = EstadoCompra.ACTIVA, metodoPagoId = t, categoriaId = categoria()))
        hoy = LocalDate.of(2026, 11, 20)
        val vista = repo.agenda.first().pagosTarjeta(hoy).single()
        assertEquals(LocalDate.of(2026, 11, 25), vista.periodo.limite)
        assertEquals(100_000L, vista.mesesCentavos)

        repo.pagarTarjeta(t, vista.periodo.limite)
        val ag = repo.agenda.first()
        assertEquals(com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta.Estado.Pagada, ag.pagosTarjeta(hoy).single().estado)
        assertEquals(EstadoCobro.PAGADO, db.dao().cobrosLista().first { it.fecha == LocalDate.of(2026, 11, 25) }.estado)
        assertEquals("el siguiente mes sigue pendiente", EstadoCobro.PROGRAMADO, db.dao().cobrosLista().first { it.fecha == LocalDate.of(2026, 12, 25) }.estado)
    }

    @Test fun tarjetaNuevaNoApareceVencidaPorUnMesQueLaAppNoSiguio() = runTest {
        tarjeta()
        hoy = LocalDate.of(2026, 11, 10) // el límite del 25 oct ya pasó, pero la tarjeta se agregó hoy
        assertEquals(com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta.Estado.Pagada, repo.agenda.first().pagosTarjeta(hoy).single().estado)
    }

    @Test fun periodoSeguidoYNoPagadoQuedaVencido() = runTest {
        val t = tarjeta()
        repo.marcarAvisoTarjeta(t, LocalDate.of(2026, 11, 25), previo = true)
        hoy = LocalDate.of(2026, 11, 26)
        assertEquals(com.tuusuario.cuentasclaras.dominio.fechas.VentanaTarjeta.Estado.Vencida, repo.agenda.first().pagosTarjeta(hoy).single().estado)
    }

    @Test fun tarjetaConDiasCalculaLaFechaLimiteYLosMeses() = runTest {
        val t = repo.guardarMetodo(MetodoPago(alias = "Oro", tipo = TipoMetodo.CREDITO, diaCorte = 15, diasParaPagar = 20))
        repo.guardarCompra(CompraMeses(descripcion = "Bici", totalCentavos = 300_000, meses = 3, conIntereses = false, pagoMensualCentavos = 0,
            fechaCompra = LocalDate.of(2026, 11, 7), estado = EstadoCompra.ACTIVA, metodoPagoId = t, categoriaId = categoria()))
        assertEquals(listOf(LocalDate.of(2026, 12, 5), LocalDate.of(2027, 1, 4), LocalDate.of(2027, 2, 4)), db.dao().cobrosLista().map { it.fecha }.sorted())
        hoy = LocalDate.of(2026, 11, 20)
        val v = repo.agenda.first().pagosTarjeta(hoy).single()
        assertEquals(LocalDate.of(2026, 12, 5), v.periodo.limite)
        assertEquals(100_000L, v.mesesCentavos)
        assertEquals(setOf(5), repo.agenda.first().diasLimiteEn(java.time.YearMonth.of(2026, 12)))
    }
}
