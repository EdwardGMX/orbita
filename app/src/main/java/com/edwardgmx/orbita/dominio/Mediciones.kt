package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** Una barra de la gráfica: un día o un mes. */
data class BarraMedida(val etiqueta: String, val lectura: String, val valor: Double, val cumplida: Boolean, val futura: Boolean, val dia: Long)

/** Todo lo que se midió de un hábito en un periodo. */
data class Medicion(
    val total: Double,
    val titulo: String,
    val comparacion: String,
    val barras: List<BarraMedida>,
    /** La meta diaria, o 0 si no hay o cambia de un día a otro. */
    val meta: Double,
    val promedio: Double,
    val mejor: Double,
    /** Días o meses con algo registrado, de los que ya pasaron. */
    val activos: Int,
    val posibles: Int,
    /** Cuánto se hace en cada hora del día, de 0 a 1. */
    val horas: List<Float>,
    val frase: String,
    val desde: Long,
)

data class DiaMedido(val dia: Long, val segundos: Long, val filas: List<FilaMedida>)
data class FilaMedida(val habito: Habito, val registro: Registro, val nota: String, val valor: String)

object Mediciones {
    /** Los que se cuentan en tiempo. Los de sí o no también, cuando se cronometran. */
    fun esTiempo(h: Habito): Boolean = h.tipo != TipoHabito.MEDIBLE || Unidades.esTiempo(h.unidad)

    /** Hábitos con algo medido alguna vez. */
    fun medidos(datos: Datos): List<Habito> = datos.activos.filter { h -> datos.registros[h.id].orEmpty().values.any { l -> l.any { esMedida(h, it) } } }

    private fun esMedida(h: Habito, r: Registro): Boolean = r.segundos > 0 || h.tipo == TipoHabito.MEDIBLE && r.valor > Reglas.SIN_META

    /** Segundos si se mide en tiempo, o la cantidad en su unidad. */
    fun valor(datos: Datos, h: Habito, dia: Long): Double =
        if (esTiempo(h)) Estadisticas.segundosDe(datos, h, dia).toDouble() else datos.registrosDe(h.id, dia).sumOf { it.valor }

    /** 52.5 h, 40 min, 12 km o 8,000 pasos. */
    fun texto(h: Habito, v: Double): String = if (esTiempo(h)) Estadisticas.horas(Math.round(v)) else Unidades.cantidad(Math.round(v * 10) / 10.0, h.unidad)

    /** Con minutos exactos, para un solo día. */
    private fun exacto(h: Habito, v: Double): String = if (esTiempo(h)) Fechas.sesion(Math.round(v)) else Unidades.cantidad(Math.round(v * 100) / 100.0, h.unidad)

    fun de(datos: Datos, h: Habito, periodo: Periodo, hoy: Long, atras: Int = 0, zona: ZoneId = ZoneId.systemDefault()): Medicion {
        val (desde, hasta) = Estadisticas.limites(periodo, hoy, atras)
        val fin = minOf(hasta, hoy)
        fun suma(a: Long, b: Long): Double = datos.registros[h.id].orEmpty().keys.filter { it in a..b }.sumOf { valor(datos, h, it) }

        val primero = LocalDate.ofEpochDay(desde)
        val barras = if (periodo == Periodo.ANIO) (1..12).map { m ->
            val mes = LocalDate.of(primero.year, m, 1)
            val a = mes.toEpochDay()
            val v = suma(a, mes.withDayOfMonth(mes.lengthOfMonth()).toEpochDay())
            BarraMedida(Fechas.mesCorto(m).take(1).uppercase(), "${Fechas.mes(mes).mayuscula()}: ${texto(h, v)}", v, true, a > hoy, a)
        } else (desde..hasta).map { d ->
            val v = valor(datos, h, d)
            val n = LocalDate.ofEpochDay(d).dayOfMonth
            val etiqueta = if (periodo == Periodo.SEMANA) (if (d == hoy) "hoy" else Fechas.diaCorto(d)) else if (n % 7 == 1) "$n" else ""
            BarraMedida(etiqueta, "${Fechas.diaCorto(d).mayuscula()} ${Fechas.corta(d)}: ${exacto(h, v)}", v, v > 0 && Reglas.evaluar(datos, h, d).cumplido, d > hoy, d)
        }
        val total = barras.sumOf { it.valor }
        val vivas = barras.filter { !it.futura }
        val conAlgo = vivas.filter { it.valor > 0 }
        val horas = porHora(datos, h, desde, fin, zona)
        val veces = datos.registros[h.id].orEmpty().filterKeys { it in desde..fin }.values.sumOf { l -> l.count { esMedida(h, it) } }
        return Medicion(
            total = total,
            titulo = Estadisticas.tituloDe(periodo, hoy, atras),
            comparacion = comparar(h, periodo, total, desde, hasta, hoy, conAlgo, ::suma),
            barras = barras,
            meta = if (periodo == Periodo.ANIO) 0.0 else metaFija(datos, h),
            promedio = if (conAlgo.isEmpty()) 0.0 else total / conAlgo.size,
            mejor = barras.maxOfOrNull { it.valor } ?: 0.0,
            activos = conAlgo.size,
            posibles = vivas.size,
            horas = horas,
            frase = if (veces < 3) "Con más registros verás aquí tu horario" else frase(horas),
            desde = desde,
        )
    }

