package com.edwardgmx.orbita.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.DiaHabito
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.tenue
import androidx.compose.ui.graphics.toArgb
import com.edwardgmx.orbita.dominio.Vidrio

/** Anillo de avance con el icono al centro. Con varios horarios se parte en tramos. */
@Composable
fun AnilloHabito(e: DiaHabito, modifier: Modifier = Modifier, tam: Dp = 46.dp) {
    val c = Orbita.colores
    val color = c.tono(e.habito.color)
    val pista = c.borde.tenue(if (c.oscuro) 0.75f else 0.6f)
    val avance by animateFloatAsState(e.progreso, tween(420), label = "avance")
    Box(modifier.size(tam), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (e.porTramos) tramos(e.tramos.sortedBy { it.indice }.map { it.duracion.coerceAtLeast(1).toFloat() to it.hecho }, color, pista)
            else anillo(avance, color, pista)
        }
        Icono(e.habito.icono, tam = tam * 0.44f, color = color)
    }
}

private fun DrawScope.anillo(avance: Float, color: Color, pista: Color) {
    val g = size.minDimension * 0.068f
    val s = Size(size.width - g, size.height - g)
    drawArc(pista, 0f, 360f, false, Offset(g / 2, g / 2), s, style = Stroke(g))
    if (avance > 0) drawArc(color, -90f, 360f * avance, false, Offset(g / 2, g / 2), s, style = Stroke(g, cap = StrokeCap.Round))
}

private fun DrawScope.tramos(partes: List<Pair<Float, Boolean>>, color: Color, pista: Color) {
    val g = size.minDimension * 0.1f
    val s = Size(size.width - g, size.height - g)
    val total = partes.sumOf { it.first.toDouble() }.toFloat()
    val hueco = minOf(16f, 360f / partes.size * 0.3f)
    var desde = -90f
    for ((peso, hecho) in partes) {
        val giro = 360f * peso / total
        drawArc(if (hecho) color else pista, desde + hueco / 2, (giro - hueco).coerceAtLeast(2f), false, Offset(g / 2, g / 2), s, style = Stroke(g))
        desde += giro
    }
}

@Composable
fun TarjetaHabito(e: DiaHabito, alMarcar: () -> Unit, alAbrir: () -> Unit, alMantener: () -> Unit, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    val tono = c.tono(e.habito.color)
    val lleno = e.lleno
    val fondo by animateColorAsState(if (lleno) tono else c.alta, label = "boton")
    val suma = e.suma
    Tarjeta(modifier.height(112.dp), color = tinte(e.habito.color, e.cumplido), relleno = PaddingValues(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 11.dp), alTocar = alAbrir, alMantener = alMantener) {
        Row(Modifier.fillMaxWidth()) {
            AnilloHabito(e)
            Spacer(Modifier.weight(1f))
            BotonIcono(
                if (suma) "mas" else "marca",
                when {
                    lleno -> "Quitar lo último de ${e.habito.nombre}"
                    suma -> "Sumar ${Unidades.amable(e.habito.paso, e.habito.unidad)} a ${e.habito.nombre}"
                    else -> "Marcar ${e.habito.nombre}"
                },
                alMarcar, fondo = fondo, color = if (lleno) c.sobreTono else c.tinta, icono = 20.dp, grosor = 2.5f,
            )
        }
        Spacer(Modifier.weight(1f))
        Texto(e.habito.nombre, tam = 15, peso = FontWeight.SemiBold, lineas = 1)
        Gris(Frases.estado(e), tam = 13, lineas = 1)
    }
}

/** Con vidrio, la tarjeta de algo cumplido se tiñe de su color. */
@Composable
fun tinte(color: Int, si: Boolean = true): Color {
    val c = Orbita.colores
    val fondo by animateColorAsState(if (si && c.vidrio) Color(Vidrio.tinte(c.tono(color).toArgb(), c.oscuro)) else c.superficie, tween(350), label = "tinte")
    return fondo
}

/** Cuadro de un día: se llena de abajo hacia arriba según el avance. */
@Composable
fun CeldaDia(e: DiaHabito?, esHoy: Boolean, modifier: Modifier = Modifier, texto: String = valorCorto(e), tenue: Boolean = e?.toca == false, alTocar: (() -> Unit)? = null) {
    val c = Orbita.colores
    val forma = Orbita.formas.r(12)
    val avance = if (e == null) 0f else if (e.cumplido) 1f else e.progreso
    val desc = e?.let { "${Fechas.larga(it.dia)}: ${Frases.estado(it)}" }.orEmpty()
    Box(
        modifier.clip(forma).background(if (tenue) c.alta.tenue(0.32f) else c.alta).then(if (esHoy) Modifier.border(2.dp, c.tinta, forma) else Modifier)
            .then(if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier).semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        if (e != null && avance > 0) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(avance)
                    .background(if (e.cumplido) c.tono(e.habito.color) else c.parcial(e.habito.color)),
            )
        }
        if (e != null && e.cumplido && e.habito.tipo != TipoHabito.MEDIBLE) Icono("marca", tam = 15.dp, color = c.sobreTono, grosor = 3.2f)
        else if (e?.omitido == true) Icono("omitir", tam = 13.dp, color = c.gris)
        else Texto(texto, tam = 13, peso = FontWeight.Bold, lineas = 1, color = if (e?.cumplido == true) c.sobreTono else c.tinta)
    }
}

fun valorCorto(e: DiaHabito?): String = when {
    e == null || e.valor <= Reglas.SIN_META -> ""
    e.habito.tipo != TipoHabito.MEDIBLE -> if (e.varios) "${e.hechos}" else ""
    e.valor >= 1000 -> "${Unidades.numero(Math.round(e.valor / 100) / 10.0)}k"
    e.valor >= 10 -> Unidades.numero(Math.round(e.valor).toDouble())
    else -> Unidades.numero(e.valor)
}

/** Barras verticales simples, con su valor arriba y su etiqueta abajo. */
data class BarraVista(val etiqueta: String, val valor: Float, val texto: String, val color: Color)

@Composable
fun Barras(barras: List<BarraVista>, alto: Dp, modifier: Modifier = Modifier, tope: Float? = null) {
    val maximo = tope ?: barras.maxOfOrNull { it.valor }?.takeIf { it > 0 } ?: 1f
    Row(
        modifier.fillMaxWidth().height(alto),
        horizontalArrangement = Arrangement.spacedBy(if (barras.size > 8) 5.dp else 10.dp), verticalAlignment = Alignment.Bottom,
    ) {
        barras.forEach { b ->
            val v by animateFloatAsState(b.valor / maximo, tween(450), label = "barra")
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Texto(b.texto, tam = if (barras.size > 8) 11 else 13, peso = FontWeight.SemiBold, lineas = 1)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(((alto.value - 44).coerceAtLeast(10f) * v).coerceAtLeast(if (b.valor > 0) 6f else 3f).dp)
                        .clip(Orbita.formas.r(10)).background(if (b.valor > 0) b.color else Orbita.colores.alta),
                )
                Spacer(Modifier.height(4.dp))
                Gris(b.etiqueta, tam = if (barras.size > 8) 11 else 12, lineas = 1)
            }
        }
    }
}
