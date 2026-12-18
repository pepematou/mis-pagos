package com.tuusuario.cuentasclaras.datos.local

import com.tuusuario.cuentasclaras.dominio.fechas.ReglaPago
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.Medio
import com.tuusuario.cuentasclaras.dominio.modelo.OrigenGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCompra
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoSuscripcion
import com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMetodo
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime

// Las entidades son también el formato del respaldo JSON (@Serializable), así no hay dos modelos que mantener.

@Serializable
@Entity(tableName = "categoria")
data class Categoria(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "color_hex") val colorHex: String,
    val predeterminada: Boolean = false,
    /** 1.8: tope mensual opcional; avisa al 80 % y al pasarlo. */
    @ColumnInfo(name = "limite_centavos") val limiteCentavos: Long? = null,
    /** 1.14: grupo para la regla 50/30/20 (opcional). */
    val grupo: GrupoPresupuesto? = null,
)

enum class GrupoPresupuesto { NECESIDAD, GUSTO, AHORRO }

@Serializable
@Entity(tableName = "metodo_pago")
data class MetodoPago(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alias: String,
    val tipo: TipoMetodo,
    val ultimos4: String? = null,
    @ColumnInfo(name = "dia_corte") val diaCorte: Int? = null,
    @ColumnInfo(name = "dia_limite_pago") val diaLimitePago: Int? = null,
    /** 1.4: avisar la fecha límite de pago de la tarjeta completa. */
    @ColumnInfo(name = "avisar_pago", defaultValue = "1") val avisarPago: Boolean = true,
    /** 1.5: días naturales después del corte para pagar. Si es null se usa [diaLimitePago] (tarjetas anteriores). */
    @ColumnInfo(name = "dias_para_pagar") val diasParaPagar: Int? = null,
    // 1.14: para el plan para salir de deudas (opcionales; tasa en centésimas de %: 45.5 % = 4550)
    @ColumnInfo(name = "saldo_centavos") val saldoCentavos: Long? = null,
    @ColumnInfo(name = "tasa_anual") val tasaAnual: Int? = null,
    @ColumnInfo(name = "pago_minimo_centavos") val pagoMinimoCentavos: Long? = null,
) {
    /** Regla de la fecha límite, o null si no es una tarjeta de crédito completa. */
    fun regla(): ReglaPago? = if (tipo != TipoMetodo.CREDITO || diaCorte == null || (diasParaPagar == null && diaLimitePago == null)) null
        else runCatching { ReglaPago(diaCorte!!, diaLimitePago.takeIf { diasParaPagar == null }, diasParaPagar) }.getOrNull()
}

@Serializable
@Entity(
    tableName = "suscripcion",
    foreignKeys = [
        ForeignKey(entity = Categoria::class, parentColumns = ["id"], childColumns = ["categoria_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = MetodoPago::class, parentColumns = ["id"], childColumns = ["metodo_pago_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("categoria_id"), Index("metodo_pago_id")],
)
data class Suscripcion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "monto_centavos") val montoCentavos: Long,
    val frecuencia: Frecuencia,
    @ColumnInfo(name = "fecha_inicio") @Serializable(FechaSerializer::class) val fechaInicio: LocalDate,
    @ColumnInfo(name = "proximo_cobro") @Serializable(FechaSerializer::class) val proximoCobro: LocalDate,
    @ColumnInfo(name = "dia_ancla") val diaAncla: Int,
    @ColumnInfo(name = "dias_aviso") val diasAviso: Int,
    val estado: EstadoSuscripcion,
    @ColumnInfo(name = "fin_prueba") @Serializable(FechaSerializer::class) val finPrueba: LocalDate? = null,
    @ColumnInfo(name = "categoria_id") val categoriaId: Long,
    @ColumnInfo(name = "metodo_pago_id") val metodoPagoId: Long? = null,
    val notas: String = "",
    @ColumnInfo(name = "creada_en") val creadaEn: Long,
    @ColumnInfo(name = "cancelada_en") @Serializable(FechaSerializer::class) val canceladaEn: LocalDate? = null,
    // 1.11: luz, agua, gas: el monto cambia cada vez; pagar otro monto no se toma como aumento
    @ColumnInfo(name = "monto_variable", defaultValue = "0") val montoVariable: Boolean = false,
    @ColumnInfo(name = "persona_id") val personaId: Long? = null,
    /** 1.16: el banco lo cobra solo; al pasar la fecha queda pagado en vez de vencido. */
    @ColumnInfo(name = "domiciliado", defaultValue = "0") val domiciliado: Boolean = false,
)

