package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.dominio.DiaAcomodado
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Medido
import com.edwardgmx.orbita.dominio.MedidasDia
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.ParteDia
import com.edwardgmx.orbita.dominio.Pieza
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.tema.Capas
import com.edwardgmx.orbita.ui.tema.FondoHecho
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.recordarCapas
import com.edwardgmx.orbita.ui.tema.vidrioLleno
import kotlin.math.abs
import kotlin.math.sqrt

/** De dónde a dónde va una pieza a lo ancho. */
private class Ancho(val x: Dp, val w: Dp)

/**
 * El día a escala: cada cosa mide lo que dura y las horas van a la izquierda.
 * A la derecha, una línea por cada hábito que se puede hacer a cierta parte del día.
 */
@Composable
fun HorarioDelDia(d: DiaAcomodado, medidas: MedidasDia, abierto: Boolean, m: ManosAgenda, alAbrir: (Boolean) -> Unit) {
    val c = Orbita.colores
    val capas = recordarCapas()
    val letra = medidas.minimo / 36f
    val izquierda = (54 * letra).dp
    val carriles = (d.lineas.maxOfOrNull { it.lugar } ?: -1) + 1
    // Con muchas líneas se juntan un poco para no quitarles lugar a las tarjetas.
    val paso = if (carriles <= 4) 12f else (48f / carriles).coerceAtLeast(6f)
    val alto by animateDpAsState(d.alto.dp, tween(320), label = "alto")
    val actual by rememberUpdatedState(d)
    val manos by rememberUpdatedState(m)
    val total = d.alto
    fun lugar(minuto: Int) = (d.y(minuto) / total).coerceIn(0f, 1f)
    val paradas = listOf(
        0f to capas.parte(ParteDia.MANANA), lugar(10 * 60) to capas.parte(ParteDia.MANANA, 0.85f), lugar(14 * 60) to capas.parte(ParteDia.TARDE),
        lugar(18 * 60) to capas.parte(ParteDia.TARDE, 0.9f), lugar(21 * 60) to capas.parte(ParteDia.NOCHE), 1f to capas.parte(ParteDia.NOCHE, 0.8f),
    )
    val fondo = remember(paradas, c.luz) { FondoHecho.vertical(paradas, c.luz, 0.06f) }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(alto).vidrioLleno(Orbita.formas.r(28), fondo, sombra = true, recortar = false).clipToBounds()
            .pointerInput(Unit) { detectTapGestures { p -> manos.agregar(actual.minutoEn(p.y / density).coerceAtMost(MINUTOS_DIA - 15)) } },
    ) {
        val w = maxWidth
        Horas(d, izquierda, letra)

        val anchos = HashMap<String, Ancho>()
        for (p in d.piezas) {
            val madre = p.padre?.let { anchos[it] }
            val x0 = madre?.let { it.x + 10.dp } ?: izquierda
            val x1 = madre?.let { it.x + it.w - 9.dp } ?: (w - if (p.lineas == 0) 8.dp else (10 + (p.lineas - 1) * paso + 13).dp)
            val an = (x1 - x0 - 4.dp * (p.carril.total - 1)) / p.carril.total
            anchos[p.e.clave] = Ancho(x0 + (an + 4.dp) * p.carril.indice, an.coerceAtLeast(20.dp))
        }
        // El trabajo va debajo de la línea de la hora. Lo demás, encima.
        for (p in d.piezas) if (p.cabeza != null && p.nivel == 0) key("zona-${p.e.clave}") { EnSuLugar(p.y, p.alto, anchos.getValue(p.e.clave)) { Zona(p, capas, m) } }
        d.yAhora?.let { LineaAhora(it, m.ahora ?: 0, izquierda, letra) }
        for (p in d.piezas) key(p.e.clave) {
            val a = anchos.getValue(p.e.clave)
            if (p.cabeza != null && p.nivel == 0) EnSuLugar(p.y + p.cabeza, medidas.cabeza, a) {
                if (p.e.medido != null && conRatos(p.e)) Box(Modifier.fillMaxSize().clickable(onClickLabel = "Ver sus ratos") { m.abrir(p.e) }) { ContenidoMedido(p.e, p.e.medido, medidas.cabeza, a.w, letra, m) }
                else Contenido(p, medidas.cabeza, a.w, letra, m)
            }
            else EnSuLugar(p.y, p.alto, a) { TarjetaPieza(p, a.w, medidas, letra, capas, m) }
        }
        Lineas(d, paso)
        if (d.corte != null) Antes(d, medidas, abierto, capas, m, alAbrir)
    }
}

