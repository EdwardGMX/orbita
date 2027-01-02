package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Cuándo se hizo de verdad un hábito: uno o varios ratos que van juntos. */
data class Medido(
    /** De qué minuto a qué minuto fue cada rato, en orden. */
    val ratos: List<Pair<Int, Int>>,
    /** Lo que se hizo, sin contar las pausas. */
    val segundos: Long,
    /** Solo se sabe cuánto duró y cuándo se anotó. */
    val anotado: Boolean = false,
    /** El cronómetro sigue puesto, corriendo o en pausa. */
    val vivo: Boolean = false,
    /** Todavía falta para la meta del día. */
    val parcial: Boolean = false,
    /** Con los ratos y sus pausas, o solo cuánto fue en total. */
    val detalle: Boolean = true,
    /** El rango en que se podía hacer, para su línea de la derecha. */
    val rango: Pair<Int, Int>? = null,
) {
    val inicio: Int get() = ratos.first().first
    val fin: Int get() = ratos.last().second

    /** Si se dibuja la barrita con sus ratos. */
    val conPausas: Boolean get() = detalle && ratos.size > 1

    /** El cronómetro lleva al menos un minuto detenido. */
    fun detenido(ahora: Int): Boolean = vivo && fin < ahora - 1

    /** 45 min, 1 h 12 o 40 s */
    val total: String get() = if (segundos in 1..59) Fechas.sesion(segundos) else Fechas.breve(minutos)
    val minutos: Int get() = Math.round(segundos / 60.0).toInt()
}

/** Lo que se midió de un hábito en un día. */
class DiaDeRatos(
    val grupos: List<Medido>,
    /** Lo que se anotó por duración, puesto justo antes de anotarse. */
    val anotados: List<Medido>,
    /** Los segundos que se anotaron otro día, así que no se sabe a qué hora fueron. */
    val sinCuando: Long = 0,
) {
    val vacio: Boolean get() = grupos.isEmpty() && anotados.isEmpty()
}

/** Lo que va en el horario y lo que se queda sin hora, ya con el tiempo medido. */
class AgendaMedida(
    val elementos: List<Elemento>,
    /** Lo hecho que no tiene lugar en el horario, porque no se sabe cuándo fue. */
    private val sinHora: List<Elemento> = emptyList(),
    /** Los hábitos libres que ya se ven en el horario y no hace falta repetir. */
    private val colocados: Set<Long> = emptySet(),
) {
    /** Lo que no tiene hora, sin repetir lo que ya está en el horario. */
    fun sueltos(s: Sueltos): Sueltos {
        if (sinHora.isEmpty() && colocados.isEmpty()) return s
        fun de(x: Suelto) = if (x.elemento.origen == Origen.HABITO) sinHora.firstOrNull { it.refId == x.elemento.refId } else null
        val lista = s.lista.filter { it.elemento.origen != Origen.HABITO || it.elemento.refId !in colocados }.map { x -> de(x)?.let { x.copy(elemento = it) } ?: x }
        val nuevos = sinHora.filter { e -> lista.none { it.elemento === e } }.map { Suelto(it, false) }
        val (habitos, tareas) = lista.partition { it.elemento.origen == Origen.HABITO }
        return s.copy(lista = habitos + nuevos + tareas)
    }
}

object Medidos {
    /** Con una hora o menos entre uno y otro, los ratos se juntan. */
    private const val JUNTOS = 3600L
    private const val DIA = MINUTOS_DIA * 60L

    /** Un pedazo de tiempo en segundos del día. */
    private class Trozo(val a: Long, val b: Long, val segundos: Long = b - a, val vivo: Boolean = false)

    /** Las pausas se guardan como segundos desde el inicio: «600-1800;2400-2460». */
    fun pausas(texto: String): List<LongRange> = texto.split(';').mapNotNull { p ->
        val n = p.split('-').mapNotNull { it.toLongOrNull() }
        if (n.size == 2 && n[1] > n[0] && n[0] >= 0) n[0]..n[1] else null
    }.sortedBy { it.first }

