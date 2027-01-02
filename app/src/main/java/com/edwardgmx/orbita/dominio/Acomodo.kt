package com.edwardgmx.orbita.dominio

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Lo que mide cada cosa en el horario, en dp. Crece junto con la letra del teléfono. */
data class MedidasDia(
    /** Alto de una hora. */
    val hora: Float = 50f,
    /** Lo menos que mide una tarjeta. */
    val minimo: Float = 36f,
    /** El título de algo que lleva otras cosas adentro. */
    val cabeza: Float = 43f,
    /** El botón para ocultar lo que ya pasó. */
    val boton: Float = 42f,
    /** La fila «Antes», con lo que ya pasó. */
    val franja: Float = 68f,
    /** Lo menos que mide una tarjeta de dos renglones. */
    val doble: Float = 45f,
) {
    /** Los minutos que ocupa a la vista algo muy corto. */
    val cortos: Int get() = ceil((minimo + SEPARACION) / hora * 60).toInt()

    companion object {
        const val SEPARACION = 4f

        fun conLetra(escala: Float): MedidasDia = escala.coerceIn(1f, 1.6f).let { MedidasDia(50f, 36 * it, 43 * it, 42 * it, 68 * it, 45 * it) }
    }
}

/** Una tarjeta en su lugar. [y] y [alto] van en dp desde arriba del horario. */
data class Pieza(
    val e: Elemento,
    val y: Float,
    val alto: Float,
    /** La clave de la pieza que la lleva adentro. En la lista siempre va antes. */
    val padre: String? = null,
    /** 0 es lo de afuera, 1 lo que va dentro de algo y 2 lo que va dentro de eso. */
    val nivel: Int = 0,
    /** Su lugar a lo ancho, cuando otra cosa pasa a la misma hora. */
    val carril: Carril = Carril(0, 1),
    /** Si lleva cosas adentro, a qué altura de la pieza va su título. */
    val cabeza: Float? = null,
    /** Cuántas líneas de hábitos pasan a su derecha. */
    val lineas: Int = 0,
    /** Las horas que pasan por dentro, contadas desde [y]. */
    val rayas: List<Float> = emptyList(),
    val pasada: Boolean = false,
    /** Un hábito para una parte del día: se acomoda solo donde haya lugar. */
    val suelta: Boolean = false,
)

/** El horario en que se puede hacer un hábito, como una línea a la derecha. */
data class LineaDia(val e: Elemento, val lugar: Int, val y: Float, val alto: Float)

/** El día completo, listo para dibujarse. */
class DiaAcomodado(
    val piezas: List<Pieza>,
    val lineas: List<LineaDia>,
    /** Las horas a la izquierda, con su altura. */
    val horas: List<Pair<Int, Float>>,
    val yAhora: Float?,
    val alto: Float,
    /** Si hay algo que ocultar porque ya pasó, desde qué minuto se ve el horario cuando se oculta. */
    val corte: Int?,
    /** Lo que quedó oculto, en orden. */
    val antes: List<Elemento>,
    /** Los hábitos que no caben en ningún momento de su rango. */
    val sinHueco: List<Elemento>,
    private val escala: (Int) -> Float,
) {
    /** A qué altura queda un minuto del día. */
    fun y(minuto: Int): Float = escala(minuto)

    /** El minuto que está a esa altura. */
    fun minutoEn(altura: Float): Int {
        var a = 0
        var b = MINUTOS_DIA
        while (a < b) ((a + b + 1) / 2).let { if (escala(it) <= altura) a = it else b = it - 1 }
        return a
    }

    /** Lo que se ocultó sin haberse hecho. */
    val faltan: List<Elemento> get() = antes.filter { !it.hecho && (it.origen == Origen.HABITO || it.origen == Origen.TAREA) }
}

/**
 * Pone cada cosa a su hora y del tamaño que dura. Los hábitos para una parte del día se mueven junto con la hora:
 * van enfrente si caben, después de lo que sigue si no, y cuando ya no hay lugar se quedan atrás.
 */
