package com.edwardgmx.orbita.widgets

import com.edwardgmx.orbita.avisos.Acciones
import com.edwardgmx.orbita.avisos.abrirEn
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.dominio.Agenda
import com.edwardgmx.orbita.dominio.Carril
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Fijos
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.OpcionesAgenda
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Renglon
import com.edwardgmx.orbita.dominio.carriles
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.pantallas.notaDe
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// Los widgets de la agenda, los horarios fijos y los avances. Usan las piezas de Escena.

// --- Agenda con la hora ---

/** Un renglón de la agenda, y el trabajo en el que está metido. */
private class Linea(val r: Renglon, val zona: Elemento?)

private fun aplanar(l: List<Renglon>, zona: Elemento? = null): List<Linea> =
    l.flatMap { r -> if (r is Renglon.Zona) listOf(Linea(r, r.e)) + aplanar(r.dentro, r.e) else listOf(Linea(r, zona)) }

private fun alto(r: Renglon, fila: Float): Float = when (r) {
    is Renglon.Encabezado -> 28f
    is Renglon.Cosa -> fila
    is Renglon.Juntos -> 26f
    is Renglon.Zona -> 42f
    is Renglon.Ahora -> 28f
    is Renglon.MasTareas -> 0f
}

/** Antes de la hora solo cabe lo más útil: el trabajo en curso, lo último que faltó y el resumen de lo hecho. */
private fun recortar(l: List<Linea>, antes: Int): List<Linea> {
    val k = l.indexOfFirst { it.r is Renglon.Ahora }
    if (k <= antes) return l
    val previos = l.take(k)
    val orden = previos.filter { it.r is Renglon.Zona } + previos.filter { (it.r as? Renglon.Cosa)?.aunPuedes == true }.reversed() +
        previos.filter { it.r is Renglon.Juntos }.reversed() + previos.filter { it.r is Renglon.Cosa && !it.r.aunPuedes }.reversed()
    val quedan = orden.take(antes).toSet()
    return previos.filter { it in quedan } + l.drop(k)
}

internal fun Escena.agendaConHora() {
    val conHora = Agenda.conHora(x.datos, x.eventos, x.dia, x.dia, inicioSemana)
    val sueltos = Agenda.sueltos(x.datos, x.dia, x.dia, inicioSemana)
    abrir = "plan"
    if (conHora.isEmpty() && sueltos.lista.isEmpty()) {
        aviso("calendario", "Nada para hoy", "Toca para ver tu plan")
        return
    }
    tarjeta()
    val conTitulo = h >= 230
    val hoy = LocalDate.ofEpochDay(x.dia)
    val fecha = "${Fechas.nombreDia(Fechas.diaSemana(x.dia)).mayuscula()} ${hoy.dayOfMonth}"
    if (conTitulo) {
        l.texto(fecha, 18f, 13f, 36f, 20f, t.tinta, titulo, maximo = w - 90, minimo = 14f)
        boton("mas", w - 14 - 36, 13f, 36f, t.acento, t.sobreTono, "Agregar") { abrirEn(it, "agregar") }
    }
    val y0 = if (conTitulo) 54f else 10f
    val lineas = recortar(aplanar(Agenda.armar(conHora, sueltos, x.minuto, OpcionesAgenda(x.aj.agendaPasado, x.aj.agendaJuntar, x.aj.agendaSinHora))), if (h >= 330) 3 else if (h >= 200) 2 else 1)

    // Cuántos caben, sin dejar un título solo al final y con lugar para decir cuántos faltan.
    fun faltan(n: Int) = lineas.drop(n).count { it.r is Renglon.Cosa } + sueltos.mas
    fun cuantos(fila: Float): Int {
        var n = 0
        var y = y0
        while (n < lineas.size && y + alto(lineas[n].r, fila) <= h - 10) y += alto(lineas[n++].r, fila)
        if (faltan(n) > 0) while (n > 1 && y + 18 > h - 6) y -= alto(lineas[--n].r, fila)
        while (n > 1 && lineas[n - 1].r is Renglon.Encabezado) n--
        return n
    }
    // Un poco más juntos solo si así cabe algo más.
    val fila = if (cuantos(42f) > cuantos(46f)) 42f else 46f
    val caben = cuantos(fila)
    val visibles = lineas.take(caben)

    // El trabajo lleva un fondo que abarca todo lo que pasa adentro.
    var arriba = y0
    var i = 0
    while (i < visibles.size) {
        val zona = visibles[i].zona
        var fin = arriba
        var j = i
        while (j < visibles.size && visibles[j].zona?.clave == zona?.clave) fin += alto(visibles[j++].r, fila)
        if (zona != null) l.caja(8f, arriba + 1, w - 16, fin - arriba - 2, 18 * factor, Paleta.conAlfa(colorDe(zona), if (t.oscuro) 0.17f else 0.13f))
        arriba = fin
        i = j
    }
    var y = y0
    for (r in visibles.map { it.r }) {
        renglon(r, y, fila)
        y += alto(r, fila)
    }
    val resto = faltan(caben)
    if (resto > 0 && caben > 0) l.texto(if (resto == 1) "y 1 cosa más" else "y $resto cosas más", w / 2, y, 18f, 12.5f, t.gris, lado = Lado.CENTRO, maximo = w - 30)
    val pendientes = visibles.count { it.r is Renglon.Cosa && !it.r.e.hecho && !it.r.pasado }
    descripcion = "Agenda de hoy a ${Fechas.conArticulo(x.minuto)}, $pendientes cosas a la vista"
}

