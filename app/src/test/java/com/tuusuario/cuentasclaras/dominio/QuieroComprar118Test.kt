package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.Deseo
import com.tuusuario.cuentasclaras.datos.local.Ingreso
import com.tuusuario.cuentasclaras.datos.local.MetodoPago
import com.tuusuario.cuentasclaras.datos.red.Descargador
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** 1.18: en orden, tarjetas, liberación, MSI o contado, liquidar, temporadas y más tiendas. */
class QuieroComprar118Test {
    private val hoy = LocalDate.of(2026, 12, 18)
    private val sueldo = Ingreso(1, "Sueldo", 2_000_000, Frecuencia.MENSUAL) // $20,000 al mes; colchón $2,000
    private fun deseo(id: Long, precio: Long, msi: Int?) = Deseo(id = id, nombre = "D$id", precioCentavos = precio, msi = msi, creadoEn = hoy)

    @Test fun enOrdenElSegundoEsperaAlPrimero() {
        val ag = Agenda(ingresos = listOf(sueldo))
        val a = deseo(1, 3_000_000, 3); val b = deseo(2, 3_000_000, 3)
        // Solo, B alcanza ya a 3 MSI ($10,000/mes de $20,000)
        assertEquals(YearMonth.of(2026, 12), Analisis.mejor(Analisis.cuandoAlcanza(ag, hoy, 3_000_000, 3))!!.desde)
        val cadena = Analisis.enCadena(ag, hoy, listOf(a, b))
        assertEquals(YearMonth.of(2026, 12), Analisis.mejor(cadena[1]!!)!!.desde)
        // Después de A (ene-mar ocupados con $10,000), B: a 3 MSI hasta marzo; de contado juntando $18k + $8k + $8k = febrero
        val mb = Analisis.mejor(cadena[2]!!)!!
        assertEquals(1, mb.meses)
        assertEquals(YearMonth.of(2027, 2), mb.desde)
        assertEquals(YearMonth.of(2027, 3), cadena[2]!!.single { it.meses == 3 }.desde)
    }

    @Test fun laDeudaDeTarjetaRetrasaLaFecha() {
        // $45,000 a 3 MSI = $15,000/mes; sin deuda cabe ya (20k − 15k ≥ 2k)
        assertEquals(YearMonth.of(2026, 12), Analisis.cuandoAlcanza(Agenda(ingresos = listOf(sueldo)), hoy, 4_500_000, 3).single { it.meses == 3 }.desde)
        // Debes $10,000 con mínimo de $5,000 sin interés: dic y ene se van $5,000 → enero ya no cabe; empieza en enero (pagos feb-abr)
        val oro = MetodoPago(5, "Oro", TipoMetodo.CREDITO, diaCorte = 1, diaLimitePago = 20, saldoCentavos = 1_000_000, tasaAnual = 0, pagoMinimoCentavos = 500_000)
        assertEquals(YearMonth.of(2027, 1), Analisis.cuandoAlcanza(Agenda(ingresos = listOf(sueldo), metodos = listOf(oro)), hoy, 4_500_000, 3).single { it.meses == 3 }.desde)
        // Sin mínimo anotado no se adivina nada
        assertEquals(YearMonth.of(2026, 12), Analisis.cuandoAlcanza(Agenda(ingresos = listOf(sueldo), metodos = listOf(oro.copy(pagoMinimoCentavos = null))), hoy, 4_500_000, 3).single { it.meses == 3 }.desde)
    }

    private val celular = CompraMeses(1, "Celular", 3_600_000, 4, false, 900_000, hoy.minusMonths(1), EstadoCompra.ACTIVA, 5, 1)
    private val cobrosCelular = (0..3).map { i -> Cobro(10L + i, null, 1, i + 1, LocalDate.of(2026, 12, 20).plusMonths(i.toLong()), 900_000, EstadoCobro.PROGRAMADO) }

    @Test fun liberacionDiceCuandoTerminaYCuanto() {
        val l = Analisis.liberacion(Agenda(compras = listOf(celular), cobros = cobrosCelular), hoy)
        assertEquals(listOf(Analisis.Liberacion(YearMonth.of(2027, 4), 900_000, listOf("Celular"), 900_000)), l)
    }

    @Test fun msiOContado() {
        // Sin descuento, a meses conviene (lo que rinde el dinero mientras pagas)
        val sin = Analisis.msiVsContado(1_200_000, 0, 12)
        assertTrue(sin.porMsi in 30_000..50_000)
        // Con 15 % de descuento conviene de contado
        assertTrue(Analisis.msiVsContado(1_200_000, 15, 12).porMsi < 0)
    }

