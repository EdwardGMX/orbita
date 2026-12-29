package com.edwardgmx.orbita.avisos

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.edwardgmx.orbita.OrbitaApp
import com.edwardgmx.orbita.datos.JSON
import com.edwardgmx.orbita.dominio.Aviso
import com.edwardgmx.orbita.dominio.Avisos
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.widgets.Widgets
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Alarma a la hora exacta si el teléfono lo permite; si no, lo más cerca posible. */
fun AlarmManager.ponerExacta(cuando: Long, pi: PendingIntent, despertar: Boolean = true) {
    val tipo = if (despertar) AlarmManager.RTC_WAKEUP else AlarmManager.RTC
    val exacta = Build.VERSION.SDK_INT < 31 || canScheduleExactAlarms()
    runCatching {
        when {
            exacta && despertar -> setExactAndAllowWhileIdle(tipo, cuando, pi)
            exacta -> setExact(tipo, cuando, pi)
            despertar -> setAndAllowWhileIdle(tipo, cuando, pi)
            else -> set(tipo, cuando, pi)
        }
    }.onFailure { set(tipo, cuando, pi) }
}

@Serializable
private data class Pospuesto(val esTarea: Boolean, val refId: Long, val tramo: Int, val dia: Long, val cuando: Long)

/** Mantiene una sola alarma: la del siguiente recordatorio. Al sonar, avisa y programa el que sigue. */
class Programador(private val app: OrbitaApp) {
    private val prefs = app.getSharedPreferences("avisos", Context.MODE_PRIVATE)
    private val turno = Mutex()

    private var pospuestos: List<Pospuesto>
        get() = prefs.getString("pospuestos", null)?.let { runCatching { JSON.decodeFromString<List<Pospuesto>>(it) }.getOrNull() }.orEmpty()
        set(v) = prefs.edit().putString("pospuestos", JSON.encodeToString(v)).apply()

    suspend fun posponer(esTarea: Boolean, refId: Long, tramo: Int, dia: Long) = turno.withLock {
        val cuando = System.currentTimeMillis() + app.ajustes.valor.posponer * 60_000L
        pospuestos = pospuestos.filterNot { it.esTarea == esTarea && it.refId == refId && it.tramo == tramo } +
            Pospuesto(esTarea, refId, tramo, dia, cuando)
    }

    /** Muestra lo que venció desde la última vez y deja lista la alarma siguiente. */
    suspend fun procesar() = turno.withLock {
        val zona = ZoneId.systemDefault()
        val ahora = System.currentTimeMillis()
        val ajustes = app.ajustes.valor
        Fechas.formato24 = android.text.format.DateFormat.is24HourFormat(app)
        val datos = app.repo.foto()
        // Lo que venció con el teléfono apagado hace más de una hora ya no se avisa.
        val ultimo = prefs.getLong("ultimo", ahora).coerceIn(ahora - 60 * 60_000L, ahora)
        val fechaAhora = fecha(ahora, zona)

        val candidatos = if (ajustes.avisos) Avisos.proximos(datos, fecha(ultimo, zona), inicioSemana = ajustes.inicioSemana) else emptyList()
        candidatos.filter { it.cuando <= fechaAhora }.forEach { mostrar(it, ajustes.posponer) }
        Notificaciones.limpiar(app, datos, fechaAhora.toLocalDate().toEpochDay())

        val (listos, faltan) = pospuestos.partition { it.cuando <= ahora }
        if (ajustes.avisos) listos.forEach { p ->
            // Si mientras tanto ya se hizo, no hace falta insistir.
            val titulo = if (p.esTarea) datos.tareas.firstOrNull { it.id == p.refId && !it.hecha }?.titulo else datos.habito(p.refId)?.takeIf { h ->
                val e = Reglas.evaluar(datos, h, p.dia)
                !e.cumplido && !e.omitido && e.tramos.none { it.indice == p.tramo && !it.pendiente }
            }?.nombre
            if (titulo != null) mostrar(Aviso("", fechaAhora, p.esTarea, p.refId, p.tramo, p.dia, titulo, "Lo pospusiste, ya es hora"), ajustes.posponer)
        }
        if (listos.isNotEmpty()) pospuestos = faltan
        prefs.edit().putLong("ultimo", ahora).apply()

        val siguiente = listOfNotNull(
            candidatos.firstOrNull { it.cuando > fechaAhora }?.cuando?.atZone(zona)?.toInstant()?.toEpochMilli(),
            faltan.minOfOrNull { it.cuando },
        ).minOrNull()
        val am = app.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            app, 1, Intent(app, AlarmaReceiver::class.java).setAction(AlarmaReceiver.AVISO),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (siguiente != null) am.ponerExacta(siguiente, pi) else am.cancel(pi)
    }

    private suspend fun mostrar(a: Aviso, posponer: Int) =
        Notificaciones.aviso(app, a, if (a.esTarea || a.esFijo) null else app.repo.foto().habito(a.refId), posponer)

    private fun fecha(ms: Long, zona: ZoneId): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zona)
}

class AlarmaReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val app = ctx.orbita
        val espera = goAsync()
        app.ambito.launch {
            try {
                when (intent.action) {
                    AVISO -> app.programador.procesar()
                    FIN_REGRESIVA -> {
                        app.cronometro.alLlegarACero()
                        Widgets.actualizar(app)
                    }
                    MINUTO -> Widgets.alPasarElMinuto(app)
                    else -> {
                        // Reinicio, cambio de hora o actualización de la app: se vuelve a programar todo.
                        app.cronometro.refrescar()
                        app.programador.procesar()
                        Widgets.actualizar(app)
                    }
                }
            } finally {
                espera.finish()
            }
        }
    }

    companion object {
        const val AVISO = "com.edwardgmx.orbita.AVISO"
        const val FIN_REGRESIVA = "com.edwardgmx.orbita.FIN_REGRESIVA"
        const val MINUTO = "com.edwardgmx.orbita.MINUTO"
    }
}
