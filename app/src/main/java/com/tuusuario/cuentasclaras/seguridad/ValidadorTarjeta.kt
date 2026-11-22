package com.tuusuario.cuentasclaras.seguridad

/**
 * RF-14 / RNF-12: nunca se guardan números completos de tarjeta ni CVV.
 * Se aplica en cada campo de texto libre que el usuario captura y al importar respaldos.
 */
object ValidadorTarjeta {
    enum class Error { VACIO, LARGO, NUMERO_TARJETA, CVV, ULTIMOS4 }

    const val MAX_ALIAS = 30

    // 13 a 19 dígitos con hasta 2 separadores entre ellos (espacio, guion, punto, guion bajo o diagonal)
    private val candidato = Regex("""(?:\d[ .\-_/]{0,2}){12,18}\d""")
    private val cvv = Regex("""\b(cvv|cvc|cvv2|c[oó]digo de seguridad)\b""", RegexOption.IGNORE_CASE)

    fun errorAlias(alias: String): Error? {
        val a = alias.trim()
        return when {
            a.isEmpty() -> Error.VACIO
            a.length > MAX_ALIAS -> Error.LARGO
            else -> errorTextoLibre(a)
        }
    }

    fun errorTextoLibre(texto: String): Error? = when {
        candidato.findAll(texto).any { m -> pareceTarjeta(m.value.filter(Char::isDigit)) } -> Error.NUMERO_TARJETA
        cvv.containsMatchIn(texto) -> Error.CVV
        else -> null
    }

    /** Una corrida de 13 a 19 dígitos (o cualquier tramo de ella) que pasa la suma de Luhn, como todas las tarjetas reales. */
    private fun pareceTarjeta(digitos: String): Boolean =
        (13..minOf(19, digitos.length)).any { largo -> (0..digitos.length - largo).any { luhn(digitos.substring(it, it + largo)) } }

    private fun luhn(n: String): Boolean = n.reversed().mapIndexed { i, ch ->
        val d = ch - '0'
        if (i % 2 == 1) (d * 2).let { if (it > 9) it - 9 else it } else d
    }.sum() % 10 == 0

    fun errorUltimos4(texto: String): Error? =
        if (texto.isEmpty() || Regex("""^\d{4}$""").matches(texto)) null else Error.ULTIMOS4
}
