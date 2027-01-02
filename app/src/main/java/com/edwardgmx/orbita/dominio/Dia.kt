package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.EnReloj
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

enum class Origen { EVENTO, HABITO, TAREA, SUENO, FIJO }

/** BLOQUE tiene duración, PUNTO es una hora exacta y FRANJA es una parte del día sin hora fija. */
enum class Forma { BLOQUE, PUNTO, FRANJA }

/** Algo que se ve en el reloj y en el plan. Los minutos se cuentan desde las 0:00 del día y pueden pasar de 1440. */
data class Elemento(
    val clave: String,
    val origen: Origen,
    val forma: Forma,
    val titulo: String,
    val inicio: Int,
    val fin: Int,
    /** Índice de la paleta si es un hábito, o color completo si viene del calendario. */
    val color: Int = 0,
    val dePaleta: Boolean = false,
    val icono: String = "",
    val hecho: Boolean = false,
    val refId: Long = 0,
    val tramo: Int = -1,
    val dia: Long = 0,
    val nota: String = "",
    /** Solo en los horarios fijos. */
    val tipo: TipoFijo? = null,
    /** En el reloj va detrás de lo demás, como una zona. */
    val fondo: Boolean = false,
    /** Un horario fijo que ese día no va. Solo se ve en la agenda. */
    val omitido: Boolean = false,
    /** Empezó el día anterior, como un turno de noche. */
    val deAyer: Boolean = false,
    /** Lo que se hizo de un hábito, a la hora en que pasó. */
    val medido: Medido? = null,
    /** Un hábito a medias se puede terminar aunque ya haya pasado su hora: hasta qué minuto. 0 si no aplica. */
    val hasta: Int = 0,
) {
    val duracion: Int get() = fin - inicio

    /** El trabajo y lo que va de fondo llevan adentro lo que pasa a esas horas. */
    val contiene: Boolean get() = !omitido && (fondo || tipo == TipoFijo.TRABAJO)
}

/** Lo que dice el centro del reloj. */
data class Momento(val hora: Int, val linea: String, val titulo: String, val elemento: Elemento?, val enCurso: Boolean)

/** Cuántas cosas de hoy faltan, y si ninguna tiene una hora exacta. */
data class Restantes(val cuantos: Int = 0, val sinHora: Boolean = true)

