package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.CambioDia
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.TipoHabito
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.min

/** Un horario concreto de un hábito en un día, ya con los cambios de ese día aplicados. */
data class Tramo(
    val indice: Int,
    val inicio: Int,
    val duracion: Int,
    val hecho: Boolean,
    val omitido: Boolean,
    val movido: Boolean,
) {
    val fin: Int get() = inicio + duracion
    val pendiente: Boolean get() = !hecho && !omitido
}

/** Cómo va un hábito en un día. */
data class DiaHabito(
    val habito: Habito,
    val dia: Long,
    /** Si ese día de la semana le corresponde. */
    val toca: Boolean,
    val omitido: Boolean,
    val valor: Double,
    val meta: Double,
    val tramos: List<Tramo>,
    val cumplido: Boolean,
    val progreso: Float,
    val segundos: Long,
) {
    val varios: Boolean get() = tramos.size > 1
    val hechos: Int get() = tramos.count { it.hecho }
    val siguiente: Tramo? get() = tramos.firstOrNull { it.pendiente }
    val medible: Boolean get() = habito.tipo == TipoHabito.MEDIBLE

    /** Ya no queda nada por marcar: el botón sirve para quitar lo último. Sin meta siempre se puede sumar más. */
    val lleno: Boolean get() = cumplido && siguiente == null && !(medible && meta <= 0)

    /** El botón suma una cantidad en vez de marcar un horario. */
    val suma: Boolean get() = medible && !lleno && (!varios || siguiente == null)

    /** Si el anillo se dibuja por horarios. Cuando ya se hicieron todos y aún falta para la meta, se ve el avance. */
    val porTramos: Boolean get() = varios && (cumplido || siguiente != null)
}

data class Racha(val actual: Int, val mejor: Int, val enSemanas: Boolean) {
    fun unidad(n: Int = actual): String = when {
        enSemanas -> if (n == 1) "semana" else "semanas"
        else -> if (n == 1) "día" else "días"
    }
}

/** Qué días tocaba un hábito desde cierta fecha. */
data class Vigencia(val desde: Long, val frecuencia: Frecuencia, val dias: Int, val veces: Int)

object Reglas {
    private const val MARGEN = 1e-6

    /** Se guarda como meta cuando no hay: cualquier cantidad la alcanza. */
    const val SIN_META = 1e-5
    private val vigencias = ConcurrentHashMap<String, List<Vigencia>>()

    // --- Días que tocan ---

    fun vigenciasDe(h: Habito): List<Vigencia> {
        if (h.historia.isBlank()) return listOf(Vigencia(Long.MIN_VALUE, h.frecuencia, h.dias, h.vecesSemana))
        return vigencias.getOrPut(h.historia) {
            h.historia.split(';').mapNotNull { parte ->
                val c = parte.split('|')
                if (c.size != 4) null
                else Vigencia(c[0].toLong(), Frecuencia.valueOf(c[1]), c[2].toInt(), c[3].toInt())
            }.sortedBy { it.desde }
        }
    }

    fun vigenciaEn(h: Habito, dia: Long): Vigencia {
        val lista = vigenciasDe(h)
        return lista.lastOrNull { it.desde <= dia } ?: lista.first()
    }

    /** Guarda en el hábito editado qué días tenía antes, para que el pasado se evalúe como era. */
    fun conHistoria(antes: Habito, despues: Habito, hoy: Long): Habito {
        val igual = antes.frecuencia == despues.frecuencia &&
            (if (antes.frecuencia == Frecuencia.DIAS) antes.dias == despues.dias else antes.vecesSemana == despues.vecesSemana)
        if (igual) return despues.copy(historia = antes.historia)
        val previas = vigenciasDe(antes).filter { it.desde < hoy }
        val todas = previas + Vigencia(if (previas.isEmpty()) Long.MIN_VALUE else hoy, despues.frecuencia, despues.dias, despues.vecesSemana)
        return despues.copy(historia = todas.joinToString(";") { "${it.desde}|${it.frecuencia}|${it.dias}|${it.veces}" })
    }

    fun toca(h: Habito, dia: Long): Boolean {
        val v = vigenciaEn(h, dia)
        return v.frecuencia == Frecuencia.VECES_SEMANA || (v.dias shr Fechas.diaSemana(dia)) and 1 == 1
    }

