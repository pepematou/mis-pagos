package com.tuusuario.cuentasclaras.datos

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.tuusuario.cuentasclaras.datos.local.BaseDatos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** RNF-11: actualizar de 1.0 a 1.1 conserva los datos y deja el esquema que Room espera. */
@RunWith(RobolectricTestRunner::class)
class MigracionTest {
    @get:Rule
    val ayudante = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), BaseDatos::class.java, emptyList(), FrameworkSQLiteOpenHelperFactory())

    @Test fun de1a2ConservaDatos() {
        ayudante.createDatabase("prueba", 1).apply {
            execSQL("INSERT INTO categoria (id, nombre, color_hex, predeterminada) VALUES (1, 'Otros', '#687089', 1)")
            execSQL("INSERT INTO suscripcion (id, nombre, monto_centavos, frecuencia, fecha_inicio, proximo_cobro, dia_ancla, dias_aviso, estado, categoria_id, notas, creada_en) VALUES (1, 'Netflix', 21900, 'MENSUAL', 20000, 20009, 9, 3, 'ACTIVA', 1, '', 0)")
            execSQL("INSERT INTO cobro (suscripcion_id, numero_pago, fecha, monto_centavos, estado) VALUES (1, 0, 20009, 21900, 'PROGRAMADO')")
            close()
        }
        // Valida el esquema contra 2.json y que las tablas nuevas existen
        val db = ayudante.runMigrationsAndValidate("prueba", 2, true, BaseDatos.MIGRACION_1_2)
        db.query("SELECT nombre FROM suscripcion").use { it.moveToFirst(); assertEquals("Netflix", it.getString(0)) }
        db.query("SELECT COUNT(*) FROM cobro").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM gasto").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test fun de2a3ConservaTarjetasYAvisaPorDefecto() {
        ayudante.createDatabase("prueba3", 2).apply {
            execSQL("INSERT INTO metodo_pago (id, alias, tipo, ultimos4, dia_corte, dia_limite_pago) VALUES (1, 'Crédito azul', 'CREDITO', NULL, 15, 25)")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba3", 3, true, BaseDatos.MIGRACION_2_3)
        db.query("SELECT alias, avisar_pago FROM metodo_pago").use { it.moveToFirst(); assertEquals("Crédito azul", it.getString(0)); assertEquals(1, it.getInt(1)) }
        db.query("SELECT COUNT(*) FROM periodo_tarjeta").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test fun de3a4ConservaElDiaFijo() {
        ayudante.createDatabase("prueba4", 3).apply {
            execSQL("INSERT INTO metodo_pago (id, alias, tipo, ultimos4, dia_corte, dia_limite_pago, avisar_pago) VALUES (1, 'Crédito azul', 'CREDITO', NULL, 15, 25, 1)")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba4", 4, true, BaseDatos.MIGRACION_3_4)
        db.query("SELECT dia_limite_pago, dias_para_pagar FROM metodo_pago").use {
            it.moveToFirst(); assertEquals(25, it.getInt(0)); assertTrue(it.isNull(1))
        }
    }

    @Test fun de4a5PasaElDiaFijoADias() {
        ayudante.createDatabase("prueba5", 4).apply {
            execSQL("INSERT INTO metodo_pago (id, alias, tipo, ultimos4, dia_corte, dia_limite_pago, avisar_pago, dias_para_pagar) VALUES (1, 'Azul', 'CREDITO', NULL, 15, 5, 1, NULL)")
            execSQL("INSERT INTO metodo_pago (id, alias, tipo, ultimos4, dia_corte, dia_limite_pago, avisar_pago, dias_para_pagar) VALUES (2, 'Roja', 'CREDITO', NULL, 1, 31, 1, NULL)")
            execSQL("INSERT INTO metodo_pago (id, alias, tipo, ultimos4, dia_corte, dia_limite_pago, avisar_pago, dias_para_pagar) VALUES (3, 'Verde', 'CREDITO', NULL, 10, NULL, 1, 25)")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba5", 5, true, BaseDatos.MIGRACION_4_5)
        db.query("SELECT dia_limite_pago, dias_para_pagar FROM metodo_pago ORDER BY id").use {
            it.moveToNext(); assertTrue(it.isNull(0)); assertEquals(20, it.getInt(1))
            it.moveToNext(); assertEquals(31, it.getInt(0)); assertTrue(it.isNull(1))
            it.moveToNext(); assertTrue(it.isNull(0)); assertEquals(25, it.getInt(1))
        }
    }

    @Test fun de5a6CreaAvisosIgnorados() {
        ayudante.createDatabase("prueba6", 5).close()
        val db = ayudante.runMigrationsAndValidate("prueba6", 6, true, BaseDatos.MIGRACION_5_6)
        db.query("SELECT COUNT(*) FROM aviso_ignorado").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test fun de6a7AgregaIngresosYLimite() {
        ayudante.createDatabase("prueba7", 6).apply {
            execSQL("INSERT INTO categoria (id, nombre, color_hex, predeterminada) VALUES (1, 'Otros', '#687089', 1)")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba7", 7, true, BaseDatos.MIGRACION_6_7)
        db.query("SELECT nombre, limite_centavos FROM categoria").use { it.moveToFirst(); assertEquals("Otros", it.getString(0)); assertTrue(it.isNull(1)) }
        db.query("SELECT COUNT(*) FROM ingreso").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test fun de7a8AgregaPrestamosMetasYMontoVariable() {
        ayudante.createDatabase("prueba8", 7).apply {
            execSQL("INSERT INTO categoria (id, nombre, color_hex, predeterminada) VALUES (1, 'Otros', '#687089', 1)")
            execSQL("INSERT INTO suscripcion (id, nombre, monto_centavos, frecuencia, fecha_inicio, proximo_cobro, dia_ancla, dias_aviso, estado, categoria_id, notas, creada_en) VALUES (1, 'Luz', 50000, 'MENSUAL', 0, 0, 1, 3, 'ACTIVA', 1, '', 0)")
            execSQL("INSERT INTO ingreso (id, nombre, monto_centavos, frecuencia) VALUES (1, 'Sueldo', 1000000, 'QUINCENAL')")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba8", 8, true, BaseDatos.MIGRACION_7_8)
        db.query("SELECT nombre, monto_variable FROM suscripcion").use { it.moveToFirst(); assertEquals("Luz", it.getString(0)); assertEquals(0, it.getInt(1)) }
        db.query("SELECT nombre, proximo_pago FROM ingreso").use { it.moveToFirst(); assertEquals("Sueldo", it.getString(0)); assertTrue(it.isNull(1)) }
        db.query("SELECT COUNT(*) FROM prestamo").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM meta").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test fun de8a9AgregaPersonasGarantiasYRetos() {
        ayudante.createDatabase("prueba9", 8).apply {
            execSQL("INSERT INTO categoria (id, nombre, color_hex, predeterminada) VALUES (1, 'Otros', '#687089', 1)")
            execSQL("INSERT INTO gasto (id, monto_centavos, comercio, fecha, tipo, medio, origen, estado, categoria_id, notas) VALUES (1, 5000, 'OXXO', 0, 'COMPRA', 'TARJETA', 'MANUAL', 'CONFIRMADO', 1, '')")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba9", 9, true, BaseDatos.MIGRACION_8_9)
        db.query("SELECT comercio, persona_id, garantia_hasta, foto FROM gasto").use {
            it.moveToFirst(); assertEquals("OXXO", it.getString(0)); assertTrue(it.isNull(1) && it.isNull(2) && it.isNull(3))
        }
        db.query("SELECT COUNT(*) FROM persona").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM reto").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test fun de9a10AgregaDeudasYGrupos() {
        ayudante.createDatabase("prueba10", 9).apply {
            execSQL("INSERT INTO categoria (id, nombre, color_hex, predeterminada) VALUES (1, 'Hogar y servicios', '#000', 1), (2, 'Entretenimiento', '#000', 1), (3, 'Entretenimiento', '#000', 0)")
            execSQL("INSERT INTO metodo_pago (id, alias, tipo, avisar_pago) VALUES (1, 'Azul', 'CREDITO', 1)")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba10", 10, true, BaseDatos.MIGRACION_9_10)
        db.query("SELECT grupo FROM categoria ORDER BY id").use {
            it.moveToFirst(); assertEquals("NECESIDAD", it.getString(0))
            it.moveToNext(); assertEquals("GUSTO", it.getString(0))
            it.moveToNext(); assertTrue(it.isNull(0)) // las propias quedan sin grupo
        }
        db.query("SELECT alias, saldo_centavos, tasa_anual, pago_minimo_centavos FROM metodo_pago").use {
            it.moveToFirst(); assertEquals("Azul", it.getString(0)); assertTrue(it.isNull(1) && it.isNull(2) && it.isNull(3))
        }
    }

    @Test fun de10a11AgregaDomiciliadoYCategoriasSinRepetir() {
        ayudante.createDatabase("prueba11", 10).apply {
            execSQL("INSERT INTO categoria (id, nombre, color_hex, predeterminada) VALUES (1, 'Otros', '#000', 1), (2, 'Mascotas', '#123', 0)")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba11", 11, true, BaseDatos.MIGRACION_10_11)
        db.query("SELECT COUNT(*) FROM categoria WHERE nombre = 'Mascotas'").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT color_hex, predeterminada FROM categoria WHERE nombre = 'Mascotas'").use { it.moveToFirst(); assertEquals("#123", it.getString(0)); assertEquals(0, it.getInt(1)) }
        db.query("SELECT grupo FROM categoria WHERE nombre = 'Súper y comida'").use { it.moveToFirst(); assertEquals("NECESIDAD", it.getString(0)) }
        db.query("SELECT COUNT(*) FROM categoria").use { it.moveToFirst(); assertEquals(6, it.getInt(0)) }
        db.query("PRAGMA table_info(suscripcion)").use { c -> var hay = false; while (c.moveToNext()) if (c.getString(1) == "domiciliado") hay = true; assertTrue(hay) }
    }

    @Test fun de11a12AgregaDeseosSinTocarLoDemas() {
        ayudante.createDatabase("prueba12", 11).apply {
            execSQL("INSERT INTO categoria (id, nombre, color_hex, predeterminada, grupo) VALUES (1, 'Otros', '#000', 1, 'GUSTO')")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba12", 12, true, BaseDatos.MIGRACION_11_12)
        db.query("SELECT COUNT(*) FROM categoria").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.execSQL("INSERT INTO deseo (nombre, creado_en, comprado) VALUES ('Tele', 20000, 0)")
        db.query("SELECT nombre, precio_centavos FROM deseo").use { it.moveToFirst(); assertEquals("Tele", it.getString(0)); assertTrue(it.isNull(1)) }
    }

    @Test fun de12a13AgregaOrdenEHistorialConElPrecioQueYaHabia() {
        ayudante.createDatabase("prueba13", 12).apply {
            execSQL("INSERT INTO deseo (id, nombre, precio_centavos, creado_en, comprado) VALUES (1, 'Dron', 2339900, 20000, 0), (2, 'Sin precio', NULL, 20000, 0)")
            close()
        }
        val db = ayudante.runMigrationsAndValidate("prueba13", 13, true, BaseDatos.MIGRACION_12_13)
        db.query("SELECT orden, descuento_contado FROM deseo WHERE id = 1").use { it.moveToFirst(); assertEquals(0, it.getInt(0)); assertTrue(it.isNull(1)) }
        db.query("SELECT deseo_id, centavos FROM precio_visto").use { assertEquals(1, it.count); it.moveToFirst(); assertEquals(1, it.getInt(0)); assertEquals(2339900L, it.getLong(1)) }
    }
}