object Dia {
    /**
     * Lo que va en el reloj ese día, en orden. Los eventos para dormir se ven aparte.
     * Con [todo] salen también esos eventos, lo que se quitó del reloj y los horarios fijos que ese día no van.
     */
    fun elementos(datos: Datos, eventos: List<Evento>, dia: Long, zona: ZoneId = ZoneId.systemDefault(), todo: Boolean = false): List<Elemento> {
        val salida = mutableListOf<Elemento>()
        val cero = LocalDate.ofEpochDay(dia).atStartOfDay()

        for (e in eventos) {
            if (e.todoElDia || e.dormir && !todo) continue
            val a = minutos(cero, e.inicio, zona)
            val b = minutos(cero, e.fin, zona)
            if (a >= MINUTOS_DIA || b <= 0 && a < 0 || b < 0) continue
            // En la agenda no hace falta ver lo que se durmió anoche.
            if (todo && b <= MINUTOS_DIA / 2 && Suenos.esDormir(e)) continue
            val inicio = a.coerceAtLeast(0)
            val fin = maxOf(b, inicio)
            salida += Elemento(
                clave = "e${e.id}-${e.inicio}", origen = Origen.EVENTO,
                forma = if (fin > inicio) Forma.BLOQUE else Forma.PUNTO,
                titulo = e.titulo.ifBlank { "Sin título" }, inicio = inicio, fin = fin,
                color = e.color, icono = Iconografia.paraEvento(e.titulo), refId = e.id, dia = dia, nota = e.lugar, deAyer = a < 0,
            )
        }

        for (h in datos.activos) {
            if (!h.enReloj && !todo || h.modo == ModoHorario.LIBRE) continue
            val estado = Reglas.evaluar(datos, h, dia)
            if (!estado.toca && !estado.cumplido || estado.omitido) continue
            val nota = if (h.tipo == TipoHabito.MEDIBLE && estado.meta > 0) Unidades.cantidad(estado.meta, h.unidad) else ""
            if (h.modo == ModoHorario.PARTE) {
                salida += Elemento(
                    clave = "h${h.id}", origen = Origen.HABITO, forma = Forma.FRANJA, titulo = h.nombre,
                    inicio = h.parteInicio, fin = h.parteFin, color = h.color, dePaleta = true, icono = h.icono,
                    hecho = estado.cumplido, refId = h.id, dia = dia, nota = nota,
                )
            } else {
                for (t in estado.tramos) {
                    if (t.omitido && !t.hecho) continue
                    salida += Elemento(
                        clave = "h${h.id}-${t.indice}", origen = Origen.HABITO,
                        forma = if (t.duracion > 0) Forma.BLOQUE else Forma.PUNTO, titulo = h.nombre,
                        inicio = t.inicio, fin = t.fin, color = h.color, dePaleta = true, icono = h.icono,
                        hecho = t.hecho || estado.cumplido, refId = h.id, tramo = t.indice, dia = dia, nota = nota,
                    )
                }
            }
        }

        for (f in datos.fijos) {
            if (f.enReloj == EnReloj.NO && !todo) continue
            // Lo que empezó ayer y termina hoy, como un turno de noche, también es de este día.
            for (corrido in -1..0) for (x in Fijos.delDia(datos, f, dia + corrido)) {
                val fin = x.fin + corrido * MINUTOS_DIA
                val omitido = Fijos.saltado(f, dia + corrido)
                if (fin <= 0 || omitido && (!todo || corrido < 0)) continue
                salida += Elemento(
                    clave = "f${x.id}-${dia + corrido}", origen = Origen.FIJO, forma = Forma.BLOQUE, titulo = f.nombre,
                    inicio = (x.inicio + corrido * MINUTOS_DIA).coerceAtLeast(0), fin = fin, color = f.color, dePaleta = true, icono = f.icono,
                    refId = f.id, dia = dia + corrido, nota = f.lugar, tipo = f.tipo, fondo = f.enReloj == EnReloj.FONDO, omitido = omitido, deAyer = corrido < 0,
                )
            }
        }

        for (t in datos.tareas) {
            val hora = t.hora ?: continue
            if (t.dia != dia) continue
            salida += Elemento(
                clave = "t${t.id}", origen = Origen.TAREA,
                forma = if (t.duracion > 0) Forma.BLOQUE else Forma.PUNTO, titulo = t.titulo,
                inicio = hora, fin = hora + t.duracion, icono = "tarea", hecho = t.hecha, refId = t.id, dia = dia,
            )
        }
        return salida.sortedWith(compareBy({ it.inicio }, { it.fin }, { it.clave }))
    }

    /** Lo de este día y el siguiente, para la vista de 12 horas que cruza la medianoche. */
    fun conManana(datos: Datos, eventos: List<Evento>, dia: Long, zona: ZoneId = ZoneId.systemDefault()): List<Elemento> {
        val hoy = elementos(datos, eventos, dia, zona)
        val manana = elementos(datos, eventos, dia + 1, zona)
            .filter { m -> m.inicio > 0 || hoy.none { it.clave == m.clave } }
            .map { it.copy(clave = it.clave + "m", inicio = it.inicio + MINUTOS_DIA, fin = it.fin + MINUTOS_DIA) }
        return hoy + manana
    }

    fun todoElDia(eventos: List<Evento>, dia: Long): List<Evento> = eventos.filter { e ->
        // El calendario guarda estos eventos en hora universal, y el final es el día siguiente.
        e.todoElDia && diaUtc(e.inicio) <= dia && dia < maxOf(diaUtc(e.fin), diaUtc(e.inicio) + 1)
    }

    private fun diaUtc(ms: Long): Long = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()

