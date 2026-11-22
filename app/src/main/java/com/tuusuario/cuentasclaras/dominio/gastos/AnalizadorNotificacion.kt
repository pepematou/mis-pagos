package com.tuusuario.cuentasclaras.dominio.gastos

import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import java.text.Normalizer

/** Patrones de una regla de banco (spec 9.2b ReglaBanco). Cada patrón tiene un grupo con el valor. */
data class Patrones(val monto: String?, val comercio: String?, val ultimos4: String?)

data class ResultadoAnalisis(
    val montoCentavos: Long?,
    val comercio: String?,
    val ultimos4: String?,
    val tipo: TipoMovimiento,
    val confianza: Double,
)

/** Diagrama 9.15. Kotlin puro: se prueba sin Android. Trabaja sobre texto normalizado (sin acentos ni espacios dobles). */
object AnalizadorNotificacion {

    fun normalizar(texto: String): String =
        // Sin "\\": así las anclas de las reglas aprendidas siempre caben en la forma segura que valida el respaldo
        Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('\\', ' ').replace(Regex("\\s+"), " ").trim()

    private val montoGenerico = Regex("""(?:\$|MXN)\s?(\d{1,3}(?:,\d{3})+|\d+)(?:\.(\d{2}))?""", RegexOption.IGNORE_CASE)
    private val ultimos4Generico = Regex("""(?:terminacion|termina en|\*{1,4}|x{2,4})\s?(\d{4})\b""", RegexOption.IGNORE_CASE)
    private val comercioEn = Regex("""\sen\s(.+?)(?:\scon\s|\sel\s|\.(?:\s|$)|$)""", RegexOption.IGNORE_CASE)
    private val comercioCargo = Regex("""(?:cargo recurrente|cargo domiciliado|cargo de|pago a)\s+(.+?)\s*(?:por\s*)?(?:\$|MXN|$)""", RegexOption.IGNORE_CASE)

    /** RN-16 y RN-17. El orden importa: "compra rechazada" se ignora aunque diga "compra". */
    fun tipo(normalizado: String): TipoMovimiento {
        // "Saldo disponible para retiro…" no dice nada del movimiento: esas frases no cuentan
        val todo = normalizado.lowercase()
        val t = sinFrasesSensibles(normalizado).lowercase()
        fun tiene(vararg p: String) = p.any { Regex("\\b$it\\b").containsMatchIn(t) }
        fun enTodo(vararg p: String) = p.any { Regex("\\b$it\\b").containsMatchIn(todo) }
        return when {
            enTodo("rechazada", "rechazado", "declinada", "declinado", "no aprobada", "no autorizada") -> TipoMovimiento.IGNORAR
            // 1.6.2: dinero que entra; "Devolución de compra" no es un gasto aunque diga "compra"
            enTodo("devolucion", "reembolso", "bonificacion", "reverso", "compra cancelada", "cancelacion de compra", "cashback", "recibimos tu pago", "pago recibido") -> TipoMovimiento.IGNORAR
            // 1.6.1: solo es retiro seguro si habla de cajero o de efectivo; "Retiro/Compra con tarjeta" es una compra
            tiene("cajero", "atm", "retiro de efectivo", "retiro en efectivo", "retiraste efectivo", "disposicion de efectivo", "retiro sin tarjeta") -> TipoMovimiento.RETIRO_EFECTIVO
            tiene("cargo recurrente", "cargo domiciliado", "domiciliacion", "suscripcion") -> TipoMovimiento.CARGO_RECURRENTE
            tiene("compra", "compraste", "cargo", "pago con tarjeta", "pagaste", "consumo", "pago de servicio", "pago en") -> TipoMovimiento.COMPRA
            tiene("retiro", "retiraste") -> TipoMovimiento.RETIRO_EFECTIVO
            enTodo("abono", "deposito", "recibiste", "recibido", "transferencia recibida", "codigo", "saldo", "clave", "nip", "token") -> TipoMovimiento.IGNORAR
            else -> TipoMovimiento.DESCONOCIDO
        }
    }

    fun analizar(texto: String, regla: Patrones? = null): ResultadoAnalisis {
        val n = normalizar(texto)
        val tipo = tipo(n)
        fun grupo(patron: String?): String? = patron?.let { runCatching { Regex(it, RegexOption.IGNORE_CASE).find(n)?.groupValues?.getOrNull(1) }.getOrNull() }

        // La regla del banco tiene prioridad; si no encuentra algo, se usa la genérica
        val monto = grupo(regla?.monto)?.let(::montoDeTexto) ?: montoGenerico.find(n)?.let { m ->
            montoDeTexto(m.groupValues[1] + (m.groupValues[2].takeIf { it.isNotEmpty() }?.let { ".$it" } ?: ""))
        }
        val ultimos4 = grupo(regla?.ultimos4)?.takeIf { Regex("^\\d{4}$").matches(it) } ?: ultimos4Generico.find(n)?.groupValues?.get(1)
        val comercio = (grupo(regla?.comercio) ?: if (tipo == TipoMovimiento.RETIRO_EFECTIVO) null else
            (comercioEn.find(n) ?: comercioCargo.find(n))?.groupValues?.get(1))
            ?.let(::limpiarComercio)
        val confianza = when {
            monto == null || tipo == TipoMovimiento.DESCONOCIDO -> 0.0
            comercio == null && tipo != TipoMovimiento.RETIRO_EFECTIVO -> 0.7
            else -> 1.0
        }
        return ResultadoAnalisis(monto, comercio, ultimos4, tipo, confianza)
    }