object Acomodo {
    /** Lo que se deja entre la línea de la hora y lo primero de enfrente. */
    private const val AIRE = 5

    /** Cuánto de lo que acaba de pasar se sigue viendo. */
    private const val RECIENTE = 30
    private const val NIVELES = 3
    private const val PIE = 8f

    /** Lo que se aparta para un hábito que no dice cuánto dura. */
    private const val SIN_DURACION = 30

    private class Nodo(val e: Elemento, val a: Int, val b: Int, var padre: Nodo?, val suelta: Boolean = false) {
        val hijos = mutableListOf<Nodo>()
        val dura: Int get() = b - a
        val nivel: Int get() = padre?.let { it.nivel + 1 } ?: 0

        /** El cronómetro sigue puesto: la tarjeta crece hasta la línea de la hora, pero todavía no pasa. */
        val vivo: Boolean get() = e.medido?.vivo == true

        /** Lo que se hizo o se acomoda solo se ve mientras su final esté cerca, aunque haya empezado antes. */
        val flexible: Boolean get() = suelta || e.medido != null

        /** Lo que falta de otra parte del día lleva dos renglones, para decir de cuándo es. */
        fun minimo(m: MedidasDia): Float = if (e.hasta > 0 && ',' in e.nota) m.doble else m.minimo

        /** El lugar de la barrita de sus ratos, debajo de lo que lleva adentro. */
        val pie: Float get() = if (e.medido?.conPausas == true) PIE else 0f
        var carril = Carril(0, 1)

        /** Cuánto baja para no quedar encima de otra cosa a la misma hora. */
        var corrido = 0f

        /** Lo que empieza junto con un trabajo va primero, y su título después. */
        var antesDelTitulo: List<Nodo> = emptyList()
    }

    private class Rato(val a: Int, val b: Int)

    /** Lo menos que debe haber entre dos momentos del día. */
    private class Regla(val de: Int, val hasta: Int, val alto: Float)

