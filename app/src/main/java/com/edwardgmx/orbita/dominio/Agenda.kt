package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.Instant
import java.time.ZoneId

/** Si se ve lo que no tiene hora. [JUNTO] es de versiones anteriores y ahora es igual que [DESPUES]. */
enum class LugarSinHora { DESPUES, JUNTO, OCULTAR }

/** Algo que no tiene hora: un hábito libre, o una tarea de hoy, atrasada o sin fecha. */
data class Suelto(val elemento: Elemento, val pendiente: Boolean)

/** Lo que va sin hora, y cuántas tareas más no caben. */
data class Sueltos(val lista: List<Suelto> = emptyList(), val mas: Int = 0) {
    val pendientes: Int get() = lista.count { it.pendiente }
}

/** Una parte del día con lo que le toca: primero lo que no tiene hora exacta y luego lo demás, en orden. */
data class ParteAgenda(val parte: ParteDia, val sueltos: List<Elemento>, val conHora: List<Elemento>, val pasada: Boolean, val actual: Boolean) {
    val faltan: List<Elemento> get() = (sueltos + conHora).filter { !it.hecho && (it.origen == Origen.HABITO || it.origen == Origen.TAREA) }
}

/** Junta lo que toca cada día, con hora y sin ella. */
object Agenda {
    private const val TAREAS_EXTRA = 5

    /** Lo de ese día que no tiene hora. Las tareas atrasadas, sin fecha y de los dos días que siguen solo salen en hoy. */
    fun sueltos(datos: Datos, dia: Long, hoy: Long, inicioSemana: Int = 0): Sueltos {
        val habitos = datos.activos.filter { it.modo == ModoHorario.LIBRE }.mapNotNull { h ->
            val e = Reglas.evaluar(datos, h, dia)
            if (!e.toca && !e.cumplido || e.omitido || dia == hoy && !Reglas.cuentaHoy(datos, h, dia, inicioSemana)) return@mapNotNull null
            val nota = when {
                h.tipo == TipoHabito.MEDIBLE -> Unidades.avance(Math.round(e.valor * 100) / 100.0, e.meta, h.unidad)
                e.cumplido -> ""
                h.tipo == TipoHabito.DEJAR -> "Evitarlo"
                else -> "Hábito"
            }
            Suelto(
                Elemento("h${h.id}", Origen.HABITO, Forma.PUNTO, h.nombre, 0, 0, h.color, true, h.icono, e.cumplido, h.id, dia = dia, nota = nota),
                !e.cumplido,
            )
        }
        fun suelta(t: Tarea, nota: String, pendiente: Boolean) =
            Suelto(Elemento("t${t.id}", Origen.TAREA, Forma.PUNTO, t.titulo, 0, 0, icono = "tarea", hecho = t.hecha, refId = t.id, dia = dia, nota = nota), pendiente)

        val delDia = datos.tareas.filter { it.dia == dia && it.hora == null }.sortedBy { it.orden }
            .map { suelta(it, if (dia == hoy) "Tarea para hoy" else "Tarea", !it.hecha) }
        if (dia != hoy) return Sueltos(habitos + delDia)
        val libres = datos.tareas.filter { !it.hecha }
        val atrasadas = libres.filter { it.dia != null && it.dia < hoy }.sortedBy { it.dia }.map { suelta(it, "Tarea, era para ${cuando(it.dia!!, hoy)}", true) }
        val otras = libres.filter { it.dia != null && it.dia in hoy + 1..hoy + 2 }.sortedBy { it.dia }.map { suelta(it, "Tarea, vence ${cuando(it.dia!!, hoy)}", false) } +
            libres.filter { it.dia == null }.sortedBy { it.orden }.map { suelta(it, "Tarea sin fecha", false) }
        return Sueltos(habitos + atrasadas + delDia + otras.take(TAREAS_EXTRA), (otras.size - TAREAS_EXTRA).coerceAtLeast(0))
    }

    private fun cuando(dia: Long, hoy: Long): String = when (dia - hoy) {
        -1L -> "ayer"
        1L -> "mañana"
        in 2L..6L -> "el ${Fechas.nombreDia(Fechas.diaSemana(dia))}"
        else -> "el ${Fechas.corta(dia)}"
    }