    private fun metaFija(datos: Datos, h: Habito): Double {
        if (h.tipo != TipoHabito.MEDIBLE || h.meta <= 0 || Reglas.porDia(datos.horariosDe(h.id))) return 0.0
        val porUnidad = Unidades.de(h.unidad).segundos
        return if (porUnidad > 0) h.meta * porUnidad else h.meta
    }

    private fun comparar(h: Habito, periodo: Periodo, total: Double, desde: Long, hasta: Long, hoy: Long, conAlgo: List<BarraMedida>, suma: (Long, Long) -> Double): String {
        if (periodo == Periodo.ANIO) return conAlgo.maxByOrNull { it.valor }?.let { "Mejor mes: ${Fechas.mes(LocalDate.ofEpochDay(it.dia))}" }.orEmpty()
        val antes: Double
        val contra: String
        if (periodo == Periodo.SEMANA) {
            antes = suma(desde - 7, desde - 1)
            contra = "que la semana anterior"
        } else {
            // Un mes a medias se compara con los mismos días del mes pasado.
            val mes = LocalDate.ofEpochDay(desde).minusMonths(1)
            val dias = if (hoy < hasta) minOf((hoy - desde).toInt() + 1, mes.lengthOfMonth()) else mes.lengthOfMonth()
            antes = suma(mes.toEpochDay(), mes.toEpochDay() + dias - 1)
            contra = if (hoy < hasta) "que a estas fechas de ${Fechas.mes(mes)}" else "que en ${Fechas.mes(mes)}"
        }
        if (antes <= 0) return ""
        val dif = total - antes
        return if (abs(dif) < antes * 0.01) "Igual $contra" else "${texto(h, abs(dif))} ${if (dif > 0) "más" else "menos"} $contra"
    }

    /** Reparte lo registrado entre las horas del día. La hora más usada vale 1. */
    fun porHora(datos: Datos, h: Habito, desde: Long, hasta: Long, zona: ZoneId = ZoneId.systemDefault()): List<Float> {
        val cuenta = DoubleArray(24)
        fun repartir(inicio: Int, minutos: Int) {
            var m = inicio
            val fin = inicio + minutos.coerceIn(1, MINUTOS_DIA)
            while (m < fin) {
                val corte = minOf((m / 60 + 1) * 60, fin)
                cuenta[Math.floorMod(m / 60, 24)] += (corte - m) / minutos.coerceIn(1, MINUTOS_DIA).toDouble()
                m = corte
            }
        }
        for ((dia, l) in datos.registros[h.id].orEmpty()) {
            if (dia !in desde..hasta) continue
            val tramos = if (l.any { it.tramo >= 0 }) Reglas.evaluar(datos, h, dia).tramos else emptyList()
            for (r in Correcciones.ratos(h, dia, l, tramos, zona)) {
                if (!esMedida(h, r.registro)) continue
                val inicio = r.inicio ?: if (r.deTiempo) null else Correcciones.horaDelTramo(r.registro, dia, tramos, zona)
                if (inicio != null) repartir(Math.floorMod(inicio, MINUTOS_DIA), if (r.deTiempo) r.minutos else 1)
                else Correcciones.horaDeMarca(r.registro, dia, zona)?.let { repartir(it, 1) }
            }
        }
        val tope = cuenta.max()
        return cuenta.map { if (tope > 0) (it / tope).toFloat() else 0f }
    }

