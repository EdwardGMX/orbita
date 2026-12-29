package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Rapido
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.DialogoNumero
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita
import kotlin.math.PI
import kotlin.math.sin
import com.edwardgmx.orbita.ui.tema.placa

/** La pantalla se llena como un vaso conforme te acercas a la meta. */
@Composable
fun PantallaCantidad(ir: Ir, id: Long) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val c = Orbita.colores
    val accion = recordarAccion()
    val h = d.habito(id)
    if (h == null) {
        LaunchedEffect(Unit) { ir.atras() }
        return
    }
    val e = Reglas.evaluar(d, h, hoy)
    val nivel by animateFloatAsState(if (e.meta > 0) (e.valor / e.meta).toFloat().coerceIn(0f, 1f) else if (e.valor > 0) 0.5f else 0f, tween(700), label = "nivel")
    val fase by rememberInfiniteTransition(label = "ola").animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "fase")
    val color = c.parcial(h.color)
    var otra by remember { mutableStateOf(false) }
    // Sin agua detrás, los botones necesitan su propio fondo para notarse.
    val fondoBoton = if (nivel < 0.34f || c.vidrio) c.superficie else c.fondo
    val u = Unidades.de(h.unidad)
    val rapidos = if (u in Unidades.BASE) u.rapidos else listOf(h.paso, h.paso * 2, h.paso * 5).map { Rapido(it, "") }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            if (nivel <= 0f) return@Canvas
            val arriba = size.height * (1 - nivel * 0.92f)
            val alto = 9.dp.toPx() * if (nivel > 0.985f) 0.4f else 1f
            val p = Path().apply {
                moveTo(0f, size.height)
                var x = 0f
                while (x <= size.width + 12f) {
                    lineTo(x, arriba + alto * sin((x / size.width * 1.5f + fase) * 2 * PI).toFloat())
                    x += 12f
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(p, color)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Titulo(h.nombre, 24, lineas = 1)
                    Gris(Fechas.larga(hoy))
                }
                BotonIcono("historial", "Ver historial", { ir.detalle(h.id) }, fondo = c.superficie, forma = CircleShape, icono = 20.dp)
                BotonIcono("cerrar", "Cerrar", ir::atras, fondo = c.superficie, forma = CircleShape, icono = 20.dp)
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val texto = Unidades.numero(e.valor)
                Text(texto, style = Orbita.letras.titulo(if (texto.length <= 4) 100 else if (texto.length <= 6) 76 else 56), maxLines = 1)
                if (e.meta > 0) Texto("de ${Unidades.cantidad(e.meta, h.unidad)}", tam = 18, peso = FontWeight.Medium) else Texto(h.unidad, tam = 18, peso = FontWeight.Medium)
                Texto(
                    when {
                        e.cumplido -> "Meta cumplida"
                        e.meta > 0 -> Unidades.conVerbo("Te falta", e.meta - e.valor, h.unidad)
                        else -> "Suma lo que quieras"
                    },
                    Modifier.padding(top = 4.dp), color = c.media,
                )
            }
            Spacer(Modifier.weight(1.3f))
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rapidos.forEach { r ->
                        Column(
                            Modifier.weight(1f).placa(Orbita.formas.r(24), fondoBoton).clickable { accion(true) { repo.sumar(h, hoy, r.valor) } }.heightIn(min = 90.dp).padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            Titulo(Unidades.suma(r.valor, h.unidad), 20, lineas = 1)
                            if (r.nota.isNotEmpty()) Gris(r.nota, lineas = 1)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonGrande("Deshacer", { accion(true) { repo.deshacer(h, hoy) } }, Modifier.weight(1f), fondo = fondoBoton, tinta = c.tinta, activo = e.valor > 0)
                    BotonGrande("Otra cantidad", { otra = true }, Modifier.weight(1f), fondo = fondoBoton, tinta = c.tinta)
                }
                BotonGrande("Listo", ir::atras, Modifier.fillMaxWidth(), fondo = c.tono(h.color), tinta = c.sobreTono)
            }
        }
    }
    if (otra) DialogoNumero("¿Cuánto sumas?", null, h.unidad, "Sumar", { v -> accion(true) { repo.sumar(h, hoy, v) } }, { otra = false })
}
