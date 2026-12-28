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

object Estadisticas {
    /** [atras] mueve el periodo hacia el pasado: 0 es el actual. */
    fun resumen(datos: Datos, periodo: Periodo, hoy: Long, atras: Int = 0, inicioSemana: Int = 0): Resumen {
        val f = LocalDate.ofEpochDay(hoy)
        val (desde, hasta) = when (periodo) {
            Periodo.SEMANA -> (hoy - 7L * atras - 6) to (hoy - 7L * atras)
            Periodo.MES -> f.minusMonths(atras.toLong()).let { it.withDayOfMonth(1).toEpochDay() to it.withDayOfMonth(it.lengthOfMonth()).toEpochDay() }
            Periodo.ANIO -> f.minusYears(atras.toLong()).let { LocalDate.of(it.year, 1, 1).toEpochDay() to LocalDate.of(it.year, 12, 31).toEpochDay() }
        }
        val inicio = LocalDate.ofEpochDay(desde)
        val titulo = when (periodo) {
            Periodo.SEMANA -> if (atras == 0) "en los últimos 7 días" else "del ${Fechas.corta(desde)} al ${Fechas.corta(hasta)}"
            Periodo.MES -> "en ${Fechas.mes(inicio)}" + if (inicio.year == f.year) "" else " de ${inicio.year}"
            Periodo.ANIO -> "en ${inicio.year}"
        }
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

    private fun barras(datos: Datos, periodo: Periodo, desde: Long, hasta: Long, hoy: Long, inicioSemana: Int): List<Barra> = when (periodo) {
        Periodo.SEMANA -> (desde..hasta).map { d -> Barra(if (d == hoy) "hoy" else Fechas.diaCorto(d), delDia(datos, d, hoy)) }
        Periodo.MES -> {
            val salida = mutableListOf<Barra>()
            var a = desde
            while (a <= hasta) {
                val b = min(Reglas.inicioDeSemana(a, inicioSemana) + 6, hasta)
                val n1 = LocalDate.ofEpochDay(a).dayOfMonth
                val n2 = LocalDate.ofEpochDay(b).dayOfMonth
                salida += Barra(if (n1 == n2) "$n1" else "$n1 al $n2", if (a > hoy) null else promedio(datos, a, b, hoy, inicioSemana))
                a = b + 1
            }
            salida
        }
        Periodo.ANIO -> {
            val anio = LocalDate.ofEpochDay(desde).year
            (1..12).map { m ->
                val mes = LocalDate.of(anio, m, 1)
                val a = mes.toEpochDay()
                Barra(Fechas.mesCorto(m), if (a > hoy) null else promedio(datos, a, mes.withDayOfMonth(mes.lengthOfMonth()).toEpochDay(), hoy, inicioSemana))
            }
        }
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