private fun Escena.colorDe(e: Elemento): Int = when {
    e.origen == Origen.TAREA -> t.tinta
    e.dePaleta -> t.tono(e.color)
    else -> ColoresReloj.OSCURO.bloque(e)
}

private fun Escena.renglon(r: Renglon, y: Float, fila: Float) {
    val margen = 16f
    when (r) {
        is Renglon.Encabezado -> {
            val an = l.texto(r.nota, w - 18, y + 4, 22f, 12.5f, t.gris, lado = Lado.DERECHA, maximo = w * 0.45f, minimo = 11f)
            l.texto(r.texto, 18f, y + 4, 22f, 15f, t.tinta, titulo, maximo = w - 46 - an, minimo = 12f)
        }
        is Renglon.Juntos -> {
            val an = l.texto(r.titulo, 18f, y, 26f, 13f, t.gris, fuerte, maximo = w * 0.45f, minimo = 11f)
            l.texto(r.resumen, w - 18, y, 26f, 13f, t.gris, lado = Lado.DERECHA, maximo = w - 48 - an, minimo = 11f)
        }
        is Renglon.Ahora -> {
            val cy = y + 14
            val hora = l.texto(Fechas.hora(r.minuto), margen, y, 28f, 13.5f, t.tinta, fuerte)
            val libre = if (r.ocupado || r.libre == null || r.libre < 5) "" else if (r.zona == null) Fechas.libre(r.libre) else "${Fechas.duracion(r.libre)} sin ${if (r.zona.tipo == TipoFijo.TRABAJO) "juntas" else "nada"}"
            val an = if (w < 220) 0f else l.texto(libre, w - 18, y, 28f, 13f, t.acento, fuerte, Lado.DERECHA, w * 0.4f, 11f)
            val x0 = margen + hora + 10
            l.caja(x0 - 2, cy - 5, 10f, 10f, 5f, t.tinta)
            l.caja(x0, cy - 1.25f, w - 18 - an - (if (an > 0) 8 else 0) - x0, 2.5f, 1.2f, t.tinta)
        }
        is Renglon.Zona -> {
            val lado = 30f
            cuadro(r.e, margen + 2, y + 6, lado, false)
            val falta = if (r.e.fin > x.minuto) Frases.falta(r.e, x.minuto).mayuscula() else ""
            val an = l.texto(falta, w - 20, y, 42f, 13f, t.tinta, fuerte, Lado.DERECHA, w * 0.4f, 11f)
            val x0 = margen + lado + 12
            l.texto(r.e.titulo, x0, y + 3, 20f, 16f, t.tinta, titulo, maximo = w - x0 - an - 30, minimo = 12f)
            l.texto(Fechas.rango(r.e.inicio, r.e.fin), x0, y + 22, 16f, 12.5f, t.gris, maximo = w - x0 - an - 30, minimo = 10.5f)
        }
        is Renglon.Cosa -> cosa(r, y, fila)
        is Renglon.MasTareas -> Unit
    }
}

