package com.tuusuario.cuentasclaras.di

import android.content.Context
import com.tuusuario.cuentasclaras.datos.local.BaseDatos
import com.tuusuario.cuentasclaras.seguridad.LlaveBaseDatos
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ModuloApp {
    @Provides @Singleton
    fun baseDatos(@ApplicationContext context: Context): BaseDatos {
        val llave = try {
            LlaveBaseDatos.obtener(context)
        } catch (e: LlaveBaseDatos.LlaveIlegible) {
            LlaveBaseDatos.apartar(context, BaseDatos.NOMBRE)
            LlaveBaseDatos.obtener(context)
        }
        return BaseDatos.crear(context, llave)
    }

    /** Lee la zona horaria en cada llamada: si el usuario viaja, "hoy" cambia sin reiniciar la app. */
    @Provides @Singleton
    fun reloj(): Clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()
        override fun withZone(zone: ZoneId): Clock = system(zone)
        override fun instant(): Instant = Instant.now()
    }
}
