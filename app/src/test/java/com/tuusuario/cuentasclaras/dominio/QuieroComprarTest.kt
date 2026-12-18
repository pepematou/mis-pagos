package com.tuusuario.cuentasclaras.dominio

import com.tuusuario.cuentasclaras.datos.local.Cobro
import com.tuusuario.cuentasclaras.datos.local.CompraMeses
import com.tuusuario.cuentasclaras.datos.local.Ingreso
import com.tuusuario.cuentasclaras.datos.repositorio.Agenda
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** 1.17: leer productos de tiendas y calcular cuándo alcanza. */
class QuieroComprarTest {

    // ---------- LectorProducto ----------

    @Test fun precioDesdeJsonLdConGraph() {
        val html = """<html><head><title>Audífonos Sony WH-1000XM5 | Liverpool</title>
            <script type="application/ld+json">{"@context":"https://schema.org","@graph":[{"@type":"BreadcrumbList"},
            {"@type":"Product","name":"Audífonos","offers":{"@type":"Offer","price":"7499.00","priceCurrency":"MXN"}}]}</script>
            </head><body>Hasta 18 meses sin intereses o 6 MSI</body></html>"""
        val p = LectorProducto.leer(html)
        assertEquals(749_900L, p.precioCentavos)
        assertEquals(18, p.msi)
        assertEquals("Audífonos Sony WH-1000XM5", p.titulo)
    }

    @Test fun droneDjiConPrecioYMeses() {
        val url = "https://store.dji.com/mx/product/dji-mini-4-pro"
        val html = """<html><head><meta property="og:title" content="DJI Mini 4 Pro - Tienda DJI">
            <script type="application/ld+json">{"@type":"Product","name":"DJI Mini 4 Pro","offers":{"@type":"Offer","price":17999,"priceCurrency":"MXN"}}</script>
            </head><body>Paga hasta en 18 meses sin intereses con tarjetas participantes</body></html>"""
        val p = LectorProducto.leer(html)
        assertEquals(1_799_900L, p.precioCentavos)
        assertEquals(18, p.msi)
        assertEquals("DJI Mini 4 Pro - Tienda DJI", p.titulo)
        assertEquals("DJI", LectorProducto.tienda(url))
        assertEquals(url, LectorProducto.primeraUrl("Mira este dron $url"))
        // La tienda de DJI a veces da solo "DJI México" de título: no se usa como nombre; un nombre real sí
        assertTrue(LectorProducto.esSoloLaTienda("DJI México", "DJI"))
        assertTrue(LectorProducto.esSoloLaTienda("Mercado Libre", "Mercado Libre"))
        assertTrue(!LectorProducto.esSoloLaTienda("DJI Mini 4 Pro", "DJI"))
    }

    @Test fun precioDesdeMetaOItemprop() {
        assertEquals(1_299_900L, LectorProducto.precio("""<meta property="product:price:amount" content="12,999.00">"""))
        assertEquals(1_299_950L, LectorProducto.precio("""<meta content="12999,50" property="og:price:amount">"""))
        assertEquals(45_000L, LectorProducto.precio("""<span itemprop="price" content="450">$450</span>"""))
        // AggregateOffer: el precio más bajo
        assertEquals(10_000L, LectorProducto.precio("""<script type="application/ld+json">[{"@type":["Product"],"offers":{"@type":"AggregateOffer","lowPrice":100}}]</script>"""))
    }

    @Test fun sinPrecioRegresaNullYNoInventaMeses() {
        val p = LectorProducto.leer("<html><head><meta property=\"og:title\" content=\"Mesa &amp; sillas\"></head><body>Envío gratis. 48 meses de garantía</body></html>")
        assertNull(p.precioCentavos)
        assertNull(p.msi)
        assertEquals("Mesa & sillas", p.titulo)
    }

