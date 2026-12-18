package com.tuusuario.cuentasclaras.dominio

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal

/**
 * 1.17: saca nombre, precio y meses sin intereses de la página de un producto. Puro: no descarga nada
 * (eso lo hace [com.tuusuario.cuentasclaras.datos.red.Descargador]). Si la tienda no trae los datos, regresa nulls.
 */
object LectorProducto {

    /** [precioAntes]: precio tachado de la tienda (solo si es mayor que el actual). */
    data class Producto(val titulo: String?, val precioCentavos: Long?, val msi: Int?, val precioAntes: Long? = null)

    private const val MAX_URL = 500
    private const val MAX_TITULO = 40
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun urlValida(url: String): Boolean = url.length <= MAX_URL && url.startsWith("https://") &&
        runCatching { java.net.URI(url).host }.getOrNull().orEmpty().contains('.')

    /** Lo que se comparte desde la app de una tienda suele ser "Mira esto: https://…"; se toma el primer link. */
    fun primeraUrl(texto: String): String? =
        Regex("""https://[^\s"'<>]+""").find(texto)?.value?.trimEnd('.', ',', ')', ']')?.takeIf(::urlValida)

    private val tiendas = listOf(
        "amazon" to "Amazon", "amzn" to "Amazon", "mercadolibre" to "Mercado Libre", "meli.la" to "Mercado Libre",
        "liverpool" to "Liverpool", "walmart" to "Walmart", "coppel" to "Coppel", "sears" to "Sears",
        "elpalaciodehierro" to "Palacio de Hierro", "sanborns" to "Sanborns", "bestbuy" to "Best Buy",
        "costco" to "Costco", "dji" to "DJI", "homedepot" to "Home Depot", "shein" to "Shein", "apple" to "Apple",
    )

    fun tienda(url: String): String? {
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase()?.removePrefix("www.") ?: return null
        return tiendas.firstOrNull { host.contains(it.first) }?.second ?: host.take(MAX_TITULO)
    }

    /** "Mercado Libre" o "DJI México" como título: es la tienda, no el producto. */
    fun esSoloLaTienda(titulo: String, tienda: String?): Boolean =
        tienda != null && titulo.replace(Regex("""\s+(México|Mexico|MX)$""", RegexOption.IGNORE_CASE), "").trim().equals(tienda, ignoreCase = true)

    fun leer(html: String): Producto {
        val p = precio(html)
        return Producto(titulo(html), p, msi(html), antes(html)?.takeIf { p != null && it > p })
    }

    // ---------------- Precio ----------------

