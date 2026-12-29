package com.edwardgmx.orbita.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.edwardgmx.orbita.OrbitaApp
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.hoy
import com.edwardgmx.orbita.datos.minutoActual
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.dominio.DiaHabito
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.tema.Orbita
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Ahora(val dia: Long, val minuto: Int, val formato24: Boolean = false)

/** Todo lo guardado, disponible en cualquier pantalla. */
val LocalDatos = compositionLocalOf { Datos() }

/** Día y minuto actuales. Un solo reloj para toda la app. */
val LocalAhora = compositionLocalOf { Ahora(0, 0) }

@Composable
fun recordarAhora(): State<Ahora> {
    val dueno = LocalLifecycleOwner.current
    val ctx = LocalContext.current
    fun leer(): Ahora {
        Fechas.formato24 = DateFormat.is24HourFormat(ctx)
        return Ahora(hoy(), minutoActual(), Fechas.formato24)
    }
    return produceState(remember { leer() }, dueno) {
        dueno.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = leer()
                delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
            }
        }
    }
}

/** Eventos del calendario del teléfono entre dos días. Se actualizan solos si cambian. */
@Composable
fun recordarEventos(desde: Long, hasta: Long): List<Evento> {
    val app = LocalContext.current.orbita
    val aj = Orbita.ajustes
    val dueno = LocalLifecycleOwner.current
    val clave = remember(desde, hasta, aj.calendariosOcultos) { Triple(desde, hasta, aj.calendariosOcultos) }
    val eventos by produceState(if (aj.calendario) app.eventosRecientes[clave].orEmpty() else emptyList(), clave, aj.calendario, dueno) {
        if (!aj.calendario) {
            value = emptyList()
            return@produceState
        }
        dueno.repeatOnLifecycle(Lifecycle.State.STARTED) {
            app.calendario.cambios.collectLatest {
                val nuevos = withContext(Dispatchers.IO) { app.calendario.eventos(desde, hasta, aj.calendariosOcultos) }
                app.eventosRecientes[clave] = nuevos
                value = nuevos
                delay(400)
            }
        }
    }
    return remember(eventos, aj.suenoActivo, aj.suenoCalendario) { aj.conSueno(eventos) }
}

/** Ejecuta algo que guarda datos sin detenerlo si la pantalla se cierra. Vibra apenas, si está activado. */
@Composable
fun recordarAccion(): (vibrar: Boolean, bloque: suspend OrbitaApp.() -> Unit) -> Unit {
    val app = LocalContext.current.orbita
    val tacto = LocalHapticFeedback.current
    val permitido = Orbita.ajustes.vibrar
    return remember(app, tacto, permitido) {
        { vibrar, bloque ->
            if (vibrar && permitido) tacto.performHapticFeedback(HapticFeedbackType.LongPress)
            app.ambito.launch { app.bloque() }
        }
    }
}

object Frases {
    /** Lo que dice la tarjeta de un hábito debajo del nombre. */
    fun estado(e: DiaHabito): String {
        val h = e.habito
        if (e.omitido) return "Omitido por hoy"
        if (e.varios) {
            // Hizo todos los horarios pero no llegó a la cantidad: importa cuánto le falta.
            if (e.siguiente == null && !e.cumplido && e.medible && e.meta > 0) return Unidades.avance(redondo(e.valor), e.meta, h.unidad)
            val sigue = Reglas.proximo(e, if (e.dia == hoy()) minutoActual() else null)
            val van = "${e.hechos} de ${e.tramos.size}"
            return if (e.siguiente == null) (if (e.cumplido) "$van, listo" else van) else if (sigue == null) van else "$van, sigue ${Fechas.hora(sigue.inicio)}"
        }
        if (h.tipo == TipoHabito.MEDIBLE) return Unidades.avance(redondo(e.valor), e.meta, h.unidad)
        if (e.cumplido) return if (h.tipo == TipoHabito.DEJAR) "Lo evitaste" else "Hecho"
        return when (h.modo) {
            ModoHorario.EXACTA -> e.tramos.firstOrNull()?.let { Fechas.hora(it.inicio) } ?: "Sin marcar"
            ModoHorario.PARTE -> parte(h.parteInicio, h.parteFin)
            else -> "Sin marcar"
        }
    }

    private fun redondo(v: Double) = Math.round(v * 100) / 100.0

    /** En la mañana, En la tarde, En la noche o el rango de horas. */
    fun parte(inicio: Int, fin: Int): String = PARTES.firstOrNull { it.inicio == inicio && it.fin == fin }?.frase ?: Fechas.rango(inicio, fin)