private fun Escena.cuadro(e: Elemento, x0: Float, y0: Float, lado: Float, apagado: Boolean) {
    val color = colorDe(e)
    val suave = e.origen == Origen.FIJO
    l.caja(x0, y0, lado, lado, lado * 0.33f * factor, Paleta.conAlfa(color, if (suave) (if (t.oscuro) 0.24f else 0.16f) else if (apagado) 0.6f else 1f))
    l.icono(e.icono, x0 + lado / 2, y0 + lado / 2, lado * 0.54f, if (suave) color else if (e.origen == Origen.TAREA) t.fondoPleno else if (e.dePaleta) t.sobreTono else 0xFF101415.toInt(), 2.1f)
}

/** Algo de la agenda: su hora, su icono, qué es, y su botón si se puede marcar. */
private fun Escena.cosa(r: Renglon.Cosa, y: Float, al: Float) {
    val e = r.e
    val apagado = r.pasado && !r.aunPuedes || e.omitido
    val cy = y + al / 2
    var x0 = 16f
    if (r.conHora && w >= 230) {
        l.texto(if (e.forma == Forma.FRANJA) Frases.parteCorta(e.inicio, e.fin) else Fechas.hora(e.inicio), x0 + 54, y, al, 12.5f, t.gris, lado = Lado.DERECHA, maximo = 54f, minimo = 10.5f)
        x0 += 63
    }
    val lado = min(32f, al - 12)
    cuadro(e, x0, cy - lado / 2, lado, apagado)
    val conBoton = e.origen == Origen.HABITO || e.origen == Origen.TAREA
    val bx = w - 16 - 34
    val derecha = if (conBoton || r.pasado || e.omitido || !r.conHora || e.fin <= x.minuto) "" else Frases.falta(e, x.minuto)
    val an = if (derecha.isEmpty()) 0f else l.texto(derecha, w - 18, y, al, 12.5f, t.tinta, fuerte, Lado.DERECHA, w * 0.3f, 10.5f)
    val x1 = x0 + lado + 10
    val maximo = (if (conBoton) bx - 8 else w - 26 - an) - x1
    l.texto(e.titulo, x1, cy - 18.5f, 20f, 15f, if (apagado) t.gris else t.tinta, fuerte, maximo = maximo, minimo = 12f)
    l.texto(notaDe(r), x1, cy + 0.5f, 17f, 12.5f, t.gris, maximo = maximo, minimo = 11f)
    val ruta = if (e.origen == Origen.HABITO) "habito/${e.refId}" else if (e.origen == Origen.TAREA) "tarea?id=${e.refId}" else "plan"
    toque(0f, y, if (conBoton) bx - 4 else w, al, e.titulo) { abrirEn(it, ruta) }
    if (!conBoton) return
    val libre = x.datos.habito(e.refId)?.takeIf { e.origen == Origen.HABITO && it.modo == ModoHorario.LIBRE }
    val suma = libre != null && Reglas.evaluar(x.datos, libre, x.dia).suma
    val tono = if (e.dePaleta) t.tono(e.color) else t.acento
    boton(
        if (suma) "mas" else "marca", bx, cy - 17, 34f, if (e.hecho) tono else t.alta, if (e.hecho) t.sobreTono else t.tinta,
        if (e.hecho) "Desmarcar ${e.titulo}" else if (suma) "Sumar a ${e.titulo}" else "Marcar ${e.titulo}",
    ) { if (e.origen == Origen.TAREA) Acciones.alternarTarea(it, e.refId) else Acciones.enAgenda(it, e.refId, x.dia, e.tramo) }
}