    /**
     * [ahora] es null cuando no se ve el día de hoy. [dura] son los minutos que pide un hábito sin hora,
     * y [hechoA] el minuto en que se marcó.
     */
    fun armar(
        todo: List<Elemento>, ahora: Int?, minimizado: Boolean = true, m: MedidasDia = MedidasDia(),
        dura: (Elemento) -> Int = { 0 }, hechoA: (Elemento) -> Int? = { null },
    ): DiaAcomodado {
        val visibles = todo.filter { !it.omitido && it.inicio < MINUTOS_DIA }
        val (franjas, fijas) = visibles.partition { it.forma == Forma.FRANJA }
        val desde = (listOfNotNull(6 * 60, ahora) + visibles.filter { !it.deAyer }.map { it.inicio }).min() / 60 * 60
        val hasta = ((listOfNotNull(23 * 60, ahora) + visibles.map { maxOf(it.fin, if (it.forma == Forma.FRANJA) 0 else it.inicio + m.cortos) }).max() + 59).div(60).times(60).coerceAtMost(MINUTOS_DIA)

        val nodos = arbol(fijas.filter { !it.deAyer || it.fin > desde }, desde, hasta)
        val sinHueco = mutableListOf<Elemento>()
        nodos += sueltos(franjas, nodos, ahora, desde, hasta, dura, hechoA, sinHueco)

        val corte = ahora?.let { corte(nodos, it, desde) }
        val t0 = if (minimizado && corte != null) corte else desde
        val arriba = if (corte == null) 8f else if (minimizado) m.franja else m.boton
        fun paso(x: Nodo) = t0 > desde && (x.b <= t0 || x.a < t0 && (x.dura == 0 || !x.flexible && ahora != null && x.b <= ahora))
        val quedan = nodos.filterNot(::paso)
        // Si algo sigue a la vista y lo que lo contenía ya no, pasa a ir afuera.
        quedan.forEach { if (it.padre?.let(::paso) == true) it.padre = null }
        quedan.forEach { x -> x.hijos.clear() }
        quedan.forEach { x -> x.padre?.hijos?.add(x) }

        fun ini(x: Nodo) = max(x.a, t0)
        val reglas = mutableListOf<Regla>()
        ordenar(quedan.filter { it.padre == null }, null, ahora, m, ::ini, reglas)
        val escala = escala(quedan, reglas, ahora, t0, hasta, arriba, m, ::ini)
        fun y(minuto: Int): Float = if (minuto >= t0) escala(minuto) else if (minuto > desde) arriba * (minuto - desde) / (t0 - desde) else 0f

        val yAhora = ahora?.let(::y)
        // Lo que tenía una hora exacta y quedó a medias también se acomoda, pero no lleva línea. Lo hecho a otra hora sí la conserva.
        val conLinea = franjas.filter { it.tramo < 0 } + fijas.mapNotNull { e -> e.medido?.takeIf { !it.detalle }?.rango?.let { (a, b) -> e.copy(inicio = a, fin = b) } }
        val lugares = carriles(conLinea)
        val lineas = conLinea.filter { it.fin > t0 + 10 }.mapNotNull { e ->
            val a = y(max(e.inicio, t0)) + 4
            val b = y(min(e.fin, hasta)) - 4
            if (b - a < 4) null else LineaDia(e, lugares[e.clave]?.indice ?: 0, a, b - a)
        }
        val piezas = quedan.filter { it.padre == null }.flatMap { raiz ->
            val grupo = piezas(raiz, null, ahora, t0, hasta, m, ::ini, ::y)
            val techo = grupo.minOf { it.y }
            val piso = grupo.maxOf { it.y + it.alto }
            val n = lineas.filter { it.y < piso && it.y + it.alto > techo }.maxOfOrNull { it.lugar + 1 } ?: 0
            grupo.map { it.copy(lineas = n) }
        }
        val horas = (t0 + 59).div(60).rangeTo(hasta / 60).map { it * 60 }.filter { it < hasta && it > desde }.map { it to y(it) }
            .filter { (_, alto) -> yAhora == null || abs(alto - yAhora) > 23 }
        return DiaAcomodado(
            piezas, lineas, horas, yAhora, y(hasta) + 6, corte,
            nodos.filter { paso(it) && !it.e.contiene }.sortedWith(compareBy({ it.a }, { it.b })).map { it.e }, sinHueco, ::y,
        )
    }

    /** Lo que pasa durante otra cosa más larga va adentro de ella. */
    private fun arbol(fijas: List<Elemento>, desde: Int, hasta: Int): MutableList<Nodo> {
        val nodos = mutableListOf<Nodo>()
        for (e in fijas.sortedWith(compareBy<Elemento> { max(it.inicio, desde) }.thenBy { -it.fin }.thenBy { !it.contiene }.thenBy { it.clave })) {
            val a = max(e.inicio, desde)
            val b = min(max(e.fin, a), hasta)
            var padre = nodos.filter { p ->
                p.dura > b - a && a >= p.a && a < p.b && (b <= p.b || p.e.contiene) && (p.e.contiene || !e.contiene && (a > p.a || (b - a) * 2 <= p.dura))
            }.minByOrNull { it.dura }
            while (padre != null && padre.nivel >= NIVELES - 1) padre = padre.padre
            nodos += Nodo(e, a, b, padre).also { padre?.hijos?.add(it) }
        }
        return nodos
    }

