package com.tuusuario.cuentasclaras.actualizaciones

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Una versión publicada en GitHub: "1.7.1" y la página de la release. */
data class VersionNueva(val version: String, val enlace: String, val apk: String? = null)

/**
 * 1.7: una de las dos cosas que la app hace con internet (la otra, desde 1.17, es leer el precio de los links de Quiero comprar). Pregunta a GitHub cuál es la última release del repositorio público.
 * No se envía ningún dato del usuario: es un GET sin parámetros, igual que abrir la página en el navegador.
 */
@Singleton
class Actualizaciones @Inject constructor(@ApplicationContext private val ctx: Context) {

    /** Se puede cambiar en pruebas para no salir a internet. */
    var descargar: suspend () -> String? = {
        withContext(Dispatchers.IO) {
            runCatching {
                (URL(API).openConnection() as HttpURLConnection).run {
                    connectTimeout = 10_000; readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    try { if (responseCode == 200) inputStream.use { it.readBytes().take(LIMITE).toByteArray().decodeToString() } else null } finally { disconnect() }
                }
            }.getOrNull()
        }
    }

    /** null si no hay internet, GitHub falla o ya se tiene la más nueva. */
    suspend fun buscar(versionLocal: String): VersionNueva? = descargar()?.let(::leer)?.takeIf { esMasNueva(it.version, versionLocal) }

    fun programar(activo: Boolean) {
        val wm = WorkManager.getInstance(ctx)
        if (!activo) { wm.cancelUniqueWork(NOMBRE); return }
        val pedido = PeriodicWorkRequestBuilder<ActualizacionWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(NOMBRE, ExistingPeriodicWorkPolicy.KEEP, pedido)
    }

    @Serializable
    private data class Archivo(val name: String = "", @SerialName("browser_download_url") val url: String = "")

    @Serializable
    private data class Release(
        @SerialName("tag_name") val etiqueta: String, @SerialName("html_url") val enlace: String,
        val draft: Boolean = false, val prerelease: Boolean = false, val assets: List<Archivo> = emptyList(),
    )

    companion object {
        const val REPO = "pepematou/mis-pagos"
        private const val API = "https://api.github.com/repos/$REPO/releases/latest"
        private const val PAGINA = "https://github.com/$REPO/"
        const val DESCARGAS = "https://github.com/$REPO/releases/download/"
        private const val NOMBRE = "buscar_actualizaciones"
        private const val LIMITE = 256 * 1024
        private val json = Json { ignoreUnknownKeys = true }
        private val NUMEROS = Regex("^v?(\\d{1,4})\\.(\\d{1,4})\\.(\\d{1,4})$")

        /** Lo que viene de internet no es confiable: solo se acepta una etiqueta x.y.z y un enlace a la página del repositorio. */
        fun leer(texto: String): VersionNueva? {
            val r = runCatching { json.decodeFromString(Release.serializer(), texto) }.getOrNull() ?: return null
            if (r.draft || r.prerelease || !r.enlace.startsWith(PAGINA) || NUMEROS.matchEntire(r.etiqueta) == null) return null
            // 1.8: el APK solo se acepta si se descarga del propio repositorio
            val apk = r.assets.firstOrNull { it.name.endsWith(".apk") && it.url.startsWith(DESCARGAS) }?.url
            return VersionNueva(r.etiqueta.removePrefix("v"), r.enlace, apk)
        }

        /** "1.10.0" es más nueva que "1.9.9"; se compara número por número. Una etiqueta rara nunca es más nueva. */
        fun esMasNueva(remota: String, local: String): Boolean {
            fun partes(v: String) = NUMEROS.matchEntire(v.trim())?.groupValues?.drop(1)?.map { it.toInt() }
            val a = partes(remota) ?: return false
            val b = partes(local) ?: return true
            return a.zip(b).firstOrNull { (x, y) -> x != y }?.let { (x, y) -> x > y } ?: false
        }
    }
}
