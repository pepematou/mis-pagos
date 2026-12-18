package com.tuusuario.cuentasclaras.datos.preferencias

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tuusuario.cuentasclaras.dominio.modelo.Tema
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.ajustes by preferencesDataStore("ajustes")

data class Ajustes(
    val tema: Tema = Tema.AUTOMATICO,
    val minutoAviso: Int = 9 * 60,
    val bloqueo: Boolean = false,
    val resumenSemanal: Boolean = true,
    val diasAvisoMeses: Int = 3,
    val versionLegalAceptada: Int = 0,
    val bienvenidaVista: Boolean = false,
    val permisoNotificacionesPedido: Boolean = false,
    val deteccionPausada: Boolean = false,
    val ultimaLectura: Long = 0,
    // 1.7: revisar en GitHub si hay versión nueva; se puede apagar
    val buscarActualizaciones: Boolean = true,
    // 1.9.1: capturas de pantalla bloqueadas salvo que el usuario las permita
    val permitirCapturas: Boolean = false,
    val versionAvisada: String = "",
    val versionDisponible: String = "",
    val apkDisponible: String = "",
    val limitesAvisados: Set<String> = emptySet(),
    val consejosVistos: Set<String> = emptySet(),
    // 1.10: resumen del último día del mes y aumentos de precio ya avisados o descartados (id del cambio)
    val cierreMes: Boolean = true,
    val aumentosAvisados: Set<String> = emptySet(),
    val aumentosDescartados: Set<String> = emptySet(),
    // 1.13
    val rarosDescartados: Set<String> = emptySet(),
    /** 1.16: apps (solo el paquete) que mandaron un aviso con monto en pesos; van primero al elegir bancos. */
    val appsConMontos: Set<String> = emptySet(),
    val rarosAvisados: Set<String> = emptySet(),
    val sugerenciasDescartadas: Set<String> = emptySet(),
    // 1.14: respaldo automático (uri de la carpeta con permiso persistente)
    val respaldoCarpeta: String? = null,
    val ultimoRespaldo: java.time.LocalDate? = null,
    // 1.15: funciones que el usuario apagó (nombres de Funcion) y modo privado
    val funcionesApagadas: Set<String> = emptySet(),
    val modoPrivado: Boolean = false,
    // 1.16: tope de gastos del día para todo el mes (centavos); null = sin presupuesto
    val presupuestoMes: Long? = null,
    val primerosPasosOcultos: Boolean = false,
    // 1.17: Quiero comprar
    val revisarPrecios: Boolean = true,
    val deseosEnOrden: Boolean = true,
    val deseosAvisados: Set<String> = emptySet(),
    val estilo: com.tuusuario.cuentasclaras.dominio.modelo.Estilo = com.tuusuario.cuentasclaras.dominio.modelo.Estilo.CLASICO,
)

