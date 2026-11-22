package com.tuusuario.cuentasclaras.datos.local

import androidx.room.TypeConverter
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.time.LocalDateTime

class Convertidores {
    @TypeConverter fun deFecha(f: LocalDate?): Long? = f?.toEpochDay()
    @TypeConverter fun aFecha(d: Long?): LocalDate? = d?.let(LocalDate::ofEpochDay)
    // Texto ISO (2026-11-07T18:14:00): se ordena bien como texto y no depende de la zona horaria
    @TypeConverter fun deFechaHora(f: LocalDateTime?): String? = f?.toString()
    @TypeConverter fun aFechaHora(t: String?): LocalDateTime? = t?.let(LocalDateTime::parse)
}

object FechaHoraSerializer : KSerializer<LocalDateTime> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDateTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDateTime = LocalDateTime.parse(decoder.decodeString())
}

object FechaSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}