    /** Busca lugar para los hábitos que no tienen hora exacta. Lo que no cabe se anota en [sinHueco]. */
    private fun sueltos(
        franjas: List<Elemento>, nodos: List<Nodo>, ahora: Int?, desde: Int, hasta: Int,
        dura: (Elemento) -> Int, hechoA: (Elemento) -> Int?, sinHueco: MutableList<Elemento>,
    ): List<Nodo> {
        fun ocupa(x: Nodo) = Rato(x.a, max(x.b, x.a + AIRE))
        val raices = nodos.filter { it.padre == null }
        val zonas = raices.filter { it.e.contiene }
        val solas = raices.filter { !it.e.contiene }.map(::ocupa)
        val afuera = (solas + zonas.map { Rato(it.a, it.b) }).toMutableList()
        // Dentro del trabajo también hay lugar, entre una cosa y otra.
        val adentro = (solas + zonas.flatMap { z -> z.hijos.map(::ocupa) + Rato(z.a, z.a + AIRE) }).toMutableList()

        val salida = mutableListOf<Nodo>()
        fun poner(e: Elemento, a: Int, largo: Int) {
            val z = zonas.firstOrNull { a < it.b && a + largo > it.a }
            salida += Nodo(e, a, a + largo, z, suelta = true).also { z?.hijos?.add(it) }
            val r = Rato(a, a + largo)
            afuera += r
            adentro += r
        }
        // Basta con que quepa lo que dura. Si en la pantalla queda apretado, ese rato se estira.
        fun largo(e: Elemento) = dura(e).let { if (it <= 0) SIN_DURACION else it.coerceIn(AIRE, 240) }

        val (hechos, faltan) = franjas.partition { it.hecho }
        for (e in hechos.sortedBy { hechoA(it) ?: it.inicio }) {
            // Lo hecho se queda a la hora en que se marcó, o lo más cerca que haya lugar.
            val largo = largo(e)
            val fin = hechoA(e)?.coerceIn(desde + largo, hasta)
            val lugar = if (fin != null) buscar(afuera, desde, fin, largo, true) ?: buscar(adentro, desde, fin, largo, true) ?: buscar(afuera, fin - largo, hasta, largo) ?: buscar(adentro, fin - largo, hasta, largo)
            else buscar(afuera, e.inicio, e.fin, largo) ?: buscar(adentro, e.inicio, e.fin, largo) ?: buscar(afuera, desde, hasta, largo)
            if (lugar == null) sinHueco += e else poner(e, lugar, largo)
        }
        for (e in faltan.sortedWith(compareBy({ it.fin }, { it.inicio }))) {
            val largo = largo(e)
            val fin = min(if (e.hasta > 0) e.hasta else e.fin, hasta)
            val frente = if (ahora == null) e.inicio else max(e.inicio, ahora + AIRE)
            val lugar = buscar(afuera, frente, fin, largo) ?: buscar(adentro, frente, fin, largo) ?: if (ahora == null) null
            else min(ahora, fin).let { atras -> buscar(afuera, e.inicio, atras, largo, true) ?: buscar(adentro, e.inicio, atras, largo, true) }
            if (lugar == null) sinHueco += e else poner(e, lugar, largo)
        }
        return salida
    }

    /** El primer hueco de [largo] minutos entre [a] y [b], o el último si [atras]. */
    private fun buscar(ocupados: List<Rato>, a: Int, b: Int, largo: Int, atras: Boolean = false): Int? {
        var t = if (atras) b - largo else a
        while (t >= a && t + largo <= b) {
            val chocan = ocupados.filter { it.a < t + largo && it.b > t }
            if (chocan.isEmpty()) return t
            t = if (atras) chocan.minOf { it.a } - largo else chocan.maxOf { it.b }
        }
        return null
    }

    /** Desde dónde se ve el día sin lo que ya pasó. Lo que sigue en curso se ve desde que empezó, salvo el trabajo. */
    private fun corte(nodos: List<Nodo>, ahora: Int, desde: Int): Int? {
        var c = ahora - RECIENTE
        val cosas = nodos.filter { !it.e.contiene && it.padre?.e?.contiene != false }
        while (true) {
            val x = cosas.filter { it.a < c && it.b > c && (it.flexible || it.b > ahora) }.minByOrNull { it.a } ?: break
            val p = x.padre
            // Se dejan unos minutos para que quepa el título del trabajo.
            c = if (p != null && x.a > p.a) max(p.a, x.a - 10) else x.a
        }
        val oculta = cosas.any { it.a < c && (it.b <= c || !it.flexible && it.b <= ahora) }
        return c.takeIf { it > desde && (oculta || it - desde >= 60) }
    }

