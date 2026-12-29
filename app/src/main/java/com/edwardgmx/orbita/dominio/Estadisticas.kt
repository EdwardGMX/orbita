package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToInt

enum class Periodo { SEMANA, MES, ANIO }

data class Barra(val etiqueta: String, val porcentaje: Int?)
data class AvanceHabito(val habito: Habito, val porcentaje: Int)
data class TiempoHabito(val habito: Habito, val segundos: Long)

data class Resumen(
    val desde: Long,
    val hasta: Long,
    val titulo: String,
    val porcentaje: Int?,
    val habitos: List<AvanceHabito>,
    val tituloBarras: String,
    val barras: List<Barra>,
    val tiempos: List<TiempoHabito>,
    /** Total de días cumplidos entre todos los hábitos. */
    val logros: Int,
)

/** El tiempo de un periodo partido entre los hábitos, y lo mismo en cada barra. */
data class Pila(val etiqueta: String, val leer: String, val segundos: List<Long>)
data class PilasDeTiempo(val habitos: List<Habito>, val hayOtros: Boolean, val pilas: List<Pila>) {
    /** Uno por hábito, y al final los demás juntos si no cupieron. */
    val totales: List<Long> get() = List(habitos.size + if (hayOtros) 1 else 0) { i -> pilas.sumOf { it.segundos[i] } }
}

data class Cambio(val habito: Habito, val puntos: Int)

object Estadisticas {
    /** Primer y último día de un periodo. */
    fun limites(periodo: Periodo, hoy: Long, atras: Int = 0): Pair<Long, Long> {
        val f = LocalDate.ofEpochDay(hoy)
        return when (periodo) {
            Periodo.SEMANA -> (hoy - 7L * atras - 6) to (hoy - 7L * atras)
            Periodo.MES -> f.minusMonths(atras.toLong()).let { it.withDayOfMonth(1).toEpochDay() to it.withDayOfMonth(it.lengthOfMonth()).toEpochDay() }
            Periodo.ANIO -> f.minusYears(atras.toLong()).let { LocalDate.of(it.year, 1, 1).toEpochDay() to LocalDate.of(it.year, 12, 31).toEpochDay() }
        }
    }

    fun tituloDe(periodo: Periodo, hoy: Long, atras: Int = 0): String {
        val (desde, hasta) = limites(periodo, hoy, atras)
        val inicio = LocalDate.ofEpochDay(desde)
        return when (periodo) {
            Periodo.SEMANA -> if (atras == 0) "en los últimos 7 días" else "del ${Fechas.corta(desde)} al ${Fechas.corta(hasta)}"
            Periodo.MES -> "en ${Fechas.mes(inicio)}" + if (inicio.year == LocalDate.ofEpochDay(hoy).year) "" else " de ${inicio.year}"
            Periodo.ANIO -> "en ${inicio.year}"
        }
    }

    /** En qué se fue el tiempo. Los hábitos con más tiempo van primero, hasta [maximo]; lo demás se junta. */
    fun pilas(datos: Datos, periodo: Periodo, hoy: Long, atras: Int = 0, inicioSemana: Int = 0, maximo: Int = 5): PilasDeTiempo {
        val (desde, hasta) = limites(periodo, hoy, atras)
        val todos = tiempos(datos, desde, hasta).map { it.habito }
        val visibles = if (todos.size <= maximo) todos else todos.take(maximo - 1)
        val otros = todos.drop(visibles.size)
        val pilas = tramosDe(periodo, desde, hasta, inicioSemana).map { (a, b, etiqueta) ->
            fun de(h: Habito) = segundos(h, datos.registros[h.id].orEmpty().filterKeys { it in a..b }.values.flatten())
            Pila(
                if (periodo == Periodo.SEMANA && a == hoy) "hoy" else etiqueta,
                if (periodo == Periodo.SEMANA) Fechas.larga(a) else if (periodo == Periodo.MES) "Del $etiqueta" else Fechas.mes(LocalDate.ofEpochDay(a)).mayuscula(),
                visibles.map(::de) + if (otros.isEmpty()) emptyList() else listOf(otros.sumOf(::de)),
            )
        }
        return PilasDeTiempo(visibles, otros.isNotEmpty(), pilas)
    }