internal fun Escena.sinHora() {
    abrir = "plan"
    val s = Agenda.sueltos(x.datos, x.dia, x.dia, inicioSemana)
    if (s.lista.isEmpty()) {
        aviso("sol", "Nada sin hora", "Hoy no te falta nada suelto")
        return
    }
    tarjeta()
    val n = s.pendientes
    val y0 = encabezado("Hoy, sin hora", if (n == 0) "Todo listo" else if (n == 1) "1 pendiente" else "$n pendientes") + 5
    descripcion = "Hoy, sin hora: $n pendientes"
    val al = ((h - y0 - 8) / s.lista.size).coerceIn(46f, 56f)
    val caben = ((h - y0 - 6) / al).toInt().coerceAtLeast(1)
    // Si no caben todos, lo que falta de hoy va primero.
    val lista = if (s.lista.size <= caben) s.lista else s.lista.sortedBy { if (it.pendiente) 0 else if (!it.elemento.hecho) 1 else 2 }
    val visibles = lista.take(caben)
    val paso = min((h - y0 - 8) / visibles.size, 56f).coerceAtLeast(al)
    visibles.forEachIndexed { i, s -> cosa(Renglon.Cosa(s.elemento, conHora = false), y0 + i * paso, paso) }
}

// --- Clases y trabajo ---

internal fun Escena.horarioDeLaSemana() {
    val ratos = Fijos.semana(x.datos, x.dia).filterNot { it.fijo.pausado }
    if (ratos.isEmpty()) {
        abrir = if (x.datos.fijos.isEmpty()) "horario" else "semana"
        aviso("repetir", if (x.datos.fijos.isEmpty()) "Arma tu semana" else "Sin horarios activos", if (x.datos.fijos.isEmpty()) "Agrega tus clases o tu trabajo" else "Están en pausa o ya terminaron")
        return
    }
    tarjeta()
    abrir = "semana"
    val dias = Fijos.diasDeSemana(ratos, x.dia, inicioSemana)
    val desde = ratos.minOf { it.inicio } / 60
    val hasta = max((ratos.maxOf { it.fin } + 59) / 60, desde + 6)
    val izq = if (w < 200) 10f else 42f
    val sep = 3f
    val an = (w - izq - 12 - sep * (dias.size - 1)) / dias.size
    val y0 = 52f
    val u = (h - y0 - 14) / (hasta - desde)
    val paso = if (u >= 24) 1 else if (u >= 12) 2 else 4
    if (izq > 10) for (n in desde..hasta step paso) {
        val y = y0 + (n - desde) * u
        l.texto(Mediciones.hora(n), izq - 7, y - 7, 14f, 10.5f, t.gris, lado = Lado.DERECHA, maximo = izq - 10, minimo = 8f)
        l.caja(izq, y - 0.5f, w - izq - 12, 1f, 0f, t.linea)
    }
    val ahora = Fijos.proximo(x.datos, x.dia, x.minuto)
    dias.forEachIndexed { k, dia ->
        val x0 = izq + k * (an + sep)
        val si = dia == x.dia
        if (si) l.caja(x0, 10f, an, 34f, 11 * factor, t.acento)
        val tinta = if (si) t.sobreTono else t.tinta
        l.texto(if (an >= 26) Fechas.diaCorto(dia) else Fechas.letra(dia), x0 + an / 2, 12f, 15f, 11.5f, tinta, fuerte, Lado.CENTRO, an, 8f)
        l.texto("${LocalDate.ofEpochDay(dia).dayOfMonth}", x0 + an / 2, 26f, 16f, 13f, tinta, fuerte, Lado.CENTRO, an, 8f)
        val suyos = ratos.filter { it.dia == Fechas.diaSemana(dia) }.mapIndexed { n, r -> Elemento("$n", Origen.FIJO, Forma.BLOQUE, r.fijo.nombre, r.inicio, r.fin) to r }
        val lugares = carriles(suyos.map { it.first })
        for ((e, r) in suyos) {
            val lugar = lugares[e.clave] ?: Carril(0, 1)
            val an1 = an / lugar.total
            val xb = x0 + lugar.indice * an1
            val yb = y0 + (r.inicio / 60f - desde) * u
            val al = max((r.fin - r.inicio) / 60f * u - 2, 5f)
            val vivo = ahora != null && si && ahora.fijo.id == r.fijo.id && ahora.inicio == r.inicio
            l.caja(xb, yb, an1 - if (lugar.total > 1) 1 else 0, al, 8 * factor, Paleta.conAlfa(t.tono(r.fijo.color), if (vivo) 1f else 0.78f))
            if (vivo) l.borde(xb, yb, an1, al, 8 * factor, 1.8f, t.tinta)
            if (al >= 14 && an1 >= 18) l.texto(Fijos.corto(r.fijo.nombre), xb + an1 / 2, yb + 1, min(al, 19f), 11.5f, t.sobreTono, fuerte, Lado.CENTRO, an1 - 4, 8f)
        }
        val minuto = x.minuto / 60f
        if (si && minuto >= desde && minuto <= hasta) l.caja(x0 - 2, y0 + (minuto - desde) * u - 1.25f, an + 4, 2.5f, 1.2f, t.tinta)
    }
    descripcion = "Horario de la semana" + (ahora?.let { ". ${if (it.enCurso(x.minuto)) "Ahora" else "Sigue"} ${it.fijo.nombre}" } ?: "")
}