    /** Lo que sí tiene hora o parte del día, también lo que se quitó del reloj. */
    fun conHora(datos: Datos, eventos: List<Evento>, dia: Long, hoy: Long, inicioSemana: Int = 0, zona: ZoneId = ZoneId.systemDefault()): List<Elemento> =
        Dia.elementos(datos, eventos, dia, zona, todo = true).filter { e ->
            // Los de cierto número de veces dejan de pedirse al completar la semana.
            dia != hoy || e.origen != Origen.HABITO || e.hecho || datos.habito(e.refId)?.let { Reglas.cuentaHoy(datos, it, dia, inicioSemana) } != false
        }

    /** Los minutos que pide un hábito sin hora exacta, si se mide en tiempo. Si ya se hizo una parte, lo que falta. */
    fun dura(datos: Datos, e: Elemento): Int {
        val h = datos.habito(e.refId) ?: return 0
        val x = Reglas.evaluar(datos, h, e.dia)
        val falta = if (e.hecho || x.varios) x.meta else x.meta - x.valor
        return Math.ceil(falta * Unidades.de(h.unidad).segundos / 60 - 0.01).toInt().coerceAtLeast(0)
    }

    /** El minuto en que se marcó por última vez ese día, o null si se anotó otro día. */
    fun hechoA(datos: Datos, e: Elemento, zona: ZoneId = ZoneId.systemDefault()): Int? =
        datos.registrosDe(e.refId, e.dia).maxOfOrNull { it.momento }?.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(zona) }
            ?.takeIf { it.toLocalDate().toEpochDay() == e.dia }?.let { it.hour * 60 + it.minute }

    /**
     * Los hábitos que se pueden hacer ahora, para marcarlos de un toque: los de este rato, los que se pasaron
     * y al final los que ya se hicieron, por si hay que quitarlos.
     */
    fun paraAhora(elementos: List<Elemento>, ahora: Int): List<Elemento> {
        val habitos = elementos.filter { it.origen == Origen.HABITO && !it.omitido }
        // Lo que ya se midió está a la hora en que se hizo, pero sigue siendo de su rato.
        fun rato(e: Elemento) = if (e.forma == Forma.FRANJA) e.inicio to e.fin else e.medido?.rango
        val (deRato, resto) = habitos.partition { e -> rato(e)?.let { (a, b) -> ahora in a until b } == true }
        val perdidos = resto.filter { !it.hecho && paso(it, ahora) }
        // De uno con varias horas perdidas basta la última: al marcarla sale la anterior.
        val ultimos = perdidos.filter { e -> perdidos.last { it.refId == e.refId } === e }
        return deRato.filter { !it.hecho } + ultimos + deRato.filter { it.hecho }
    }

    fun paso(e: Elemento, ahora: Int): Boolean = if (e.duracion > 0) e.fin <= ahora else e.inicio < ahora

    /** El día en mañana, tarde y noche. De lo que ya pasó solo queda lo que falta. */
    fun porPartes(elementos: List<Elemento>, ahora: Int): List<ParteAgenda> {
        val actual = ParteDia.de(ahora)
        // Un rango propio, como de 10 a 4, sale donde se está mientras dura.
        fun lugar(e: Elemento) = if (e.forma == Forma.FRANJA) ParteDia.de(ahora.coerceIn(e.inicio, e.fin - 1)) else ParteDia.de(if (e.inicio <= ahora && ahora < e.fin) ahora else e.inicio)
        val porLugar = elementos.filter { !it.omitido && it.inicio < MINUTOS_DIA }.groupBy(::lugar)
        return ParteDia.entries.map { p ->
            val (sueltos, conHora) = porLugar[p].orEmpty().partition { it.forma == Forma.FRANJA }
            fun falta(e: Elemento) = !e.hecho && (e.origen == Origen.HABITO || e.origen == Origen.TAREA)
            val quedan = conHora.filter { !paso(it, ahora) || falta(it) }
            ParteAgenda(p, sueltos.sortedBy { it.hecho }, quedan.sortedWith(compareBy({ !paso(it, ahora) }, { it.inicio }, { it.fin })), pasada = p < actual, actual = p == actual)
        }
    }
}
