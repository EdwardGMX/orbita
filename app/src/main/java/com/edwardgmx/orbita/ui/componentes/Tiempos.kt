package com.edwardgmx.orbita.ui.componentes

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa
import com.edwardgmx.orbita.ui.tema.tenue

/** Una hora o duración con botones para moverla poco a poco. Tocar el valor permite elegirlo directo. */
@Composable
fun AjusteTiempo(nombre: String, valor: String, paso: Int, alMover: (Int) -> Unit, alTocar: () -> Unit, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).clip(Orbita.formas.r(12)).clickable(onClickLabel = "Elegir", onClick = alTocar).padding(vertical = 2.dp)) {
            Gris(nombre)
            Titulo(valor, 22, lineas = 1)
        }
        listOf(-paso to "−$paso", paso to "+$paso").forEach { (n, texto) ->
            Box(
                Modifier.size(54.dp, 46.dp).placa(Orbita.formas.r(15), c.alta).clickable(role = Role.Button) { alMover(n) }
                    .semantics { contentDescription = "$nombre, ${if (n < 0) "$paso minutos menos" else "$paso minutos más"}" },
                contentAlignment = Alignment.Center,
            ) { Texto(texto, tam = 15, peso = FontWeight.SemiBold) }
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
