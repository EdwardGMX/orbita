package com.edwardgmx.orbita.tiempo

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.edwardgmx.orbita.avisos.AlarmaReceiver
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.avisos.ponerExacta
import com.edwardgmx.orbita.datos.AlmacenAjustes
import com.edwardgmx.orbita.datos.JSON
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.Repositorio
import com.edwardgmx.orbita.datos.hoy
import com.edwardgmx.orbita.datos.minutoActual
import com.edwardgmx.orbita.dominio.Medidos
import com.edwardgmx.orbita.dominio.Reglas
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.time.Instant
import java.time.ZoneId

/** Guarda horas de inicio y no segundos contados, por eso sigue bien aunque el teléfono cierre la app. */
@Serializable
data class EstadoTiempo(
    val activo: Boolean = false,
    val habitoId: Long = 0,
    val tramo: Int = Registro.SIN_TRAMO,
    val empezo: Long = 0,
    val acumulado: Long = 0,
    /** Momento en que se reanudó, o 0 si está en pausa. */
    val desde: Long = 0,
    /** Duración de la cuenta regresiva en milisegundos, o 0 si es cronómetro. */
    val total: Long = 0,
    /** Las pausas que ya terminaron, como se guardan en el registro. */
    val pausas: String = "",
    /** Cuándo empezó la pausa en la que está, o 0. */
    val pausa: Long = 0,
) {
    val corriendo: Boolean get() = activo && desde > 0
    val regresiva: Boolean get() = total > 0

    fun transcurrido(ahora: Long = System.currentTimeMillis()): Long {
        val t = acumulado + if (desde > 0) (ahora - desde).coerceAtLeast(0) else 0
        return if (regresiva) t.coerceAtMost(total) else t
    }

    /** Lo que se guardaría si terminara ahora, para verlo mientras tanto en la agenda. */
    fun registro(ahora: Long = System.currentTimeMillis()): Registro? {
        if (!activo || habitoId == 0L) return null
        val dia = Instant.ofEpochMilli(empezo).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        return Registro(Medidos.EN_VIVO, habitoId, dia, 0.0, tramo, momento = ahora, segundos = Math.round(transcurrido(ahora) / 1000.0), inicio = empezo, pausas = pausas)
    }

    /** Las pausas con la que termina en [ahora]. Las de menos de un minuto no se notan. */
    fun conPausa(ahora: Long = System.currentTimeMillis()): String {
        if (pausa <= 0 || ahora - pausa < 60_000) return pausas
        return Medidos.texto(Medidos.pausas(pausas) + listOf((pausa - empezo) / 1000..(ahora - empezo) / 1000))
    }

    fun restante(ahora: Long = System.currentTimeMillis()): Long = (total - transcurrido(ahora)).coerceAtLeast(0)
}

class Cronometro(private val ctx: Context, private val repo: Repositorio, private val ajustes: AlmacenAjustes) {
    private val prefs = ctx.getSharedPreferences("tiempo", Context.MODE_PRIVATE)
    private val turno = Mutex()
    private val _estado = MutableStateFlow(leer())
    val estado: StateFlow<EstadoTiempo> = _estado.asStateFlow()

    private fun leer(): EstadoTiempo = prefs.getString("estado", null)
        ?.let { runCatching { JSON.decodeFromString<EstadoTiempo>(it) }.getOrNull() } ?: EstadoTiempo()

    private suspend fun poner(e: EstadoTiempo) {
        _estado.value = e
        prefs.edit().putString("estado", JSON.encodeToString(e)).commit()
        refrescar()
    }

    /** Vuelve a poner la notificación y la alarma del final. Se usa al cambiar y al reiniciar el teléfono. */
    suspend fun refrescar() {
        val e = _estado.value
        val alarma = PendingIntent.getBroadcast(
            ctx, 2, Intent(ctx, AlarmaReceiver::class.java).setAction(AlarmaReceiver.FIN_REGRESIVA),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (e.corriendo && e.regresiva) am.ponerExacta(System.currentTimeMillis() + e.restante(), alarma) else am.cancel(alarma)
        if (e.activo) Notificaciones.tiempo(ctx, e, repo.foto().habito(e.habitoId)) else Notificaciones.quitarTiempo(ctx)
    }

    /** Si ya había un tiempo en marcha, lo guarda antes de empezar el nuevo. */
    suspend fun iniciar(habitoId: Long, tramo: Int = Registro.SIN_TRAMO, totalMs: Long = 0) = turno.withLock {
        guardarActual()
        val d = repo.foto()
        val h = d.habito(habitoId) ?: return@withLock
        val elegido = if (tramo != Registro.SIN_TRAMO) tramo else Reglas.tramoCercano(Reglas.evaluar(d, h, hoy()), minutoActual())
        val ahora = System.currentTimeMillis()
        poner(EstadoTiempo(activo = true, habitoId = habitoId, tramo = elegido, empezo = ahora, desde = ahora, total = totalMs))
    }

    suspend fun pausar() = turno.withLock {
        val e = _estado.value
        if (e.corriendo) System.currentTimeMillis().let { poner(e.copy(acumulado = e.transcurrido(it), desde = 0, pausa = it)) }
    }

    suspend fun continuar() = turno.withLock {
        val e = _estado.value
        if (e.activo && !e.corriendo) System.currentTimeMillis().let { poner(e.copy(desde = it, pausas = e.conPausa(it), pausa = 0)) }
    }

    suspend fun cancelar() = turno.withLock { if (_estado.value.activo) poner(EstadoTiempo()) }

    /** Guarda lo que llevaba y regresa los segundos guardados. */
    suspend fun terminar(): Long = turno.withLock {
        val s = guardarActual()
        if (_estado.value.activo) poner(EstadoTiempo())
        s
    }

    /** La llama la alarma y también la pantalla. Solo actúa una vez. */
    suspend fun alLlegarACero() = turno.withLock {
        val e = _estado.value
        if (!e.corriendo || !e.regresiva || e.restante() > 500) return@withLock
        val h = repo.foto().habito(e.habitoId)
        guardarActual()
        poner(EstadoTiempo())
        if (h != null) Notificaciones.finRegresiva(ctx, h, e.total / 1000, ajustes.valor.sonarAlTerminar)
    }

    private suspend fun guardarActual(): Long {
        val e = _estado.value
        if (!e.activo) return 0
        val segundos = Math.round(e.transcurrido() / 1000.0)
        val h = repo.foto().habito(e.habitoId)
        // Menos de cinco segundos es un toque por error.
        if (h == null || segundos < 5) return 0
        val dia = Instant.ofEpochMilli(e.empezo).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        repo.guardarTiempo(h, dia, e.empezo, segundos, e.tramo, e.pausas)
        return segundos
    }
}