    /** Reparte el ancho entre lo que pasa a la misma hora, y anota cuánto espacio necesita cada cosa. */
    private fun ordenar(grupo: List<Nodo>, padre: Nodo?, ahora: Int?, m: MedidasDia, ini: (Nodo) -> Int, reglas: MutableList<Regla>) {
        val lista = grupo.sortedWith(compareBy({ ini(it) }, { -it.dura }, { it.e.clave }))
        val lugares = carriles(lista.filter { it.dura > 0 }.map { it.e.copy(inicio = it.a, fin = it.b) })
        fun alto(x: Nodo) = x.minimo(m) + MedidasDia.SEPARACION
        fun juntos(p: Nodo, q: Nodo) = p.carril.total == 1 || q.carril.total == 1 || p.carril.indice == q.carril.indice || p.b <= q.a
        lista.forEachIndexed { i, x ->
            x.carril = lugares[x.e.clave] ?: Carril(0, 1)
            x.corrido = if (padre != null && !padre.e.contiene && ini(x) == ini(padre)) m.cabeza else 0f
            for (p in lista.take(i)) if (juntos(p, x)) {
                if (ini(p) == ini(x)) x.corrido = max(x.corrido, p.corrido + alto(p)) else reglas += Regla(ini(p), ini(x), p.corrido + alto(p))
            }
            if (ahora != null && x.b <= ahora && ini(x) < ahora) reglas += Regla(ini(x), ahora, x.corrido + alto(x))
        }
        if (padre != null && lista.isNotEmpty()) {
            val a = ini(padre)
            val primeros = if (padre.e.contiene) lista.filter { ini(it) == a } else emptyList()
            padre.antesDelTitulo = primeros
            val base = (primeros.maxOfOrNull { it.corrido + alto(it) } ?: 0f) + m.cabeza
            for (x in lista) {
                if (ini(x) > a) {
                    reglas += Regla(a, ini(x), base)
                    primeros.filter { it.b < ini(x) }.forEach { reglas += Regla(it.b, ini(x), m.cabeza) }
                }
                if (x.b <= padre.b) reglas += Regla(ini(x), padre.b, x.corrido + alto(x) + 3 + padre.pie)
            }
            reglas += Regla(a, padre.b, base)
            primeros.filter { it.b < padre.b }.forEach { reglas += Regla(it.b, padre.b, m.cabeza) }
        }
        lista.forEach { ordenar(it.hijos.toList(), it, ahora, m, ini, reglas) }
    }

    /** Convierte minutos en altura. Un rato se estira solo cuando lo que lleva no cabe a su tamaño real. */
    private fun escala(nodos: List<Nodo>, reglas: MutableList<Regla>, ahora: Int?, t0: Int, hasta: Int, arriba: Float, m: MedidasDia, ini: (Nodo) -> Int): (Int) -> Float {
        // El título de un trabajo no se encima con la línea de la hora.
        for (x in nodos) if (ahora != null && (x.e.contiene || x.hijos.isNotEmpty()) && x.antesDelTitulo.isEmpty() && ini(x) < ahora && ahora < x.b) reglas += Regla(ini(x), ahora, m.cabeza)
        val tiempos = (listOf(t0, hasta) + listOfNotNull(ahora) + nodos.flatMap { listOf(ini(it), it.b) }).filter { it in t0..hasta }.distinct().sorted()
        val lugar = tiempos.withIndex().associate { (i, t) -> t to i }
        val porFinal = reglas.filter { it.de < it.hasta && it.de in lugar && it.hasta in lugar }.groupBy { it.hasta }
        val y = FloatArray(tiempos.size)
        y[0] = arriba
        for (i in 1 until tiempos.size) {
            y[i] = y[i - 1] + (tiempos[i] - tiempos[i - 1]) / 60f * m.hora
            porFinal[tiempos[i]]?.forEach { y[i] = max(y[i], y[lugar.getValue(it.de)] + it.alto) }
        }
        return { t ->
            val i = tiempos.binarySearch(t).let { if (it >= 0) it else -it - 1 }
            when {
                i <= 0 -> y[0]
                i >= y.size -> y.last() + (t - tiempos.last()) / 60f * m.hora
                else -> y[i - 1] + (y[i] - y[i - 1]) * (t - tiempos[i - 1]) / (tiempos[i] - tiempos[i - 1])
            }
        }
    }