    private fun minutos(cero: LocalDateTime, ms: Long, zona: ZoneId): Int =
        ChronoUnit.MINUTES.between(cero, LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zona))
            .coerceIn(-100_000L, 100_000L).toInt()

    /**
     * Lo que está pasando ahora: un bloque sin terminar que ya empezó.
     * Una zona de fondo, como el trabajo, solo cuenta si no hay nada más antes de que termine.
     */
    fun enCurso(elementos: List<Elemento>, ahora: Int): Elemento? {
        val (fondos, bloques) = elementos.filter { it.forma == Forma.BLOQUE && !it.hecho && it.inicio <= ahora && ahora < it.fin }.partition { it.fondo }
        bloques.maxByOrNull { it.inicio }?.let { return it }
        val sigue = siguiente(elementos, ahora)?.inicio ?: Int.MAX_VALUE
        return fondos.maxByOrNull { it.inicio }?.takeIf { sigue >= it.fin }
    }

    fun siguiente(elementos: List<Elemento>, ahora: Int): Elemento? =
        elementos.firstOrNull { it.forma != Forma.FRANJA && !it.hecho && it.inicio > ahora }

    /** Lo pendiente después de ahora, sin contar franjas ya terminadas. */
    fun pendientes(elementos: List<Elemento>, ahora: Int): List<Elemento> =
        elementos.filter { !it.hecho && (if (it.forma == Forma.FRANJA) it.fin > ahora else it.inicio > ahora) }

    /** Minutos libres entre el final de [e] y lo que sigue, o null si nada sigue. */
    fun libreDespues(elementos: List<Elemento>, e: Elemento, sueno: Sueno): Int? {
        val proximo = elementos.filter { it.clave != e.clave && it.forma != Forma.FRANJA && it.inicio >= e.fin }.minOfOrNull { it.inicio }
        val choca = elementos.any { it.clave != e.clave && it.forma == Forma.BLOQUE && it.inicio < e.fin && it.fin > e.fin }
        if (choca) return 0
        val dormir = sueno.hoy(e.fin - 1)?.inicio
        val limite = listOfNotNull(proximo, dormir).minOrNull() ?: return null
        return limite - e.fin
    }

    /**
     * Lo de hoy que falta y ya no tiene hora por delante: hábitos libres o de una parte del día,
     * horas que ya pasaron, y tareas de hoy o atrasadas.
     */
    fun restantes(datos: Datos, dia: Long, ahora: Int, inicioSemana: Int = 0): Restantes {
        val habitos = datos.activos.filter { h -> Reglas.cuentaHoy(datos, h, dia, inicioSemana) && !Reglas.evaluar(datos, h, dia).cumplido }
        val tareas = datos.tareas.filter { !it.hecha && it.dia != null && it.dia <= dia && (it.hora == null || it.dia < dia || it.hora <= ahora) }
        val conHora = habitos.any { it.modo == ModoHorario.EXACTA || it.modo == ModoHorario.CADA } || tareas.any { it.hora != null }
        return Restantes(habitos.size + tareas.size, !conHora)
    }

    fun momento(elementos: List<Elemento>, ahora: Int, faltan: Restantes = Restantes()): Momento {
        enCurso(elementos, ahora)?.let {
            return Momento(ahora, Fechas.conVerbo("Queda", it.fin - ahora), it.titulo, it, enCurso = true)
        }
        // Lo de mañana no importa todavía si hoy quedan pendientes.
        siguiente(elementos, ahora)?.takeIf { it.inicio < MINUTOS_DIA || faltan.cuantos == 0 }?.let {
            return Momento(ahora, "En ${Fechas.duracion(it.inicio - ahora)}", it.titulo, it, enCurso = false)
        }
        if (faltan.cuantos > 0) return Momento(ahora, if (faltan.cuantos == 1) "1 pendiente" else "${faltan.cuantos} pendientes", if (faltan.sinHora) "sin hora fija" else "para hoy", null, enCurso = false)
        return Momento(ahora, if (elementos.any { it.inicio < MINUTOS_DIA }) "Nada más por hoy" else "Día libre", "", null, enCurso = false)
    }
}