    fun primerDia(datos: Datos, h: Habito): Long {
        val primero = datos.registros[h.id]?.keys?.minOrNull() ?: return h.creado
        return min(primero, h.creado)
    }

    // --- Horarios ---

    /** Los horarios que valen en un día. Cada día de la semana puede tener los suyos. */
    fun delDia(horarios: List<Horario>, dia: Long): List<Horario> = delDiaSemana(horarios, Fechas.diaSemana(dia))

    fun delDiaSemana(horarios: List<Horario>, indice: Int): List<Horario> =
        if (porDia(horarios)) horarios.filter { it.dia == indice } else horarios

    fun porDia(horarios: List<Horario>): Boolean = horarios.any { it.dia != Horario.CADA_DIA }

    /**
     * Con horas distintas cada día, la meta de un hábito de tiempo es lo que duran los horarios de ese día.
     * null si la meta es la misma siempre.
     */
    fun metaPorHorario(h: Habito, horarios: List<Horario>): Double? {
        val porUnidad = Unidades.de(h.unidad).segundos
        if (h.tipo != TipoHabito.MEDIBLE || h.meta <= 0 || h.modo != ModoHorario.EXACTA || porUnidad == 0) return null
        if (!porDia(horarios) || horarios.any { it.duracion <= 0 }) return null
        return horarios.sumOf { it.duracion } * 60.0 / porUnidad
    }

    /** Inicio y duración de cada horario, tal como se configuró. */
    fun horariosBase(h: Habito, horarios: List<Horario>): List<Pair<Int, Int>> = when (h.modo) {
        ModoHorario.EXACTA -> horarios.sortedBy { it.inicio }.map { it.inicio to it.duracion }
        ModoHorario.CADA -> horasCada(h.cadaDesde, h.cadaHasta, h.cadaMin).map { it to 0 }
        else -> emptyList()
    }

    fun horasCada(desde: Int, hasta: Int, cada: Int): List<Int> {
        val paso = cada.coerceAtLeast(15)
        return generateSequence(desde) { it + paso }.takeWhile { it <= hasta }.toList()
    }

    /** Cuánto suma a la meta marcar un horario. Con tiempo usa su duración; si no, reparte la meta. */
    fun porcion(h: Habito, base: List<Pair<Int, Int>>, indice: Int, meta: Double = h.meta): Double {
        if (h.tipo != TipoHabito.MEDIBLE) return 1.0
        if (base.size <= 1) return if (meta > 0) meta else h.paso
        val porUnidad = Unidades.de(h.unidad).segundos
        val duracion = base.getOrNull(indice)?.second ?: 0
        if (porUnidad > 0 && duracion > 0) return duracion * 60.0 / porUnidad
        return if (meta > 0) meta / base.size else h.paso
    }

    /** Lo que se pide en un día. Con meta libre basta cualquier cantidad. */
    fun metaDe(h: Habito, delDia: List<Horario> = emptyList()): Double = when {
        h.tipo != TipoHabito.MEDIBLE -> 1.0
        h.meta > 0 -> metaPorHorario(h, delDia) ?: h.meta
        else -> SIN_META
    }

    /** La meta de un día para mostrarla, o 0 si es libre. */
    fun metaVisible(datos: Datos, h: Habito, dia: Long): Double =
        if (h.tipo != TipoHabito.MEDIBLE || h.meta <= 0) 0.0 else metaDe(h, delDia(datos.horariosDe(h.id), dia))

    /** Cuántos horarios hacen falta para que el día cuente, o [Registro.POR_CANTIDAD] si se decide por la meta. */
    fun necesarios(h: Habito, horarios: List<Horario>, registros: List<Registro>, cambios: List<CambioDia>): Int {
        val base = horariosBase(h, horarios)
        if (base.size <= 1 || h.regla == ReglaDia.META && h.tipo == TipoHabito.MEDIBLE) return Registro.POR_CANTIDAD
        val exigibles = base.indices.count { i -> registros.any { it.tramo == i } || cambios.none { it.tramo == i && it.omitido } }
        return (if (h.regla == ReglaDia.AL_MENOS) min(h.reglaN, exigibles) else exigibles).coerceAtLeast(1)
    }

