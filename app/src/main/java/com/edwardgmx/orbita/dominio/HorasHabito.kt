package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.TipoHabito

/**
 * Las horas exactas de un hábito mientras se editan. Guarda por separado las iguales y las de cada día,
 * para poder ir y venir entre pestañas sin perder nada. Un día que no tiene las suyas usa las iguales.
 */
data class HorasHabito(
    val iguales: List<Horario> = emptyList(),
    val porDia: Map<Int, List<Horario>> = emptyMap(),
    val distintas: Boolean = false,
) {
    fun delDia(dia: Int): List<Horario> = porDia[dia] ?: iguales

    /** Lo que se guarda, en orden. En [dias] cada bit es un día de la semana que sí toca. */
    fun lista(dias: Int): List<Horario> = (
        if (!distintas) iguales
        else enDias(dias).flatMap { i -> delDia(i).map { if (it.dia == i) it else it.copy(id = 0, dia = i) } }
        ).sortedBy { it.inicio }

    /** Cuántas veces al día, en el día que más tiene. */
    fun veces(dias: Int): Int = if (distintas) enDias(dias).maxOfOrNull { delDia(it).size } ?: 0 else iguales.size

    /** Cambia las horas de un día, o las iguales si [dia] es null. */
    fun poner(dia: Int?, l: List<Horario>): HorasHabito = if (dia == null) copy(iguales = l) else copy(porDia = porDia + (dia to l))

    /** Usa las horas de un día en toda la semana. */
    fun copiarATodos(dia: Int): HorasHabito = delDia(dia).let { l -> copy(porDia = (0..6).associateWith { l }) }

    companion object {
        /** La hora con la que empieza un hábito que todavía no tiene ninguna. */
        val PRIMERA = Horario(inicio = 7 * 60, duracion = 30)
        const val MAXIMO = 12

        fun de(l: List<Horario>): HorasHabito {
            if (!Reglas.porDia(l)) return HorasHabito(l)
            val dias = l.groupBy { it.dia }.toSortedMap()
            return HorasHabito(dias.values.first().map { it.copy(id = 0, dia = Horario.CADA_DIA) }, dias, distintas = true)
        }

        private fun enDias(dias: Int) = (0..6).filter { (dias shr it) and 1 == 1 }

        /** Una hora más, separada de las que ya hay: tres horas después de la última, o antes de la primera si ya es tarde. */
        fun otra(l: List<Horario>): Horario {
            val ultima = l.maxByOrNull { it.inicio } ?: return PRIMERA
            val primera = l.minOf { it.inicio }
            val fin = ultima.inicio + ultima.duracion
            val inicio = when {
                fin + 180 <= 22 * 60 -> fin + 180
                primera - 180 >= 6 * 60 -> primera - 180
                else -> (fin + 60).coerceAtMost(MINUTOS_DIA - 30)
            }
            return Horario(inicio = inicio, duracion = ultima.duracion)
        }

        /** Con cantidades conviene contar la meta total; con marcas, dejar una de margen si son varias. */
        fun regla(h: Habito, veces: Int): ReglaDia = when {
            h.tipo == TipoHabito.MEDIBLE && h.meta > 0 -> ReglaDia.META
            veces >= 3 -> ReglaDia.AL_MENOS
            else -> ReglaDia.TODOS
        }
    }
}

/** Una duración escrita en horas y minutos. */
object Duraciones {
    const val MEDIO_DIA = 12 * 60

    /** Suma las dos partes. Lo vacío cuenta como cero, y se vale escribir 1.5 horas o 90 minutos. null si algo no es un número. */
    fun leer(horas: String, minutos: String): Int? {
        val h = if (horas.isBlank()) 0.0 else Unidades.leer(horas) ?: return null
        val m = if (minutos.isBlank()) 0.0 else Unidades.leer(minutos) ?: return null
        return Math.round((h * 60 + m).coerceAtMost(100_000.0)).toInt()
    }
}