    /** Casi siempre entre 10 am y 12 pm, si hay uno o dos ratos claros. */
    fun frase(horas: List<Float>): String {
        val total = horas.sum()
        if (total <= 0f) return "No se sabe a qué hora lo hiciste"
        for (ancho in 1..5) {
            val a = (0..24 - ancho).maxByOrNull { i -> horas.subList(i, i + ancho).sum() } ?: 0
            if (horas.subList(a, a + ancho).sum() >= total * 0.7f) return "Casi siempre entre ${hora(a)} y ${hora(a + ancho)}"
        }
        // Dos ratos separados, como en la mañana y en la noche.
        val a = mejorPar(horas) ?: 0
        val b = mejorPar(horas.mapIndexed { i, v -> if (i in a - 1..a + 2) 0f else v })
        if (b != null) {
            val dos = listOf(a, b).sorted()
            if (dos.sumOf { (horas[it] + horas[it + 1]).toDouble() } >= total * 0.7) return "Casi siempre " + dos.joinToString(" y ") { i ->
                val desde = if (horas[i] < 0.1f) i + 1 else i
                val hasta = if (horas[i + 1] < 0.1f) i + 1 else i + 2
                "de ${hora(desde)} a ${hora(hasta)}"
            }
        }
        return "Repartido entre ${hora(horas.indexOfFirst { it > 0 })} y ${hora(horas.indexOfLast { it > 0 } + 1)}"
    }

    /** Las dos horas seguidas con más actividad. */
    private fun mejorPar(horas: List<Float>): Int? = (0..22).maxByOrNull { horas[it] + horas[it + 1] }?.takeIf { horas[it] + horas[it + 1] > 0f }

    /** 10 am, o 10:00 con formato de 24 horas. */
    fun hora(h: Int): String {
        val n = Math.floorMod(h, 24)
        return if (Fechas.formato24) "$n:00" else "${if (n % 12 == 0) 12 else n % 12} ${if (n < 12) "am" else "pm"}"
    }

    /** Lo medido día por día, de lo más nuevo a lo más viejo. */
    fun registros(datos: Datos, habito: Long? = null, zona: ZoneId = ZoneId.systemDefault()): List<DiaMedido> {
        val porDia = sortedMapOf<Long, MutableList<Pair<Int, FilaMedida>>>(reverseOrder())
        for (h in datos.activos) {
            if (habito != null && h.id != habito) continue
            for ((dia, l) in datos.registros[h.id].orEmpty()) {
                val medidos = l.filter { esMedida(h, it) }
                if (medidos.isEmpty()) continue
                val tramos = if (medidos.any { it.tramo >= 0 }) Reglas.evaluar(datos, h, dia).tramos else emptyList()
                Correcciones.ratos(h, dia, medidos, tramos, zona).forEach { r ->
                    val anotado = Correcciones.horaDeMarca(r.registro, dia, zona)
                    porDia.getOrPut(dia) { mutableListOf() } += (r.inicio ?: anotado ?: -1) to fila(h, r, anotado)
                }
            }
        }
        return porDia.map { (dia, l) ->
            val delDia = l.map { it.second.habito }.distinctBy { it.id }
            DiaMedido(dia, delDia.sumOf { Estadisticas.segundosDe(datos, it, dia) }, l.sortedByDescending { it.first }.map { it.second })
        }
    }

    private fun fila(h: Habito, r: Rato, anotado: Int?): FilaMedida {
        val inicio = r.inicio
        val soloTiempo = r.deTiempo && (Correcciones.mideTiempo(h) || h.tipo != TipoHabito.MEDIBLE || r.valor <= 0)
        val nota = when {
            r.deTiempo && inicio != null -> Fechas.rango(inicio, inicio + r.minutos)
            anotado != null -> "Anotado a ${Fechas.conArticulo(anotado)}"
            else -> "Sin hora"
        }
        return FilaMedida(h, r.registro, nota, if (soloTiempo) Fechas.sesion(r.segundos) else Unidades.amable(Math.round(r.valor * 100) / 100.0, h.unidad))
    }
}