    // --- Evaluar un día ---

    fun evaluar(datos: Datos, h: Habito, dia: Long): DiaHabito =
        evaluar(h, dia, delDia(datos.horariosDe(h.id), dia), datos.registrosDe(h.id, dia), datos.cambiosDe(h.id, dia))

    /** [horarios] son solo los de ese día. */
    fun evaluar(
        h: Habito,
        dia: Long,
        horarios: List<Horario>,
        registros: List<Registro>,
        cambios: List<CambioDia>,
    ): DiaHabito {
        val valor = registros.sumOf { it.valor }
        val pedido = registros.lastOrNull { it.meta > 0 }?.meta ?: metaDe(h, horarios)
        val meta = if (pedido <= SIN_META) 0.0 else pedido
        val lograda = valor > 0 && valor >= pedido - MARGEN
        val base = horariosBase(h, horarios)
        val varios = base.size > 1
        val tramos = base.mapIndexed { i, (inicio, duracion) ->
            val cambio = cambios.firstOrNull { it.tramo == i }
            Tramo(
                indice = i,
                inicio = cambio?.inicio ?: inicio,
                duracion = duracion,
                hecho = registros.any { it.tramo == i } || (!varios && lograda),
                omitido = cambio?.omitido == true,
                movido = cambio?.inicio != null,
            )
        }.sortedBy { it.inicio }

        // Se respeta lo que pedía el hábito cuando se registró, aunque después se haya partido en más horarios.
        val faltaban = registros.lastOrNull { it.necesarios != 0 }?.necesarios ?: necesarios(h, horarios, registros, cambios)
        val porCantidad = faltaban == Registro.POR_CANTIDAD
        val marcados = registros.filter { it.tramo >= 0 }.distinctBy { it.tramo }.size
        val cumplido = if (porCantidad) lograda else marcados >= faltaban
        val progreso = when {
            cumplido -> 1f
            !porCantidad -> marcados.toFloat() / faltaban
            h.tipo == TipoHabito.MEDIBLE && meta > 0 -> (valor / meta).toFloat()
            else -> 0f
        }.coerceIn(0f, 1f)
        val omitido = !cumplido && (
            cambios.any { it.tramo == Registro.SIN_TRAMO && it.omitido } ||
                (tramos.isNotEmpty() && tramos.all { it.omitido })
            )
        return DiaHabito(h, dia, toca(h, dia), omitido, valor, meta, tramos, cumplido, progreso, registros.sumOf { it.segundos })
    }

    /** Lo que se marca con un toque: el pendiente más reciente que ya tocaba, o el primero que viene. */
    fun queMarcar(e: DiaHabito, minuto: Int?): Tramo? {
        val pendientes = e.tramos.filter { it.pendiente }
        if (minuto == null) return pendientes.firstOrNull()
        return pendientes.lastOrNull { it.inicio <= minuto + 30 } ?: pendientes.firstOrNull()
    }

    /** El siguiente que todavía no pasa, o null si ya pasaron todos. */
    fun proximo(e: DiaHabito, minuto: Int?): Tramo? = e.tramos.firstOrNull { it.pendiente && (minuto == null || it.fin >= minuto) }

    /** El horario pendiente que más se acerca a este momento, si está a menos de tres horas. */
    fun tramoCercano(e: DiaHabito, minuto: Int): Int {
        if (!e.varios) return if (e.tramos.isEmpty()) Registro.SIN_TRAMO else 0
        return e.tramos.filter { it.pendiente }
            .minByOrNull { if (minuto in it.inicio..it.fin) 0 else min(abs(it.inicio - minuto), abs(it.fin - minuto)) }
            ?.takeIf { minuto in it.inicio - 180..it.fin + 180 }?.indice ?: Registro.SIN_TRAMO
    }

    // --- Rachas ---

    fun racha(datos: Datos, h: Habito, hoy: Long, inicioSemana: Int = 0): Racha =
        if (h.frecuencia == Frecuencia.VECES_SEMANA) rachaSemanas(datos, h, hoy, inicioSemana) else rachaDias(datos, h, hoy)

