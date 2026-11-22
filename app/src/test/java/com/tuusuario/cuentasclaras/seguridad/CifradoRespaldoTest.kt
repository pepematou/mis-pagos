package com.tuusuario.cuentasclaras.seguridad

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CifradoRespaldoTest {
    private val datos = """{"hola":"mundo"}""".toByteArray()
    private val it = 100_000 // mínimo aceptado; las pruebas no necesitan 600k

    @Test fun idaYVuelta() {
        val c = CifradoRespaldo.cifrar(datos, "contraseña1".toCharArray(), it)
        assertFalse(String(c).contains("mundo"))
        assertArrayEquals(datos, CifradoRespaldo.descifrar(c, "contraseña1".toCharArray()))
    }

    @Test(expected = CifradoRespaldo.ContrasenaIncorrecta::class)
    fun contrasenaIncorrecta() {
        CifradoRespaldo.descifrar(CifradoRespaldo.cifrar(datos, "contraseña1".toCharArray(), it), "otra-cosa".toCharArray())
    }

    @Test(expected = CifradoRespaldo.ContrasenaIncorrecta::class)
    fun detectaManipulacion() {
        val c = CifradoRespaldo.cifrar(datos, "contraseña1".toCharArray(), it)
        c[c.size - 1] = (c[c.size - 1].toInt() xor 1).toByte()
        CifradoRespaldo.descifrar(c, "contraseña1".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaArchivoAjeno() { CifradoRespaldo.descifrar(ByteArray(64) { 7 }, "contraseña1".toCharArray()) }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaIteracionesAbusivas() {
        val c = CifradoRespaldo.cifrar(datos, "contraseña1".toCharArray(), it)
        c[4] = 0x7F // 2 mil millones de iteraciones
        CifradoRespaldo.descifrar(c, "contraseña1".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun contrasenaCorta() { CifradoRespaldo.cifrar(datos, "corta".toCharArray(), it) }
}
