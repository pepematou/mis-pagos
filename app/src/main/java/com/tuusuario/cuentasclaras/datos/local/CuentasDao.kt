package com.tuusuario.cuentasclaras.datos.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoCobro
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

@Dao
interface CuentasDao {
    // Categorías
    @Query("SELECT * FROM categoria ORDER BY predeterminada DESC, nombre") fun categorias(): Flow<List<Categoria>>
    @Query("SELECT * FROM categoria") suspend fun categoriasLista(): List<Categoria>
    @Upsert suspend fun guardarCategoria(c: Categoria): Long
    @Insert suspend fun insertarCategorias(c: List<Categoria>)
    @Delete suspend fun borrarCategoria(c: Categoria)
    @Query("SELECT (SELECT COUNT(*) FROM suscripcion WHERE categoria_id = :id) + (SELECT COUNT(*) FROM compra_meses WHERE categoria_id = :id)")
    suspend fun usosCategoria(id: Long): Int
    @Query("UPDATE suscripcion SET categoria_id = :nueva WHERE categoria_id = :vieja") suspend fun reasignarSuscripciones(vieja: Long, nueva: Long)
    @Query("UPDATE compra_meses SET categoria_id = :nueva WHERE categoria_id = :vieja") suspend fun reasignarCompras(vieja: Long, nueva: Long)

    // Métodos de pago
    @Query("SELECT * FROM metodo_pago ORDER BY alias") fun metodos(): Flow<List<MetodoPago>>
    @Query("SELECT * FROM metodo_pago") suspend fun metodosLista(): List<MetodoPago>
    @Query("SELECT * FROM metodo_pago WHERE id = :id") suspend fun metodo(id: Long): MetodoPago?
    @Upsert suspend fun guardarMetodo(m: MetodoPago): Long
    @Delete suspend fun borrarMetodo(m: MetodoPago)
    @Query("SELECT COUNT(*) FROM compra_meses WHERE metodo_pago_id = :id") suspend fun comprasConMetodo(id: Long): Int

    // Suscripciones
    @Query("SELECT * FROM suscripcion ORDER BY nombre") fun suscripciones(): Flow<List<Suscripcion>>
    @Query("SELECT * FROM suscripcion") suspend fun suscripcionesLista(): List<Suscripcion>
    @Query("SELECT * FROM suscripcion WHERE id = :id") fun suscripcion(id: Long): Flow<Suscripcion?>
    @Query("SELECT * FROM suscripcion WHERE id = :id") suspend fun suscripcionAhora(id: Long): Suscripcion?
    @Insert suspend fun insertarSuscripcion(s: Suscripcion): Long
    @Update suspend fun actualizarSuscripcion(s: Suscripcion)
    @Delete suspend fun borrarSuscripcion(s: Suscripcion)

    // Compras a meses
    @Query("SELECT * FROM compra_meses ORDER BY fecha_compra DESC") fun compras(): Flow<List<CompraMeses>>
    @Query("SELECT * FROM compra_meses") suspend fun comprasLista(): List<CompraMeses>
    @Query("SELECT * FROM compra_meses WHERE id = :id") suspend fun compra(id: Long): CompraMeses?
    @Insert suspend fun insertarCompra(c: CompraMeses): Long
    @Update suspend fun actualizarCompra(c: CompraMeses)
    @Delete suspend fun borrarCompra(c: CompraMeses)