internal fun Escena.proximaClase() {
    val p = Fijos.proximo(x.datos, x.dia, x.minuto)
    if (p == null) {
        val nada = x.datos.fijos.isEmpty()
        abrir = if (nada) "horario" else "semana"
        aviso("repetir", if (nada) "Agrega tu horario" else "Nada próximo", if (nada) "Clases o trabajo" else "Mira tu semana")
        return
    }
    val pastel = Paleta.de(p.fijo.color).pastel
    val tinta = tintaSobre(pastel)
    tarjeta(t.velo(pastel))
    val enCurso = p.enCurso(x.minuto)
    abrir = if (p.enDias <= 0) "plan" else "semana"
    val cuando = when {
        enCurso -> Fechas.conVerbo("Queda", p.fin - x.minuto)
        p.enDias == 0 -> "En ${Fechas.duracion(p.inicio - x.minuto)}"
        p.enDias == 1 -> "Mañana"
        p.enDias < 7 -> "El ${Fechas.nombreDia(Fechas.diaSemana(x.dia + p.enDias))}"
        else -> "El ${Fechas.corta(x.dia + p.enDias)}"
    }
    val m = min(16f, w * 0.1f)
    l.texto(cuando, m, m - 2, 20f, 14f, tinta, fuerte, maximo = w - 2 * m - 28, minimo = 10.5f)
    l.icono(p.fijo.icono, w - m - 10, m + 8, 20f, tinta, 2.1f)
    val piso = h - m - if (enCurso) 12 else 0
    l.texto(Fechas.rango(Math.floorMod(p.inicio, MINUTOS_DIA), Math.floorMod(p.fin, MINUTOS_DIA)), m, piso - 19, 19f, 14f, tinta, fuerte, maximo = w - 2 * m, minimo = 10f)
    var y = piso - 19
    if (p.fijo.lugar.isNotEmpty() && h >= 120) {
        y -= 18
        l.texto(p.fijo.lugar, m, y, 18f, 13.5f, tinta, maximo = w - 2 * m, minimo = 10.5f)
    }
    // En dos renglones solo si ninguna palabra se parte.
    val palabras = p.fijo.nombre.split(' ')
    val lineas = if (y - m - 24 >= 54 && palabras.size > 1 && palabras.all { l.ancho(it, 23f, titulo) <= w - 2 * m }) 2 else 1
    val alto = l.parrafo(p.fijo.nombre, m, 0f, w - 2 * m, 23f, tinta, titulo, lineas, medir = true)
    if (lineas == 1 || alto < 34) l.texto(p.fijo.nombre, m, y - 32, 30f, 24f, tinta, titulo, maximo = w - 2 * m, minimo = 14f)
    else l.parrafo(p.fijo.nombre, m, y - alto - 2, w - 2 * m, 23f, tinta, titulo, lineas)
    if (enCurso) {
        l.caja(m, h - m - 7, w - 2 * m, 7f, 3.5f, Paleta.mezclar(pastel, 0xFFFFFFFF.toInt(), 0.4f))
        l.caja(m, h - m - 7, (w - 2 * m) * ((x.minuto - p.inicio).toFloat() / p.duracion.coerceAtLeast(1)).coerceIn(0.04f, 1f), 7f, 3.5f, tinta)
    }
    descripcion = "${p.fijo.nombre}. $cuando"
}

