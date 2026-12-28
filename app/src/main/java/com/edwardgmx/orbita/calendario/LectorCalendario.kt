package com.edwardgmx.orbita.calendario

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import androidx.core.content.ContextCompat
import com.edwardgmx.orbita.datos.CalendarioTelefono
import com.edwardgmx.orbita.datos.Evento
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDate
import java.time.ZoneId

/** Lee el calendario del teléfono. Solo lectura: esta clase no tiene forma de crear ni cambiar eventos. */
class LectorCalendario(private val ctx: Context) {

    fun permitido(): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendarios(): List<CalendarioTelefono> {
        if (!permitido()) return emptyList()
        val columnas = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
        )
        return runCatching {
            ctx.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, columnas, null, null, null)?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(CalendarioTelefono(c.getLong(0), c.getString(1).orEmpty().ifBlank { "Calendario" }, c.getString(2).orEmpty(), c.getInt(3)))
                    }
                }
            }
        }.getOrNull().orEmpty().sortedBy { it.nombre.lowercase() }
    }

    /** Eventos entre dos días, incluidos ambos. */
    fun eventos(desde: Long, hasta: Long, ocultos: Set<Long>): List<Evento> {
        if (!permitido()) return emptyList()
        val zona = ZoneId.systemDefault()
        // Un día extra de cada lado, porque los eventos de todo el día se guardan en hora universal.
        val a = LocalDate.ofEpochDay(desde - 1).atStartOfDay(zona).toInstant().toEpochMilli()
        val b = LocalDate.ofEpochDay(hasta + 2).atStartOfDay(zona).toInstant().toEpochMilli()
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, a)
            ContentUris.appendId(it, b)
        }.build()
        val columnas = arrayOf(
            Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY,
            Instances.DISPLAY_COLOR, Instances.CALENDAR_ID, Instances.EVENT_LOCATION,
            Instances.SELF_ATTENDEE_STATUS, Instances.STATUS,
        )
        return runCatching {
            ctx.contentResolver.query(uri, columnas, null, null, "${Instances.BEGIN} ASC")?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val calendario = c.getLong(6)
                        val rechazado = c.getInt(8) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                        val cancelado = !c.isNull(9) && c.getInt(9) == Instances.STATUS_CANCELED
                        if (calendario in ocultos || rechazado || cancelado) continue
                        add(
                            Evento(
                                id = c.getLong(0), titulo = c.getString(1).orEmpty().trim(), inicio = c.getLong(2), fin = c.getLong(3),
                                todoElDia = c.getInt(4) == 1, color = c.getInt(5), calendario = calendario, lugar = c.getString(7).orEmpty(),
                            ),
                        )
                    }
                }
            }
        }.getOrNull().orEmpty()
    }

    /** Avisa cada vez que el calendario del teléfono cambia o se sincroniza. */
    val cambios: Flow<Unit> = callbackFlow {
        trySend(Unit)
        val observador = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registrado = permitido() && runCatching {
            ctx.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observador)
        }.isSuccess
        awaitClose { if (registrado) ctx.contentResolver.unregisterContentObserver(observador) }
    }
}