    /** "1,234.56" → 123456 centavos. Solo montos válidos de la app ($0.01 a $999,999.99). */
    fun montoDeTexto(t: String): Long? {
        val limpio = t.replace(",", "").trim()
        if (!Regex("""^\d+(\.\d{1,2})?$""").matches(limpio)) return null
        val partes = limpio.split('.')
        val c = (partes[0].toLongOrNull() ?: return null) * 100 + (partes.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0)
        return c.takeIf { it in 1..99_999_999 }
    }

    private fun limpiarComercio(c: String): String? =
        c.trim().trimEnd('.', ',', ';', ':').replace(Regex("""\s*(?:por\s*)?(?:\$|MXN).*$""", RegexOption.IGNORE_CASE), "")
            .take(40).trim().takeIf { it.length >= 2 }

    /** 1.6: la "forma" de un aviso: mismo texto con cada número (o número tapado) cambiado por #. */
    fun plantilla(texto: String): String = normalizar(texto).lowercase().replace(Regex("[\\d•]+(?:[.,][\\d•]+)*"), "#")

    /** Para comparar comercios: sin acentos, minúsculas y solo letras y números. */
    fun comercioNormalizado(c: String): String = normalizar(c).lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    /**
     * RF-36: crea una regla a partir de una notificación que no se entendió y de lo que el usuario dice que es
     * el monto y el comercio. Usa el texto que rodea a cada valor como ancla.
     */
    fun crearRegla(texto: String, montoEscrito: String, comercioEscrito: String?): Patrones? {
        val n = normalizar(texto)
        val montoN = normalizar(montoEscrito).removePrefix("$").trim()
        val iMonto = n.indexOf(montoN).takeIf { it >= 0 } ?: return null
        val antesMonto = n.substring(maxOf(0, iMonto - 14), iMonto).replace(Regex("[\\d$]"), "").trimStart()
        val patronMonto = Regex.escape(antesMonto) + """\s*\$?\s*(\d{1,3}(?:,\d{3})*(?:\.\d{2})?|\d+(?:\.\d{2})?)"""
        val patronComercio = comercioEscrito?.let { normalizar(it) }?.takeIf { it.isNotEmpty() }?.let { c ->
            val i = n.indexOf(c).takeIf { it >= 0 } ?: return@let null
            val antes = n.substring(maxOf(0, i - 12), i)
            val despues = n.substring(i + c.length).take(6)
            Regex.escape(antes) + "(.+?)" + if (despues.isBlank()) "$" else Regex.escape(despues)
        }
        return Patrones(patronMonto, patronComercio, null)
    }

    /**
     * RNF-18: del texto del banco nunca se guardan saldos, códigos ni números largos.
     * Se quitan las frases con saldo/código/clave y se tapan corridas de 5 o más dígitos.
     */
    fun sanitizar(texto: String): String {
        val sinFrases = sinFrasesSensibles(texto)
        // Se apartan los montos ($1,234.56) y se tapa cualquier otra corrida de 5 o más dígitos (cuentas, referencias, tarjetas)
        val montos = mutableListOf<String>()
        val apartado = montoEnTexto.replace(sinFrases) { montos += it.value; "\u0000${montos.size - 1}\u0000" }
        val tapado = apartado.replace(Regex("""\d(?:[ -]?\d){4,}"""), "•••••")
        return Regex("\u0000(\\d+)\u0000").replace(tapado) { montos[it.groupValues[1].toInt()] }.take(500)
    }

    private fun sinFrasesSensibles(texto: String): String = texto.split(Regex("(?<=[.!?])\\s+"))
        .filterNot { Regex("(?i)saldo|disponible|l[ií]mite|adeudo|c[oó]digo|clave|\\bnip\\b|token|contrase[nñ]a|cvv").containsMatchIn(it) }
        .joinToString(" ")

    private val montoEnTexto = Regex("""(?:\$|MXN)\s?\d{1,3}(?:,\d{3})+(?:\.\d{2})?|(?:\$|MXN)\s?\d+(?:\.\d{2})?""", RegexOption.IGNORE_CASE)
}