    private fun piezas(x: Nodo, padre: Pieza?, ahora: Int?, t0: Int, hasta: Int, m: MedidasDia, ini: (Nodo) -> Int, y: (Int) -> Float): List<Pieza> {
        val techo = y(ini(x)) + 2 + x.corrido
        var alto = max(x.minimo(m), y(x.b) - techo - 2)
        if (padre != null && x.b <= (x.padre?.b ?: 0)) alto = min(alto, padre.y + padre.alto - techo - 4 - (x.padre?.pie ?: 0f)).coerceAtLeast(x.minimo(m))
        val abierta = x.e.contiene || x.hijos.isNotEmpty()
        val cabeza = if (!abierta) null else (x.antesDelTitulo.maxOfOrNull { max(y(it.b), y(ini(it)) + 2 + it.corrido + m.minimo) - techo } ?: 0f)
        val rayas = if (cabeza == null) emptyList() else (t0 / 60 + 1..hasta / 60).map { it * 60 }.filter { it > ini(x) && it < x.b }.map { y(it) - techo }
            .filter { it < cabeza || it > cabeza + m.cabeza - 3 }
        val yo = Pieza(x.e, techo, alto, padre?.e?.clave, x.nivel, x.carril, cabeza, 0, rayas, ahora != null && !x.vivo && x.b <= ahora && (x.dura > 0 || x.a < ahora), x.suelta)
        return listOf(yo) + x.hijos.flatMap { piezas(it, yo, ahora, t0, hasta, m, ini, y) }
    }
}

/** Lo que dice el cuadro de la hora: qué se está haciendo y qué sigue. */
data class MomentoAgenda(
    val actual: Elemento? = null,
    /** En qué se está metido mientras tanto: una llamada dentro del trabajo. */
    val afuera: Elemento? = null,
    val sigue: Elemento? = null,
    /** En qué minuto empieza lo que sigue, o a qué hora se regresa a [afuera]. */
    val sigueA: Int = 0,
) {
    companion object {
        fun de(elementos: List<Elemento>, ahora: Int): MomentoAgenda {
            val vivo = elementos.firstOrNull { it.medido?.vivo == true }
            val cosas = elementos.filter { it.forma != Forma.FRANJA && !it.omitido && !it.hecho && it.inicio < MINUTOS_DIA }
            val curso = cosas.filter { it.duracion > 0 && it.inicio <= ahora && ahora < it.fin }.sortedWith(compareBy({ it.contiene }, { -it.inicio }, { it.duracion }))
            if (vivo != null) {
                // Lo que mide el cronómetro es lo que se está haciendo, y no se sabe cuándo termina.
                val sigue = cosas.filter { it.inicio > ahora }.minWithOrNull(compareBy({ it.inicio }, { it.fin }))
                return MomentoAgenda(vivo, curso.firstOrNull { it.contiene } ?: curso.firstOrNull(), sigue, sigue?.inicio ?: 0)
            }
            val actual = curso.firstOrNull()
            val afuera = actual?.let { a -> curso.filter { it !== a && it.fin > a.fin && it.duracion > a.duracion }.minByOrNull { it.duracion } }
            val proximo = cosas.filter { it.inicio > ahora }.minWithOrNull(compareBy({ it.inicio }, { it.fin }))
            return if (afuera != null && (proximo == null || afuera.fin > actual.fin && actual.fin < proximo.inicio)) MomentoAgenda(actual, afuera, afuera, actual.fin)
            else MomentoAgenda(actual, afuera, proximo, proximo?.inicio ?: 0)
        }
    }
}