    fun parteCorta(inicio: Int, fin: Int): String = PARTES.firstOrNull { it.inicio == inicio && it.fin == fin }?.nombre ?: Fechas.hora(inicio)

    data class Parte(val nombre: String, val frase: String, val inicio: Int, val fin: Int)

    val PARTES = listOf(
        Parte("Mañana", "En la mañana", 6 * 60, 12 * 60),
        Parte("Tarde", "En la tarde", 12 * 60, 20 * 60),
        Parte("Noche", "En la noche", 20 * 60, 23 * 60),
    )

    /** 5 km, 4 días por semana */
    fun resumen(h: Habito, horarios: List<Horario> = emptyList()): String {
        val que = when (h.tipo) {
            TipoHabito.MEDIBLE -> if (h.meta <= 0) "Cualquier cantidad" else if (Reglas.metaPorHorario(h, horarios) != null) "${Fechas.duracion(horarios.sumOf { it.duracion })} a la semana" else Unidades.cantidad(h.meta, h.unidad)
            TipoHabito.SI_NO -> "Sí o no"
            TipoHabito.DEJAR -> "Evitarlo"
        }
        return "$que, ${dias(h)}"
    }

    fun dias(h: Habito): String {
        if (h.frecuencia == Frecuencia.VECES_SEMANA) return if (h.vecesSemana == 1) "1 vez por semana" else "${h.vecesSemana} veces por semana"
        val n = Integer.bitCount(h.dias)
        return when {
            h.dias == Habito.TODOS_LOS_DIAS -> "todos los días"
            h.dias == 0b0011111 -> "de lunes a viernes"
            h.dias == 0b1100000 -> "fines de semana"
            n == 1 -> "los ${Fechas.nombreDia(Integer.numberOfTrailingZeros(h.dias))}".let { if (it.endsWith("s")) it else it + "s" }
            else -> "$n días por semana"
        }
    }

    /** 7:00 am, 30 min o el resumen de varios horarios. */
    fun cuando(h: Habito, horarios: List<Horario>): String = when (h.modo) {
        ModoHorario.LIBRE -> "A cualquier hora"
        ModoHorario.PARTE -> parte(h.parteInicio, h.parteFin)
        ModoHorario.CADA -> "Cada ${Fechas.duracion(h.cadaMin)}, de ${Fechas.hora(h.cadaDesde)} a ${Fechas.hora(h.cadaHasta)}"
        ModoHorario.EXACTA -> if (Reglas.porDia(horarios)) porDias(horarios) else {
            val l = horarios.sortedBy { it.inicio }
            when (l.size) {
                0 -> "Sin hora"
                1 -> Fechas.hora(l[0].inicio) + if (l[0].duracion > 0) ", ${Fechas.duracion(l[0].duracion)}" else ""
                else -> "${l.size} horarios: ${l.joinToString(", ") { Fechas.hora(it.inicio) }}"
            }
        }
    }

    /** Lun 10:00 am, mar 7:00 pm y 2 días más. */
    private fun porDias(horarios: List<Horario>): String {
        val dias = horarios.groupBy { it.dia }.toSortedMap().map { (dia, l) -> "${Fechas.nombreDia(dia).take(3)} ${Fechas.hora(l.minOf { it.inicio })}" }
        val resto = dias.size - 2
        return (dias.take(if (resto > 0) 2 else 3).joinToString(", ") + if (resto > 0) " y $resto ${if (resto == 1) "día" else "días"} más" else "").mayuscula()
    }

    /** En 1 h 26 min, o el día si no es hoy. */
    fun falta(e: Elemento, ahora: Int): String = when {
        e.inicio > ahora -> "en ${Fechas.duracion(e.inicio - ahora)}"
        e.fin > ahora -> Fechas.conVerbo("queda", e.fin - ahora)
        else -> "hace ${Fechas.duracion(ahora - maxOf(e.fin, e.inicio))}"
    }

    fun horario(e: Elemento): String {
        val manana = if (e.inicio >= MINUTOS_DIA) "Mañana, " else ""
        return manana + if (e.duracion > 0) Fechas.rango(e.inicio, e.fin) else Fechas.hora(e.inicio)
    }

    fun saludo(minuto: Int): String = when (minuto / 60) {
        in 5..11 -> "Buenos días"
        in 12..18 -> "Buenas tardes"
        else -> "Buenas noches"
    }
}
