package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Fijo
import com.edwardgmx.orbita.datos.HoraFija

/** Un rato en la semana, para dibujarla completa. [dia] es 0 el lunes. */
data class RatoSemana(val fijo: Fijo, val dia: Int, val inicio: Int, val fin: Int)

/** La clase o el trabajo que está pasando, o el que sigue. Los minutos se cuentan desde las 0:00 de hoy. */
data class ProximoFijo(val fijo: Fijo, val inicio: Int, val fin: Int) {
    val duracion: Int get() = fin - inicio

    /** Cuántos días faltan. */
    val enDias: Int get() = Math.floorDiv(inicio, MINUTOS_DIA)

    fun enCurso(ahora: Int): Boolean = inicio <= ahora && ahora < fin
}

/** Reglas de los horarios que se repiten cada semana: clases, trabajo y lo que se parezca. */
object Fijos {
    fun saltados(f: Fijo): List<Long> = if (f.saltados.isBlank()) emptyList() else f.saltados.split(',').mapNotNull { it.toLongOrNull() }

    fun saltado(f: Fijo, dia: Long): Boolean = f.saltados.isNotBlank() && dia in saltados(f)

    fun terminado(f: Fijo, dia: Long): Boolean = f.hasta != null && dia > f.hasta

    /** Las horas que empiezan ese día. Vacío si está en pausa o ya terminó. */
    fun delDia(datos: Datos, f: Fijo, dia: Long): List<HoraFija> =
        if (f.pausado || terminado(f, dia)) emptyList() else Fechas.diaSemana(dia).let { i -> datos.horasDe(f.id).filter { it.dia == i } }

    /** Toda la semana de los que siguen vigentes. Lo que cruza la medianoche se parte en dos días. */
    fun semana(datos: Datos, hoy: Long): List<RatoSemana> = datos.fijos.filterNot { terminado(it, hoy) }.flatMap { f ->
        datos.horasDe(f.id).flatMap { x ->
            val primero = RatoSemana(f, x.dia, x.inicio, minOf(x.fin, MINUTOS_DIA))
            if (x.fin <= MINUTOS_DIA) listOf(primero) else listOf(primero, RatoSemana(f, (x.dia + 1) % 7, 0, x.fin - MINUTOS_DIA))
        }
    }.sortedWith(compareBy({ it.dia }, { it.inicio }))

    /** Qué días se dibujan: el fin de semana solo si tiene algo, o si es hoy. */
    fun diasDeSemana(ratos: List<RatoSemana>, hoy: Long, inicioSemana: Int = 0): List<Long> {
        val primero = Reglas.inicioDeSemana(hoy, inicioSemana)
        return (primero..primero + 6).filter { x -> Fechas.diaSemana(x).let { i -> i < 5 || x == hoy || ratos.any { it.dia == i } } }
    }

    /** Lo que está pasando ahora, y si no hay nada, lo primero de los días que siguen. */
    fun proximo(datos: Datos, hoy: Long, ahora: Int, dias: Int = 14): ProximoFijo? {
        val todos = (-1..dias).flatMap { n ->
            datos.fijos.filterNot { saltado(it, hoy + n) }.flatMap { f -> delDia(datos, f, hoy + n).map { ProximoFijo(f, it.inicio + n * MINUTOS_DIA, it.fin + n * MINUTOS_DIA) } }
        }
        return todos.filter { it.enCurso(ahora) }.maxByOrNull { it.inicio } ?: todos.filter { it.inicio > ahora }.minWithOrNull(compareBy({ it.inicio }, { it.fin }))
    }

    /** Si todos los días que toca tienen las mismas horas. */
    fun iguales(horas: List<HoraFija>): Boolean =
        horas.groupBy { it.dia }.values.map { l -> l.map { it.inicio to it.duracion }.sortedBy { it.first } }.distinct().size <= 1

    /** Cuánto dura desde una hora hasta otra. Si termina antes de empezar, es al día siguiente. */
    fun duracion(inicio: Int, fin: Int): Int = Math.floorMod(fin - inicio, MINUTOS_DIA).let { if (it == 0) MINUTOS_DIA else it }

    /** Mar y jue, 3:00 a 4:30 pm; vie, 10:00 a 11:30 am. */
    fun resumen(horas: List<HoraFija>): String {
        val porHoras = horas.groupBy { it.dia }.toSortedMap().entries
            .groupBy({ (_, l) -> l.sortedBy { it.inicio }.joinToString(" y ") { Fechas.rango(it.inicio, it.fin) } }, { it.key })
        return porHoras.entries.joinToString("; ") { (rango, dias) -> "${dias(dias)}, $rango" }.mayuscula()
    }

    /** Lun a vie, o mar y jue. */
    fun dias(l: List<Int>): String {
        val seguidos = l.size > 2 && l.last() - l.first() == l.size - 1
        val cortos = l.map { Fechas.nombreDia(it).take(3) }
        return when {
            l.size == 7 -> "todos los días"
            seguidos -> "${cortos.first()} a ${cortos.last()}"
            cortos.size > 1 -> "${cortos.dropLast(1).joinToString(", ")} y ${cortos.last()}"
            else -> cortos.firstOrNull().orEmpty()
        }
    }

    /** El nombre en el ancho de un día de la semana: Progr. o Redes. */
    fun corto(nombre: String): String {
        val palabra = nombre.trim().substringBefore(' ')
        return if (palabra.length <= 6) palabra else palabra.take(5).trimEnd { it.lowercaseChar() in "aeiouáéíóú" } + "."
    }
}