    private val ldJson = Regex("""<script[^>]*application/ld\+json[^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val metaPrecio = listOf(
        Regex("""<meta[^>]+(?:property|name|itemprop)\s*=\s*["'](?:product:price:amount|og:price:amount|price)["'][^>]*content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]*(?:property|name|itemprop)\s*=\s*["'](?:product:price:amount|og:price:amount|price)["']""", RegexOption.IGNORE_CASE),
        Regex("""itemprop\s*=\s*["']price["'][^>]*content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
    )

    fun precio(html: String): Long? {
        ldJson.findAll(html).forEach { m ->
            val raiz = runCatching { json.parseToJsonElement(m.groupValues[1].trim()) }.getOrNull() ?: return@forEach
            precioDeProducto(raiz)?.let { return it }
        }
        metaPrecio.forEach { r -> r.find(html)?.groupValues?.get(1)?.let(::aCentavos)?.let { return it } }
        liverpool(html)?.first?.let { return it }
        amazonPrecio.forEach { r -> r.find(html)?.groupValues?.get(1)?.let(::aCentavos)?.let { return it } }
        return null
    }

    // 1.18: tiendas que no usan JSON-LD

    /** Liverpool (Next.js): el primer `priceInfo` con `salePrice` es el del producto; los demás son recomendados. Par (precio, precio de lista). */
    private val liverpoolPrecio = Regex(""""priceInfo":\{"salePrice":([0-9.]+),"listPrice":\{"(?:minPrice|price)":([0-9.]+)""")
    private fun liverpool(html: String): Pair<Long?, Long?>? {
        if (!html.contains("priceInfo")) return null
        val m = liverpoolPrecio.find(html.replace("\\\"", "\"")) ?: return null
        return aCentavos(m.groupValues[1]) to aCentavos(m.groupValues[2])
    }

    /** Amazon: el JSON de la ficha o el precio grande de la página. */
    private val amazonPrecio = listOf(
        Regex(""""priceAmount"\s*:\s*([0-9.]+)"""),
        Regex("""class="a-price-whole">([0-9.,]+)<"""),
    )

    private val metaAntes = Regex("""<meta[^>]+(?:property|name)\s*=\s*["'](?:og:price:standard_amount|product:original_price:amount)["'][^>]*content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val amazonAntes = Regex("""a-text-price"[^>]*>\s*<span class="a-offscreen">\$?([0-9.,]+)""")
    private val ldAntes = Regex(""""priceType"\s*:\s*"[^"]*(?:Strikethrough|ListPrice)[^"]*"[^}]*?"price"\s*:\s*"?([0-9.]+)|"price"\s*:\s*"?([0-9.]+)"?[^}]*?"priceType"\s*:\s*"[^"]*(?:Strikethrough|ListPrice)""")

    /** Precio tachado, si la página lo trae. */
    fun antes(html: String): Long? {
        metaAntes.find(html)?.groupValues?.get(1)?.let(::aCentavos)?.let { return it }
        ldAntes.find(html)?.let { m -> (m.groupValues[1].ifEmpty { m.groupValues[2] }).let(::aCentavos)?.let { return it } }
        liverpool(html)?.second?.let { return it }
        amazonAntes.find(html)?.groupValues?.get(1)?.let(::aCentavos)?.let { return it }
        return null
    }

    // ---------------- Shopify (1.18) ----------------

    /** Tiendas Shopify (DJI y muchas más) dan los datos limpios en `/products/<handle>.js`. null si no es Shopify. */
    fun urlShopify(url: String, html: String): String? {
        if (!html.contains("cdn.shopify.com") && !html.contains("Shopify.shop")) return null
        val u = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        val handle = Regex("""/products/([A-Za-z0-9_-]+)""").find(u.path.orEmpty())?.groupValues?.get(1) ?: return null
        return "https://${u.host}/products/$handle.js".takeIf(::urlValida)
    }

    /** El JSON de Shopify trae los precios ya en centavos. */
    fun leerShopify(texto: String): Producto? = runCatching {
        val o = json.parseToJsonElement(texto) as JsonObject
        fun centavos(k: String) = (o[k] as? JsonPrimitive)?.content?.toLongOrNull()?.takeIf { it in 1..Dinero.MAXIMO }
        val precio = centavos("price")
        Producto(
            (o["title"] as? JsonPrimitive)?.content?.let(::entidades)?.trim()?.take(MAX_TITULO)?.takeIf { it.isNotBlank() },
            precio, null, centavos("compare_at_price")?.takeIf { precio != null && it > precio },
        )
    }.getOrNull()

    /** Junta lo de la página con lo del JSON de Shopify: lo que falta en uno se toma del otro. */
    fun juntar(pagina: Producto, shopify: Producto?): Producto {
        if (shopify == null) return pagina
        val precio = pagina.precioCentavos ?: shopify.precioCentavos
        return Producto(
            pagina.titulo ?: shopify.titulo, precio, pagina.msi,
            (pagina.precioAntes ?: shopify.precioAntes)?.takeIf { precio != null && it > precio },
        )
    }

    /** Busca un objeto Product (también dentro de @graph o listas) y saca offers.price o lowPrice. */
    private fun precioDeProducto(e: JsonElement, profundidad: Int = 0): Long? {
        if (profundidad > 6) return null
        return when (e) {
            is JsonArray -> e.firstNotNullOfOrNull { precioDeProducto(it, profundidad + 1) }
            is JsonObject -> {
                val tipo = e["@type"]
                val esProducto = (tipo as? JsonPrimitive)?.content?.contains("Product") == true ||
                    (tipo as? JsonArray)?.any { (it as? JsonPrimitive)?.content?.contains("Product") == true } == true
                val propio = if (esProducto) e["offers"]?.let(::precioDeOferta) else null
                propio ?: e.values.firstNotNullOfOrNull { if (it is JsonObject || it is JsonArray) precioDeProducto(it, profundidad + 1) else null }
            }
            else -> null
        }
    }

    private fun precioDeOferta(o: JsonElement): Long? = when (o) {
        is JsonArray -> o.firstNotNullOfOrNull(::precioDeOferta)
        is JsonObject -> listOf("price", "lowPrice").firstNotNullOfOrNull { k -> (o[k] as? JsonPrimitive)?.content?.let(::aCentavos) }
            ?: o["priceSpecification"]?.let(::precioDeOferta)
        else -> null
    }

    /** "12999", "12999.00", "12,999.00", "$ 12,999" o con coma decimal "12999,50". */
    fun aCentavos(texto: String): Long? {
        var t = texto.trim().removePrefix("$").replace(" ", "").replace("MXN", "", ignoreCase = true)
        t = when {
            t.contains(',') && t.contains('.') -> t.replace(",", "")
            Regex("""^\d+,\d{2}$""").matches(t) -> t.replace(',', '.')
            else -> t.replace(",", "")
        }
        val n = t.toBigDecimalOrNull() ?: return null
        val c = n.multiply(BigDecimal(100)).toLong()
        return c.takeIf { it in 1..Dinero.MAXIMO }
    }

    // ---------------- Meses sin intereses ----------------

    private val patronMsi = Regex("""(\d{1,2})\s*(?:meses\s+sin\s+intereses|msi\b)""", RegexOption.IGNORE_CASE)

    /** El plazo más largo que menciona la página (máximo 24, lo que ofrecen las tiendas en México). */
    fun msi(html: String): Int? = patronMsi.findAll(html).mapNotNull { it.groupValues[1].toIntOrNull() }.filter { it in 2..24 }.maxOrNull()

    // ---------------- Nombre ----------------

    private val ogTitle = listOf(
        Regex("""<meta[^>]+property\s*=\s*["']og:title["'][^>]*content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]*property\s*=\s*["']og:title["']""", RegexOption.IGNORE_CASE),
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)),
    )

    fun titulo(html: String): String? = ogTitle.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }
        ?.let(::entidades)?.replace(Regex("""\s+"""), " ")?.trim()
        // "Audífonos Sony | Mercado Libre" → solo el producto
        ?.substringBefore(" | ")?.trim()
        ?.take(MAX_TITULO)?.trim()?.takeIf { it.isNotBlank() }

    private fun entidades(t: String) = t
        .replace(Regex("""&#(\d+);""")) { it.groupValues[1].toIntOrNull()?.let { n -> String(Character.toChars(n)) } ?: "" }
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { it.groupValues[1].toIntOrNull(16)?.let { n -> String(Character.toChars(n)) } ?: "" }
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace("&aacute;", "á").replace("&eacute;", "é").replace("&iacute;", "í").replace("&oacute;", "ó").replace("&uacute;", "ú").replace("&ntilde;", "ñ")
}