    private fun rachaDias(datos: Datos, h: Habito, hoy: Long): Racha {
        var mejor = 0
        var corrida = 0
        for (dia in primerDia(datos, h)..hoy) {
            val e = evaluar(datos, h, dia)
            when {
                e.cumplido -> corrida++
                !e.toca || e.omitido || dia == hoy -> Unit
                vigenciaEn(h, dia).frecuencia == Frecuencia.VECES_SEMANA -> Unit
                else -> corrida = 0
            }
            if (corrida > mejor) mejor = corrida
        }
        return Racha(corrida, mejor, enSemanas = false)
    }

    private fun rachaSemanas(datos: Datos, h: Habito, hoy: Long, inicioSemana: Int): Racha {
        var mejor = 0
        var corrida = 0
        val primera = inicioDeSemana(primerDia(datos, h), inicioSemana)
        val actual = inicioDeSemana(hoy, inicioSemana)
        var lunes = primera
        while (lunes <= actual) {
            val hechos = (lunes..lunes + 6).count { it <= hoy && evaluar(datos, h, it).cumplido }
            val omitidos = (lunes..lunes + 6).count { it <= hoy && evaluar(datos, h, it).omitido }
            val v = vigenciaEn(h, lunes + 6)
            val necesarios = if (v.frecuencia == Frecuencia.VECES_SEMANA) v.veces else Integer.bitCount(v.dias)
            when {
                hechos >= necesarios.coerceAtLeast(1) -> corrida++
                lunes == actual || omitidos == 7 -> Unit
                else -> corrida = 0
            }
            if (corrida > mejor) mejor = corrida
            lunes += 7
        }
        return Racha(corrida, mejor, enSemanas = true)
    }

    /** Primer día de la semana de [dia]. inicio 0 es lunes y 6 es domingo. */
    fun inicioDeSemana(dia: Long, inicio: Int = 0): Long = dia - Math.floorMod(Fechas.diaSemana(dia) - inicio, 7)

    /** Días cumplidos en la semana de [dia], para los hábitos de cierto número de veces. */
    fun hechosEnSemana(datos: Datos, h: Habito, dia: Long, inicioSemana: Int = 0): Int {
        val inicio = inicioDeSemana(dia, inicioSemana)
        return (inicio..inicio + 6).count { evaluar(datos, h, it).cumplido }
    }

    /** Si hoy cuenta para el total del día: los de veces por semana dejan de pedirse al llegar a la meta. */
    fun cuentaHoy(datos: Datos, h: Habito, hoy: Long, inicioSemana: Int = 0): Boolean {
        val e = evaluar(datos, h, hoy)
        if (e.cumplido) return true
        if (!e.toca || e.omitido) return false
        return h.frecuencia == Frecuencia.DIAS || hechosEnSemana(datos, h, hoy, inicioSemana) < h.vecesSemana
    }

    // --- Porcentajes ---

    /** De 0 a 1, o null si en ese periodo no tocaba. El día de hoy solo cuenta si ya lo cumpliste. */
    fun cumplimiento(datos: Datos, h: Habito, desde: Long, hasta: Long, hoy: Long, inicioSemana: Int = 0): Float? {
        val a = maxOf(desde, primerDia(datos, h))
        val b = min(hasta, hoy)
        if (a > b) return null
        var logrados = 0.0
        var esperados = 0.0
        var semana = inicioDeSemana(a, inicioSemana)
        while (semana <= b) {
            val dias = maxOf(semana, a)..min(semana + 6, b)
            val v = vigenciaEn(h, dias.last)
            if (v.frecuencia == Frecuencia.VECES_SEMANA) {
                val hechos = dias.count { evaluar(datos, h, it).cumplido }
                val validos = dias.count { it != hoy && !evaluar(datos, h, it).omitido }
                logrados += min(hechos, v.veces)
                esperados += maxOf(v.veces * validos / 7.0, min(hechos, v.veces).toDouble())
            } else {
                for (dia in dias) {
                    val e = evaluar(datos, h, dia)
                    if (e.cumplido) {
                        logrados++
                        esperados++
                    } else if (e.toca && !e.omitido && dia != hoy) esperados++
                }
            }
            semana += 7
        }
        if (esperados <= 0.0) return null
        return (logrados / esperados).toFloat().coerceIn(0f, 1f)
    }
}