// --- Avances ---

private fun Escena.sinHabitos(): Boolean {
    if (x.datos.activos.isNotEmpty()) return false
    abrir = "nuevo"
    aviso("circulo_marca", "Crea tu primer hábito", "Toca aquí para empezar")
    return true
}

internal fun Escena.constancia() {
    abrir = "avances"
    if (sinHabitos()) return
    tarjeta()
    val promedio = Estadisticas.promedio(x.datos, x.dia - 29, x.dia, x.dia, inicioSemana)
    val y0 = encabezado("Tu constancia", promedio?.let { "$it% en 30 días" } ?: "Aún sin registros", if (promedio == null) t.gris else t.acento) + 8
    val conMeses = h >= 165
    val sep = 3.5f
    val lado = ((h - y0 - (if (conMeses) 30 else 16) - 6 * sep) / 7).coerceIn(4f, 24f)
    val columnas = ((w - 36 + sep) / (lado + sep)).toInt().coerceIn(4, 53)
    val an = (w - 36 - (columnas - 1) * sep) / columnas
    val semanas = Estadisticas.constancia(x.datos, x.dia, columnas, inicioSemana)
    semanas.forEachIndexed { s, dias ->
        dias.forEachIndexed { k, (dia, p) ->
            if (dia <= x.dia) l.caja(
                18 + s * (an + sep), y0 + k * (lado + sep), an, lado, min(5f, lado * 0.32f) * factor,
                if (p == null || p == 0) t.vacia else Paleta.conAlfa(t.acento, if (p < 34) 0.32f else if (p < 67) 0.52f else if (p < 100) 0.74f else 1f),
            )
        }
    }
    if (conMeses) {
        val meses = semanas.map { LocalDate.ofEpochDay(it.first().first).monthValue }
        val cortes = (listOf(0) + (1 until meses.size).filter { meses[it] != meses[it - 1] } + meses.size).distinct()
        cortes.zipWithNext().forEach { (a, b) ->
            if ((b - a) * (an + sep) >= 26) l.texto(Fechas.mesCorto(meses[a]), 18 + a * (an + sep), y0 + 7 * (lado + sep), 16f, 11.5f, t.gris)
        }
    }
    val buenos = semanas.sumOf { d -> d.count { (_, p) -> p != null && p > 0 } }
    descripcion = "Tu constancia: $buenos días con metas cumplidas en $columnas semanas"
}

