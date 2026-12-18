package com.tuusuario.cuentasclaras.deseos

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tuusuario.cuentasclaras.avisos.Notificador
import com.tuusuario.cuentasclaras.datos.local.Deseo
import com.tuusuario.cuentasclaras.datos.preferencias.Funcion
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.preferencias.prendida
import com.tuusuario.cuentasclaras.datos.red.Descargador
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.dominio.Analisis
import com.tuusuario.cuentasclaras.dominio.LectorProducto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 1.17: vuelve a leer el precio de lo que el usuario quiere comprar (una vez al día, con red)
 * y avisa una sola vez si bajó, si ahora tiene más meses sin intereses o si ya le alcanza.
 */
@Singleton
class RevisorDeseos @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val repo: Repositorio,
    private val prefs: Preferencias,
    private val descargador: Descargador,
    private val notificador: Notificador,
) {
    /** Aplica lo leído de la tienda. Un precio que no se pudo leer no borra el que ya había. */
    fun conLectura(d: Deseo, p: LectorProducto.Producto, ahora: Long): Deseo {
        val nuevo = p.precioCentavos ?: d.precioCentavos
        val cambio = nuevo != null && d.precioCentavos != null && nuevo != d.precioCentavos
        return d.copy(
            precioCentavos = nuevo,
            precioAnterior = if (cambio) d.precioCentavos else d.precioAnterior,
            precioMinimo = listOfNotNull(d.precioMinimo, nuevo).minOrNull(),
            msi = p.msi ?: d.msi,
            // El precio tachado solo vale junto con el precio que se leyó
            precioAntesTienda = if (p.precioCentavos != null) p.precioAntes else d.precioAntesTienda,
            revisadoEn = ahora,
        )
    }

    suspend fun revisar() {
        val a = prefs.actual()
        if (!a.revisarPrecios || !a.prendida(Funcion.DESEOS)) return
        val hoy = repo.hoy()
        val mes = hoy.year * 100 + hoy.monthValue
        val avisados = a.deseosAvisados
        val nuevos = mutableSetOf<String>()
        val ag = repo.agenda.first()
        repo.deseosLista().filter { !it.comprado }.take(MAXIMO).forEach { antes ->
            var d = antes
            if (d.url != null) descargador.producto(d.url!!)?.let { p ->
                d = conLectura(d, p, System.currentTimeMillis())
                repo.guardarDeseo(d)
                p.precioCentavos?.let { repo.anotarPrecio(d.id, it) }
            }
            val precio = d.precioCentavos ?: return@forEach
            val ant = antes.precioCentavos
            if (ant != null && precio < ant && "baja-${d.id}-$precio" !in avisados) {
                notificador.avisarDeseo(d.id, notificador.textoBaja(d.nombre, ant - precio, precio)); nuevos += "baja-${d.id}-$precio"
            }
            if ((d.msi ?: 0) > (antes.msi ?: 0) && antes.msi != null && "msi-${d.id}-${d.msi}" !in avisados) {
                notificador.avisarDeseo(d.id, notificador.textoMsi(d.nombre, d.msi!!)); nuevos += "msi-${d.id}-${d.msi}"
            }
            val ya = Analisis.cuandoAlcanza(ag, hoy, precio, d.msi).firstOrNull { it.desde == java.time.YearMonth.from(hoy) }
            if (ya != null && "alcanza-${d.id}-$mes" !in avisados) {
                notificador.avisarDeseo(d.id, notificador.textoAlcanza(d.nombre, ya.meses)); nuevos += "alcanza-${d.id}-$mes"
            }
        }
        // Solo se guardan claves de productos que siguen en la lista: el set no crece sin fin
        val ids = repo.deseosLista().map { it.id.toString() }.toSet()
        if (nuevos.isNotEmpty()) prefs.deseosAvisados((avisados + nuevos).filter { it.split('-').getOrNull(1) in ids }.toSet())
    }

    /**
     * 1.18: 5 días antes del Buen Fin o del Hot Sale, si hay algo en la lista, un aviso (una vez por temporada).
     * Va en el revisor diario, que corre aunque no haya internet.
     */
    suspend fun avisarTemporada() {
        val a = prefs.actual()
        if (!a.prendida(Funcion.DESEOS)) return
        val hoy = repo.hoy()
        val t = com.tuusuario.cuentasclaras.dominio.Temporadas.proxima(hoy)
        val dias = java.time.temporal.ChronoUnit.DAYS.between(hoy, t.inicio)
        val clave = "temporada-${t.inicio.year}-${t.nombre}"
        if (dias !in 0..5 || clave in a.deseosAvisados) return
        val pendientes = repo.deseosLista().count { !it.comprado }
        if (pendientes == 0) return
        notificador.avisarTemporada(t, pendientes)
        prefs.deseosAvisados(a.deseosAvisados + clave)
    }

    /** Con algo con link en la lista y la revisión prendida, una vez al día con red; si no, se cancela. */
    suspend fun programar() {
        val a = prefs.actual()
        val wm = WorkManager.getInstance(ctx)
        val hay = repo.deseosLista().any { !it.comprado && it.url != null }
        if (!hay || !a.revisarPrecios || !a.prendida(Funcion.DESEOS)) { wm.cancelUniqueWork(NOMBRE); return }
        val pedido = PeriodicWorkRequestBuilder<RevisorDeseosWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(NOMBRE, ExistingPeriodicWorkPolicy.KEEP, pedido)
    }

    companion object {
        const val NOMBRE = "revisar_deseos"
        private const val MAXIMO = 30
    }
}