    @Test fun liquidarAntes() {
        val sin = Analisis.liquidarAntes(celular, cobrosCelular, hoy)
        assertEquals(3_600_000L, sin.pagoHoy); assertEquals(0L, sin.ahorro); assertEquals(900_000L, sin.mensualidad)
        assertEquals(YearMonth.of(2026, 12), sin.libera)
        // Con intereses: $10,000 pagados en 12 de $1,000 → hoy debes casi los $10,000 y te ahorras ~$2,000
        val tele = CompraMeses(2, "Tele", 1_000_000, 12, true, 100_000, hoy.minusDays(10), EstadoCompra.ACTIVA, 5, 1)
        val cobros = (1..12).map { i -> Cobro(100L + i, null, 2, i, hoy.plusMonths(i.toLong()), 100_000, EstadoCobro.PROGRAMADO) }
        val con = Analisis.liquidarAntes(tele, cobros, hoy)
        assertTrue("pago ${con.pagoHoy}", con.pagoHoy in 999_000..1_001_000)
        assertTrue("ahorro ${con.ahorro}", con.ahorro in 199_000..201_000)
    }

    @Test fun temporadas() {
        assertEquals(LocalDate.of(2025, 11, 13), Temporadas.buenFin(2025).inicio) // así fue
        assertEquals(LocalDate.of(2025, 11, 17), Temporadas.buenFin(2025).fin)
        assertEquals(LocalDate.of(2026, 11, 12), Temporadas.buenFin(2026).inicio)
        assertEquals(LocalDate.of(2025, 5, 26), Temporadas.hotSale(2025).inicio)
        assertEquals(LocalDate.of(2025, 6, 3), Temporadas.hotSale(2025).fin)
        val p = Temporadas.proxima(hoy)
        assertEquals(Temporadas.Nombre.HOT_SALE, p.nombre); assertEquals(LocalDate.of(2027, 5, 31), p.inicio)
        // En pleno Buen Fin, la próxima es esa misma
        assertEquals(Temporadas.Nombre.BUEN_FIN, Temporadas.proxima(LocalDate.of(2026, 11, 14)).nombre)
    }

    // ---------- Tiendas ----------

    @Test fun liverpoolTomaElProductoYNoLosRecomendados() {
        val html = """<script>self.__next_f.push([1,"{\"priceInfo\":{\"minimumListPrice\":19999,\"promoPrice\":19999}}"])</script>
            <script>self.__next_f.push([1,"{\"priceInfo\":{\"salePrice\":5499,\"listPrice\":{\"minPrice\":6249,\"maxPrice\":6249},\"promoPrice\":{\"minPrice\":4564.17}}}"])</script>"""
        val p = LectorProducto.leer(html)
        assertEquals(549_900L, p.precioCentavos)
        assertEquals(624_900L, p.precioAntes)
    }

    @Test fun amazonPrecioYTachado() {
        val html = """<span class="a-price"><span class="a-price-whole">12,999<span class="a-price-decimal">.</span></span></span>
            <span class="a-price a-text-price" data-a-strike="true"><span class="a-offscreen">$15,999.00</span></span>"""
        val p = LectorProducto.leer(html)
        assertEquals(1_299_900L, p.precioCentavos)
        assertEquals(1_599_900L, p.precioAntes)
    }

    @Test fun shopifyCompletaLoQueFaltaConSuJson() = runTest {
        val url = "https://mx.store.dji.com/products/dji-air-3s?variant=1"
        val html = """<script src="https://cdn.shopify.com/x.js"></script><meta property="og:title" content="DJI Air 3S"><meta property="og:price:amount" content="23,399.00">"""
        val js = """{"title":"DJI Air 3S","price":2339900,"compare_at_price":2599900,"variants":[]}"""
        assertEquals("https://mx.store.dji.com/products/dji-air-3s.js", LectorProducto.urlShopify(url, html))
        assertNull(LectorProducto.urlShopify("https://www.liverpool.com.mx/tienda/pdp/x/1", html))
        val pedidas = mutableListOf<String>()
        val d = Descargador().also { it.bajar = { u -> pedidas += u; if (u.endsWith(".js")) js else html } }
        val p = d.producto(url)!!
        assertEquals(2_339_900L, p.precioCentavos)
        assertEquals(2_599_900L, p.precioAntes)
        assertEquals(2, pedidas.size)
        // Un compare_at_price menor o igual al precio no es descuento
        assertNull(LectorProducto.leerShopify("""{"title":"X","price":1000,"compare_at_price":1000}""")!!.precioAntes)
    }
}