/** Pone algo en su lugar, y lo desliza cuando cambia. */
@Composable
private fun EnSuLugar(y: Float, alto: Float, a: Ancho, contenido: @Composable () -> Unit) {
    val arriba = animateDpAsState(y.dp, tween(320), label = "lugar")
    Box(Modifier.offset { IntOffset(a.x.roundToPx(), arriba.value.roundToPx()) }.size(a.w, alto.dp)) { contenido() }
}

@Composable
private fun Horas(d: DiaAcomodado, izquierda: Dp, letra: Float) {
    val oscuro = Orbita.colores.oscuro
    val raya = Color.White.copy(alpha = if (oscuro) 0.1f else 0.55f)
    Canvas(Modifier.fillMaxSize()) {
        for ((_, y) in d.horas) drawLine(raya, Offset(izquierda.toPx(), y.dp.toPx()), Offset(size.width, y.dp.toPx()), 1.dp.toPx())
    }
    val alto = 18 * letra
    for ((minuto, y) in d.horas) Texto(
        Mediciones.hora(minuto / 60), Modifier.offset(0.dp, (y - alto / 2).dp).width(izquierda - 8.dp), tam = 12, peso = FontWeight.Medium,
        color = Color(ParteDia.de(minuto).letra(oscuro)), alineado = TextAlign.End, lineas = 1,
    )
    // Un icono donde empieza cada parte del día.
    for (p in ParteDia.entries) {
        val y = d.y(p.inicio) + if (p == ParteDia.MANANA) 9f else 21 * letra
        val cabe = d.y(p.inicio) >= d.y(d.horas.firstOrNull()?.first ?: 0) - 60 && (d.corte == null || d.piezas.isEmpty() || d.y(p.inicio) > 40f)
        if (cabe && y > 8 && d.horas.none { abs(it.second - y) < 17 * letra } && (d.yAhora == null || abs(d.yAhora - y) > 23)) {
            Icono(p.icono, Modifier.offset(izquierda - 29.dp, (y - 9).dp), tam = 18.dp, color = Color(p.letra(oscuro)))
        }
    }
}

@Composable
private fun LineaAhora(y: Float, minuto: Int, izquierda: Dp, letra: Float) {
    val c = Orbita.colores
    val lugar = animateDpAsState(y.dp, tween(320), label = "ahora")
    val alto = 24.dp * letra
    val luz = c.luz?.let { Color(it.brillo) }
    Box(Modifier.fillMaxWidth().offset { IntOffset(0, (lugar.value - alto / 2).roundToPx()) }.height(alto)) {
        Canvas(Modifier.fillMaxSize()) {
            val x = (izquierda / 2).toPx()
            if (luz != null && c.oscuro) drawCircle(Brush.radialGradient(listOf(luz.copy(alpha = 0.55f), luz.copy(alpha = 0f)), Offset(x, center.y), 42.dp.toPx()), 42.dp.toPx(), Offset(x, center.y))
            drawLine(c.tinta, Offset(x, center.y), Offset(size.width, center.y), 3.dp.toPx())
        }
        Box(Modifier.padding(start = 3.dp).width(izquierda - 7.dp).fillMaxHeight().clip(CircleShape).background(c.tinta), contentAlignment = Alignment.Center) {
            Texto(Fechas.horaSola(minuto), tam = 13, peso = FontWeight.Bold, color = if (c.oscuro) Color(0xFF10202B) else Color.White, lineas = 1)
        }
    }
}

@Composable
private fun Zona(p: Pieza, capas: Capas, m: ManosAgenda) {
    val vivo = vivo(p.e)
    val raya = if (Orbita.colores.oscuro) Color.White.copy(alpha = 0.15f) else Color(0xFF14323C).copy(alpha = 0.12f)
    // Puede medir medio día, así que no se recorta: las rayas se acortan en las esquinas y al tocarla no lleva onda.
    val tocar = if (p.e.contiene) Modifier else Modifier.clickable(interactionSource = null, indication = null) { m.abrir(p.e) }
    val x = p.e.medido
    val fondo = if (x == null) capas.zona(vivo) else if (conRatos(p.e)) capas.medida(vivo, x) else capas.neutra(true)
    Box(Modifier.fillMaxSize().vidrioLleno(Orbita.formas.r(20), fondo, 0.1f, filo = vivo.copy(alpha = if (x != null && !conRatos(p.e)) 0.2f else 0.5f), recortar = false).then(tocar)) {
        Canvas(Modifier.fillMaxSize()) {
            val r = 20.dp.toPx()
            for (y in p.rayas) {
                val h = y.dp.toPx()
                val dentro = (r - minOf(h, size.height - h)).coerceIn(0f, r)
                val x = r - sqrt(r * r - dentro * dentro)
                drawLine(raya, Offset(x, h), Offset(size.width - x, h), 1.dp.toPx())
            }
        }
        Barrita(p.e)
    }
}

