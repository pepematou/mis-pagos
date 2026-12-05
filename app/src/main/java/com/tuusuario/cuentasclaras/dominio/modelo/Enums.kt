package com.tuusuario.cuentasclaras.dominio.modelo

/** Cuánto avanza cada cobro: por días (semanal, quincenal) o por meses. */
enum class Frecuencia(val dias: Long, val meses: Long, private val num: Long, private val den: Long) {
    SEMANAL(7, 0, 52, 12),
    QUINCENAL(14, 0, 2, 1),
    MENSUAL(0, 1, 1, 1),
    BIMESTRAL(0, 2, 1, 2),
    TRIMESTRAL(0, 3, 1, 3),
    SEMESTRAL(0, 6, 1, 6),
    ANUAL(0, 12, 1, 12);

    /** RN-02 con enteros y redondeo a centavo para no arrastrar errores de Double. */
    fun mensualDe(montoCentavos: Long): Long = (montoCentavos * num * 2 + den) / (den * 2)
}

enum class EstadoSuscripcion { PRUEBA, ACTIVA, PAUSADA, CANCELADA }
enum class EstadoCompra { ACTIVA, LIQUIDADA, TERMINADA }
enum class EstadoCobro { PROGRAMADO, AVISADO, PAGADO, VENCIDO }
enum class TipoMetodo { CREDITO, DEBITO, EFECTIVO, TRANSFERENCIA, OTRO }
enum class Tema { AUTOMATICO, CLARO, OSCURO }
/** 1.8.1: aparte de claro/oscuro. CRISTAL = fondo con luces de color y superficies de vidrio. */
enum class Estilo { CLASICO, CRISTAL, SUNBRINGER }

enum class TipoMovimiento { COMPRA, CARGO_RECURRENTE, RETIRO_EFECTIVO, IGNORAR, DESCONOCIDO }
enum class Medio { TARJETA, EFECTIVO }
enum class OrigenGasto { MANUAL, NOTIFICACION, TICKET, ESTADO_CUENTA }
/** SIN_LEER: notificación de banco que no se entendió; guarda el texto para "Enseñarle a la app" (§10.5). */
enum class EstadoGasto { PENDIENTE, CONFIRMADO, DESCARTADO, DUPLICADO, SIN_LEER }