    /** Las barras de un periodo: días, semanas o meses, con su primer y último día. */
    private fun tramosDe(periodo: Periodo, desde: Long, hasta: Long, inicioSemana: Int): List<Triple<Long, Long, String>> = when (periodo) {
        Periodo.SEMANA -> (desde..hasta).map { Triple(it, it, Fechas.diaCorto(it)) }
        Periodo.MES -> buildList {
            var a = desde
            while (a <= hasta) {
                val b = min(Reglas.inicioDeSemana(a, inicioSemana) + 6, hasta)
                val n1 = LocalDate.ofEpochDay(a).dayOfMonth
                val n2 = LocalDate.ofEpochDay(b).dayOfMonth
                add(Triple(a, b, if (n1 == n2) "$n1" else "$n1 al $n2"))
                a = b + 1
            }
        }
        Periodo.ANIO -> (1..12).map { m ->
            val mes = LocalDate.of(LocalDate.ofEpochDay(desde).year, m, 1)
            Triple(mes.toEpochDay(), mes.withDayOfMonth(mes.lengthOfMonth()).toEpochDay(), Fechas.mesCorto(m))
        }
    }

    /** Cuánto cambió el cumplimiento de cada hábito contra el periodo anterior, de lo que más subió a lo que más bajó. */
    fun cambios(datos: Datos, periodo: Periodo, hoy: Long, atras: Int = 0, inicioSemana: Int = 0): List<Cambio> {
        val (a, b) = limites(periodo, hoy, atras)
        val (a0, b0) = limites(periodo, hoy, atras + 1)
        return datos.activos.mapNotNull { h ->
            val ahora = Reglas.cumplimiento(datos, h, a, b, hoy, inicioSemana) ?: return@mapNotNull null
            val antes = Reglas.cumplimiento(datos, h, a0, b0, hoy, inicioSemana) ?: return@mapNotNull null
            Cambio(h, (ahora * 100).roundToInt() - (antes * 100).roundToInt())
        }.sortedByDescending { it.puntos }
    }

    fun contraQue(periodo: Periodo, hoy: Long, atras: Int = 0): String = when (periodo) {
        Periodo.SEMANA -> if (atras == 0) "la semana anterior" else "los 7 días de antes"
        else -> tituloDe(periodo, hoy, atras + 1).removePrefix("en ")
    }

    /** Porcentaje de cada día de las últimas semanas, en columnas que empiezan el primer día de la semana. */
    fun constancia(datos: Datos, hoy: Long, semanas: Int, inicioSemana: Int = 0): List<List<Pair<Long, Int?>>> {
        val primera = Reglas.inicioDeSemana(hoy, inicioSemana) - 7L * (semanas - 1)
        return (0 until semanas).map { s -> (0..6).map { k -> (primera + s * 7L + k).let { it to delDia(datos, it, hoy) } } }
    }

    /** [atras] mueve el periodo hacia el pasado: 0 es el actual. */
    fun resumen(datos: Datos, periodo: Periodo, hoy: Long, atras: Int = 0, inicioSemana: Int = 0): Resumen {
        val (desde, hasta) = limites(periodo, hoy, atras)
        val titulo = tituloDe(periodo, hoy, atras)
        val avances = datos.activos.mapNotNull { h ->
            Reglas.cumplimiento(datos, h, desde, hasta, hoy, inicioSemana)?.let { AvanceHabito(h, (it * 100).roundToInt()) }
        }
        return Resumen(
            desde = desde,
            hasta = hasta,
            titulo = titulo,
            porcentaje = avances.takeIf { it.isNotEmpty() }?.map { it.porcentaje }?.average()?.roundToInt(),
            habitos = avances,
            tituloBarras = when (periodo) {
                Periodo.SEMANA -> "Por día"
                Periodo.MES -> "Por semana"
                Periodo.ANIO -> "Por mes"
            },
            barras = barras(datos, periodo, desde, hasta, hoy, inicioSemana),
            tiempos = tiempos(datos, desde, hasta),
            logros = datos.activos.sumOf { h ->
                datos.registros[h.id].orEmpty().keys.count { it in desde..hasta && Reglas.evaluar(datos, h, it).cumplido }
            },
        )
    }