    // Cobros
    @Query("SELECT * FROM cobro") fun cobros(): Flow<List<Cobro>>
    @Query("SELECT * FROM cobro") suspend fun cobrosLista(): List<Cobro>
    @Query("SELECT * FROM cobro WHERE id = :id") suspend fun cobro(id: Long): Cobro?
    @Query("SELECT * FROM cobro WHERE suscripcion_id = :id ORDER BY fecha DESC") fun cobrosDeSuscripcion(id: Long): Flow<List<Cobro>>
    @Query("SELECT * FROM cobro WHERE suscripcion_id = :id") suspend fun cobrosDeSuscripcionLista(id: Long): List<Cobro>
    @Query("SELECT * FROM cobro WHERE compra_meses_id = :id ORDER BY numero_pago") suspend fun cobrosDeCompra(id: Long): List<Cobro>
    @Query("SELECT * FROM cobro WHERE estado IN ('PROGRAMADO','AVISADO') AND fecha < :hoy") suspend fun pendientesAntesDe(hoy: LocalDate): List<Cobro>
    @Query("SELECT * FROM cobro WHERE estado = 'PROGRAMADO' AND fecha >= :hoy") suspend fun programadosDesde(hoy: LocalDate): List<Cobro>
    @Insert suspend fun insertarCobro(c: Cobro): Long
    @Insert suspend fun insertarCobros(c: List<Cobro>)
    @Update suspend fun actualizarCobro(c: Cobro)
    @Query("UPDATE cobro SET estado = :estado WHERE id IN (:ids)") suspend fun cambiarEstadoCobros(ids: List<Long>, estado: EstadoCobro)
    @Query("DELETE FROM cobro WHERE suscripcion_id = :id AND estado IN ('PROGRAMADO','AVISADO')") suspend fun borrarPendientesDeSuscripcion(id: Long)
    @Query("DELETE FROM cobro WHERE compra_meses_id = :id AND estado IN ('PROGRAMADO','AVISADO')") suspend fun borrarPendientesDeCompra(id: Long)
    @Query("UPDATE cobro SET monto_centavos = :monto WHERE suscripcion_id = :id AND estado IN ('PROGRAMADO','AVISADO')") suspend fun cambiarMontoPendientes(id: Long, monto: Long)

    // Cambios de precio
    @Query("SELECT * FROM cambio_precio ORDER BY fecha DESC") fun cambios(): Flow<List<CambioPrecio>>
    @Query("SELECT * FROM cambio_precio") suspend fun cambiosLista(): List<CambioPrecio>
    @Query("SELECT * FROM cambio_precio WHERE suscripcion_id = :id") suspend fun cambiosDeSuscripcion(id: Long): List<CambioPrecio>
    @Insert suspend fun insertarCambio(c: CambioPrecio)

    // ---------- Gastos (1.1) ----------
    @Query("SELECT * FROM gasto WHERE estado IN ('PENDIENTE','CONFIRMADO','SIN_LEER') ORDER BY fecha DESC") fun gastos(): Flow<List<Gasto>>
    @Query("SELECT * FROM gasto") suspend fun gastosLista(): List<Gasto>
    @Query("SELECT * FROM gasto WHERE id = :id") suspend fun gasto(id: Long): Gasto?
    @Query("SELECT * FROM gasto WHERE fecha >= :desde AND origen = 'NOTIFICACION' AND estado != 'SIN_LEER'") suspend fun detectadosDesde(desde: LocalDateTime): List<Gasto>
    @Query("SELECT COUNT(*) FROM gasto WHERE estado = 'SIN_LEER' AND paquete_app = :paquete AND texto_original = :texto AND fecha >= :desde")
    suspend fun sinLeerDesde(paquete: String, texto: String, desde: LocalDateTime): Int
    @Insert suspend fun insertarGasto(g: Gasto): Long
    @Insert suspend fun insertarGastos(g: List<Gasto>)
    @Update suspend fun actualizarGasto(g: Gasto)
    @Query("UPDATE gasto SET texto_original = NULL WHERE fecha < :antes") suspend fun borrarTextosAntesDe(antes: LocalDateTime)
    @Query("DELETE FROM gasto WHERE fecha < :antes AND estado IN ('SIN_LEER','DESCARTADO','DUPLICADO')") suspend fun borrarDescartadosAntesDe(antes: LocalDateTime)
    @Query("UPDATE gasto SET categoria_id = :nueva WHERE categoria_id = :vieja") suspend fun reasignarGastos(vieja: Long, nueva: Long)
    @Query("SELECT COUNT(*) FROM gasto WHERE categoria_id = :id") suspend fun gastosConCategoria(id: Long): Int

    @Query("SELECT * FROM regla_banco ORDER BY nombre_banco") fun reglas(): Flow<List<ReglaBanco>>
    @Query("SELECT * FROM regla_banco") suspend fun reglasLista(): List<ReglaBanco>
    @Query("SELECT * FROM regla_banco WHERE paquete_app = :paquete") suspend fun regla(paquete: String): ReglaBanco?
    @Upsert suspend fun guardarRegla(r: ReglaBanco): Long
    @Insert suspend fun insertarReglas(r: List<ReglaBanco>)

