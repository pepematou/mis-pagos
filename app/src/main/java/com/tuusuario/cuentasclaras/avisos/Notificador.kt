package com.tuusuario.cuentasclaras.avisos

import com.tuusuario.cuentasclaras.datos.repositorio.PagoTarjetaVista
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tuusuario.cuentasclaras.MainActivity
import com.tuusuario.cuentasclaras.R
import com.tuusuario.cuentasclaras.datos.local.Gasto
import com.tuusuario.cuentasclaras.datos.repositorio.CobroVista
import com.tuusuario.cuentasclaras.dominio.modelo.EstadoGasto
import com.tuusuario.cuentasclaras.dominio.modelo.TipoMovimiento
import com.tuusuario.cuentasclaras.gastos.AccionGastoReceiver
import kotlinx.coroutines.flow.first
import com.tuusuario.cuentasclaras.dominio.Dinero
import com.tuusuario.cuentasclaras.ui.componentes.Formato
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notificador @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val r get() = ctx.resources

    fun crearCanales() {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL_COBROS, r.getString(R.string.canal_cobros), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = r.getString(R.string.canal_cobros_desc)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        })
        nm.createNotificationChannel(NotificationChannel(CANAL_GASTOS, r.getString(R.string.canal_gastos), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = r.getString(R.string.canal_gastos_desc)
            // Comercio y monto de cada compra: nunca en la pantalla bloqueada, aunque el teléfono muestre todo
            lockscreenVisibility = NotificationCompat.VISIBILITY_SECRET
        })
        nm.createNotificationChannel(NotificationChannel(CANAL_RESUMEN, r.getString(R.string.canal_resumen), NotificationManager.IMPORTANCE_LOW).apply {
            description = r.getString(R.string.canal_resumen_desc)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        })
        nm.createNotificationChannel(NotificationChannel(CANAL_ACTUALIZACIONES, r.getString(R.string.canal_actualizaciones), NotificationManager.IMPORTANCE_LOW))
    }

    private fun base(canal: String) = NotificationCompat.Builder(ctx, canal)
        .setSmallIcon(R.drawable.ic_notificacion)
        .setColor(ContextCompat.getColor(ctx, R.color.tinta))
        .setAutoCancel(true)
        // No se reenvían a relojes ni autos: los datos no salen del teléfono
        .setLocalOnly(true)
        // En pantalla bloqueada no se muestran montos ni servicios
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(
            NotificationCompat.Builder(ctx, canal).setSmallIcon(R.drawable.ic_notificacion).setLocalOnly(true)
                .setContentTitle(r.getString(R.string.app_name)).setContentText(r.getString(R.string.notif_publica)).build(),
        )

    private fun abrir(suscripcionId: Long?, codigo: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (suscripcionId != null) i.putExtra(MainActivity.EXTRA_SUSCRIPCION, suscripcionId)
        return PendingIntent.getActivity(ctx, codigo, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun accionPagar(ids: List<Long>, idNotif: Int): PendingIntent {
        val i = Intent(ctx, AccionPagoReceiver::class.java)
            .setAction(AccionPagoReceiver.ACCION_PAGAR)
            .putExtra(AccionPagoReceiver.EXTRA_COBROS, ids.toLongArray())
            .putExtra(AccionPagoReceiver.EXTRA_NOTIFICACION, idNotif)
        return PendingIntent.getBroadcast(ctx, idNotif, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cuando(fecha: LocalDate, hoy: LocalDate) = Formato.relativo(r, fecha, hoy).replaceFirstChar { it.uppercase() }

    /** RF-07 / RN-07: un aviso por día de cobro; si son varios se agrupan con resumen expandible. */
    fun avisarCobros(fecha: LocalDate, cobros: List<CobroVista>, hoy: LocalDate, pruebas: Set<Long>) {
        val id = (fecha.toEpochDay() * 2).toInt()
        val total = cobros.sumOf { it.montoCentavos }
        val b = base(CANAL_COBROS)
        if (cobros.size == 1) {
            val c = cobros.single()
            val texto = if (c.domiciliado) {
                r.getString(R.string.notif_domiciliado, Dinero.formatear(c.montoCentavos), c.metodo ?: r.getString(R.string.tu_metodo), Formato.fechaConDia(r, fecha))
            } else if (c.suscripcionId in pruebas) {
                // RF-15
                r.getString(R.string.notif_prueba, c.nombre, Formato.fechaLarga(r, fecha), Dinero.formatear(c.montoCentavos))
            } else {
                r.getString(R.string.notif_cobro_texto, Dinero.formatear(c.montoCentavos), c.metodo ?: r.getString(R.string.tu_metodo), Formato.fechaConDia(r, fecha))
            }
            b.setContentTitle(r.getString(R.string.notif_cobro_titulo, cuando(fecha, hoy), c.nombre))
                .setContentText(texto).setStyle(NotificationCompat.BigTextStyle().bigText(texto))
                .setContentIntent(abrir(c.suscripcionId, id))
            // 1.16: lo domiciliado se paga solo; no tiene caso "Ya lo pagué"
            if (!c.domiciliado) b.addAction(0, r.getString(R.string.ya_lo_pague), accionPagar(listOfNotNull(c.cobroId), id))
            b.addAction(0, r.getString(R.string.ver_detalle), abrir(c.suscripcionId, id + 1))
        } else {
            val estilo = NotificationCompat.InboxStyle()
            cobros.forEach { estilo.addLine("${it.nombre}  ${Dinero.formatear(it.montoCentavos)}") }
            b.setContentTitle(r.getQuantityString(R.plurals.notif_varios_titulo, cobros.size, cuando(fecha, hoy), cobros.size))
                .setContentText(r.getString(R.string.notif_varios_texto, Dinero.formatear(total)))
                .setStyle(estilo).setContentIntent(abrir(null, id))
                .addAction(0, r.getString(R.string.ya_los_pague), accionPagar(cobros.mapNotNull { it.cobroId }, id))
        }
        publicar(id, b)
    }

    /** RF-27: los pagos a meses de una tarjeta se avisan juntos. */
    fun avisarMeses(fecha: LocalDate, tarjeta: String, cobros: List<CobroVista>, hoy: LocalDate) {
        val id = 1_000_000 + (tarjeta.hashCode() and 0xFFF) * 100_000 + (fecha.toEpochDay() % 100_000).toInt() * 2
        val texto = r.getString(R.string.notif_meses, fecha.dayOfMonth, Dinero.formatear(cobros.sumOf { it.montoCentavos }), tarjeta)
        val b = base(CANAL_COBROS)
            .setContentTitle(r.getString(R.string.notif_meses_titulo, cuando(fecha, hoy)))
            .setContentText(texto)
            .setStyle(NotificationCompat.InboxStyle().also { s -> s.setSummaryText(texto); cobros.forEach { s.addLine("${it.nombre}  ${Dinero.formatear(it.montoCentavos)}") } })
            .setContentIntent(abrir(null, id))
            .addAction(0, r.getString(R.string.ya_lo_pague), accionPagar(cobros.mapNotNull { it.cobroId }, id))
        publicar(id, b)
    }

    /** 1.4: fecha límite de la tarjeta completa. [ultimoDia] cambia el texto a "hoy es el último día". */
    fun avisarTarjeta(t: PagoTarjetaVista, hoy: LocalDate, ultimoDia: Boolean) {
        val id = ID_TARJETAS + (t.metodoId.toInt() and 0xFFFF) * 2
        val titulo = if (ultimoDia) r.getString(R.string.notif_tarjeta_hoy, t.nombre)
            else r.getString(R.string.notif_tarjeta_titulo, t.nombre, Formato.fechaLarga(r, t.periodo.limite))
        val texto = if (t.mesesCentavos > 0) r.getString(R.string.notif_tarjeta_meses, Dinero.formatear(t.mesesCentavos)) else r.getString(R.string.notif_tarjeta_texto)
        val pagar = PendingIntent.getBroadcast(
            ctx, id,
            Intent(ctx, AccionPagoReceiver::class.java).setAction(AccionPagoReceiver.ACCION_PAGAR_TARJETA)
                .putExtra(AccionPagoReceiver.EXTRA_TARJETA, t.metodoId)
                .putExtra(AccionPagoReceiver.EXTRA_FECHA, t.periodo.limite.toEpochDay())
                .putExtra(AccionPagoReceiver.EXTRA_NOTIFICACION, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = base(CANAL_COBROS).setContentTitle(titulo).setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrir(null, id))
            .addAction(0, r.getString(R.string.ya_la_pague), pagar)
        if (ultimoDia) b.setPriority(NotificationCompat.PRIORITY_HIGH)
        publicar(id, b)
    }

    /** RF-16 */
    fun resumenSemanal(cobros: List<CobroVista>) {
        if (cobros.isEmpty()) return
        val mayor = cobros.maxBy { it.montoCentavos }
        val texto = r.getString(R.string.notif_semana_texto, Dinero.formatear(cobros.sumOf { it.montoCentavos }), mayor.nombre, Dinero.formatear(mayor.montoCentavos))
        publicar(
            ID_SEMANA,
            base(CANAL_RESUMEN).setContentTitle(r.getQuantityString(R.plurals.notif_semana_titulo, cobros.size, cobros.size))
                .setContentText(texto).setStyle(NotificationCompat.BigTextStyle().bigText(texto)).setContentIntent(abrir(null, ID_SEMANA)),
        )
    }

    /** 1.10: último día del mes. Montos solo en la versión privada (CANAL_RESUMEN es PRIVATE). */
    fun cierreMes(mes: java.time.YearMonth, c: com.tuusuario.cuentasclaras.datos.repositorio.Agenda.Cierre) {
        val nombreMes = mes.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.forLanguageTag("es-MX"))
        val dif = c.total - c.totalAnterior
        val comparacion = when {
            c.totalAnterior == 0L -> ""
            dif > 0 -> r.getString(R.string.notif_cierre_mas, Dinero.formatear(dif, false))
            dif < 0 -> r.getString(R.string.notif_cierre_menos, Dinero.formatear(-dif, false))
            else -> r.getString(R.string.notif_cierre_igual)
        }
        val texto = r.getString(R.string.notif_cierre_texto, Dinero.formatear(c.pagos, false), Dinero.formatear(c.gastos, false)) + comparacion
        publicar(ID_CIERRE, base(CANAL_RESUMEN).setContentTitle(r.getString(R.string.notif_cierre_titulo, nombreMes, Dinero.formatear(c.total, false)))
            .setContentText(texto).setStyle(NotificationCompat.BigTextStyle().bigText(texto)).setContentIntent(abrir(null, ID_CIERRE)))
    }

    /** 1.11: recordatorio de un préstamo el día que el usuario eligió. */
    fun prestamo(p: com.tuusuario.cuentasclaras.datos.local.Prestamo) {
        val id = ID_PRESTAMO + p.id.toInt()
        val titulo = r.getString(if (p.direccion == com.tuusuario.cuentasclaras.datos.local.DireccionPrestamo.ME_DEBEN) R.string.notif_prestamo_deben else R.string.notif_prestamo_debo, p.persona)
        val fecha = r.getString(R.string.fecha_larga, p.fecha.dayOfMonth, r.getStringArray(R.array.meses)[p.fecha.monthValue - 1])
        publicar(id, base(CANAL_COBROS).setContentTitle(titulo).setContentText(r.getString(R.string.notif_prestamo_texto, Dinero.formatear(p.montoCentavos), fecha)).setContentIntent(abrir(null, id)))
    }

    /** 1.10: un servicio subió de precio (uno por cambio; abre su detalle). */
    fun aumento(a: com.tuusuario.cuentasclaras.datos.repositorio.Agenda.AvisoAumento) {
        val id = ID_AUMENTO + a.suscripcion.id.toInt()
        val texto = r.getString(R.string.subio_desc, Dinero.formatear(a.cambio.montoAnterior), Dinero.formatear(a.cambio.montoNuevo), Dinero.formatear(a.aumento.anual, false))
        publicar(id, base(CANAL_COBROS).setContentTitle(r.getString(R.string.notif_aumento_titulo, a.suscripcion.nombre))
            .setContentText(texto).setStyle(NotificationCompat.BigTextStyle().bigText(texto)).setContentIntent(abrir(a.suscripcion.id, id)))
    }

    /** 1.14: el respaldo automático no se pudo escribir; abre la app para revisarlo en Ajustes. */
    fun respaldoFallo() {
        val texto = r.getString(R.string.respaldo_auto_fallo_desc)
        publicar(ID_RESPALDO, base(CANAL_COBROS).setContentTitle(r.getString(R.string.respaldo_auto_fallo)).setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto)).setContentIntent(abrir(null, ID_RESPALDO)))
    }

    /** 1.13: gasto fuera de lo normal o posible doble cobro; abre el gasto. */
    fun gastoRaro(rr: com.tuusuario.cuentasclaras.dominio.Analisis.GastoRaro) {
        val id = ID_RARO + rr.gasto.id.toInt()
        val nombre = rr.gasto.comercio ?: Dinero.formatear(rr.gasto.montoCentavos)
        val doble = rr.tipo == com.tuusuario.cuentasclaras.dominio.Analisis.TipoRaro.DOBLE
        val titulo = r.getString(if (doble) R.string.raro_doble else R.string.raro_atipico, nombre)
        val texto = if (doble) r.getString(R.string.raro_doble_desc, Dinero.formatear(rr.gasto.montoCentavos))
            else r.getString(R.string.raro_atipico_desc, Dinero.formatear(rr.gasto.montoCentavos), Dinero.formatear(rr.normalCentavos))
        publicar(id, base(CANAL_COBROS).setContentTitle(titulo).setContentText(texto).setStyle(NotificationCompat.BigTextStyle().bigText(texto)).setContentIntent(abrir(null, id)))
    }

    /** 1.12: la garantía de una compra vence en 30 o 7 días. */
    fun garantia(g: Gasto, dias: Int) {
        val id = ID_GARANTIA + g.id.toInt()
        val fecha = r.getString(R.string.fecha_larga, g.fecha.dayOfMonth, r.getStringArray(R.array.meses)[g.fecha.monthValue - 1])
        publicar(id, base(CANAL_COBROS).setContentTitle(r.getString(R.string.notif_garantia_titulo, g.comercio ?: Dinero.formatear(g.montoCentavos), dias))
            .setContentText(r.getString(R.string.notif_garantia_texto, fecha)).setContentIntent(abrir(null, id)))
    }

    /** 1.12: el día después de terminar un reto, su resultado. */
    fun retoTerminado(a: com.tuusuario.cuentasclaras.datos.repositorio.Agenda.AvanceReto) {
        val id = ID_RETO + a.reto.id.toInt()
        publicar(id, base(CANAL_RESUMEN).setContentTitle(r.getString(R.string.notif_reto_titulo, a.reto.nombre))
            .setContentText(r.getString(R.string.notif_reto_texto, a.cumplidos, a.reto.dias, Dinero.formatear(a.ahorrado, false))).setContentIntent(abrir(null, id)))
    }

    /** RF-34: "¿Registrar $345 en OXXO?" con Registrar y Editar. Nada se registra sin confirmación. */
    suspend fun gastoDetectado(g: Gasto, agenda: kotlinx.coroutines.flow.Flow<com.tuusuario.cuentasclaras.datos.repositorio.Agenda>) {
        val id = AccionGastoReceiver.idNotificacion(g.id)
        val editar = PendingIntent.getActivity(
            ctx, id, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_GASTO, g.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = base(CANAL_GASTOS).setContentIntent(editar).setVisibility(NotificationCompat.VISIBILITY_SECRET)
        if (g.estado == EstadoGasto.SIN_LEER) {
            b.setContentTitle(r.getString(R.string.notif_sin_leer)).setContentText(r.getString(R.string.notif_sin_leer_texto))
        } else {
            val monto = Dinero.formatear(g.montoCentavos)
            val titulo = when {
                g.cobroId != null -> r.getString(R.string.notif_marcar_pagado, agenda.first().nombreCobro(g.cobroId) ?: g.comercio.orEmpty())
                g.tipo == TipoMovimiento.RETIRO_EFECTIVO -> r.getString(R.string.notif_registrar_retiro, monto)
                else -> r.getString(R.string.notif_registrar_gasto, monto, g.comercio ?: r.getString(R.string.comercio_desconocido))
            }
            // requestCode distinto por botón: si no, Android reusa el mismo PendingIntent y se pierde la categoría
            fun registrar(boton: Int, categoria: Long?) = PendingIntent.getBroadcast(
                ctx, id + boton * 7, Intent(ctx, AccionGastoReceiver::class.java).setAction(AccionGastoReceiver.ACCION_REGISTRAR)
                    .putExtra(AccionGastoReceiver.EXTRA_GASTO, g.id).apply { if (categoria != null) putExtra(AccionGastoReceiver.EXTRA_CATEGORIA, categoria) },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            b.setContentTitle(titulo).setContentText(r.getString(R.string.notif_gasto_texto))
            if (g.cobroId != null || g.tipo == TipoMovimiento.RETIRO_EFECTIVO) {
                b.addAction(0, r.getString(R.string.registrar), registrar(0, null)).addAction(0, r.getString(R.string.editar), editar)
            } else {
                // 1.16: registrar eligiendo categoría sin abrir la app (Android muestra máximo 3 botones; tocar el aviso edita)
                val ag = agenda.first()
                val opciones = (listOfNotNull(g.categoriaId) + com.tuusuario.cuentasclaras.datos.repositorio.Agenda.categoriasFrecuentes(ag.gastos, ag.categorias)).distinct()
                    .mapNotNull { cid -> ag.categorias.firstOrNull { it.id == cid } }.take(3)
                b.setContentText(r.getString(R.string.notif_gasto_elige))
                opciones.forEachIndexed { i, cat -> b.addAction(0, cat.nombre.substringBefore(" y "), registrar(i, cat.id)) }
                if (opciones.isEmpty()) b.addAction(0, r.getString(R.string.registrar), registrar(0, null)).addAction(0, r.getString(R.string.editar), editar)
            }
        }
        publicar(id, b)
    }

    fun marcadoPagado(idNotif: Int) {
        publicar(idNotif, base(CANAL_COBROS).setContentTitle(r.getString(R.string.marcado_pagado)).setTimeoutAfter(5_000).setSilent(true))
    }

    private fun publicar(id: Int, b: NotificationCompat.Builder) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 33
        ) return
        NotificationManagerCompat.from(ctx).notify(id, b.build())
    }

    /** 1.8: canal de gastos (montos ocultos en pantalla bloqueada). Un aviso por categoría: el 100 % reemplaza al 80 %. */
    fun avisarLimite(u: com.tuusuario.cuentasclaras.datos.repositorio.Agenda.UsoLimite, pasado: Boolean) {
        val titulo = if (pasado) r.getString(R.string.notif_limite_pasado, u.categoria.nombre) else r.getString(R.string.notif_limite_80, u.categoria.nombre)
        val texto = r.getString(R.string.notif_limite_texto, Dinero.formatear(u.gastado), Dinero.formatear(u.limite))
        publicar(ID_LIMITES + u.categoria.id.toInt(), base(CANAL_GASTOS).setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentTitle(titulo).setContentText(texto).setContentIntent(abrir(null, ID_LIMITES + u.categoria.id.toInt())))
    }

    fun avisarPresupuesto(gastado: Long, tope: Long, pasado: Boolean) {
        val titulo = r.getString(if (pasado) R.string.notif_presupuesto_pasado else R.string.notif_presupuesto_80)
        val texto = r.getString(R.string.notif_limite_texto, Dinero.formatear(gastado), Dinero.formatear(tope))
        publicar(ID_LIMITES - 1, base(CANAL_GASTOS).setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentTitle(titulo).setContentText(texto).setContentIntent(abrir(null, ID_LIMITES - 1)))
    }

    // 1.17: Quiero comprar
    fun textoBaja(nombre: String, baja: Long, ahora: Long) = r.getString(R.string.notif_deseo_baja, Dinero.formatear(baja, false), nombre, Dinero.formatear(ahora, false))
    fun textoMsi(nombre: String, msi: Int) = r.getString(R.string.notif_deseo_msi, nombre, msi)
    fun textoAlcanza(nombre: String, meses: Int) =
        if (meses <= 1) r.getString(R.string.notif_deseo_alcanza_contado, nombre) else r.getString(R.string.notif_deseo_alcanza_msi, nombre, meses)

    fun avisarTemporada(t: com.tuusuario.cuentasclaras.dominio.Temporadas.Temporada, cuantos: Int) {
        val nombre = r.getString(if (t.nombre == com.tuusuario.cuentasclaras.dominio.Temporadas.Nombre.BUEN_FIN) R.string.buen_fin else R.string.hot_sale)
        val fecha = com.tuusuario.cuentasclaras.ui.componentes.Formato.fechaLarga(r, t.inicio)
        avisarDeseo(0, r.getString(R.string.notif_temporada, nombre, fecha, cuantos), r.getString(R.string.notif_temporada_texto))
    }

    fun avisarDeseo(id: Long, titulo: String, texto: String? = null) {
        val codigo = ID_DESEOS + (id % 10_000_000).toInt()
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(MainActivity.EXTRA_DESEOS, true)
        val abrir = PendingIntent.getActivity(ctx, codigo, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        publicar(codigo, base(CANAL_GASTOS).setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentTitle(titulo).setContentText(texto ?: r.getString(R.string.notif_deseo_texto)).setContentIntent(abrir))
    }

    /** 1.7: abre la página de la release en el navegador; ahí se baja el APK y se instala encima. */
    fun avisarActualizacion(v: com.tuusuario.cuentasclaras.actualizaciones.VersionNueva) {
        // 1.8: con APK se abre la app (Inicio tiene "Actualizar"); sin APK, la página de la release
        val abrirPagina = if (v.apk != null) abrir(null, ID_ACTUALIZACION) else PendingIntent.getActivity(ctx, ID_ACTUALIZACION,
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(v.enlace)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = base(CANAL_ACTUALIZACIONES).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentTitle(r.getString(R.string.notif_actualizacion_titulo, v.version))
            .setContentText(r.getString(R.string.notif_actualizacion_texto)).setContentIntent(abrirPagina)
        publicar(ID_ACTUALIZACION, b)
    }

    /** 1.8.2: Android no dejó instalar desde la app; se ofrece la página de la versión. */
    fun actualizacionFallida(bloqueada: Boolean) {
        val pagina = "https://github.com/${com.tuusuario.cuentasclaras.actualizaciones.Actualizaciones.REPO}/releases/latest"
        val abrirPagina = PendingIntent.getActivity(ctx, ID_ACTUALIZACION + 1, Intent(Intent.ACTION_VIEW, android.net.Uri.parse(pagina)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = base(CANAL_ACTUALIZACIONES).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentTitle(r.getString(R.string.notif_actualizacion_fallo))
            .setContentText(r.getString(if (bloqueada) R.string.notif_actualizacion_bloqueada else R.string.notif_actualizacion_fallo_texto))
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.getString(if (bloqueada) R.string.notif_actualizacion_bloqueada else R.string.notif_actualizacion_fallo_texto)))
            .setContentIntent(abrirPagina)
        publicar(ID_ACTUALIZACION + 1, b)
    }

    // Ids de suscripciones (día × 2) y de meses (desde 1,000,000) no se cruzan; el +1 queda libre para "Ver detalle"

    companion object {
        const val ID_TARJETAS = 1_500_000_000
        const val CANAL_COBROS = "cobros"
        const val CANAL_RESUMEN = "resumen"
        const val CANAL_GASTOS = "gastos"
        const val ID_SEMANA = 7
        const val ID_ACTUALIZACION = 8
        const val ID_CIERRE = 9
        const val ID_PRESTAMO = 1_800_000_000
        const val ID_GARANTIA = 1_900_000_000
        const val ID_RETO = 2_000_000_000
        const val ID_RARO = 1_400_000_000
        const val ID_RESPALDO = 1_399_999_999
        const val ID_AUMENTO = 1_700_000_000
        const val ID_LIMITES = 1_600_000_000
        const val ID_DESEOS = 1_700_000_000
        const val CANAL_ACTUALIZACIONES = "actualizaciones"
    }
}
