package com.tuusuario.cuentasclaras.dominio

/**
 * 1.14: simulación mes a mes para salir de deudas de tarjeta.
 * Interés mensual = saldo × tasa anual / 12. Se paga el mínimo de cada una y lo que sobra va a la prioritaria.
 */
object PlanDeudas {
    const val MAX_MESES = 600

    data class Deuda(val id: Long, val nombre: String, val saldo: Long, val tasaAnual: Int, val minimo: Long = 0)
    enum class Estrategia { AVALANCHA, BOLA_DE_NIEVE }

    sealed interface Resultado {
        data class Termina(val meses: Int, val intereses: Long, val orden: List<String>) : Resultado
        /** El pago no cubre los mínimos. */
        data class NoCubreMinimos(val minimos: Long) : Resultado
        /** El pago no alcanza ni para los intereses: la deuda nunca baja. */
        data object Nunca : Resultado
    }

    fun simular(deudas: List<Deuda>, pagoMensual: Long, estrategia: Estrategia): Resultado {
        val vivas = deudas.filter { it.saldo > 0 }
        if (vivas.isEmpty()) return Resultado.Termina(0, 0, emptyList())
        val minimos = vivas.sumOf { minOf(it.minimo, it.saldo) }
        if (pagoMensual < minimos) return Resultado.NoCubreMinimos(minimos)
        val saldo = vivas.associate { it.id to it.saldo }.toMutableMap()
        val porId = vivas.associateBy { it.id }
        val orden = mutableListOf<String>()
        var intereses = 0L
        for (mes in 1..MAX_MESES) {
            val antes = saldo.values.sum()
            saldo.keys.filter { saldo[it]!! > 0 }.forEach { id ->
                val i = Math.round(saldo[id]!! * porId[id]!!.tasaAnual / 10_000.0 / 12)
                saldo[id] = saldo[id]!! + i; intereses += i
            }
            var disponible = pagoMensual
            saldo.keys.filter { saldo[it]!! > 0 }.forEach { id ->
                val p = minOf(porId[id]!!.minimo, saldo[id]!!, disponible); saldo[id] = saldo[id]!! - p; disponible -= p
            }
            val prioridad = saldo.keys.filter { saldo[it]!! > 0 }.sortedWith(
                if (estrategia == Estrategia.AVALANCHA) compareByDescending<Long> { porId[it]!!.tasaAnual }.thenBy { saldo[it]!! }
                else compareBy<Long> { saldo[it]!! }.thenByDescending { porId[it]!!.tasaAnual },
            )
            for (id in prioridad) {
                if (disponible <= 0) break
                val p = minOf(saldo[id]!!, disponible); saldo[id] = saldo[id]!! - p; disponible -= p
            }
            vivas.filter { saldo[it.id] == 0L && it.nombre !in orden }.sortedBy { it.nombre }.forEach { orden += it.nombre }
            if (saldo.values.all { it == 0L }) return Resultado.Termina(mes, intereses, orden)
            if (saldo.values.sum() >= antes) return Resultado.Nunca
        }
        return Resultado.Nunca
    }
}
