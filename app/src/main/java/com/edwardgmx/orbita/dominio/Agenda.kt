package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.ZoneId

/** Dónde va lo que ya pasó, respecto a la línea de la hora actual. */
enum class LugarPasado { ARRIBA, FINAL, FALTA }

/** Dónde va lo que no tiene hora. */
enum class LugarSinHora { DESPUES, JUNTO, OCULTAR }

data class OpcionesAgenda(val pasado: LugarPasado = LugarPasado.ARRIBA, val juntar: Boolean = true, val sinHora: LugarSinHora = LugarSinHora.DESPUES)

/** Algo que no tiene hora: un hábito libre, o una tarea de hoy, atrasada o sin fecha. */
data class Suelto(val elemento: Elemento, val pendiente: Boolean)

/** Lo que va sin hora, y cuántas tareas más no caben. */
data class Sueltos(val lista: List<Suelto> = emptyList(), val mas: Int = 0) {
    val pendientes: Int get() = lista.count { it.pendiente }
}

/** Cada renglón de la agenda, de arriba hacia abajo. */
sealed interface Renglon {
    data class Encabezado(val texto: String, val nota: String = "") : Renglon

    /** [aunPuedes] es algo que ya pasó y sigue sin hacerse. [conHora] dice si lleva su hora a un lado. */
    data class Cosa(val e: Elemento, val pasado: Boolean = false, val aunPuedes: Boolean = false, val conHora: Boolean = true) : Renglon

    /** Varias cosas que ya pasaron, en una sola fila que se puede abrir. */
    data class Juntos(val clave: String, val titulo: String, val resumen: String, val lista: List<Elemento>) : Renglon

    /** Un horario largo, como el trabajo, con lo que pasa a esas horas. */
    data class Zona(val e: Elemento, val dentro: List<Renglon>, val pasado: Boolean, val enCurso: Boolean) : Renglon

    /** La línea de la hora. [libre] son los minutos hasta lo que sigue, o null si ya no sigue nada. */
    data class Ahora(val minuto: Int, val libre: Int?, val ocupado: Boolean, val zona: Elemento? = null) : Renglon

    data class MasTareas(val cuantas: Int) : Renglon
}