internal fun Escena.enQueSeFue() {
    abrir = "avances"
    val periodo = op.periodo ?: tipo.periodo ?: Periodo.SEMANA
    val p = Estadisticas.pilas(x.datos, periodo, x.dia, 0, inicioSemana)
    val total = p.totales.sum()
    val cuando = Estadisticas.tituloDe(periodo, x.dia)
    if (total == 0L) {
        abrir = "tiempo"
        aviso("cronometro", "Aún no mides tiempo", cuando.mayuscula())
        return
    }
    tarjeta()
    descripcion = "En qué se fue tu tiempo $cuando: " + p.habitos.mapIndexed { i, hb -> "${hb.nombre}, ${Estadisticas.horas(p.totales[i])}" }.joinToString("; ")
    var y = encabezado("En qué se fue tu tiempo", Estadisticas.horas(total), t.acento)
    val colores = p.habitos.map { t.tono(it.color) } + if (p.hayOtros) listOf(t.gris) else emptyList()
    val nombres = p.habitos.map { it.nombre } + if (p.hayOtros) listOf("Otros") else emptyList()
    if (h >= 200) {
        l.texto(cuando.mayuscula(), 18f, y - 2, 18f, 13f, t.gris, maximo = w - 36)
        y += 18
    }

    // Abajo, cada hábito con sus horas. Si no caben todos, quedan los que más tiempo llevan.
    val columnas = if (w >= 260) 2 else 1
    val filas = min((nombres.size + columnas - 1) / columnas, max(((h - y - 34) / 22).toInt(), 1))
    val yLista = h - 12 - filas * 22
    val anCol = (w - 36 - (columnas - 1) * 18) / columnas
    nombres.take(filas * columnas).forEachIndexed { i, nombre ->
        val cx = 18 + (i % columnas) * (anCol + 18)
        val cy = yLista + (i / columnas) * 22
        l.caja(cx, cy + 5.5f, 11f, 11f, 4f, colores[i])
        val an = l.texto(Estadisticas.horas(p.totales[i]), cx + anCol, cy, 22f, 13.5f, t.tinta, fuerte, Lado.DERECHA, anCol * 0.45f, 11f)
        l.texto(nombre, cx + 18, cy, 22f, 13.5f, t.tinta, maximo = anCol - 26 - an, minimo = 11f)
    }

    val alto = yLista - 8 - y
    if (alto < 66) {
        // Sin lugar para las columnas, todo el periodo va en una sola barra.
        val al = alto.coerceIn(8f, 20f)
        var cx = 18f
        p.totales.forEachIndexed { i, s ->
            val an = (w - 36 - 2 * (p.totales.size - 1)) * s / total
            l.caja(cx, y + (alto - al).coerceAtLeast(0f) / 2, an, al, 4f, colores[i])
            cx += an + 2
        }
        return
    }
    val hueco = if (p.pilas.size > 8) 5f else 9f
    val an = (w - 36 - (p.pilas.size - 1) * hueco) / p.pilas.size
    val base = yLista - 8 - 17
    val tope = p.pilas.maxOf { it.segundos.sum() }.coerceAtLeast(1)
    p.pilas.forEachIndexed { k, pila ->
        val cx = 18 + k * (an + hueco)
        var piso = base
        pila.segundos.forEachIndexed { i, s ->
            if (s > 0) {
                val al = max((base - y - 6) * s / tope, 3f)
                l.caja(cx, piso - al, an, al - 1.5f, 4 * factor, colores[i])
                piso -= al
            }
        }
        if (piso == base) l.caja(cx, base - 3, an, 3f, 1.5f, t.alta)
        l.texto(pila.etiqueta, cx + an / 2, base + 1, 16f, if (p.pilas.size > 8) 10.5f else 12f, t.gris, lado = Lado.CENTRO, maximo = an + hueco - 1, minimo = 8f)
    }
}