@Serializable
@Entity(
    tableName = "compra_meses",
    foreignKeys = [
        ForeignKey(entity = MetodoPago::class, parentColumns = ["id"], childColumns = ["metodo_pago_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Categoria::class, parentColumns = ["id"], childColumns = ["categoria_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("metodo_pago_id"), Index("categoria_id")],
)
data class CompraMeses(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val descripcion: String,
    @ColumnInfo(name = "total_centavos") val totalCentavos: Long,
    val meses: Int,
    @ColumnInfo(name = "con_intereses") val conIntereses: Boolean,
    @ColumnInfo(name = "pago_mensual_centavos") val pagoMensualCentavos: Long,
    @ColumnInfo(name = "fecha_compra") @Serializable(FechaSerializer::class) val fechaCompra: LocalDate,
    val estado: EstadoCompra,
    @ColumnInfo(name = "metodo_pago_id") val metodoPagoId: Long,
    @ColumnInfo(name = "categoria_id") val categoriaId: Long,
    // 1.12: de quién es (opcional)
    @ColumnInfo(name = "persona_id") val personaId: Long? = null,
)

/** Pertenece a una suscripción o a una compra a meses, nunca a las dos (trigger en BaseDatos). */
@Serializable
@Entity(
    tableName = "cobro",
    foreignKeys = [
        ForeignKey(entity = Suscripcion::class, parentColumns = ["id"], childColumns = ["suscripcion_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CompraMeses::class, parentColumns = ["id"], childColumns = ["compra_meses_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("fecha", "estado"), Index("suscripcion_id"), Index("compra_meses_id")],
)
data class Cobro(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "suscripcion_id") val suscripcionId: Long? = null,
    @ColumnInfo(name = "compra_meses_id") val compraMesesId: Long? = null,
    @ColumnInfo(name = "numero_pago") val numeroPago: Int = 0,
    @Serializable(FechaSerializer::class) val fecha: LocalDate,
    @ColumnInfo(name = "monto_centavos") val montoCentavos: Long,
    val estado: EstadoCobro,
    @ColumnInfo(name = "pagado_en") val pagadoEn: Long? = null,
)

@Serializable
@Entity(
    tableName = "cambio_precio",
    foreignKeys = [ForeignKey(entity = Suscripcion::class, parentColumns = ["id"], childColumns = ["suscripcion_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("suscripcion_id")],
)
data class CambioPrecio(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "suscripcion_id") val suscripcionId: Long,
    @ColumnInfo(name = "monto_anterior") val montoAnterior: Long,
    @ColumnInfo(name = "monto_nuevo") val montoNuevo: Long,
    @Serializable(FechaSerializer::class) val fecha: LocalDate,
)

// ---------------- Versión 1.1: gastos y efectivo ----------------

@Serializable
@Entity(
    tableName = "gasto",
    foreignKeys = [
        ForeignKey(entity = Categoria::class, parentColumns = ["id"], childColumns = ["categoria_id"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = MetodoPago::class, parentColumns = ["id"], childColumns = ["metodo_pago_id"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = Cobro::class, parentColumns = ["id"], childColumns = ["cobro_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("fecha", "estado"), Index("categoria_id"), Index("metodo_pago_id"), Index("cobro_id")],
)
data class Gasto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 0 solo en SIN_LEER (notificación que no se entendió). */
    @ColumnInfo(name = "monto_centavos") val montoCentavos: Long,
    val comercio: String? = null,
    @Serializable(FechaHoraSerializer::class) val fecha: LocalDateTime,
    val tipo: TipoMovimiento,
    val medio: Medio,
    val origen: OrigenGasto,
    val estado: EstadoGasto,
    /** Texto del banco ya saneado (RNF-18). Se borra a los 30 días (RNF-15). */
    @ColumnInfo(name = "texto_original") val textoOriginal: String? = null,
    @ColumnInfo(name = "paquete_app") val paqueteApp: String? = null,
    val ultimos4: String? = null,
    @ColumnInfo(name = "categoria_id") val categoriaId: Long? = null,
    @ColumnInfo(name = "metodo_pago_id") val metodoPagoId: Long? = null,
    /** Cargo detectado que corresponde a un cobro programado (RF-38). No suma a gastos del día (RN-14). */
    @ColumnInfo(name = "cobro_id") val cobroId: Long? = null,
    val notas: String = "",
    // 1.12
    @ColumnInfo(name = "persona_id") val personaId: Long? = null,
    @ColumnInfo(name = "garantia_hasta") @Serializable(FechaSerializer::class) val garantiaHasta: LocalDate? = null,
    /** Nombre del archivo en filesDir/tickets; la foto no viaja en el respaldo. */
    val foto: String? = null,
)

/** Un renglón por app de banco elegida (RF-32). Sin renglón o inactiva: la notificación se ignora sin leerse. */
@Serializable
@Entity(tableName = "regla_banco", indices = [Index(value = ["paquete_app"], unique = true)])
data class ReglaBanco(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "paquete_app") val paqueteApp: String,
    @ColumnInfo(name = "nombre_banco") val nombreBanco: String,
    @ColumnInfo(name = "patron_monto") val patronMonto: String? = null,
    @ColumnInfo(name = "patron_comercio") val patronComercio: String? = null,
    @ColumnInfo(name = "patron_ultimos4") val patronUltimos4: String? = null,
    @ColumnInfo(name = "auto_confirmar") val autoConfirmar: Boolean = false,
    val activa: Boolean = true,
    @ColumnInfo(name = "creada_por_usuario") val creadaPorUsuario: Boolean = false,
)

@Serializable
@Entity(
    tableName = "categoria_aprendida",
    foreignKeys = [ForeignKey(entity = Categoria::class, parentColumns = ["id"], childColumns = ["categoria_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("categoria_id")],
)
data class CategoriaAprendida(
    @PrimaryKey @ColumnInfo(name = "comercio_normalizado") val comercioNormalizado: String,
    @ColumnInfo(name = "categoria_id") val categoriaId: Long,
    @ColumnInfo(name = "veces_usada") val vecesUsada: Int = 1,
)

@Serializable
@Entity(tableName = "ajuste_efectivo")
data class AjusteEfectivo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Con signo: positivo suma a la bolsa, negativo resta. */
    @ColumnInfo(name = "monto_centavos") val montoCentavos: Long,
    @Serializable(FechaHoraSerializer::class) val fecha: LocalDateTime,
    val motivo: String = "",
)

/** 1.4: estado del pago de una tarjeta de crédito en un periodo (identificado por su fecha límite). */
@Serializable
@Entity(
    tableName = "periodo_tarjeta",
    primaryKeys = ["metodo_id", "fecha_limite"],
    foreignKeys = [ForeignKey(entity = MetodoPago::class, parentColumns = ["id"], childColumns = ["metodo_id"], onDelete = ForeignKey.CASCADE)],
)
data class PeriodoTarjeta(
    @ColumnInfo(name = "metodo_id") val metodoId: Long,
    @ColumnInfo(name = "fecha_limite") @Serializable(FechaSerializer::class) val fechaLimite: LocalDate,
    @ColumnInfo(name = "avisado_previo") val avisadoPrevio: Boolean = false,
    @ColumnInfo(name = "avisado_dia") val avisadoDia: Boolean = false,
    val pagada: Boolean = false,
)

/** 1.6: forma de un aviso del banco que el usuario dijo que no es un gasto (números cambiados por #). */
@Serializable
@Entity(tableName = "aviso_ignorado", primaryKeys = ["paquete_app", "plantilla"])
data class AvisoIgnorado(
    @ColumnInfo(name = "paquete_app") val paqueteApp: String,
    val plantilla: String,
)

/** 1.8: lo que gana la familia, para calcular "lo que te queda". Solo SEMANAL, QUINCENAL o MENSUAL. */
@Serializable
@Entity(tableName = "ingreso")
data class Ingreso(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "monto_centavos") val montoCentavos: Long,
    val frecuencia: com.tuusuario.cuentasclaras.dominio.modelo.Frecuencia,
    // 1.11: el siguiente día de pago, para "¿me alcanza a la quincena?" (opcional)
    @ColumnInfo(name = "proximo_pago") @Serializable(FechaSerializer::class) val proximoPago: LocalDate? = null,
)

enum class DireccionPrestamo { ME_DEBEN, DEBO }

/** 1.11: dinero prestado a alguien o que alguien prestó. No entra en "te queda": es una lista aparte. */
@Serializable
@Entity(tableName = "prestamo")
data class Prestamo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val persona: String,
    @ColumnInfo(name = "monto_centavos") val montoCentavos: Long,
    val direccion: DireccionPrestamo,
    @Serializable(FechaSerializer::class) val fecha: LocalDate,
    @Serializable(FechaSerializer::class) val recordar: LocalDate? = null,
    val saldado: Boolean = false,
    val notas: String = "",
)

/** 1.11: meta de ahorro; lo apartado lo anota el usuario. */
@Serializable
@Entity(tableName = "meta")
data class Meta(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "objetivo_centavos") val objetivoCentavos: Long,
    @ColumnInfo(name = "ahorrado_centavos") val ahorradoCentavos: Long = 0,
    @ColumnInfo(name = "fecha_limite") @Serializable(FechaSerializer::class) val fechaLimite: LocalDate? = null,
    @ColumnInfo(name = "creada_en") @Serializable(FechaSerializer::class) val creadaEn: LocalDate,
)

/** 1.17: algo que el usuario quiere comprar; el precio y los MSI se leen del link de la tienda. */
@Serializable
@Entity(tableName = "deseo")
data class Deseo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val url: String? = null,
    val tienda: String? = null,
    @ColumnInfo(name = "precio_centavos") val precioCentavos: Long? = null,
    /** Máximo de meses sin intereses que ofrece la tienda; null si no se sabe. */
    val msi: Int? = null,
    @ColumnInfo(name = "precio_anterior") val precioAnterior: Long? = null,
    @ColumnInfo(name = "precio_minimo") val precioMinimo: Long? = null,
    @ColumnInfo(name = "revisado_en") val revisadoEn: Long? = null,
    @ColumnInfo(name = "creado_en") @Serializable(FechaSerializer::class) val creadoEn: LocalDate,
    val comprado: Boolean = false,
    // 1.18
    @ColumnInfo(defaultValue = "0") val orden: Int = 0,
    /** % de descuento si se paga de contado (para "¿MSI o contado?"). */
    @ColumnInfo(name = "descuento_contado") val descuentoContado: Int? = null,
    /** Precio tachado que muestra la tienda. */
    @ColumnInfo(name = "precio_antes_tienda") val precioAntesTienda: Long? = null,
)

/** 1.18: historial de precios leídos de la tienda (máximo [com.tuusuario.cuentasclaras.datos.repositorio.Repositorio.MAX_PRECIOS] por deseo). */
@Serializable
@Entity(
    tableName = "precio_visto",
    foreignKeys = [ForeignKey(entity = Deseo::class, parentColumns = ["id"], childColumns = ["deseo_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("deseo_id")],
)
data class PrecioVisto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "deseo_id") val deseoId: Long,
    @Serializable(FechaSerializer::class) val fecha: LocalDate,
    val centavos: Long,
)

/** 1.12: para repartir gastos por persona (yo, pareja, hijos…). Sin llave foránea: al borrar se limpian las referencias. */
@Serializable
@Entity(tableName = "persona")
data class Persona(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
)

/** 1.12: reto de no gastar en una categoría durante unos días. */
@Serializable
@Entity(tableName = "reto")
data class Reto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "categoria_id") val categoriaId: Long,
    @Serializable(FechaSerializer::class) val inicio: LocalDate,
    val dias: Int,
    /** Promedio diario de la categoría en los 30 días antes de empezar. */
    @ColumnInfo(name = "promedio_diario_centavos") val promedioDiarioCentavos: Long,
)
