package com.tuusuario.cuentasclaras.seguridad

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 1.14: contraseña del respaldo automático, cifrada con una llave AES del Android Keystore
 * (mismo esquema que [LlaveBaseDatos]) en noBackupFilesDir.
 */
object LlaveRespaldo {
    private const val ALIAS = "cuentas_claras_respaldo"
    private const val ARCHIVO = "respaldo_auto.bin"

    fun guardar(context: Context, contrasena: CharArray) {
        val bytes = String(contrasena).toByteArray(Charsets.UTF_8)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, llave()) }
        File(context.noBackupFilesDir, ARCHIVO).writeBytes(byteArrayOf(c.iv.size.toByte()) + c.iv + c.doFinal(bytes))
        bytes.fill(0)
    }

    /** Null si no hay o si el Keystore ya no la puede abrir (entonces hay que volver a activarlo). */
    fun leer(context: Context): CharArray? = runCatching {
        val blob = File(context.noBackupFilesDir, ARCHIVO).takeIf { it.exists() }?.readBytes() ?: return null
        val n = blob[0].toInt()
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, blob, 1, n)) }
        val bytes = c.doFinal(blob, 1 + n, blob.size - 1 - n)
        String(bytes, Charsets.UTF_8).toCharArray().also { bytes.fill(0) }
    }.getOrNull()

    fun borrar(context: Context) { File(context.noBackupFilesDir, ARCHIVO).delete() }

    private fun llave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
        )
        return gen.generateKey()
    }
}
