package com.tuusuario.cuentasclaras.datos.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        Categoria::class, MetodoPago::class, Suscripcion::class, CompraMeses::class, Cobro::class, CambioPrecio::class,
        Gasto::class, ReglaBanco::class, CategoriaAprendida::class, AjusteEfectivo::class, PeriodoTarjeta::class, AvisoIgnorado::class, Ingreso::class,
        Prestamo::class, Meta::class, Persona::class, Reto::class, Deseo::class, PrecioVisto::class,
    ],
    version = 13,
    exportSchema = true,
)
@TypeConverters(Convertidores::class)
abstract class BaseDatos : RoomDatabase() {
    abstract fun dao(): CuentasDao

    companion object {
        const val NOMBRE = "cuentas_claras.db"

        /** Spec 9.4: COBRO pertenece a una suscripción o a una compra, nunca a las dos ni a ninguna. */
        val TRIGGERS = listOf("INSERT", "UPDATE").map { op ->
            """CREATE TRIGGER IF NOT EXISTS cobro_un_dueno_${op.lowercase()} BEFORE $op ON cobro
               WHEN (NEW.suscripcion_id IS NULL) = (NEW.compra_meses_id IS NULL)
               BEGIN SELECT RAISE(ABORT, 'cobro sin dueño único'); END"""
        }

        val alCrear = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                TRIGGERS.forEach(db::execSQL)
                CATEGORIAS_PREDETERMINADAS.forEach { (nombre, color) ->
                    db.execSQL("INSERT INTO categoria (nombre, color_hex, predeterminada) VALUES (?, ?, 1)", arrayOf(nombre, color))
                }
                GRUPOS_PREDETERMINADOS.forEach(db::execSQL)
            }
        }

        /** 1.16: categorías para los gastos del día (antes no había ni comida ni transporte). */
        val CATEGORIAS_DIARIAS = listOf(
            "Súper y comida" to "#16A34A",
            "Transporte y gasolina" to "#0891B2",
            "Restaurantes y antojos" to "#EA580C",
            "Ropa y cuidado personal" to "#DB2777",
            "Mascotas" to "#A16207",
        )


        // RF-13. Nombres en español de México; se traducen cuando se agregue otro idioma.
        val CATEGORIAS_PREDETERMINADAS = listOf(
            "Entretenimiento" to "#7B61FF",
            "Hogar y servicios" to "#1B2440",
            "Salud y deporte" to "#2F8F6B",
            "Nube y apps" to "#3A7BD5",
            "Educación" to "#E08A1E",
            "Otros" to "#687089",
        ) + CATEGORIAS_DIARIAS


        /** 1.0 → 1.1: solo agrega las tablas de gastos y efectivo. No toca datos existentes (RNF-11). */
        val MIGRACION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "CREATE TABLE IF NOT EXISTS `gasto` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `monto_centavos` INTEGER NOT NULL, `comercio` TEXT, `fecha` TEXT NOT NULL, `tipo` TEXT NOT NULL, `medio` TEXT NOT NULL, `origen` TEXT NOT NULL, `estado` TEXT NOT NULL, `texto_original` TEXT, `paquete_app` TEXT, `ultimos4` TEXT, `categoria_id` INTEGER, `metodo_pago_id` INTEGER, `cobro_id` INTEGER, `notas` TEXT NOT NULL, FOREIGN KEY(`categoria_id`) REFERENCES `categoria`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`metodo_pago_id`) REFERENCES `metodo_pago`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`cobro_id`) REFERENCES `cobro`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
                    "CREATE INDEX IF NOT EXISTS `index_gasto_fecha_estado` ON `gasto` (`fecha`, `estado`)",
                    "CREATE INDEX IF NOT EXISTS `index_gasto_categoria_id` ON `gasto` (`categoria_id`)",
                    "CREATE INDEX IF NOT EXISTS `index_gasto_metodo_pago_id` ON `gasto` (`metodo_pago_id`)",
                    "CREATE INDEX IF NOT EXISTS `index_gasto_cobro_id` ON `gasto` (`cobro_id`)",
                    "CREATE TABLE IF NOT EXISTS `regla_banco` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `paquete_app` TEXT NOT NULL, `nombre_banco` TEXT NOT NULL, `patron_monto` TEXT, `patron_comercio` TEXT, `patron_ultimos4` TEXT, `auto_confirmar` INTEGER NOT NULL, `activa` INTEGER NOT NULL, `creada_por_usuario` INTEGER NOT NULL)",
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_regla_banco_paquete_app` ON `regla_banco` (`paquete_app`)",
                    "CREATE TABLE IF NOT EXISTS `categoria_aprendida` (`comercio_normalizado` TEXT NOT NULL, `categoria_id` INTEGER NOT NULL, `veces_usada` INTEGER NOT NULL, PRIMARY KEY(`comercio_normalizado`), FOREIGN KEY(`categoria_id`) REFERENCES `categoria`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                    "CREATE INDEX IF NOT EXISTS `index_categoria_aprendida_categoria_id` ON `categoria_aprendida` (`categoria_id`)",
                    "CREATE TABLE IF NOT EXISTS `ajuste_efectivo` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `monto_centavos` INTEGER NOT NULL, `fecha` TEXT NOT NULL, `motivo` TEXT NOT NULL)",
                ).forEach(db::execSQL)
            }
        }

        /** 1.3 → 1.4: aviso de fecha límite de las tarjetas. Solo agrega; no toca datos existentes (RNF-11). */
        val MIGRACION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `metodo_pago` ADD COLUMN `avisar_pago` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE TABLE IF NOT EXISTS `periodo_tarjeta` (`metodo_id` INTEGER NOT NULL, `fecha_limite` INTEGER NOT NULL, `avisado_previo` INTEGER NOT NULL, `avisado_dia` INTEGER NOT NULL, `pagada` INTEGER NOT NULL, PRIMARY KEY(`metodo_id`, `fecha_limite`), FOREIGN KEY(`metodo_id`) REFERENCES `metodo_pago`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        /** 1.4 → 1.5: días para pagar después del corte. Las tarjetas existentes conservan su día fijo. */
        val MIGRACION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `metodo_pago` ADD COLUMN `dias_para_pagar` INTEGER")
            }
        }

        /** 1.5.1: las tarjetas de día fijo pasan a días después del corte (misma cuenta que ReglaPago.diasDesdeDiaFijo). */
        val MIGRACION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val dias = "(CASE WHEN dia_limite_pago > dia_corte THEN dia_limite_pago - dia_corte ELSE dia_limite_pago + 30 - dia_corte END)"
                db.execSQL(
                    "UPDATE metodo_pago SET dias_para_pagar = $dias, dia_limite_pago = NULL " +
                        "WHERE dias_para_pagar IS NULL AND dia_corte IS NOT NULL AND dia_limite_pago IS NOT NULL AND $dias BETWEEN 1 AND 28",
                )
            }
        }

        /** 1.6: avisos del banco que el usuario enseñó a ignorar. */
        val MIGRACION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `aviso_ignorado` (`paquete_app` TEXT NOT NULL, `plantilla` TEXT NOT NULL, PRIMARY KEY(`paquete_app`, `plantilla`))")
            }
        }

        /** 1.8: ingresos y límite mensual por categoría. */
        val MIGRACION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `categoria` ADD COLUMN `limite_centavos` INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS `ingreso` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, `monto_centavos` INTEGER NOT NULL, `frecuencia` TEXT NOT NULL)")
            }
        }

        /** 1.11: préstamos, metas de ahorro, servicios de monto variable y próximo día de pago. */
        val MIGRACION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `prestamo` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `persona` TEXT NOT NULL, `monto_centavos` INTEGER NOT NULL, `direccion` TEXT NOT NULL, `fecha` INTEGER NOT NULL, `recordar` INTEGER, `saldado` INTEGER NOT NULL, `notas` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `meta` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, `objetivo_centavos` INTEGER NOT NULL, `ahorrado_centavos` INTEGER NOT NULL, `fecha_limite` INTEGER, `creada_en` INTEGER NOT NULL)")
                db.execSQL("ALTER TABLE `suscripcion` ADD COLUMN `monto_variable` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `ingreso` ADD COLUMN `proximo_pago` INTEGER")
            }
        }

        /** 1.12: personas, garantías con foto y retos de no gastar. */
        val MIGRACION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `persona` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `reto` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, `categoria_id` INTEGER NOT NULL, `inicio` INTEGER NOT NULL, `dias` INTEGER NOT NULL, `promedio_diario_centavos` INTEGER NOT NULL)")
                listOf("gasto", "suscripcion", "compra_meses").forEach { db.execSQL("ALTER TABLE `$it` ADD COLUMN `persona_id` INTEGER") }
                db.execSQL("ALTER TABLE `gasto` ADD COLUMN `garantia_hasta` INTEGER")
                db.execSQL("ALTER TABLE `gasto` ADD COLUMN `foto` TEXT")
            }
        }

        val GRUPOS_DIARIOS = listOf(
            "UPDATE categoria SET grupo = 'NECESIDAD' WHERE predeterminada = 1 AND nombre IN ('Súper y comida', 'Transporte y gasolina', 'Mascotas')",
            "UPDATE categoria SET grupo = 'GUSTO' WHERE predeterminada = 1 AND nombre IN ('Restaurantes y antojos', 'Ropa y cuidado personal')",
        )


        /** 1.14: grupo 50/30/20 de las categorías de fábrica (las propias quedan sin grupo). */
        val GRUPOS_PREDETERMINADOS = listOf(
            "UPDATE categoria SET grupo = 'NECESIDAD' WHERE predeterminada = 1 AND nombre IN ('Hogar y servicios', 'Salud y deporte', 'Educación')",
            "UPDATE categoria SET grupo = 'GUSTO' WHERE predeterminada = 1 AND nombre IN ('Entretenimiento', 'Nube y apps')",
        ) + GRUPOS_DIARIOS


        /** 1.16: pagos domiciliados y categorías del día (sin repetir si el usuario ya tiene una con ese nombre). */
        val MIGRACION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `suscripcion` ADD COLUMN `domiciliado` INTEGER NOT NULL DEFAULT 0")
                CATEGORIAS_DIARIAS.forEach { (nombre, color) ->
                    db.execSQL("INSERT INTO categoria (nombre, color_hex, predeterminada) SELECT ?, ?, 1 WHERE NOT EXISTS (SELECT 1 FROM categoria WHERE nombre = ?)", arrayOf(nombre, color, nombre))
                }
                GRUPOS_DIARIOS.forEach(db::execSQL)
            }
        }

        /** 1.14: datos de deuda en las tarjetas y grupo 50/30/20 en las categorías. */
        val MIGRACION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `metodo_pago` ADD COLUMN `saldo_centavos` INTEGER")
                db.execSQL("ALTER TABLE `metodo_pago` ADD COLUMN `tasa_anual` INTEGER")
                db.execSQL("ALTER TABLE `metodo_pago` ADD COLUMN `pago_minimo_centavos` INTEGER")
                db.execSQL("ALTER TABLE `categoria` ADD COLUMN `grupo` TEXT")
                GRUPOS_PREDETERMINADOS.forEach(db::execSQL)
            }
        }

        /** 1.17: lista de futuras compras. */
        val MIGRACION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `deseo` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, `url` TEXT, `tienda` TEXT, `precio_centavos` INTEGER, `msi` INTEGER, `precio_anterior` INTEGER, `precio_minimo` INTEGER, `revisado_en` INTEGER, `creado_en` INTEGER NOT NULL, `comprado` INTEGER NOT NULL)")
            }
        }

        /** 1.18: prioridad, descuento de contado, precio tachado e historial de precios. */
        val MIGRACION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `deseo` ADD COLUMN `orden` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `deseo` ADD COLUMN `descuento_contado` INTEGER")
                db.execSQL("ALTER TABLE `deseo` ADD COLUMN `precio_antes_tienda` INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS `precio_visto` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `deseo_id` INTEGER NOT NULL, `fecha` INTEGER NOT NULL, `centavos` INTEGER NOT NULL, FOREIGN KEY(`deseo_id`) REFERENCES `deseo`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_precio_visto_deseo_id` ON `precio_visto` (`deseo_id`)")
                // El precio que ya tenían cuenta como primer punto del historial
                db.execSQL("INSERT INTO precio_visto (deseo_id, fecha, centavos) SELECT id, creado_en, precio_centavos FROM deseo WHERE precio_centavos IS NOT NULL")
            }
        }

        /** Base cifrada con SQLCipher. La llave viene de [com.tuusuario.cuentasclaras.seguridad.LlaveBaseDatos]. */
        fun crear(context: Context, llave: ByteArray): BaseDatos {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, BaseDatos::class.java, NOMBRE)
                .openHelperFactory(SupportOpenHelperFactory(llave))
                .addCallback(alCrear)
                .addMigrations(MIGRACION_1_2, MIGRACION_2_3, MIGRACION_3_4, MIGRACION_4_5, MIGRACION_5_6, MIGRACION_6_7, MIGRACION_7_8, MIGRACION_8_9, MIGRACION_9_10, MIGRACION_10_11, MIGRACION_11_12, MIGRACION_12_13)
                // Sin fallbackToDestructiveMigration: RNF-11, nunca se borra información al actualizar.
                .build()
        }
    }
}