    @Query("SELECT * FROM categoria_aprendida WHERE comercio_normalizado = :c") suspend fun aprendida(c: String): CategoriaAprendida?
    @Query("SELECT * FROM categoria_aprendida") suspend fun aprendidasLista(): List<CategoriaAprendida>
    @Upsert suspend fun guardarAprendida(a: CategoriaAprendida)
    @Insert suspend fun insertarAprendidas(a: List<CategoriaAprendida>)
    @Query("UPDATE categoria_aprendida SET categoria_id = :nueva WHERE categoria_id = :vieja") suspend fun reasignarAprendidas(vieja: Long, nueva: Long)

    @Query("SELECT * FROM ajuste_efectivo ORDER BY fecha DESC") fun ajustes(): Flow<List<AjusteEfectivo>>
    @Query("SELECT * FROM ajuste_efectivo") suspend fun ajustesLista(): List<AjusteEfectivo>
    @Insert suspend fun insertarAjuste(a: AjusteEfectivo)
    @Insert suspend fun insertarAjustes(a: List<AjusteEfectivo>)

    @Query("DELETE FROM gasto") suspend fun vaciarGastos()
    @Query("DELETE FROM regla_banco") suspend fun vaciarReglas()
    @Query("DELETE FROM categoria_aprendida") suspend fun vaciarAprendidas()
    @Query("DELETE FROM ajuste_efectivo") suspend fun vaciarAjustes()

    // Respaldo y restauración (orden por llaves foráneas)
    @Insert suspend fun insertarMetodos(m: List<MetodoPago>)
    @Insert suspend fun insertarSuscripciones(s: List<Suscripcion>)
    @Insert suspend fun insertarCompras(c: List<CompraMeses>)
    @Insert suspend fun insertarCambios(c: List<CambioPrecio>)
    @Query("DELETE FROM cobro") suspend fun vaciarCobros()
    @Query("DELETE FROM cambio_precio") suspend fun vaciarCambios()
    @Query("DELETE FROM suscripcion") suspend fun vaciarSuscripciones()
    @Query("DELETE FROM compra_meses") suspend fun vaciarCompras()
    @Query("DELETE FROM metodo_pago") suspend fun vaciarMetodos()
    @Query("DELETE FROM periodo_tarjeta") suspend fun vaciarPeriodos()

    @Upsert suspend fun ignorar(a: AvisoIgnorado)
    @Delete suspend fun olvidarIgnorado(a: AvisoIgnorado)
    @Query("SELECT EXISTS(SELECT 1 FROM aviso_ignorado WHERE paquete_app = :paquete AND plantilla = :plantilla)") suspend fun estaIgnorado(paquete: String, plantilla: String): Boolean
    @Query("DELETE FROM aviso_ignorado WHERE paquete_app = :paquete") suspend fun olvidarIgnorados(paquete: String)
    @Query("SELECT * FROM aviso_ignorado") fun ignorados(): Flow<List<AvisoIgnorado>>
    @Query("SELECT * FROM aviso_ignorado") suspend fun ignoradosLista(): List<AvisoIgnorado>
    @Query("DELETE FROM aviso_ignorado") suspend fun vaciarIgnorados()

    @Query("SELECT * FROM ingreso ORDER BY nombre") fun ingresos(): Flow<List<Ingreso>>
    @Query("SELECT * FROM ingreso") suspend fun ingresosLista(): List<Ingreso>
    @Upsert suspend fun guardarIngreso(i: Ingreso): Long
    @Delete suspend fun borrarIngreso(i: Ingreso)
    @Insert suspend fun insertarIngresos(i: List<Ingreso>)
    @Query("DELETE FROM ingreso") suspend fun vaciarIngresos()

    // 1.11
    @Query("SELECT * FROM cobro WHERE suscripcion_id = :sid AND estado = 'PAGADO' ORDER BY fecha DESC LIMIT :n") suspend fun ultimosPagados(sid: Long, n: Int): List<Cobro>
    @Query("SELECT * FROM prestamo ORDER BY saldado, fecha DESC") fun prestamos(): Flow<List<Prestamo>>
    @Query("SELECT * FROM prestamo") suspend fun prestamosLista(): List<Prestamo>
    @Upsert suspend fun guardarPrestamo(p: Prestamo): Long
    @Delete suspend fun borrarPrestamo(p: Prestamo)
    @Insert suspend fun insertarPrestamos(p: List<Prestamo>)
    @Query("DELETE FROM prestamo") suspend fun vaciarPrestamos()

