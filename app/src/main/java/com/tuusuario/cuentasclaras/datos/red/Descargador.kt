package com.tuusuario.cuentasclaras.datos.red

import com.tuusuario.cuentasclaras.dominio.LectorProducto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 1.17: baja la página de un producto que el usuario guardó en "Quiero comprar".
 * Es un GET simple, igual que abrirla en el navegador: no se manda nada del usuario (sin cookies ni datos).
 * Solo https, con tiempo y tamaño máximos. Si la tienda lo bloquea, regresa null y se pide el precio a mano.
 */
@Singleton
class Descargador @Inject constructor() {

    /** Se cambia en pruebas para no salir a internet. */
    var bajar: suspend (String) -> String? = { url -> withContext(Dispatchers.IO) { runCatching { pagina(url) }.getOrNull() } }

    suspend fun producto(url: String): LectorProducto.Producto? {
        if (!LectorProducto.urlValida(url)) return null
        val html = bajar(url) ?: return null
        val p = LectorProducto.leer(html)
        // 1.18: si es Shopify y falta algo, su JSON del mismo producto lo trae limpio
        if (p.precioCentavos != null && p.precioAntes != null) return p
        val js = LectorProducto.urlShopify(url, html) ?: return p
        return LectorProducto.juntar(p, bajar(js)?.let(LectorProducto::leerShopify))
    }

    private fun pagina(inicio: String): String? {
        var url = inicio
        // Links cortos (amzn.to, meli.la) redirigen; se siguen a mano para no salir nunca de https
        repeat(5) {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 10_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
                setRequestProperty("Accept", "text/html")
                setRequestProperty("Accept-Language", "es-MX,es;q=0.9")
            }
            try {
                when (c.responseCode) {
                    in 300..399 -> {
                        val sig = c.getHeaderField("Location") ?: return null
                        url = URL(URL(url), sig).toString()
                        if (!LectorProducto.urlValida(url)) return null
                    }
                    200 -> return c.inputStream.use { leerHasta(it) }
                    else -> return null
                }
            } finally { c.disconnect() }
        }
        return null
    }

    private fun leerHasta(e: java.io.InputStream): String {
        val salida = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (salida.size() < LIMITE) {
            val n = e.read(buf); if (n < 0) break
            salida.write(buf, 0, minOf(n, LIMITE - salida.size()))
        }
        return salida.toByteArray().decodeToString()
    }

    companion object { const val LIMITE = 3 * 1024 * 1024 }
}
