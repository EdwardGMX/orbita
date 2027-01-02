package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Un registro mientras se corrige: a qué hora empezó, cuánto duró o cuánto fue. */
data class Rato(
    val registro: Registro,
    /** Minuto del día en que empezó, o null si no se sabe. */
    val inicio: Int?,
    val segundos: Long,
    val valor: Double,
    /** Se mide en tiempo. Si no, es una cantidad o una marca. */
    val deTiempo: Boolean,
    val tocado: Boolean = false,
    /** Cuándo estuvo en pausa, en segundos desde que empezó. */
    val pausas: List<LongRange> = emptyList(),
) {
    val minutos: Int get() = Math.round(segundos / 60.0).toInt()

    /** Cuánto duraron las pausas. */
    val pausado: Long get() = pausas.sumOf { it.last - it.first }
    val fin: Int? get() = inicio?.plus(Math.round((segundos + pausado) / 60.0).toInt())
}

/** Lo que se puede cambiar en lo registrado de un día. Nada se guarda hasta que la persona lo pide. */
object Correcciones {
    private const val TOPE = MINUTOS_DIA + 12 * 60

    fun ratos(h: Habito, dia: Long, registros: List<Registro>, tramos: List<Tramo>, zona: ZoneId = ZoneId.systemDefault()): List<Rato> =
        registros.map { r ->
            val medido = mideTiempo(h)
            val deTiempo = medido || r.segundos > 0
            val inicio = when {
                r.inicio > 0 -> minuto(r.inicio, dia, zona)
                medido && r.segundos == 0L -> horaDelTramo(r, dia, tramos, zona)
                else -> null
            }
            Rato(r, inicio, if (medido) Math.round(r.valor * Unidades.de(h.unidad).segundos) else r.segundos, r.valor, deTiempo, pausas = if (r.inicio > 0) Medidos.pausas(r.pausas) else emptyList())
        }.sortedWith(compareBy({ it.inicio ?: horaDeMarca(it.registro, dia, zona) ?: Int.MAX_VALUE }, { it.registro.id }))

    fun mideTiempo(h: Habito): Boolean = h.tipo == TipoHabito.MEDIBLE && Unidades.esTiempo(h.unidad)

    /** A qué hora se anotó algo, si fue el mismo día. */
    fun horaDeMarca(r: Registro, dia: Long, zona: ZoneId = ZoneId.systemDefault()): Int? =
        if (r.momento <= 0) null else minuto(r.momento, dia, zona).takeIf { it in 0 until MINUTOS_DIA }

    /** La hora del horario que se marcó como hecho. Si se marcó antes de que llegara esa hora, no se sabe cuándo fue. */
    fun horaDelTramo(r: Registro, dia: Long, tramos: List<Tramo>, zona: ZoneId = ZoneId.systemDefault()): Int? {
        val inicio = tramos.firstOrNull { r.tramo >= 0 && it.indice == r.tramo }?.inicio ?: return null
        val marca = horaDeMarca(r, dia, zona)
        return inicio.takeIf { marca == null || it <= marca }
    }

