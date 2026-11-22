package com.tuusuario.cuentasclaras.seguridad

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * El respaldo sale del teléfono, así que siempre va cifrado con una contraseña que elige el usuario.
 * Formato: "CCR1" | iteraciones (4 bytes) | sal (16) | iv (12) | AES-256-GCM(json)
 */
object CifradoRespaldo {
    private val MAGIA = "CCR1".toByteArray()
    const val ITERACIONES = 600_000 // recomendación OWASP para PBKDF2-HMAC-SHA256
    const val MIN_CONTRASENA = 8
    const val MAX_ARCHIVO = 20 * 1024 * 1024

    class ContrasenaIncorrecta : Exception()

    fun cifrar(datos: ByteArray, contrasena: CharArray, iteraciones: Int = ITERACIONES): ByteArray {
        require(contrasena.size >= MIN_CONTRASENA) { "contraseña corta" }
        val sal = ByteArray(16).also(SecureRandom()::nextBytes)
        val iv = ByteArray(12).also(SecureRandom()::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, derivar(contrasena, sal, iteraciones), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIA)
        return ByteBuffer.allocate(4 + 4 + 16 + 12).put(MAGIA).putInt(iteraciones).put(sal).put(iv).array() + c.doFinal(datos)
    }

    fun descifrar(archivo: ByteArray, contrasena: CharArray): ByteArray {
        require(archivo.size in 37..MAX_ARCHIVO) { "Respaldo inválido: tamaño" }
        val b = ByteBuffer.wrap(archivo)
        val magia = ByteArray(4).also(b::get)
        require(magia.contentEquals(MAGIA)) { "Respaldo inválido: no es de Mis Pagos" }
        val iteraciones = b.int
        // Un archivo manipulado no debe poder pedir 2 mil millones de iteraciones y congelar el teléfono
        require(iteraciones in 100_000..2_000_000) { "Respaldo inválido: parámetros" }
        val sal = ByteArray(16).also(b::get)
        val iv = ByteArray(12).also(b::get)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, derivar(contrasena, sal, iteraciones), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIA)
        return try { c.doFinal(archivo, b.position(), archivo.size - b.position()) } catch (e: AEADBadTagException) { throw ContrasenaIncorrecta() }
    }

    private fun derivar(contrasena: CharArray, sal: ByteArray, iteraciones: Int): SecretKeySpec {
        val spec = PBEKeySpec(contrasena, sal, iteraciones, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