/** Si se ve con sus horas y pausas, y no solo cuánto fue. Lo que mide el cronómetro siempre se ve así. */
private fun conRatos(e: Elemento): Boolean = e.medido != null && (e.medido.detalle || e.medido.vivo)

@Composable
internal fun TarjetaPieza(p: Pieza, w: Dp, medidas: MedidasDia, letra: Float, capas: Capas, m: ManosAgenda) {
    val e = p.e
    if (e.medido != null && conRatos(e)) {
        val forma = Orbita.formas.r(if (p.alto < 30) 10 else 15)
        val vivo = vivo(e)
        Box(
            Modifier.fillMaxSize().vidrioLleno(forma, capas.medida(vivo, e.medido), 0.12f).then(if (e.medido.vivo) Modifier.border(1.5.dp, vivo.copy(alpha = 0.75f), forma) else Modifier)
                .clickable(onClickLabel = if (e.medido.vivo) "Abrir el cronómetro" else "Ver sus ratos") { m.abrir(e) },
        ) {
            ContenidoMedido(e, e.medido, if (p.cabeza != null) medidas.cabeza else p.alto, w, letra, m)
            Barrita(e)
        }
        return
    }
    val pintada = e.origen == Origen.EVENTO || e.origen == Origen.FIJO
    val color = if (pintada) capas.pintada(vivo(e), p.pasada) else capas.neutra(e.hecho || p.pasada && e.origen == Origen.TAREA)
    Box(
        Modifier.fillMaxSize().vidrioLleno(Orbita.formas.r(if (p.alto < 30) 10 else 15), color, if (e.hecho || p.pasada && pintada) 0.05f else if (pintada) 0.1f else 0.13f)
            .clickable { m.abrir(e) },
    ) { Contenido(p, if (p.cabeza != null) medidas.cabeza else p.alto, w, letra, m) }
}

/** Cuándo se hizo y cuánto fue en total. */
@Composable
private fun ContenidoMedido(e: Elemento, x: Medido, alto: Float, w: Dp, letra: Float, m: ManosAgenda) {
    val c = Orbita.colores
    val grande = alto > 50 * letra
    val detenido = m.ahora?.let(x::detenido) == true
    // Sin lugar para la barrita abajo, el texto sube un poco para no encimarse.
    val abajo = if (!grande && x.conPausas) 7.dp else 0.dp
    Row(
        Modifier.fillMaxWidth().height(alto.dp).padding(start = 7.dp, end = 11.dp, top = if (grande) 7.dp else 0.dp, bottom = abajo),
        verticalAlignment = if (grande) Alignment.Top else Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (w > 92.dp * letra) {
            val color = colorDe(e)
            val icono = if (x.vivo || x.parcial && !x.anotado) e.icono else "marca"
            Box(
                Modifier.size(24.dp).clip(CircleShape).then(if (x.anotado) Modifier.background(if (c.oscuro) Color(0x590A121A) else Color(0x66FFFFFF)).border(2.dp, color, CircleShape) else Modifier.background(color)),
                contentAlignment = Alignment.Center,
            ) { Icono(icono, tam = 14.dp, color = if (x.anotado) color else sobreColor(e), grosor = if (icono == "marca") 3f else 2.2f) }
        }
        Column(Modifier.weight(1f).padding(top = if (grande) 2.dp else 0.dp)) {
            Texto(e.titulo, tam = 14, peso = FontWeight.SemiBold, lineas = 1)
            if (grande) Texto(
                when {
                    x.anotado -> "Anotado a ${Fechas.conArticulo(x.fin)}"
                    x.vivo -> "Desde ${Fechas.conArticulo(e.inicio)}"
                    else -> Fechas.rango(e.inicio, e.fin)
                },
                tam = 12, lineas = 1,
            )
        }
        val en = if (x.conPausas) "en ${Fechas.breve(e.duracion)}" else ""
        if (grande) Column(Modifier.padding(top = 2.dp), horizontalAlignment = Alignment.End) {
            Texto(x.total, tam = 14, peso = FontWeight.Bold, lineas = 1)
            val nota = if (detenido) "En pausa" else en
            if (nota.isNotEmpty() && w >= 150.dp * letra) Texto(nota, tam = 12, lineas = 1)
        } else if (w >= 120.dp * letra) Texto(if (en.isEmpty() || w < 190.dp * letra) x.total else "${x.total} $en", tam = 13, peso = FontWeight.Bold, lineas = 1)
    }
}