    @Query("SELECT * FROM meta ORDER BY creada_en") fun metas(): Flow<List<Meta>>
    @Query("SELECT * FROM meta") suspend fun metasLista(): List<Meta>
    @Upsert suspend fun guardarMeta(m: Meta): Long
    @Delete suspend fun borrarMeta(m: Meta)
    @Insert suspend fun insertarMetas(m: List<Meta>)
    @Query("DELETE FROM meta") suspend fun vaciarMetas()

    // 1.17
    @Query("SELECT * FROM deseo ORDER BY comprado, orden, creado_en DESC") fun deseos(): Flow<List<Deseo>>
    @Query("SELECT * FROM deseo") suspend fun deseosLista(): List<Deseo>
    @Query("SELECT * FROM deseo WHERE id = :id") suspend fun deseo(id: Long): Deseo?
    @Upsert suspend fun guardarDeseo(d: Deseo): Long
    @Delete suspend fun borrarDeseo(d: Deseo)
    @Insert suspend fun insertarDeseos(d: List<Deseo>)
    @Query("DELETE FROM deseo") suspend fun vaciarDeseos()
    @Query("SELECT * FROM precio_visto ORDER BY fecha") fun preciosVistos(): Flow<List<PrecioVisto>>
    @Query("SELECT * FROM precio_visto") suspend fun preciosVistosLista(): List<PrecioVisto>
    @Insert suspend fun insertarPrecioVisto(p: PrecioVisto)
    @Insert suspend fun insertarPreciosVistos(p: List<PrecioVisto>)
    @Query("DELETE FROM precio_visto WHERE deseo_id = :deseo AND fecha = :fecha") suspend fun borrarPrecioDelDia(deseo: Long, fecha: java.time.LocalDate)
    @Query("DELETE FROM precio_visto WHERE deseo_id = :deseo AND id NOT IN (SELECT id FROM precio_visto WHERE deseo_id = :deseo ORDER BY fecha DESC LIMIT :max)") suspend fun recortarPrecios(deseo: Long, max: Int)
    @Query("DELETE FROM precio_visto") suspend fun vaciarPreciosVistos()

    // 1.12
    @Query("SELECT * FROM persona ORDER BY nombre") fun personas(): Flow<List<Persona>>
    @Query("SELECT * FROM persona") suspend fun personasLista(): List<Persona>
    @Upsert suspend fun guardarPersona(p: Persona): Long
    @Delete suspend fun borrarPersona(p: Persona)
    @Insert suspend fun insertarPersonas(p: List<Persona>)
    @Query("DELETE FROM persona") suspend fun vaciarPersonas()
    @Query("UPDATE gasto SET persona_id = NULL WHERE persona_id = :id") suspend fun soltarPersonaGastos(id: Long)
    @Query("UPDATE suscripcion SET persona_id = NULL WHERE persona_id = :id") suspend fun soltarPersonaSuscripciones(id: Long)
    @Query("UPDATE compra_meses SET persona_id = NULL WHERE persona_id = :id") suspend fun soltarPersonaCompras(id: Long)

    @Query("SELECT * FROM reto ORDER BY inicio DESC") fun retos(): Flow<List<Reto>>
    @Query("SELECT * FROM reto") suspend fun retosLista(): List<Reto>
    @Upsert suspend fun guardarReto(r: Reto): Long
    @Delete suspend fun borrarReto(r: Reto)
    @Insert suspend fun insertarRetos(r: List<Reto>)
    @Query("DELETE FROM reto") suspend fun vaciarRetos()
    @Query("DELETE FROM reto WHERE categoria_id = :categoriaId") suspend fun borrarRetosDeCategoria(categoriaId: Long)
    @Query("SELECT foto FROM gasto WHERE foto IS NOT NULL") suspend fun fotos(): List<String>

    @Query("SELECT * FROM periodo_tarjeta") fun periodos(): Flow<List<PeriodoTarjeta>>
    @Query("SELECT * FROM periodo_tarjeta") suspend fun periodosLista(): List<PeriodoTarjeta>
    @Query("SELECT * FROM periodo_tarjeta WHERE metodo_id = :metodoId AND fecha_limite = :limite") suspend fun periodo(metodoId: Long, limite: LocalDate): PeriodoTarjeta?
    @Upsert suspend fun guardarPeriodo(p: PeriodoTarjeta)
    @Query("DELETE FROM categoria") suspend fun vaciarCategorias()
}