@Singleton
class Preferencias @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val tema = stringPreferencesKey("tema")
        val minutoAviso = intPreferencesKey("minuto_aviso")
        val bloqueo = booleanPreferencesKey("bloqueo")
        val resumenSemanal = booleanPreferencesKey("resumen_semanal")
        val diasAvisoMeses = intPreferencesKey("dias_aviso_meses")
        val versionLegal = intPreferencesKey("version_legal")
        val bienvenida = booleanPreferencesKey("bienvenida")
        val permisoPedido = booleanPreferencesKey("permiso_notificaciones_pedido")
        val ultimoResumen = longPreferencesKey("ultimo_resumen")
        val pausada = booleanPreferencesKey("deteccion_pausada")
        val ultimaLectura = longPreferencesKey("ultima_lectura")
        val buscarActualizaciones = booleanPreferencesKey("buscar_actualizaciones")
        val permitirCapturas = booleanPreferencesKey("permitir_capturas")
        val versionAvisada = stringPreferencesKey("version_avisada")
        val versionDisponible = stringPreferencesKey("version_disponible")
        val apkDisponible = stringPreferencesKey("apk_disponible")
        val limitesAvisados = stringSetPreferencesKey("limites_avisados")
        val consejosVistos = stringSetPreferencesKey("consejos_vistos")
        val estilo = stringPreferencesKey("estilo")
        val cierreMes = booleanPreferencesKey("cierre_mes")
        val ultimoCierre = longPreferencesKey("ultimo_cierre")
        val aumentosAvisados = stringSetPreferencesKey("aumentos_avisados")
        val aumentosDescartados = stringSetPreferencesKey("aumentos_descartados")
        val rarosDescartados = stringSetPreferencesKey("raros_descartados")
        val appsConMontos = stringSetPreferencesKey("apps_con_montos")
        val rarosAvisados = stringSetPreferencesKey("raros_avisados")
        val sugerenciasDescartadas = stringSetPreferencesKey("sugerencias_descartadas")
        val respaldoCarpeta = stringPreferencesKey("respaldo_carpeta")
        val ultimoRespaldo = longPreferencesKey("ultimo_respaldo")
        val funcionesApagadas = stringSetPreferencesKey("funciones_apagadas")
        val modoPrivado = booleanPreferencesKey("modo_privado")
        val presupuestoMes = longPreferencesKey("presupuesto_mes")
        val primerosPasosOcultos = booleanPreferencesKey("primeros_pasos_ocultos")
        val revisarPrecios = booleanPreferencesKey("revisar_precios")
        val deseosEnOrden = booleanPreferencesKey("deseos_en_orden")
        val deseosAvisados = stringSetPreferencesKey("deseos_avisados")
    }

    val ajustes: Flow<Ajustes> = context.ajustes.data.map { p ->
        Ajustes(
            tema = p[K.tema]?.let { runCatching { Tema.valueOf(it) }.getOrNull() } ?: Tema.AUTOMATICO,
            minutoAviso = p[K.minutoAviso] ?: 9 * 60,
            bloqueo = p[K.bloqueo] ?: false,
            resumenSemanal = p[K.resumenSemanal] ?: true,
            diasAvisoMeses = p[K.diasAvisoMeses] ?: 3,
            versionLegalAceptada = p[K.versionLegal] ?: 0,
            bienvenidaVista = p[K.bienvenida] ?: false,
            permisoNotificacionesPedido = p[K.permisoPedido] ?: false,
            deteccionPausada = p[K.pausada] ?: false,
            ultimaLectura = p[K.ultimaLectura] ?: 0,
            buscarActualizaciones = p[K.buscarActualizaciones] ?: true,
            permitirCapturas = p[K.permitirCapturas] ?: false,
            versionAvisada = p[K.versionAvisada] ?: "",
            versionDisponible = p[K.versionDisponible] ?: "",
            apkDisponible = p[K.apkDisponible] ?: "",
            limitesAvisados = p[K.limitesAvisados] ?: emptySet(),
            consejosVistos = p[K.consejosVistos] ?: emptySet(),
            cierreMes = p[K.cierreMes] ?: true,
            aumentosAvisados = p[K.aumentosAvisados] ?: emptySet(),
            aumentosDescartados = p[K.aumentosDescartados] ?: emptySet(),
            rarosDescartados = p[K.rarosDescartados] ?: emptySet(),
            appsConMontos = p[K.appsConMontos] ?: emptySet(),
            rarosAvisados = p[K.rarosAvisados] ?: emptySet(),
            sugerenciasDescartadas = p[K.sugerenciasDescartadas] ?: emptySet(),
            respaldoCarpeta = p[K.respaldoCarpeta],
            ultimoRespaldo = p[K.ultimoRespaldo]?.let(java.time.LocalDate::ofEpochDay),
            funcionesApagadas = p[K.funcionesApagadas] ?: emptySet(),
            presupuestoMes = p[K.presupuestoMes],
            primerosPasosOcultos = p[K.primerosPasosOcultos] ?: false,
            revisarPrecios = p[K.revisarPrecios] ?: true,
            deseosEnOrden = p[K.deseosEnOrden] ?: true,
            deseosAvisados = p[K.deseosAvisados] ?: emptySet(),
            modoPrivado = p[K.modoPrivado] ?: false,
            estilo = p[K.estilo]?.let { runCatching { com.tuusuario.cuentasclaras.dominio.modelo.Estilo.valueOf(it) }.getOrNull() } ?: com.tuusuario.cuentasclaras.dominio.modelo.Estilo.CLASICO,
        )
    }

    suspend fun actual() = ajustes.first()

    private suspend fun <T> poner(k: Preferences.Key<T>, v: T) { context.ajustes.edit { it[k] = v } }

    suspend fun tema(t: Tema) = poner(K.tema, t.name)
    suspend fun minutoAviso(m: Int) = poner(K.minutoAviso, m.coerceIn(0, 24 * 60 - 1))
    suspend fun bloqueo(b: Boolean) = poner(K.bloqueo, b)
    suspend fun resumenSemanal(b: Boolean) = poner(K.resumenSemanal, b)
    suspend fun diasAvisoMeses(d: Int) = poner(K.diasAvisoMeses, d.coerceIn(0, 7))
    suspend fun aceptarLegal(version: Int) = poner(K.versionLegal, version)
    suspend fun bienvenidaVista() = poner(K.bienvenida, true)
    suspend fun permisoNotificacionesPedido() = poner(K.permisoPedido, true)
    suspend fun pausarDeteccion(b: Boolean) = poner(K.pausada, b)
    suspend fun ultimaLectura(millis: Long) = poner(K.ultimaLectura, millis)
    suspend fun buscarActualizaciones(b: Boolean) = poner(K.buscarActualizaciones, b)
    suspend fun permitirCapturas(b: Boolean) = poner(K.permitirCapturas, b)
    suspend fun versionAvisada(v: String) = poner(K.versionAvisada, v)
    suspend fun versionDisponible(version: String, apk: String) { context.ajustes.edit { it[K.versionDisponible] = version; it[K.apkDisponible] = apk } }
    suspend fun limitesAvisados(s: Set<String>) = poner(K.limitesAvisados, s)
    suspend fun consejoVisto(clave: String) { context.ajustes.edit { it[K.consejosVistos] = (it[K.consejosVistos] ?: emptySet()) + clave } }
    suspend fun reiniciarConsejos() = poner(K.consejosVistos, emptySet())
    suspend fun cierreMes(b: Boolean) = poner(K.cierreMes, b)
    suspend fun aumentosAvisados(ids: Set<String>) { context.ajustes.edit { it[K.aumentosAvisados] = (it[K.aumentosAvisados] ?: emptySet()) + ids } }
    suspend fun appConMonto(paquete: String) { context.ajustes.edit { val l = it[K.appsConMontos] ?: emptySet(); if (paquete !in l && l.size < 60) it[K.appsConMontos] = l + paquete } }
    suspend fun descartarRaro(id: String) { context.ajustes.edit { it[K.rarosDescartados] = (it[K.rarosDescartados] ?: emptySet()) + id } }
    suspend fun rarosAvisados(ids: Set<String>) { context.ajustes.edit { it[K.rarosAvisados] = ((it[K.rarosAvisados] ?: emptySet()) + ids).toList().takeLast(500).toSet() } }
    suspend fun respaldoCarpeta(uri: String?) { context.ajustes.edit { if (uri == null) { it.remove(K.respaldoCarpeta); it.remove(K.ultimoRespaldo) } else it[K.respaldoCarpeta] = uri } }
    suspend fun ultimoRespaldo(d: java.time.LocalDate) = poner(K.ultimoRespaldo, d.toEpochDay())
    suspend fun funcion(f: Funcion, prendida: Boolean) { context.ajustes.edit { val a = it[K.funcionesApagadas] ?: emptySet(); it[K.funcionesApagadas] = if (prendida) a - f.name else a + f.name } }
    suspend fun modoPrivado(b: Boolean) = poner(K.modoPrivado, b)
    suspend fun presupuestoMes(c: Long?) { context.ajustes.edit { if (c == null) it.remove(K.presupuestoMes) else it[K.presupuestoMes] = c } }
    suspend fun ocultarPrimerosPasos() = poner(K.primerosPasosOcultos, true)
    suspend fun revisarPrecios(b: Boolean) = poner(K.revisarPrecios, b)
    suspend fun deseosEnOrden(b: Boolean) = poner(K.deseosEnOrden, b)
    suspend fun deseosAvisados(s: Set<String>) = poner(K.deseosAvisados, s)
    suspend fun descartarSugerencia(clave: String) { context.ajustes.edit { it[K.sugerenciasDescartadas] = (it[K.sugerenciasDescartadas] ?: emptySet()) + clave } }
    suspend fun descartarAumento(id: String) { context.ajustes.edit { it[K.aumentosDescartados] = (it[K.aumentosDescartados] ?: emptySet()) + id } }

    /** Como [marcarResumen], para el cierre del mes. */
    suspend fun marcarCierre(dia: Long): Boolean {
        var nuevo = false
        context.ajustes.edit { if (it[K.ultimoCierre] != dia) { it[K.ultimoCierre] = dia; nuevo = true } }
        return nuevo
    }
    suspend fun estilo(e: com.tuusuario.cuentasclaras.dominio.modelo.Estilo) = poner(K.estilo, e.name)

    /** Devuelve true solo la primera vez que se pide para ese día (evita resumen semanal doble). */
    suspend fun marcarResumen(dia: Long): Boolean {
        var nuevo = false
        context.ajustes.edit { if (it[K.ultimoResumen] != dia) { it[K.ultimoResumen] = dia; nuevo = true } }
        return nuevo
    }
}

/** 1.15: funciones que se pueden apagar en Ajustes › Funciones. Todas vienen prendidas. */
enum class Funcion { ALCANCE, PRONOSTICO, GASTOS_RAROS, SUGERIR_SUSCRIPCIONES, REGLA_503020, RETOS, POR_PERSONA, TENDENCIAS, ETIQUETAS, DESEOS, LIBERACION }

fun Ajustes.prendida(f: Funcion) = f.name !in funcionesApagadas
