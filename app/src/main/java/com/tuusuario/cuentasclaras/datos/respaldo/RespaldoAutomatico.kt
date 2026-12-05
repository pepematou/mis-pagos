package com.tuusuario.cuentasclaras.datos.respaldo

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tuusuario.cuentasclaras.avisos.Notificador
import com.tuusuario.cuentasclaras.datos.preferencias.Preferencias
import com.tuusuario.cuentasclaras.datos.repositorio.Repositorio
import com.tuusuario.cuentasclaras.seguridad.CifradoRespaldo
import com.tuusuario.cuentasclaras.seguridad.LlaveRespaldo
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** 1.14: respaldo cifrado cada semana en la carpeta que eligió el usuario; se quedan los 4 más recientes. */
object RespaldoAutomatico {
    const val NOMBRE = "respaldo_automatico"
    const val CONSERVAR = 4
    private const val PREFIJO = "cuentas-claras-auto-"
    private const val EXTENSION = ".ccr"

    fun nombre(hoy: LocalDate) = "$PREFIJO$hoy$EXTENSION"

    /** Respaldos propios (por nombre) que sobran; nunca toca otros archivos de la carpeta. */
    fun sobrantes(nombres: List<String>, conservar: Int = CONSERVAR): List<String> =
        nombres.filter { it.startsWith(PREFIJO) && it.endsWith(EXTENSION) }.sortedDescending().drop(conservar)

    fun programar(ctx: Context) {
        val pedido = PeriodicWorkRequestBuilder<RespaldoAutomaticoWorker>(7, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(NOMBRE, ExistingPeriodicWorkPolicy.UPDATE, pedido)
    }

    fun cancelar(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork(NOMBRE)

    /** Escribe el respaldo de hoy (reemplaza uno del mismo día) y borra los viejos. */
    suspend fun ejecutar(ctx: Context, repo: Repositorio, carpeta: Uri, contrasena: CharArray) {
        val cr = ctx.contentResolver
        val raiz = DocumentsContract.buildDocumentUriUsingTree(carpeta, DocumentsContract.getTreeDocumentId(carpeta))
        val hijos = DocumentsContract.buildChildDocumentsUriUsingTree(carpeta, DocumentsContract.getTreeDocumentId(carpeta))
        fun listar(): Map<String, String> = buildMap {
            cr.query(hijos, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) put(c.getString(1), c.getString(0))
            }
        }
        val bytes = CifradoRespaldo.cifrar(repo.exportar().aJson(), contrasena)
        val nombre = nombre(repo.hoy())
        val destino = listar()[nombre]?.let { DocumentsContract.buildDocumentUriUsingTree(carpeta, it) }
            ?: DocumentsContract.createDocument(cr, raiz, "application/octet-stream", nombre)
            ?: error("no se pudo crear el archivo")
        cr.openOutputStream(destino, "wt")!!.use { it.write(bytes) }
        val existentes = listar()
        sobrantes(existentes.keys.toList()).forEach { n -> DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(carpeta, existentes.getValue(n))) }
    }
}

@HiltWorker
class RespaldoAutomaticoWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val repo: Repositorio,
    private val prefs: Preferencias,
    private val notificador: Notificador,
) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val carpeta = prefs.actual().respaldoCarpeta?.let(Uri::parse) ?: return Result.success()
        val pw = LlaveRespaldo.leer(applicationContext)
        try {
            checkNotNull(pw) { "sin contraseña" }
            RespaldoAutomatico.ejecutar(applicationContext, repo, carpeta, pw)
            prefs.ultimoRespaldo(repo.hoy())
        } catch (e: Exception) {
            // Carpeta borrada, permiso perdido o llave invalidada: se avisa y se reintenta la próxima semana
            notificador.respaldoFallo()
        } finally {
            pw?.fill('\u0000')
        }
        return Result.success()
    }
}