    fun texto(pausas: List<LongRange>): String = pausas.joinToString(";") { "${it.first}-${it.last}" }

    /** Cuántos segundos estuvo en pausa un registro. */
    fun enPausa(r: Registro): Long = pausas(r.pausas).sumOf { it.last - it.first }

    private fun segundoDel(dia: Long, ms: Long, zona: ZoneId): Long =
        ChronoUnit.SECONDS.between(LocalDate.ofEpochDay(dia).atStartOfDay(), LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zona))

    /** Los ratos de un registro con hora, partidos en cada pausa. */
    private fun trozos(r: Registro, dia: Long, zona: ZoneId): List<Trozo> {
        val cero = segundoDel(dia, r.inicio, zona)
        val vivo = r.id == EN_VIVO
        val salida = mutableListOf<Trozo>()
        var desde = 0L
        var quedan = r.segundos
        for (p in pausas(r.pausas)) {
            val largo = minOf(p.first - desde, quedan)
            if (largo > 0) salida += Trozo(cero + desde, cero + desde + largo, vivo = vivo)
            quedan -= largo.coerceAtLeast(0)
            desde = p.last
        }
        if (quedan > 0 || salida.isEmpty()) salida += Trozo(cero + desde, cero + desde + quedan, vivo = vivo)
        return salida
    }

    private fun porUnidad(h: Habito): Int = if (h.tipo == TipoHabito.MEDIBLE) Unidades.de(h.unidad).segundos else 0

    /** Junta los ratos de un día. Un toque de 5 minutos cuenta como los 5 minutos de antes de tocar. */
    fun delDia(h: Habito, dia: Long, registros: List<Registro>, cumplido: Boolean, zona: ZoneId = ZoneId.systemDefault()): DiaDeRatos {
        val u = porUnidad(h)
        fun anotadoA(r: Registro) = if (r.momento <= 0) null else segundoDel(dia, r.momento, zona).takeIf { it in 0 until DIA }

        val conHora = registros.filter { it.inicio > 0 && it.segundos > 0 }.flatMap { trozos(it, dia, zona) }.filter { it.b > 0 && it.a < DIA }
        // Una palomita en un horario no dice cuánto se midió. Las cantidades sueltas sí, si son de tiempo.
        val cantidades = registros.filter { it.inicio <= 0 && it.segundos <= 0 && it.tramo < 0 && u > 0 && it.valor > Reglas.SIN_META * 2 }
        val (toques, grandes) = cantidades.partition { it.valor <= h.paso + 1e-6 }
        val sueltos = toques.mapNotNull { r -> anotadoA(r)?.let { it to Math.round(r.valor * u) } }.sortedBy { it.first }
        // Varios toques seguidos se acomodan uno detrás de otro, para que quepa todo lo que suman.
        val puestos = mutableListOf<Trozo>()
        for ((momento, largo) in sueltos.asReversed()) {
            val b = minOf(momento, puestos.lastOrNull()?.a ?: Long.MAX_VALUE)
            puestos += Trozo(b - largo, b)
        }

        val porDuracion = registros.filter { it.inicio <= 0 && it.segundos > 0 }.map { it to it.segundos }
        // Si solo se palomeó, el hábito se queda como cualquier otro que ya está hecho.
        val palomeado = cumplido && conHora.isEmpty() && puestos.isEmpty() && porDuracion.isEmpty()
        val notas = if (palomeado) emptyList() else porDuracion + grandes.map { it to Math.round(it.valor * u) }

        return DiaDeRatos(
            juntar(conHora + puestos),
            notas.mapNotNull { (r, s) -> anotadoA(r)?.let { Trozo(it - s, it, s) } }.let(::encimar),
            notas.sumOf { (r, s) -> if (anotadoA(r) == null) s else 0L },
        )
    }

    private fun juntar(l: List<Trozo>): List<Medido> {
        val grupos = mutableListOf<MutableList<Trozo>>()
        var fin = Long.MIN_VALUE
        for (t in l.sortedWith(compareBy({ it.a }, { it.b }))) {
            if (grupos.isEmpty() || t.a - fin > JUNTOS) grupos += mutableListOf(t) else grupos.last() += t
            fin = maxOf(if (grupos.last().size == 1) t.b else fin, t.b)
        }
        return grupos.map { g ->
            val total = g.sumOf { it.segundos }
            val ratos = mutableListOf<Pair<Int, Int>>()
            for (t in g) {
                val a = Math.floorDiv(t.a + 30, 60L).toInt().coerceIn(0, MINUTOS_DIA - 1)
                val b = Math.floorDiv(t.b + 30, 60L).toInt().coerceAtLeast(a + 1)
                val previo = ratos.lastOrNull()
                if (previo != null && a <= previo.second) ratos[ratos.lastIndex] = previo.first to maxOf(previo.second, b) else ratos += a to b
            }
            // Si dos cosas se encimaron, el rango no puede ser más corto que lo que suman.
            val faltan = Math.round(total / 60.0).toInt() - (ratos.last().second - ratos.first().first)
            if (faltan > 0) ratos[0] = (ratos[0].first - faltan).coerceAtLeast(0) to ratos[0].second
            Medido(ratos, total, vivo = g.any { it.vivo })
        }
    }

    /** Lo anotado por duración no se junta con otros ratos. Solo se suma lo que se anotó casi a la vez. */
    private fun encimar(l: List<Trozo>): List<Medido> {
        val salida = mutableListOf<Trozo>()
        for (t in l.sortedBy { it.b }) {
            val previo = salida.lastOrNull()
            if (previo != null && t.a < previo.b) {
                val s = previo.segundos + t.segundos
                salida[salida.lastIndex] = Trozo(t.b - s, t.b, s)
            } else salida += t
        }
        return salida.map { t ->
            val b = Math.floorDiv(t.b + 30, 60L).toInt()
            // Sin recortar: si empezaría antes de la medianoche, no cabe.
            Medido(listOf(b - Math.round(t.segundos / 60.0).toInt().coerceAtLeast(1) to b), t.segundos, anotado = true)
        }
    }

    /** El identificador de lo que el cronómetro lleva y aún no se guarda. */
    const val EN_VIVO = -1L

    /** Nada termina después de esta hora: los segundos redondeados no lo dejan del otro lado de la línea. */
    private fun hastaAhora(x: Medido, ahora: Int): Medido =
        if (x.fin <= ahora) x else x.copy(ratos = x.ratos.filter { it.first < ahora }.map { (a, b) -> a to minOf(b, ahora) }.ifEmpty { listOf((ahora - 1).coerceAtLeast(0) to ahora.coerceAtLeast(1)) })

    private fun faltaDe(h: Habito, e: DiaHabito): String {
        val falta = e.meta - e.valor
        val u = porUnidad(h)
        if (u > 0) return Fechas.conVerbo("Falta", Math.ceil(falta * u / 60 - 0.01).toInt().coerceAtLeast(1))
        return "Falta${if (falta > 1) "n" else ""} ${Unidades.cantidad(Math.round(falta * 100) / 100.0, h.unidad)}"
    }

    /**
     * Cambia cada hábito por lo que de verdad pasó ese día.
     *
     * Con [detallada] se ven sus ratos y sus pausas, y aparte lo que falta. Sin ella hay una sola tarjeta por hábito:
     * donde se le dedicó más tiempo si ya está, o delante de la hora si quedó a medias.
     * [ahora] es null si no es hoy, [vivo] es lo que lleva el cronómetro y [hayLibres] dice si se ve lo que no tiene hora.
     */
    fun aplicar(
        d: Datos, todo: List<Elemento>, dia: Long, ahora: Int?, detallada: Boolean, vivo: Registro? = null, hayLibres: Boolean = true, zona: ZoneId = ZoneId.systemDefault(),
    ): AgendaMedida {
        // Un cronómetro que empezó anoche también se ve hoy.
        val enVivo = vivo?.takeIf { ahora != null && it.dia in dia - 1..dia }
        fun medir(h: Habito, l: List<Registro>, cumplido: Boolean) = delDia(h, dia, l, cumplido, zona).let { r ->
            if (ahora == null) r else DiaDeRatos(r.grupos.map { hastaAhora(it, ahora) }, r.anotados.map { hastaAhora(it, ahora) }, r.sinCuando)
        }
        class Uno(val h: Habito, val e: DiaHabito, val registros: List<Registro>, val ratos: DiaDeRatos)

        val lista = d.activos.mapNotNull { h ->
            val guardados = d.registrosDe(h.id, dia)
            val registros = if (enVivo?.habitoId == h.id) guardados + enVivo else guardados
            if (registros.isEmpty()) null else Reglas.evaluar(d, h, dia).let { e -> Uno(h, e, registros, medir(h, registros, e.cumplido)) }
        }
        if (lista.isEmpty()) return AgendaMedida(todo)

        val ocupados = todo.filter { (it.origen == Origen.EVENTO || it.origen == Origen.FIJO) && it.forma == Forma.BLOQUE && !it.omitido && !it.contiene }.map { it.inicio to it.fin }.toMutableList()
        lista.forEach { x -> x.ratos.grupos.forEach { ocupados += it.inicio to it.fin } }
        /** Lo anotado por duración solo se pone si a esa hora no había otra cosa. */
        fun cabe(m: Medido) = m.inicio >= 0 && ocupados.none { it.first < m.fin && m.inicio < it.second }

        val salida = todo.toMutableList()
        val sinHora = mutableListOf<Elemento>()
        val colocados = mutableSetOf<Long>()
        for (x in lista) {
            val h = x.h
            val e = x.e
            val suyos = todo.filter { it.origen == Origen.HABITO && it.refId == h.id }
            val libre = h.modo == ModoHorario.LIBRE
            val corre = x.ratos.grupos.any { it.vivo }
            val aMedias = h.tipo == TipoHabito.MEDIBLE && !e.cumplido && e.meta > 0 && e.valor > Reglas.SIN_META * 2
            if (x.ratos.vacio && !aMedias && (!e.cumplido || x.registros.all { it.segundos == 0L })) continue

            val conLugar = x.ratos.grupos + x.ratos.anotados.filter { m -> cabe(m).also { if (it) ocupados += m.inicio to m.fin } }
            fun tarjeta(m: Medido, clave: String, tramo: Int = -1) = Elemento(
                clave, Origen.HABITO, Forma.BLOQUE, h.nombre, m.inicio, maxOf(if (m.vivo && ahora != null) ahora else m.fin, m.inicio + 1), h.color, true, h.icono, hecho = true, refId = h.id, tramo = tramo, dia = dia, medido = m,
            )

            val total = x.registros.sumOf { if (it.segundos > 0 || porUnidad(h) == 0) it.segundos else Math.round(it.valor * porUnidad(h)) }
            val nuevos = mutableListOf<Elemento>()
            val quitar = mutableSetOf<String>()

            val suyo = suyos.firstOrNull()
            val rango = suyo?.takeIf { it.forma == Forma.FRANJA }?.let { it.inicio to it.fin }

            // Lo que ya se hizo. Un horario que solo se palomeó se queda a su hora.
            fun puestoDe(t: Elemento): Medido? = medir(h, x.registros.filter { it.tramo == t.tramo && it.segundos > 0 && it.id != EN_VIVO }, true)
                .let { r -> r.grupos + r.anotados.filter { it in conLugar } }.maxByOrNull { it.segundos }
            if (detallada) {
                // El rango va en una sola, para poder quitarlo desde el cuadro de la hora.
                conLugar.forEachIndexed { i, m -> nuevos += tarjeta(m.copy(parcial = !e.cumplido, rango = rango.takeIf { i == 0 && e.cumplido && !corre }), "m${h.id}-$i") }
                if (e.varios) suyos.filter { it.hecho && puestoDe(it) != null }.forEach { quitar += it.clave }
                else if (e.cumplido && conLugar.isNotEmpty()) suyos.forEach { quitar += it.clave }
            } else {
                if (corre) {
                    nuevos += tarjeta(conLugar.first { it.vivo }.copy(detalle = false, parcial = !e.cumplido), "m${h.id}-0")
                    if (!e.varios) suyos.forEach { quitar += it.clave }
                }
                if (e.varios) for (t in suyos.filter { it.hecho }) {
                    val m = puestoDe(t) ?: continue
                    quitar += t.clave
                    nuevos += tarjeta(Medido(listOf(m.inicio to m.fin), x.registros.filter { it.tramo == t.tramo }.sumOf { it.segundos }, detalle = false), t.clave, t.tramo)
                } else if (e.cumplido && !corre) conLugar.maxByOrNull { it.segundos }?.let { m ->
                    suyos.forEach { quitar += it.clave }
                    nuevos += tarjeta(Medido(listOf(m.inicio to m.fin), total, detalle = false, rango = rango), suyo?.clave ?: "h${h.id}", suyo?.tramo ?: -1)
                }
            }
            if (libre && e.cumplido && !corre && nuevos.isNotEmpty()) colocados += h.id

            // Lo que se sabe que se hizo, pero no a qué hora. Si tenía una hora exacta y ya se cumplió, se queda en ella.
            val fuera = x.ratos.anotados - conLugar.toSet()
            val conSuHora = suyos.any { it.forma != Forma.FRANJA }
            val suelto = when {
                !hayLibres || conSuHora && e.cumplido && conLugar.isEmpty() || e.varios && conSuHora || corre && !detallada -> 0L
                detallada && !libre -> fuera.sumOf { it.segundos } + x.ratos.sinCuando
                e.cumplido && conLugar.isEmpty() && x.registros.any { it.segundos > 0 } -> total
                else -> 0L
            }
            if (suelto > 0) {
                if (e.cumplido && conLugar.isEmpty()) suyos.forEach { quitar += it.clave }
                val cuando = fuera.lastOrNull()?.fin
                val m = Medido(listOf((cuando ?: 0) to (cuando ?: 0)), suelto, anotado = cuando != null, parcial = !e.cumplido, detalle = detallada)
                val nota = if (detallada && cuando != null) "${m.total}, anotado a ${Fechas.conArticulo(cuando)}" else m.total
                sinHora += tarjeta(m, "s${h.id}").copy(forma = Forma.PUNTO, inicio = 0, fin = 0, nota = nota)
            }

            // Lo que falta.
            for (s in suyos) if (!s.hecho) {
                if (corre && (!e.varios || s.tramo == enVivo?.tramo)) quitar += s.clave
                else if (aMedias && !e.varios) {
                    quitar += s.clave
                    val falta = faltaDe(h, e)
                    val perdido = s.forma != Forma.FRANJA && ahora != null && s.inicio <= ahora
                    val paso = s.forma == Forma.FRANJA && ahora != null && s.fin <= ahora
                    val deCuando = if (detallada && paso) ParteDia.exacta(s)?.let { ", de la ${it.nombre.lowercase()}" } ?: "" else ""
                    nuevos += s.copy(
                        forma = if (perdido) Forma.FRANJA else s.forma, fin = if (perdido) maxOf(s.fin, s.inicio + 1) else s.fin, nota = falta + deCuando, hasta = if (perdido || paso) MINUTOS_DIA else 0,
                    )
                }
            }
            salida.removeAll { it.clave in quitar && it.origen == Origen.HABITO && it.refId == h.id }
            salida += nuevos
        }
        return AgendaMedida(salida.sortedWith(compareBy({ it.inicio }, { it.fin }, { it.clave })), sinHora, colocados)
    }
}