/** Ordena el día alrededor de la hora actual. */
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

    /** [ahora] es null cuando no se ve el día de hoy: entonces todo va en orden y sin línea. */
    fun armar(elementos: List<Elemento>, sueltos: Sueltos, ahora: Int?, op: OpcionesAgenda = OpcionesAgenda()): List<Renglon> {
        val zonas = elementos.filter { it.contiene }
        val dentro = zonas.associate { it.clave to mutableListOf<Elemento>() }
        val fuera = mutableListOf<Elemento>()
        for (e in elementos) {
            if (e.contiene) continue
            val z = if (e.forma == Forma.FRANJA) null else zonas.firstOrNull { e.inicio >= it.inicio && e.inicio < it.fin }
            if (z != null) dentro.getValue(z.clave) += e else fuera += e
        }

        val salida = mutableListOf<Renglon>()
        val finales = mutableListOf<Renglon>()
        val sinHora = mutableListOf<Renglon>()
        if (sueltos.lista.isNotEmpty() && op.sinHora != LugarSinHora.OCULTAR) {
            val n = sueltos.pendientes
            sinHora += Renglon.Encabezado(if (ahora == null) "Sin hora" else "Hoy, sin hora", if (ahora == null) "" else if (n == 0) "todo listo" else if (n == 1) "1 pendiente" else "$n pendientes")
            sueltos.lista.mapTo(sinHora) { Renglon.Cosa(it.elemento, conHora = false) }
            if (sueltos.mas > 0) sinHora += Renglon.MasTareas(sueltos.mas)
        }

        if (ahora == null) {
            (fuera + zonas).sortedWith(compareBy({ it.inicio }, { it.fin })).mapTo(salida) { e ->
                if (e.contiene) Renglon.Zona(e, dentro.getValue(e.clave).map { Renglon.Cosa(it) }, pasado = false, enCurso = false) else Renglon.Cosa(e)
            }
            return salida + sinHora
        }

        // Una zona que ya terminó se deshace: lo que quedó pendiente adentro sigue a la vista.
        val viejas = zonas.filter { it.fin <= ahora }
        val pasados = (fuera.filter { paso(it, ahora) } + viejas + viejas.flatMap { dentro.getValue(it.clave) }).sortedWith(compareBy({ it.inicio }, { it.fin }))
        val quedan = fuera.filter { !paso(it, ahora) }
        val activa = zonas.filter { it.inicio <= ahora && ahora < it.fin }.maxByOrNull { it.inicio }
        val deFondo = zonas.filter { it.inicio <= ahora && ahora < it.fin && it != activa }
        val porVenir = quedan.filter { it.inicio > ahora } + zonas.filter { it.inicio > ahora }
        val enCurso = quedan.filter { it.inicio <= ahora && it.forma != Forma.FRANJA }
        val parte = quedan.filter { it.inicio <= ahora && it.forma == Forma.FRANJA }

        val arriba = pasado(pasados, "Antes de ${Fechas.conArticulo(ahora, sola = true)}", "antes", op)
        if (op.pasado == LugarPasado.FINAL) {
            if (arriba.isNotEmpty()) finales += Renglon.Encabezado("Ya pasó")
            finales += arriba
        } else salida += arriba

        val proximo = porVenir.filter { it.forma != Forma.FRANJA && !it.omitido }.minOfOrNull { it.inicio }
        if (activa == null) {
            salida += Renglon.Ahora(ahora, proximo?.let { it - ahora }, enCurso.any { !it.omitido && !it.hecho && it.fin > ahora })
        } else {
            val suyos = dentro.getValue(activa.clave)
            val (antes, despues) = suyos.partition { paso(it, ahora) }
            val sigue = despues.filter { it.inicio > ahora && !it.omitido }.minOfOrNull { it.inicio }
            val adentro = pasado(antes, "Antes de ${Fechas.conArticulo(ahora, sola = true)}", "antes-${activa.clave}", op) +
                Renglon.Ahora(ahora, sigue?.let { it - ahora }, despues.any { it.inicio <= ahora && !it.hecho && !it.omitido }, activa) +
                despues.map { Renglon.Cosa(it) }
            salida += Renglon.Zona(activa, adentro, pasado = false, enCurso = true)
        }
        deFondo.mapTo(salida) { z -> Renglon.Zona(z, dentro.getValue(z.clave).map { Renglon.Cosa(it) }, pasado = false, enCurso = false) }
        enCurso.sortedBy { it.inicio }.mapTo(salida) { Renglon.Cosa(it) }
        if (op.sinHora == LugarSinHora.JUNTO) salida += sinHora
        if (parte.isNotEmpty()) {
            salida += Renglon.Encabezado(if (ahora < 12 * 60) "Esta mañana" else if (ahora < 20 * 60) "Esta tarde" else "Esta noche", "a la hora que quieras")
            parte.mapTo(salida) { Renglon.Cosa(it, conHora = false) }
        }
        if (porVenir.isNotEmpty()) {
            salida += Renglon.Encabezado("Después")
            porVenir.sortedWith(compareBy({ it.inicio }, { it.fin })).mapTo(salida) { e ->
                if (e.contiene) Renglon.Zona(e, dentro.getValue(e.clave).map { Renglon.Cosa(it) }, pasado = false, enCurso = false) else Renglon.Cosa(e)
            }
        }
        if (op.sinHora == LugarSinHora.DESPUES) salida += sinHora
        return salida + finales
    }

    private fun paso(e: Elemento, ahora: Int): Boolean = if (e.duracion > 0) e.fin <= ahora else e.inicio < ahora

    /** Lo pasado: lo hecho se junta si son dos cosas o más, y lo que faltó queda a la vista. */
    private fun pasado(l: List<Elemento>, titulo: String, clave: String, op: OpcionesAgenda): List<Renglon> {
        val (faltan, listos) = l.partition { !it.hecho && (it.origen == Origen.HABITO || it.origen == Origen.TAREA) }
        // De un hábito con varias horas perdidas basta la última: al marcarla sale la anterior.
        val visibles = faltan.filter { e -> e.origen != Origen.HABITO || faltan.last { it.origen == Origen.HABITO && it.refId == e.refId } === e }.map { e ->
            val veces = faltan.count { it.origen == e.origen && it.refId == e.refId }
            Renglon.Cosa(if (veces > 1 && e.origen == Origen.HABITO) e.copy(nota = "Faltan $veces") else e, pasado = true, aunPuedes = true)
        }
        val hechos: List<Renglon> = when {
            op.pasado == LugarPasado.FALTA || listos.isEmpty() -> emptyList()
            op.juntar && listos.size > 1 -> listOf(Renglon.Juntos(clave, titulo, resumen(listos), listos))
            else -> listos.map { Renglon.Cosa(it, pasado = true) }
        }
        if (hechos.firstOrNull() is Renglon.Juntos) return hechos + visibles
        return (hechos + visibles).sortedBy { (it as Renglon.Cosa).e.inicio }
    }

    /** 2 clases, 1 hábito hecho. */
    fun resumen(l: List<Elemento>): String {
        fun cuantos(uno: String, varios: String, f: (Elemento) -> Boolean) = l.count(f).let { if (it == 0) "" else if (it == 1) "1 $uno" else "$it $varios" }
        return listOf(
            cuantos("clase", "clases") { it.tipo == TipoFijo.CLASE && !it.omitido },
            if (l.any { it.tipo == TipoFijo.TRABAJO && !it.omitido }) "trabajo" else "",
            cuantos("horario", "horarios") { it.tipo == TipoFijo.OTRO && !it.omitido },
            cuantos("evento", "eventos") { it.origen == Origen.EVENTO },
            cuantos("hábito hecho", "hábitos hechos") { it.origen == Origen.HABITO },
            cuantos("tarea hecha", "tareas hechas") { it.origen == Origen.TAREA },
        ).filter { it.isNotEmpty() }.let { partes ->
            // Con muchas cosas distintas no cabe todo en un renglón.
            if (partes.size > 2) partes.map { it.replace(Regex(" hech[oa]s?$"), "") } else partes
        }.joinToString(", ").ifEmpty { "Nada pendiente" }
    }
}