/** Los ratos de una tarjeta a escala, con sus pausas en blanco. */
@Composable
private fun Barrita(e: Elemento) {
    val x = e.medido?.takeIf { it.conPausas } ?: return
    val color = colorDe(e)
    val pista = if (Orbita.colores.oscuro) Color.White.copy(alpha = 0.2f) else Color(0xFF14323C).copy(alpha = 0.14f)
    Canvas(Modifier.fillMaxSize()) {
        val a = 40.dp.toPx().coerceAtMost(size.width * 0.3f)
        val largo = size.width - a - 11.dp.toPx()
        val grosor = 4.dp.toPx()
        val y = size.height - 5.dp.toPx() - grosor
        val redondo = CornerRadius(grosor / 2)
        drawRoundRect(pista, Offset(a, y), Size(largo, grosor), redondo)
        val dura = e.duracion.coerceAtLeast(1)
        for ((de, hasta) in x.ratos) {
            val x0 = a + largo * (de - e.inicio).coerceAtLeast(0) / dura
            val ancho = (largo * (minOf(hasta, e.fin) - maxOf(de, e.inicio)) / dura).coerceAtLeast(grosor)
            drawRoundRect(color, Offset(x0.coerceAtMost(a + largo - ancho), y), Size(ancho, grosor), redondo)
        }
    }
}

/** El icono, qué es, cuándo y su casilla. Se quitan datos conforme hay menos lugar. */
@Composable
private fun Contenido(p: Pieza, alto: Float, w: Dp, letra: Float, m: ManosAgenda) {
    val e = p.e
    val c = Orbita.colores
    val chica = alto < 43 * letra
    val angosta = w < 168.dp * letra
    val marca = m.seMarca(e)
    val apagada = e.hecho || p.pasada && (e.origen == Origen.EVENTO || e.origen == Origen.FIJO)
    val tam = if (chica) 24.dp else 28.dp
    val grande = alto > 52 * letra
    Row(
        Modifier.fillMaxSize().then(if (p.cabeza != null && p.nivel == 0) Modifier.clickable { m.abrir(e) } else Modifier)
            .padding(start = 7.dp, end = if (marca) 2.dp else 10.dp, top = if (grande) 7.dp else 0.dp),
        verticalAlignment = if (grande) Alignment.Top else Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (w > 92.dp * letra) Box(Modifier.alpha(if (apagada) 0.66f else 1f)) {
            if (e.origen == Origen.HABITO) Aro(e, tam)
            else Box(Modifier.size(tam).clip(Orbita.formas.r(9)).background(colorDe(e)), contentAlignment = Alignment.Center) { Icono(e.icono, tam = 16.dp, color = sobreColor(e), grosor = 2.1f) }
        }
        Column(Modifier.weight(1f).alpha(if (apagada) 0.7f else 1f)) {
            Texto(e.titulo, tam = 14, peso = FontWeight.SemiBold, lineas = 1)
            val nota = if (chica) "" else notaDe(p)
            if (nota.isNotEmpty()) Texto(nota, tam = 12, lineas = 1, color = c.media)
        }
        val lado = if (angosta) "" else ladoDe(p, chica, marca, m.ahora)
        if (lado.isNotEmpty()) Texto(lado, tam = 13, peso = FontWeight.SemiBold, lineas = 1)
        if (marca) BotonMarca(e, m, 29.dp, 26.dp, Modifier.width(44.dp).then(if (grande) Modifier.height(36.dp) else Modifier.fillMaxHeight()).then(if (grande) Modifier.offset(0.dp, (-4).dp) else Modifier))
    }
}

private fun juntar(vararg l: String) = l.filter { it.isNotEmpty() }.joinToString(", ")

/** El segundo renglón de una tarjeta. */
private fun notaDe(p: Pieza): String {
    val e = p.e
    val rango = if (e.duracion > 0) Fechas.rango(e.inicio, e.fin) else Fechas.hora(e.inicio)
    return when {
        e.medido != null -> e.medido.total
        // Lo que falta de algo que ya pasó de su hora ya no lleva la hora.
        e.hasta > 0 -> e.nota
        e.forma == Forma.FRANJA -> if (ParteDia.exacta(e) == null) juntar(e.nota, rango) else e.nota.ifEmpty { Frases.parte(e.inicio, e.fin) }
        p.cabeza != null -> rango
        e.origen == Origen.TAREA -> juntar("Tarea", rango)
        e.origen == Origen.HABITO -> juntar(e.nota, rango)
        else -> juntar(e.nota, if (e.nota.isEmpty()) rango else Fechas.duracion(e.duracion))
    }
}