    @Test fun linksYTiendas() {
        assertEquals("https://meli.la/2xYz", LectorProducto.primeraUrl("¡Mira este producto! https://meli.la/2xYz."))
        assertNull(LectorProducto.primeraUrl("http://inseguro.com/x"))
        assertEquals("Mercado Libre", LectorProducto.tienda("https://articulo.mercadolibre.com.mx/MLM-123"))
        assertEquals("Amazon", LectorProducto.tienda("https://www.amazon.com.mx/dp/B0"))
        assertEquals("tienda.ejemplo.mx", LectorProducto.tienda("https://www.tienda.ejemplo.mx/a"))
        assertTrue(!LectorProducto.urlValida("https://" + "a".repeat(600) + ".com"))
    }

    // ---------- cuandoAlcanza ----------

    private val hoy = LocalDate.of(2026, 12, 18)
    private val sueldo = Ingreso(1, "Sueldo", 2_000_000, Frecuencia.MENSUAL) // $20,000 al mes; colchón $2,000

    /** Un celular a meses de $9,000/mes que termina en marzo 2027. */
    private fun agenda(conCelular: Boolean) = Agenda(
        ingresos = listOf(sueldo),
        compras = if (conCelular) listOf(CompraMeses(1, "Celular", 3_600_000, 4, false, 900_000, hoy.minusMonths(1), EstadoCompra.ACTIVA, 5, 1)) else emptyList(),
        cobros = if (!conCelular) emptyList() else (0..3).map { i ->
            Cobro(10L + i, null, 1, i + 1, LocalDate.of(2026, 12, 20).plusMonths(i.toLong()), 900_000, EstadoCobro.PROGRAMADO)
        },
    )

    @Test fun sinIngresosNoSeCalcula() {
        assertTrue(Analisis.cuandoAlcanza(Agenda(), hoy, 100_000, 6).isEmpty())
    }

    @Test fun conLasMensualidadesDeOtraCompraAlcanzaCuandoTermina() {
        // Laptop $24,000 a 3 MSI = $8,000/mes. Libre con celular: 20,000 − 9,000 = 11,000; 11,000 − 8,000 = 3,000 ≥ 2,000 ✓
        // A 3 MSI sí cabe ya. A 1 pago (contado) hay que juntar.
        val planes = Analisis.cuandoAlcanza(agenda(true), hoy, 2_400_000, 3)
        val tres = planes.single { it.meses == 3 }
        assertEquals(800_000L, tres.cuota)
        assertEquals(YearMonth.of(2026, 12), tres.desde)
    }

    @Test fun cuotaQueNoCabeEsperaAQueTermineElCelular() {
        // $30,000 a 3 MSI = $10,000/mes: con el celular quedan 11,000 − 10,000 = 1,000 < 2,000 ✗
        // Último pago del celular: marzo 2027. Comprando en marzo, la 1.ª mensualidad cae en abril ✓
        val tres = Analisis.cuandoAlcanza(agenda(true), hoy, 3_000_000, 3).single { it.meses == 3 }
        assertEquals(YearMonth.of(2027, 3), tres.desde)
        assertEquals(listOf("Celular"), tres.terminan)
        // Sin el celular cabe desde ya
        assertEquals(YearMonth.of(2026, 12), Analisis.cuandoAlcanza(agenda(false), hoy, 3_000_000, 3).single { it.meses == 3 }.desde)
    }

    @Test fun deContadoSeJuntaMesConMes() {
        // Sin otras compras: diciembre deja 18,000 (sin gasto diario), cada mes siguiente 18,000 libres
        val contado = Analisis.cuandoAlcanza(agenda(false), hoy, 5_000_000, null).single()
        assertEquals(1, contado.meses)
        assertEquals(YearMonth.of(2027, 2), contado.desde) // 18k + 18k + 18k = 54k ≥ 50k
    }

    @Test fun demasiadoCaroNoAlcanzaEnUnAnio() {
        assertNull(Analisis.cuandoAlcanza(agenda(false), hoy, 50_000_000, 12).single { it.meses == 12 }.desde)
    }
}