    private fun barras(datos: Datos, periodo: Periodo, desde: Long, hasta: Long, hoy: Long, inicioSemana: Int): List<Barra> =
        tramosDe(periodo, desde, hasta, inicioSemana).map { (a, b, etiqueta) ->
            if (periodo == Periodo.SEMANA) Barra(if (a == hoy) "hoy" else etiqueta, delDia(datos, a, hoy))
            else Barra(etiqueta, if (a > hoy) null else promedio(datos, a, b, hoy, inicioSemana))
        }

    fun promedio(datos: Datos, desde: Long, hasta: Long, hoy: Long, inicioSemana: Int = 0): Int? =
        datos.activos.mapNotNull { Reglas.cumplimiento(datos, it, desde, hasta, hoy, inicioSemana) }
            .takeIf { it.isNotEmpty() }?.average()?.let { (it * 100).roundToInt() }

    /** Porcentaje de hábitos cumplidos en un día. Hoy se muestra como va, sin esperar a que termine. */
    fun delDia(datos: Datos, dia: Long, hoy: Long): Int? {
        var tocaban = 0
        var hechos = 0
        for (h in datos.activos) {
            if (dia < Reglas.primerDia(datos, h)) continue
            val e = Reglas.evaluar(datos, h, dia)
            if (e.cumplido) {
                tocaban++
                hechos++
            } else if (e.toca && !e.omitido && Reglas.vigenciaEn(h, dia).frecuencia == Frecuencia.DIAS) tocaban++
        }
        if (dia > hoy || tocaban == 0) return null
        return (hechos * 100.0 / tocaban).roundToInt()
    }

    /** Si el hábito se mide en minutos u horas cuenta todo lo registrado; si no, solo lo cronometrado. */
    private fun segundos(h: Habito, l: List<Registro>): Long {
        val porUnidad = if (h.tipo == TipoHabito.MEDIBLE) Unidades.de(h.unidad).segundos else 0
        return if (porUnidad > 0) Math.round(l.sumOf { it.valor } * porUnidad) else l.sumOf { it.segundos }
    }

    fun segundosDe(datos: Datos, h: Habito, dia: Long): Long = segundos(h, datos.registrosDe(h.id, dia))

    fun tiempos(datos: Datos, desde: Long, hasta: Long): List<TiempoHabito> = datos.activos.map { h ->
        TiempoHabito(h, segundos(h, datos.registros[h.id].orEmpty().filterKeys { it in desde..hasta }.values.flatten()))
    }.filter { it.segundos > 0 }.sortedByDescending { it.segundos }

    /** Hábitos listos y total de los que cuentan hoy. */
    fun conteoHoy(datos: Datos, hoy: Long, inicioSemana: Int = 0): Pair<Int, Int> {
        val cuentan = datos.activos.filter { Reglas.cuentaHoy(datos, it, hoy, inicioSemana) }
        return cuentan.count { Reglas.evaluar(datos, it, hoy).cumplido } to cuentan.size
    }

    /** 52.5 h, o 40 min si es menos de una hora. */
    fun horas(segundos: Long): String {
        if (segundos < 3600) return "${segundos / 60} min"
        return "${Unidades.numero(Math.round(segundos / 360.0) / 10.0)} h"
    }
}
