package com.tuusuario.cuentasclaras.actualizaciones

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 1.8: baja el APK de la release y lo instala encima con PackageInstaller.
 * Antes de instalar verifica que venga firmado con el MISMO certificado que la app instalada:
 * aunque alguien cambiara la release, Android no instala otra firma encima, y aquí ni siquiera se intenta.
 */
@Singleton
class Instalador @Inject constructor(@ApplicationContext private val ctx: Context) {

    sealed interface Resultado {
        data object Instalando : Resultado
        data object FaltaPermiso : Resultado
        data object FirmaDistinta : Resultado
        data object Error : Resultado
    }

    suspend fun actualizar(urlApk: String, avance: (Int) -> Unit): Resultado {
        if (!urlApk.startsWith(Actualizaciones.DESCARGAS)) return Resultado.Error
        if (!ctx.packageManager.canRequestPackageInstalls()) return Resultado.FaltaPermiso
        val archivo = File(ctx.cacheDir, "actualizacion.apk")
        try {
            if (!descargar(urlApk, archivo, avance)) return Resultado.Error
            val propio = ctx.packageManager.getPackageInfo(ctx.packageName, firmas())
            val nuevo = ctx.packageManager.getPackageArchiveInfo(archivo.path, firmas()) ?: return Resultado.Error
            if (nuevo.packageName != ctx.packageName || !mismaFirma(huellas(propio), huellas(nuevo))) return Resultado.FirmaDistinta
            instalar(archivo)
            return Resultado.Instalando
        } catch (e: Exception) {
            return Resultado.Error
        } finally {
            // El instalador ya copió el APK a su sesión; no se deja en el teléfono
            archivo.delete()
        }
    }

    /** Solo HTTPS y solo hacia GitHub; GitHub redirige la descarga a su servidor de archivos. */
    private suspend fun descargar(url: String, destino: File, avance: (Int) -> Unit): Boolean = withContext(Dispatchers.IO) {
        var actual = URL(url)
        repeat(5) {
            val c = actual.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false; c.connectTimeout = 15_000; c.readTimeout = 30_000
            try {
                when (c.responseCode) {
                    in 300..399 -> {
                        val siguiente = URL(actual, c.getHeaderField("Location") ?: return@withContext false)
                        if (siguiente.protocol != "https" || !(siguiente.host == "github.com" || siguiente.host.endsWith(".githubusercontent.com"))) return@withContext false
                        actual = siguiente
                    }
                    200 -> {
                        val total = c.contentLengthLong
                        if (total > MAX_BYTES) return@withContext false
                        var leidos = 0L
                        c.inputStream.use { entrada -> destino.outputStream().use { salida ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = entrada.read(buf); if (n < 0) break
                                leidos += n
                                if (leidos > MAX_BYTES) return@withContext false
                                salida.write(buf, 0, n)
                                if (total > 0) avance((leidos * 100 / total).toInt())
                            }
                        } }
                        return@withContext true
                    }
                    else -> return@withContext false
                }
            } finally { c.disconnect() }
        }
        false
    }

    private fun instalar(apk: File) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            apk.inputStream().use { entrada -> s.openWrite("mis-pagos.apk", 0, apk.length()).use { salida -> entrada.copyTo(salida); s.fsync(salida) } }
            val aviso = PendingIntent.getBroadcast(ctx, id, Intent(ctx, ResultadoInstalacion::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            s.commit(aviso.intentSender)
        }
    }

    @Suppress("DEPRECATION")
    private fun firmas() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    private fun huellas(p: PackageInfo): Set<String> {
        val certs = if (Build.VERSION.SDK_INT >= 28) {
            val info = p.signingInfo ?: return emptySet()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else @Suppress("DEPRECATION") p.signatures
        return certs.orEmpty().map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }.toSet()
    }

    companion object {
        private const val MAX_BYTES = 100L * 1024 * 1024

        /** Misma firma = comparten al menos un certificado y ninguno de los dos viene vacío. */
        fun mismaFirma(a: Set<String>, b: Set<String>) = a.isNotEmpty() && b.isNotEmpty() && a.intersect(b).isNotEmpty()
    }
}

/**
 * Respuesta de PackageInstaller: si Android pide confirmar, se abre su pantalla. No exportado.
 * 1.8.2: si Android la rechaza (por ejemplo Play Protect) o falla, se avisa con la opción de bajarla desde el navegador.
 */
@dagger.hilt.android.AndroidEntryPoint
class ResultadoInstalacion : BroadcastReceiver() {
    @javax.inject.Inject lateinit var notificador: com.tuusuario.cuentasclaras.avisos.Notificador

    override fun onReceive(context: Context, intent: Intent) {
        when (val estado = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmar = (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) else intent.getParcelableExtra(Intent.EXTRA_INTENT)) ?: return
                context.startActivity(confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            // El usuario tocó "Cancelar" en la pantalla del sistema: no es un error
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> notificador.actualizacionFallida(bloqueada = estado == PackageInstaller.STATUS_FAILURE_BLOCKED)
        }
    }
}
