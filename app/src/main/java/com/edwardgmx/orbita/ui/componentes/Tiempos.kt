package com.edwardgmx.orbita.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa
import com.edwardgmx.orbita.ui.tema.tenue
import kotlin.math.abs

/**
 * Una hora o duración con botones para moverla poco a poco. El recuadro con el lápiz permite poner la exacta.
 * Si el nombre no cabe a un lado, por ejemplo con letra grande, se pone arriba.
 */
@Composable
fun AjusteTiempo(
    nombre: String, valor: String, paso: Int, alMover: (Int) -> Unit, alTocar: () -> Unit, modifier: Modifier = Modifier,
    tono: Color = Orbita.colores.acento, nota: String? = null,
) {
    val densidad = LocalDensity.current
    val anchoValor = 116.dp * densidad.fontScale.coerceAtLeast(1f)
    val medidor = rememberTextMeasurer()
    val estilo = Orbita.letras.texto(15, FontWeight.SemiBold)
    // Se mide al menos como «Empieza», para que en un mismo grupo no queden unos nombres arriba y otros a un lado.
    val palabra = remember(nombre, estilo, densidad) { with(densidad) { (nombre.split(' ') + "Empieza").maxOf { medidor.measure(it, estilo).size.width }.toDp() } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val arriba = palabra + anchoValor + 116.dp > maxWidth
        val etiqueta: @Composable (Modifier) -> Unit = { m ->
            Column(m) {
                Text(nombre, style = estilo)
                if (nota != null) Gris(nota, tam = 13)
            }
        }
        val controles: @Composable (Modifier, Modifier) -> Unit = { m, recuadro ->
            Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                PasoTiempo(nombre, -paso, alMover)
                Recuadro(nombre, valor, tono, alTocar, recuadro)
                PasoTiempo(nombre, paso, alMover)
            }
        }
        if (arriba) Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            etiqueta(Modifier)
            controles(Modifier.fillMaxWidth(), Modifier.weight(1f))
        } else Row(Modifier.heightIn(min = 52.dp).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            etiqueta(Modifier.weight(1f).padding(end = 6.dp))
            controles(Modifier, Modifier.width(anchoValor))
        }
    }
}

@Composable
private fun PasoTiempo(nombre: String, n: Int, alMover: (Int) -> Unit) = Box(
    Modifier.size(46.dp, 44.dp).placa(Orbita.formas.r(15), Orbita.colores.alta).clickable(role = Role.Button) { alMover(n) }
        .semantics { contentDescription = "$nombre, ${abs(n)} minutos ${if (n < 0) "menos" else "más"}" },
    contentAlignment = Alignment.Center,
) { Texto(if (n < 0) "−${-n}" else "+$n", tam = 14, peso = FontWeight.SemiBold, lineas = 1) }

/** El valor con su orilla de color y un lápiz, para que se note que se puede cambiar. */
@Composable
private fun Recuadro(nombre: String, valor: String, tono: Color, alTocar: () -> Unit, modifier: Modifier) {
    val forma = Orbita.formas.r(15)
    Row(
        modifier.height(44.dp).clip(forma).background(tono.copy(alpha = 0.16f)).border(1.5.dp, tono.copy(alpha = 0.55f), forma)
            .clickable(role = Role.Button, onClickLabel = "Elegir", onClick = alTocar).semantics { contentDescription = "$nombre, $valor" }.padding(horizontal = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(valor, Modifier.weight(1f, fill = false), style = Orbita.letras.titulo(if (valor.length > 8) 15 else 18), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icono("editar", tam = 13.dp, color = Orbita.colores.gris)
    }
}

/** Botón chico para ver el reloj en 12 o en 24 horas. Un toque en cualquier parte lo cambia. */
@Composable
fun BotonVista(doce: Boolean, alCambiar: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    val forma = CircleShape
    Box(
        modifier.clip(forma).clickable(role = Role.Button) { alCambiar(!doce) }
            .semantics { contentDescription = if (doce) "Ver el reloj en 24 horas" else "Ver el reloj en 12 horas" }.padding(vertical = 5.dp),
    ) {
        Row(Modifier.placa(forma, if (c.vidrio) c.barra else c.superficie).border(1.dp, c.borde, forma).padding(3.dp)) {
            listOf("12" to doce, "24" to !doce).forEach { (texto, si) ->
                val fondo by animateColorAsState(if (si) c.acento else c.acento.copy(alpha = 0f), label = "vista")
                Box(Modifier.size(37.dp, 28.dp).clip(forma).background(fondo), contentAlignment = Alignment.Center) {
                    // El botón ya se describe completo, así que los números no se leen aparte.
                    Text(texto, Modifier.clearAndSetSemantics { }, style = Orbita.letras.texto(13, FontWeight.Bold), color = if (si) c.sobreAcento else c.media, maxLines = 1)
                }
            }
        }
    }
}

/** Una línea de tiempo con uno o varios ratos pintados. Los ratos van en minutos. */
@Composable
fun LineaDeTiempo(ratos: List<Triple<Int, Int, Color>>, desde: Int, hasta: Int, modifier: Modifier = Modifier, alto: Dp = 16.dp) {
    val total = (hasta - desde).coerceAtLeast(1).toFloat()
    BoxWithConstraints(modifier.fillMaxWidth().height(alto).clip(Orbita.formas.r(7)).background(Orbita.colores.alta.tenue(0.7f))) {
        val w = maxWidth
        ratos.forEach { (a, b, color) ->
            val x = ((a - desde) / total).coerceIn(0f, 1f)
            val y = ((b - desde) / total).coerceIn(0f, 1f)
            if (y > x || a == b) Box(Modifier.offset(x = w * x).width((w * (y - x)).coerceAtLeast(4.dp)).fillMaxHeight().clip(Orbita.formas.r(6)).background(color))
        }
    }
}

/** Un día de la semana con su línea de tiempo. Al tocarlo se edita abajo. */
@Composable
fun FilaDia(nombre: String, ratos: List<Triple<Int, Int, Color>>, desde: Int, hasta: Int, texto: String, elegido: Boolean, tenue: Boolean, alTocar: () -> Unit) {
    val c = Orbita.colores
    Row(
        Modifier.fillMaxWidth().placa(Orbita.formas.r(14), if (elegido) c.alta else Color.Transparent)
            .selectable(selected = elegido, role = Role.RadioButton, onClick = alTocar).heightIn(min = 46.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Texto(nombre, Modifier.width(34.dp), tam = 15, peso = FontWeight.SemiBold, lineas = 1)
        LineaDeTiempo(ratos, desde, hasta, Modifier.weight(1f))
        Texto(texto, Modifier.width(118.dp), tam = 14, peso = FontWeight.Medium, lineas = 1, alineado = TextAlign.End, color = if (tenue) c.gris else c.tinta)
    }
}

/** Las horas debajo de las líneas de tiempo de [FilaDia]. */
@Composable
fun EscalaDeDias(textos: List<String>) = Row(Modifier.fillMaxWidth().padding(start = 56.dp, end = 140.dp, top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
    textos.forEach { Gris(it, tam = 12, lineas = 1) }
}