/** Lo que va a la derecha: cuánto falta, o la hora si no cabe el segundo renglón. */
private fun ladoDe(p: Pieza, chica: Boolean, marca: Boolean, ahora: Int?): String {
    val e = p.e
    return when {
        e.medido != null -> if (chica) e.medido.total else ""
        e.forma == Forma.FRANJA -> if (chica) e.nota.substringBefore(',') else ""
        marca || e.origen == Origen.HABITO || e.origen == Origen.TAREA -> if (chica) Fechas.hora(e.inicio) else ""
        ahora == null -> if (chica) Fechas.hora(e.inicio) else ""
        p.pasada -> ""
        e.inicio > ahora -> "en ${Fechas.breve(e.inicio - ahora)}"
        else -> Fechas.conVerbo("Queda", e.fin - ahora, breve = true)
    }
}

/** El rato en que se puede hacer cada hábito. Lo que ya pasó de ese rato va más tenue. */
@Composable
private fun Lineas(d: DiaAcomodado, paso: Float) {
    val colores = d.lineas.map { colorDe(it.e) }
    Canvas(Modifier.fillMaxSize()) {
        val ahora = d.yAhora ?: -1f
        d.lineas.forEachIndexed { i, l ->
            val x = size.width - (12 + l.lugar * paso).dp.toPx()
            fun tramo(a: Float, b: Float, fuerza: Float) {
                if (b - a > 1) drawLine(colores[i].copy(alpha = fuerza), Offset(x, (a + 2).dp.toPx()), Offset(x, (b - 2).dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
            }
            val fin = l.y + l.alto
            val fuerza = if (l.e.hecho) 0.35f else 1f
            when {
                ahora <= l.y -> tramo(l.y, fin, fuerza)
                ahora >= fin -> tramo(l.y, fin, 0.35f)
                else -> {
                    tramo(l.y, ahora, 0.35f)
                    tramo(ahora, fin, fuerza)
                }
            }
        }
    }
}

/** Lo que ya pasó, junto en una fila. Al tocarla se ve el día completo. */
@Composable
private fun Antes(d: DiaAcomodado, medidas: MedidasDia, abierto: Boolean, capas: Capas, m: ManosAgenda, alAbrir: (Boolean) -> Unit) {
    val faltan = d.faltan.map { it.titulo }.distinct()
    val color = capas.neutra()
    Row(
        Modifier.padding(7.dp).fillMaxWidth().height((if (abierto) medidas.boton - 10 else medidas.franja - 14).dp)
            .vidrioLleno(Orbita.formas.r(21), color)
            .clickable(onClickLabel = if (abierto) "Ocultar lo que ya pasó" else "Ver el día completo") { alAbrir(!abierto) }
            .semantics { stateDescription = if (abierto) "Abierto" else "Cerrado" }.padding(start = 14.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Texto(if (abierto) "Ocultar lo que ya pasó" else "Antes", tam = 14, peso = FontWeight.SemiBold, lineas = 1)
            if (!abierto) Texto(
                if (faltan.isEmpty()) "Todo listo" else if (faltan.size <= 2) "Falta${if (faltan.size > 1) "n" else ""} ${faltan.joinToString(" y ")}" else "Faltan ${faltan.size} cosas",
                tam = 13, lineas = 1,
            )
        }
        if (!abierto) {
            // Lo que faltó primero, para que siempre se alcance a ver.
            val (pendientes, listos) = d.antes.distinctBy { it.origen to if (it.refId > 0) it.refId else it.clave }.partition { it in d.faltan }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { (listos.takeLast((5 - pendientes.size).coerceAtLeast(0)) + pendientes.takeLast(5)).forEach { Marquita(it, it in pendientes) } }
        }
        Icono(if (abierto) "subir_uno" else "abajo", tam = 18.dp, grosor = 2.2f)
    }
}

@Composable
private fun Marquita(e: Elemento, falta: Boolean) {
    val forma = if (e.origen == Origen.HABITO) CircleShape else Orbita.formas.r(8)
    val color = colorDe(e)
    if (falta) Box(Modifier.size(24.dp).clip(forma).background(if (Orbita.colores.oscuro) Color(0xFF14242F) else Color.White).border(2.dp, color, forma), contentAlignment = Alignment.Center) { Icono(e.icono, tam = 13.dp, color = color, grosor = 2.2f) }
    else Box(Modifier.size(24.dp).alpha(0.6f).clip(forma).background(color), contentAlignment = Alignment.Center) { Icono(e.icono, tam = 14.dp, color = sobreColor(e), grosor = 2.2f) }
}