/** Azul lo que subió y naranja lo que bajó, como en la app. */
internal fun Escena.cambios() {
    abrir = "avances"
    if (sinHabitos()) return
    val periodo = op.periodo ?: tipo.periodo ?: Periodo.MES
    val todos = Estadisticas.cambios(x.datos, periodo, x.dia, 0, inicioSemana)
    val contra = Estadisticas.contraQue(periodo, x.dia)
    if (todos.isEmpty()) {
        aviso("barras", "Aún no se compara", "Faltan registros de antes")
        return
    }
    tarjeta()
    val y0 = encabezado("Qué subió y qué bajó", if (h < 170) "" else "contra $contra") + 6
    val caben = ((h - y0 - 8) / 28).toInt().coerceAtLeast(1)
    val lista = if (todos.size <= caben) todos else if (caben == 1) listOf(todos.maxBy { abs(it.puntos) }) else todos.take((caben + 1) / 2) + todos.takeLast(caben / 2)
    val al = ((h - y0 - 10) / lista.size).coerceIn(24f, 42f)
    val tope = lista.maxOf { abs(it.puntos) }.coerceAtLeast(1)
    val nombre = min(w * 0.3f, 120f)
    val numero = 58f
    val x0 = 18 + nombre + 8
    val medio = (x0 + w - 18 - numero) / 2
    val brazo = medio - x0
    if (brazo > 6) l.caja(medio - 0.5f, y0, 1f, al * lista.size, 0f, t.linea)
    lista.forEachIndexed { i, c ->
        val y = y0 + i * al
        val n = abs(c.puntos)
        l.texto(c.habito.nombre, 18f, y, al, 14.5f, t.tinta, fuerte, maximo = nombre, minimo = 11.5f)
        if (brazo > 6 && n > 0) {
            val an = max(brazo * n / tope, 4f)
            l.caja(if (c.puntos > 0) medio + 1 else medio - 1 - an, y + al / 2 - 7, an, 14f, 4 * factor, t.tono(if (c.puntos > 0) 1 else 8))
        }
        l.texto(if (n == 0) "Igual" else "${if (c.puntos > 0) "+" else "−"}$n ${if (n == 1) "pt" else "pts"}", w - 18, y, al, 14.5f, if (n == 0) t.gris else t.tinta, fuerte, Lado.DERECHA, numero, 11f)
    }
    descripcion = "Contra $contra: " + lista.joinToString { "${it.habito.nombre} ${if (it.puntos == 0) "igual" else if (it.puntos > 0) "subió ${it.puntos}" else "bajó ${-it.puntos}"}" }
}

internal fun Escena.medicion(hb: Habito) {
    val periodo = op.periodo ?: tipo.periodo ?: Periodo.SEMANA
    val m = Mediciones.de(x.datos, hb, periodo, x.dia)
    abrir = "mediciones?habito=${hb.id}"
    tarjeta()
    val color = t.tono(hb.color)
    var y = encabezado(hb.nombre, Mediciones.texto(hb, m.total), color)
    descripcion = "${hb.nombre}: ${Mediciones.texto(hb, m.total)} ${m.titulo}"
    if (h >= 130) {
        val nota = if (m.activos == 0) "Nada registrado ${m.titulo}" else "Promedio ${Mediciones.texto(hb, m.promedio)}, mejor ${if (periodo == Periodo.ANIO) "mes" else "día"} ${Mediciones.texto(hb, m.mejor)}"
        l.texto(nota, 18f, y - 2, 18f, 13f, t.gris, maximo = w - 36, minimo = 11f)
        y += 18
    }
    y += 6
    val base = h - 30
    if (base - y < 14) return
    val hueco = if (m.barras.size > 12) 2.5f else if (m.barras.size > 8) 6f else 10f
    val an = (w - 36 - (m.barras.size - 1) * hueco) / m.barras.size
    val tope = max(m.mejor, m.meta).takeIf { it > 0 } ?: 1.0
    m.barras.forEachIndexed { i, b ->
        val cx = 18 + i * (an + hueco)
        val al = if (b.valor <= 0) 3f else max(((base - y) * b.valor / tope).toFloat(), 5f)
        if (!b.futura) l.caja(cx, base - al, an, al, min(7f, an * 0.35f) * factor, if (b.valor <= 0) t.alta else if (b.cumplida) color else Paleta.conAlfa(color, 0.5f))
        if (b.etiqueta.isNotEmpty()) l.texto(b.etiqueta, cx + an / 2, base + 3, 17f, 12f, if (b.dia == x.dia) t.tinta else t.gris, fuerte, Lado.CENTRO, max(an + hueco, 20f), 9f)
    }
    if (m.meta > 0 && m.activos > 0) {
        // La meta de cada día, como una línea de guiones.
        val yMeta = base - ((base - y) * m.meta / tope).toFloat()
        var cx = 18f
        while (cx < w - 18) {
            l.caja(cx, yMeta - 0.75f, min(5f, w - 18 - cx), 1.5f, 0.7f, t.gris)
            cx += 9
        }
    }
}