    private fun minuto(ms: Long, dia: Long, zona: ZoneId): Int =
        ChronoUnit.MINUTES.between(LocalDate.ofEpochDay(dia).atStartOfDay(), LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zona)).toInt()

    /** Un rato que va de [inicio] a [largo] segundos después. Solo quedan las pausas que siguen adentro. */
    private fun recortar(r: Rato, inicio: Int, largo: Long, pausas: List<LongRange>): Rato? {
        val quedan = pausas.filter { it.first > 0 && it.last < largo }
        val segundos = largo - quedan.sumOf { it.last - it.first }
        return if (segundos < 60) null else r.copy(inicio = inicio, segundos = segundos, pausas = quedan, tocado = true)
    }

    /** Cambia cuándo empezó sin cambiar cuándo terminó. */
    fun empezar(r: Rato, minuto: Int): Rato {
        val a = r.inicio ?: return r
        val corrido = (minuto - a) * 60L
        return if (minuto < 0) r else recortar(r, minuto, r.segundos + r.pausado - corrido, r.pausas.map { it.first - corrido..it.last - corrido }) ?: r
    }

    /** Cambia cuándo terminó. Una hora anterior al inicio es del día siguiente. */
    fun terminar(r: Rato, minuto: Int): Rato {
        val a = r.inicio ?: return r
        val fin = r.fin ?: return r
        return if (minuto > TOPE || minuto <= a) r else recortar(r, a, r.segundos + r.pausado + (minuto - fin) * 60L, r.pausas) ?: r
    }

    /** Elige a qué hora empezó. Si es después de que terminó, se recorre todo el rato. */
    fun mover(r: Rato, minuto: Int): Rato {
        val fin = r.fin ?: return r
        return if (minuto < fin) empezar(r, minuto) else r.copy(inicio = minuto, tocado = true)
    }

    /** Deja un rato sin hora en cierta cantidad de minutos. */
    fun durar(r: Rato, minutos: Int): Rato = if (minutos in 1..MINUTOS_DIA) r.copy(segundos = minutos * 60L, tocado = true) else r

    /** Le pone hora a un rato que no la tenía, terminando cuando se anotó. */
    fun ponerHora(r: Rato, dia: Long, zona: ZoneId = ZoneId.systemDefault()): Rato {
        val fin = horaDeMarca(r.registro, dia, zona) ?: (MINUTOS_DIA / 2)
        return r.copy(inicio = (fin - r.minutos).coerceAtLeast(0) / 5 * 5, tocado = true)
    }

    fun cantidad(r: Rato, valor: Double): Rato = if (valor > 0) r.copy(valor = valor, tocado = true) else r

    /** Un rato de media hora después del último, o que termina ahora si es hoy y todavía no hay ninguno. */
    fun nuevoRato(h: Habito, dia: Long, l: List<Rato>, ahora: Int?): Rato {
        val ultimo = l.mapNotNull { it.fin }.maxOrNull()
        val inicio = when {
            ultimo != null -> ultimo + 30
            ahora != null -> ahora - 30
            else -> 10 * 60
        }.let { if (ahora != null) minOf(it, ahora - 30) else it }.coerceIn(0, MINUTOS_DIA - 30) / 5 * 5
        val valor = if (h.tipo == TipoHabito.MEDIBLE) 0.0 else 1.0
        return Rato(Registro(habitoId = h.id, dia = dia, valor = valor), inicio, 30 * 60, valor, deTiempo = true, tocado = true)
    }

    fun nuevaCantidad(h: Habito, dia: Long, valor: Double): Rato =
        Rato(Registro(habitoId = h.id, dia = dia, valor = valor), null, 0, valor, deTiempo = false, tocado = true)

    /** Lo que se guarda. Lo que no se tocó queda idéntico, con todo y sus segundos. */
    fun registro(h: Habito, dia: Long, r: Rato, ahora: Long, zona: ZoneId = ZoneId.systemDefault()): Registro {
        if (!r.tocado) return r.registro
        val base = if (r.registro.momento == 0L) r.registro.copy(momento = ahora) else r.registro
        if (!r.deTiempo) return base.copy(valor = r.valor)
        val porUnidad = if (mideTiempo(h)) Unidades.de(h.unidad).segundos else 0
        val inicio = r.inicio?.let { LocalDate.ofEpochDay(dia).atStartOfDay().plusMinutes(it.toLong()).atZone(zona).toInstant().toEpochMilli() } ?: 0
        return base.copy(
            valor = if (porUnidad > 0) r.segundos.toDouble() / porUnidad else r.valor,
            segundos = if (r.inicio != null || r.registro.segundos > 0) r.segundos else 0,
            inicio = inicio,
            pausas = Medidos.texto(r.pausas),
        )
    }
}
