package com.tuusuario.cuentasclaras.seguridad

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Llave de 32 bytes al azar para SQLCipher. Se guarda cifrada con una llave AES del Android Keystore,
 * que nunca sale del hardware seguro, en noBackupFilesDir (no viaja en respaldos del sistema).
 */
object LlaveBaseDatos {
    private const val ALIAS = "cuentas_claras_db"
    private const val ARCHIVO = "llave_db.bin"

    /** El Keystore se invalidó o el archivo de la llave está dañado: los datos cifrados ya no se pueden abrir. */
    class LlaveIlegible(causa: Throwable) : Exception(causa)

    /** Nunca genera una llave nueva si ya existe una: eso dejaría la base inservible sin que nadie se entere. */
    fun obtener(context: Context): ByteArray {
        val archivo = File(context.noBackupFilesDir, ARCHIVO)
        if (archivo.exists()) return try { descifrar(archivo.readBytes()) } catch (e: Exception) { throw LlaveIlegible(e) }
        val llave = ByteArray(32).also(SecureRandom()::nextBytes)
        val tmp = File(archivo.path + ".tmp")
        tmp.writeBytes(cifrar(llave))
        check(tmp.renameTo(archivo)) { "no se pudo guardar la llave" }
        return llave
    }

    private fun llaveKeystore(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    /**
     * Aparta (no borra) la llave y la base ilegibles con un sufijo de fecha, para que la app pueda
     * arrancar con una base nueva y el usuario restaure un respaldo. Deja una marca para avisarle.
     */
    fun apartar(context: Context, nombreBase: String) {
        val sufijo = ".ilegible-" + System.currentTimeMillis()
        File(context.noBackupFilesDir, ARCHIVO).let { it.renameTo(File(it.path + sufijo)) }
        listOf("", "-wal", "-shm").forEach { ext ->
            context.getDatabasePath(nombreBase + ext).takeIf { it.exists() }?.let { it.renameTo(File(it.path + sufijo)) }
        }
        File(context.noBackupFilesDir, MARCA).writeText(sufijo)
    }

    /** true una sola vez después de apartar datos ilegibles. */
    fun hayDatosApartados(context: Context): Boolean = File(context.noBackupFilesDir, MARCA).let { it.exists() && it.delete() }

    private const val MARCA = "datos_apartados"

    private fun cifrar(datos: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, llaveKeystore()) }
        return byteArrayOf(c.iv.size.toByte()) + c.iv + c.doFinal(datos)
    }

    private fun descifrar(blob: ByteArray): ByteArray {
        val n = blob.firstOrNull()?.toInt()
        require(n == 12 && blob.size == 1 + 12 + 32 + 16) { "llave dañada" }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, llaveKeystore(), GCMParameterSpec(128, blob, 1, n))
        return c.doFinal(blob, 1 + n, blob.size - 1 - n)
    }
}
