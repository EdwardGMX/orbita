package com.edwardgmx.orbita.dominio

import java.time.LocalDate
import java.time.LocalTime

const val MINUTOS_DIA = 1440

/** Textos de fechas y horas en español, sin depender del idioma del teléfono. */
object Fechas {
    private val DIAS = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
    private val DIAS_CORTOS = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")
    private val MESES = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
    )
    private val MESES_CORTOS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
    val LETRAS = listOf("L", "M", "X", "J", "V", "S", "D")

    /** Si el teléfono usa formato de 24 horas. Se actualiza al abrir la app y al pintar widgets. */
    @Volatile
    var formato24 = false

    /** 0 es lunes y 6 es domingo. */
    fun diaSemana(dia: Long): Int = Math.floorMod(dia + 3, 7L).toInt()

    fun letra(dia: Long): String = LETRAS[diaSemana(dia)]
    fun nombreDia(indice: Int): String = DIAS[indice]
    fun diaCorto(dia: Long): String = DIAS_CORTOS[diaSemana(dia)]

    fun mes(fecha: LocalDate): String = MESES[fecha.monthValue - 1]
    fun mesCorto(numero: Int): String = MESES_CORTOS[numero - 1]

    /** Lunes 28 de diciembre */
    fun larga(dia: Long): String {
        val f = LocalDate.ofEpochDay(dia)
        return "${DIAS[diaSemana(dia)]} ${f.dayOfMonth} de ${mes(f)}".mayuscula()
    }

    /** 28 dic */
    fun corta(dia: Long): String {
        val f = LocalDate.ofEpochDay(dia)
        return "${f.dayOfMonth} ${mesCorto(f.monthValue)}"
    }

    /** lun 28 */
    fun muyCorta(dia: Long): String = "${diaCorto(dia)} ${LocalDate.ofEpochDay(dia).dayOfMonth}"

    /** Hoy, Mañana, Ayer o la fecha. */
    fun relativa(dia: Long, hoy: Long): String = when (dia - hoy) {
        0L -> "Hoy"
        1L -> "Mañana"
        -1L -> "Ayer"
        in 2L..6L -> nombreDia(diaSemana(dia)).mayuscula()
        else -> {
            val f = LocalDate.ofEpochDay(dia)
            if (f.year == LocalDate.ofEpochDay(hoy).year) corta(dia) else "${corta(dia)} ${f.year}"
        }
    }

    /** 2:34 pm, o 14:34 si el teléfono usa 24 horas. */
    fun hora(minuto: Int): String {
        val m = Math.floorMod(minuto, MINUTOS_DIA)
        val h = m / 60
        return if (formato24) "$h:${dos(m % 60)}"
        else "${if (h % 12 == 0) 12 else h % 12}:${dos(m % 60)} ${if (h < 12) "am" else "pm"}"
    }

    /** las 2:34 pm, pero la 1:00 pm. */
    fun conArticulo(minuto: Int, sola: Boolean = false): String {
        val h = if (sola) horaSola(minuto) else hora(minuto)
        return if (h.startsWith("1:")) "la $h" else "las $h"
    }

    /** La hora sin am ni pm, para el centro del reloj. */
    fun horaSola(minuto: Int): String = hora(minuto).substringBefore(' ')

    fun sufijo(minuto: Int): String = hora(minuto).substringAfter(' ', "")

    /** 4:00 a 5:30 pm. No repite am o pm cuando son iguales. */
    fun rango(inicio: Int, fin: Int): String =
        if (!formato24 && sufijo(inicio) == sufijo(fin)) "${horaSola(inicio)} a ${hora(fin)}"
        else "${hora(inicio)} a ${hora(fin)}"

    /** 1 h 26 min */
    fun duracion(minutos: Int): String {
        val m = minutos.coerceAtLeast(0)
        val h = m / 60
        val r = m % 60
        return when {
            h == 0 -> "$r min"
            r == 0 -> "$h h"
            else -> "$h h $r min"
        }
    }

    /** 1 h 26, para donde hay poco lugar. */
    fun breve(minutos: Int): String = duracion(minutos).let { if (minutos > 60) it.removeSuffix(" min") else it }

    /** 1 h libre, pero 40 min libres. */
    fun libre(minutos: Int): String = "${duracion(minutos)} ${if (minutos in 60..119 && minutos % 60 == 0) "libre" else "libres"}"

    /** Falta 1 h 5 min, pero Faltan 20 min. */
    fun conVerbo(verbo: String, minutos: Int, breve: Boolean = false): String =
        "$verbo${if (minutos == 1 || minutos in 60..119) "" else "n"} ${if (breve) breve(minutos) else duracion(minutos)}"

    /** 40 s, 25 min o 1 h 5 min, para lo que se mide con el cronómetro. */
    fun sesion(segundos: Long): String = if (segundos in 1..59) "$segundos s" else duracion(Math.round(segundos / 60.0).toInt())

    /** 1h26, 45m o 2h, para espacios pequeños dentro del reloj. */
    fun duracionCorta(minutos: Int): String {
        val h = minutos / 60
        val r = minutos % 60
        return when {
            h == 0 -> "${r}m"
            r == 0 -> "${h}h"
            else -> "${h}h${dos(r)}"
        }
    }

    /** 24:18 o 1:02:05 */
    fun cronometro(segundos: Long): String {
        val s = segundos.coerceAtLeast(0)
        val h = s / 3600
        val m = (s / 60) % 60
        return if (h > 0) "$h:${dos(m.toInt())}:${dos((s % 60).toInt())}" else "${dos(m.toInt())}:${dos((s % 60).toInt())}"
    }

    fun minutoDe(t: LocalTime): Int = t.hour * 60 + t.minute

    fun dos(n: Int): String = n.toString().padStart(2, '0')
}

fun String.mayuscula(): String = replaceFirstChar { it.uppercaseChar() }
