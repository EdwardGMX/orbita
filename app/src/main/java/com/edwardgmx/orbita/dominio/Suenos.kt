package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Evento
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Una noche, en minutos desde las 0:00 del día en que empieza. Dormirse a las 12:30 am es 1470. */
@Serializable
data class Noche(val inicio: Int, val fin: Int) {
    val duracion: Int get() = fin - inicio

    fun mover(minutos: Int) = Noche(inicio + minutos, fin + minutos)

    companion object {
        /** A partir de dos horas del reloj. Lo que empieza antes del mediodía es de la noche anterior. */
        fun de(inicio: Int, fin: Int): Noche {
            val a = Math.floorMod(inicio, MINUTOS_DIA).let { if (it < Suenos.MEDIODIA) it + MINUTOS_DIA else it }
            var b = Math.floorMod(fin, MINUTOS_DIA)
            while (b <= a) b += MINUTOS_DIA
            return Noche(a, b)
        }
    }
}

/** Las noches que tocan a un día, contadas desde sus 0:00: la que termina en la mañana, la que empieza y la siguiente. */
data class Sueno(
    val anterior: Noche? = Noche(-60, 7 * 60),
    val esta: Noche? = Noche(23 * 60, 31 * 60),
    val siguiente: Noche? = Noche(47 * 60, 55 * 60),
) {
    val noches: List<Noche> get() = listOfNotNull(anterior, esta, siguiente)

    /** A qué hora empezó el día, si ya pasó. */
    fun despertar(ahora: Int): Int? = anterior?.fin?.takeIf { it in 1 until ahora }

    /** Cuándo toca dormir después de un momento. */
    fun proximo(ahora: Int): Int? = noches.firstOrNull { it.inicio > ahora }?.inicio

    /** Igual que [proximo], pero sin contar la noche de mañana. */
    fun hoy(ahora: Int): Noche? = listOfNotNull(anterior, esta).firstOrNull { it.inicio > ahora }

    companion object {
        val NADA = Sueno(null, null, null)
    }
}

object Suenos {
    const val MEDIODIA = 12 * 60
    private val PALABRAS = setOf("dormir", "sueño", "sueno", "sleep", "mimir")

    /** Un evento de al menos dos horas cuyo título habla de dormir. */
    fun esDormir(e: Evento): Boolean =
        !e.todoElDia && e.fin - e.inicio in 2 * 3_600_000L..16 * 3_600_000L &&
            e.titulo.lowercase().split(Regex("[^\\p{L}]+")).any { it in PALABRAS }

    fun de(noche: (Int) -> Noche, dia: Long, eventos: List<Evento>, zona: ZoneId = ZoneId.systemDefault()): Sueno {
        val cero = LocalDate.ofEpochDay(dia).atStartOfDay()
        fun minuto(ms: Long) = ChronoUnit.MINUTES.between(cero, LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zona)).toInt()
        val deCalendario = eventos.filter { it.dormir }.map { Noche(minuto(it.inicio), minuto(it.fin)) }

        fun buscar(corrido: Int): Noche {
            val desde = corrido * MINUTOS_DIA + MEDIODIA
            return deCalendario.filter { it.inicio in desde until desde + MINUTOS_DIA }.maxByOrNull { it.duracion }
                ?: noche(Fechas.diaSemana(dia + corrido)).mover(corrido * MINUTOS_DIA)
        }
        return Sueno(buscar(-1), buscar(0), buscar(1))
    }
}
