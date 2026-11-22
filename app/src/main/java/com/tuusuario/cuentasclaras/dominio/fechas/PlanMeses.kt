package com.tuusuario.cuentasclaras.dominio.fechas

import java.time.LocalDate

object PlanMeses {
    data class Pago(val numero: Int, val fecha: LocalDate, val montoCentavos: Long)

    /**
     * RN-09, RN-10 y RN-11. Con intereses se usa el pago que dio el banco;
     * sin intereses se trunca y los centavos sobrantes van al último pago.
     */
    fun calcular(
        totalCentavos: Long,
        meses: Int,
        fechaCompra: LocalDate,
        diaCorte: Int,
        diaLimitePago: Int,
        pagoMensualConIntereses: Long? = null,
    ): List<Pago> = calcular(totalCentavos, meses, fechaCompra, ReglaPago(diaCorte, diaLimite = diaLimitePago), pagoMensualConIntereses)

    fun calcular(
        totalCentavos: Long,
        meses: Int,
        fechaCompra: LocalDate,
        regla: ReglaPago,
        pagoMensualConIntereses: Long? = null,
    ): List<Pago> {
        require(meses in 1..120) { "meses fuera de rango" }
        require(totalCentavos > 0) { "total debe ser positivo" }
        if (pagoMensualConIntereses != null) require(pagoMensualConIntereses > 0) { "pago debe ser positivo" }

        val primerCorte = primerCorte(fechaCompra, regla)
        val base = pagoMensualConIntereses ?: (totalCentavos / meses)
        val ultimo = pagoMensualConIntereses ?: (totalCentavos - base * (meses - 1))

        // El pago n vence en el límite del corte n
        return (1..meses).map { n ->
            val corte = regla.corteDelMes(primerCorte.withDayOfMonth(1).plusMonths((n - 1).toLong()))
            Pago(n, regla.limite(corte), if (n == meses) ultimo else base)
        }
    }

    fun primerPago(fechaCompra: LocalDate, diaCorte: Int, diaLimitePago: Int): LocalDate =
        primerPago(fechaCompra, ReglaPago(diaCorte, diaLimite = diaLimitePago))

    /** RN-10: el primer pago es el límite del primer corte en la fecha de compra o después. */
    fun primerPago(fechaCompra: LocalDate, regla: ReglaPago): LocalDate = regla.limite(primerCorte(fechaCompra, regla))

    private fun primerCorte(fechaCompra: LocalDate, regla: ReglaPago): LocalDate {
        val corte = regla.corteDelMes(fechaCompra)
        return if (corte.isBefore(fechaCompra)) regla.corteDelMes(fechaCompra.withDayOfMonth(1).plusMonths(1)) else corte
    }

    fun totalFinanciado(pagoMensual: Long, meses: Int): Long = pagoMensual * meses
    fun costoIntereses(precio: Long, pagoMensual: Long, meses: Int): Long = totalFinanciado(pagoMensual, meses) - precio
}
