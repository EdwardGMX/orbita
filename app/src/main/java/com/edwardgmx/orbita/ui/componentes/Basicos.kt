package com.edwardgmx.orbita.ui.componentes

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.edwardgmx.orbita.dominio.Trazos
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

private val caminos = mutableMapOf<String, Path>()
private fun camino(clave: String): Path = caminos.getOrPut(clave) { PathParser().parsePathString(Trazos.de(clave)).toPath() }

@Composable
fun Icono(
    clave: String,
    modifier: Modifier = Modifier,
    tam: Dp = 24.dp,
    color: Color = LocalContentColor.current,
    grosor: Float = 2f,
    descripcion: String? = null,
) {
    val trazo = remember(clave) { camino(clave) }
    val m = if (descripcion != null) modifier.semantics { contentDescription = descripcion } else modifier
    Canvas(m.size(tam)) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            drawPath(trazo, color, style = Stroke(width = grosor, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun Titulo(texto: String, tam: Int = 18, modifier: Modifier = Modifier, color: Color = LocalContentColor.current, lineas: Int = 2) {
    Text(
        texto, modifier.semantics { heading() }, style = Orbita.letras.titulo(tam), color = color,
        maxLines = lineas, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Texto(
    texto: String,
    modifier: Modifier = Modifier,
    tam: Int = 16,
    peso: FontWeight = FontWeight.Normal,
    color: Color = LocalContentColor.current,
    lineas: Int = Int.MAX_VALUE,
    alineado: TextAlign? = null,
    tachado: Boolean = false,
) {
    Text(
        texto, modifier, style = Orbita.letras.texto(tam, peso), color = color, maxLines = lineas,
        overflow = TextOverflow.Ellipsis, textAlign = alineado,
        textDecoration = if (tachado) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
    )
}

@Composable
fun Gris(texto: String, modifier: Modifier = Modifier, tam: Int = 14, lineas: Int = Int.MAX_VALUE, alineado: TextAlign? = null) =
    Texto(texto, modifier, tam, color = Orbita.colores.gris, lineas = lineas, alineado = alineado)

/** Etiqueta chica encima de un grupo de controles. */
@Composable
fun Etiqueta(texto: String, modifier: Modifier = Modifier) =
    Texto(texto, modifier.semantics { heading() }, 15, FontWeight.SemiBold, Orbita.colores.gris)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tarjeta(
    modifier: Modifier = Modifier,
    color: Color = Orbita.colores.superficie,
    tinta: Color = Orbita.colores.tinta,
    radio: Int = 22,
    relleno: PaddingValues = PaddingValues(14.dp),
    alTocar: (() -> Unit)? = null,
    alMantener: (() -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    val forma = Orbita.formas.r(radio)
    var m = modifier.placa(forma, color, sombra = true)
    if (alTocar != null) m = m.combinedClickable(onLongClick = alMantener, onClick = alTocar)
    CompositionLocalProvider(LocalContentColor provides tinta) {
        Column(m.padding(relleno), content = contenido)
    }
}

/** Botón cuadrado con icono. Mide al menos 44 dp para tocarlo sin fallar. */
@Composable
fun BotonIcono(
    clave: String,
    descripcion: String,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    fondo: Color = Color.Transparent,
    color: Color = Orbita.colores.tinta,
    tam: Dp = 44.dp,
    icono: Dp = 22.dp,
    grosor: Float = 2f,
    forma: Shape = Orbita.formas.r(15),
    activo: Boolean = true,
) {
    Box(
        modifier.size(tam).placa(forma, fondo, brillo = activo && fondo.alpha > 0.95f)
            .clickable(enabled = activo, role = Role.Button, onClick = alTocar)
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) { Icono(clave, tam = icono, color = if (activo) color else color.copy(alpha = 0.35f), grosor = grosor) }
}

@Composable
fun BotonGrande(
    texto: String,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    fondo: Color = Orbita.colores.acento,
    tinta: Color = Orbita.colores.sobreAcento,
    icono: String? = null,
    activo: Boolean = true,
    alto: Dp = 56.dp,
    tam: Int = 17,
) {
    Row(
        modifier.heightIn(min = alto).placa(Orbita.formas.r(20), if (activo) fondo else Orbita.colores.alta, brillo = activo && fondo.alpha > 0.95f)
            .clickable(enabled = activo, role = Role.Button, onClick = alTocar).padding(horizontal = if (tam < 17) 8.dp else 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (activo) tinta else Orbita.colores.gris
        if (icono != null) {
            Icono(icono, tam = 20.dp, color = c)
            Spacer(Modifier.width(10.dp))
        }
        Texto(texto, tam = tam, peso = FontWeight.Bold, color = c, lineas = 2, alineado = TextAlign.Center)
    }
}

/** Botón de apoyo, ancho completo y sin tanto peso como el principal. */
@Composable
fun BotonSuave(texto: String, alTocar: () -> Unit, modifier: Modifier = Modifier, icono: String? = null, tam: Int = 17) =
    BotonGrande(texto, alTocar, modifier, fondo = Orbita.colores.acentoSuave, tinta = Orbita.colores.acento, icono = icono, alto = 46.dp, tam = tam)

/** Opciones que se excluyen entre sí, en una sola barra. */
@Composable
fun Segmentos(
    opciones: List<String>,
    elegida: Int,
    alElegir: (Int) -> Unit,
    modifier: Modifier = Modifier,
    llenar: Boolean = true,
    fuerte: Boolean = true,
    pista: Color = Orbita.colores.superficie,
) {
    val c = Orbita.colores
    Row(
        modifier.placa(Orbita.formas.r(18), pista).padding(horizontal = 4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        opciones.forEachIndexed { i, texto ->
            val si = i == elegida
            val fondo by animateColorAsState(if (!si) Color.Transparent else if (fuerte && !c.vidrio) c.acento else c.elegido, label = "segmento")
            Box(
                (if (llenar) Modifier.weight(1f) else Modifier).selectable(selected = si, role = Role.RadioButton) { alElegir(i) }.padding(vertical = 4.dp),
            ) {
                Box(
                    Modifier.then(if (llenar) Modifier.fillMaxWidth() else Modifier).heightIn(min = 40.dp).placa(Orbita.formas.r(14), fondo)
                        .padding(horizontal = if (llenar) 4.dp else 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Texto(texto, tam = 14, peso = FontWeight.SemiBold, lineas = 1, color = if (!si) c.media else if (fuerte && !c.vidrio) c.sobreAcento else c.tinta)
                }
            }
        }
    }
}

/** Píldora que se elige con un toque. */
@Composable
fun Ficha(
    texto: String,
    elegida: Boolean,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Orbita.colores.acento,
    sobre: Color = Orbita.colores.sobreAcento,
    rellena: Boolean = false,
    tinta: Color = Orbita.colores.media,
) {
    val c = Orbita.colores
    val forma = RoundedCornerShape(22.dp)
    Box(
        modifier.heightIn(min = 44.dp).placa(forma, if (elegida) color else if (rellena || c.vidrio) c.superficie else Color.Transparent)
            .then(if (!elegida && !rellena && !c.vidrio) Modifier.border(BorderStroke(1.5.dp, c.borde), forma) else Modifier)
            .selectable(selected = elegida, role = Role.RadioButton, onClick = alTocar)
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) { Texto(texto, tam = 14, peso = FontWeight.SemiBold, color = if (elegida) sobre else tinta, lineas = 1) }
}

@Composable
fun Interruptor(activo: Boolean, alCambiar: (Boolean) -> Unit, descripcion: String, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    val pista by animateColorAsState(if (activo) c.encendido else c.borde, label = "pista")
    val lugar by animateDpAsState(if (activo) 24.dp else 0.dp, label = "bola")
    Box(
        modifier.size(56.dp, 44.dp).clip(RoundedCornerShape(15.dp))
            .toggleable(value = activo, role = Role.Switch, onValueChange = alCambiar)
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(54.dp, 30.dp).clip(CircleShape).background(pista).padding(4.dp)) {
            Box(Modifier.offset(x = lugar).size(22.dp).clip(CircleShape).background(if (activo || c.oscuro) Color(0xFFF1F5F3) else Color.White))
        }
    }
}

/** Fila de ajuste con título, explicación y un control a la derecha. */
@Composable
fun Fila(
    titulo: String,
    modifier: Modifier = Modifier,
    nota: String? = null,
    icono: String? = null,
    colorIcono: Color = Orbita.colores.acento,
    alTocar: (() -> Unit)? = null,
    control: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().then(if (alTocar != null) Modifier.clip(Orbita.formas.r(16)).clickable(onClick = alTocar) else Modifier)
            .heightIn(min = 56.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icono != null) Icono(icono, color = colorIcono)
        Column(Modifier.weight(1f)) {
            Texto(titulo, peso = FontWeight.SemiBold)
            if (nota != null) Gris(nota)
        }
        control()
    }
}

@Composable
fun FilaConInterruptor(titulo: String, activo: Boolean, alCambiar: (Boolean) -> Unit, modifier: Modifier = Modifier, nota: String? = null, icono: String? = null) =
    Fila(titulo, modifier, nota, icono, alTocar = { alCambiar(!activo) }) { Interruptor(activo, alCambiar, titulo) }

@Composable
fun Division(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(Orbita.colores.linea))

/** Botones de menos y más con el valor en medio. Tocar el valor permite escribirlo. */
@Composable
fun Ajustador(
    texto: String,
    alBajar: () -> Unit,
    alSubir: () -> Unit,
    modifier: Modifier = Modifier,
    alTocarValor: (() -> Unit)? = null,
    ancho: Dp = 96.dp,
    descripcion: String = "",
) {
    val c = Orbita.colores
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BotonIcono("menos", "Bajar $descripcion", alBajar, fondo = c.alta, icono = 18.dp, grosor = 2.4f)
        Box(
            Modifier.widthIn(min = ancho).heightIn(min = 44.dp).clip(Orbita.formas.r(12))
                .then(if (alTocarValor != null) Modifier.clickable(onClick = alTocarValor) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Text(texto, style = Orbita.letras.titulo(20), maxLines = 1, textAlign = TextAlign.Center) }
        BotonIcono("mas", "Subir $descripcion", alSubir, fondo = c.alta, icono = 18.dp, grosor = 2.4f)
    }
}

/** Encabezado con flecha para volver. */
@Composable
fun Encabezado(titulo: String, alVolver: () -> Unit, modifier: Modifier = Modifier, nota: String? = null, acciones: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 52.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(8.dp))
        BotonIcono("atras", "Volver", alVolver)
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Titulo(titulo, 22, lineas = 1)
            if (nota != null) Gris(nota, lineas = 1)
        }
        acciones()
    }
}

/** Mensaje para cuando todavía no hay nada que mostrar. */
@Composable
fun Vacio(icono: String, titulo: String, nota: String, modifier: Modifier = Modifier, accion: String? = null, alTocar: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).placa(CircleShape, Orbita.colores.acentoSuave), contentAlignment = Alignment.Center) {
            Icono(icono, tam = 34.dp, color = Orbita.colores.acento)
        }
        Spacer(Modifier.height(16.dp))
        Titulo(titulo, 20)
        Spacer(Modifier.height(6.dp))
        Gris(nota, tam = 15, alineado = TextAlign.Center)
        if (accion != null) {
            Spacer(Modifier.height(18.dp))
            BotonGrande(accion, alTocar, alto = 50.dp)
        }
    }
}

/** Pone oscuros o claros la hora y los iconos de arriba, para pantallas con encabezado de color. */
@Composable
fun IconosDeEstado(oscuros: Boolean) {
    val vista = LocalView.current
    val normal = !Orbita.colores.oscuro
    DisposableEffect(vista, oscuros, normal) {
        val control = (vista.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, vista) }
        control?.isAppearanceLightStatusBars = oscuros
        onDispose { control?.isAppearanceLightStatusBars = normal }
    }
}

@Composable
fun Circulo(color: Color, tam: Dp, modifier: Modifier = Modifier, contenido: @Composable BoxScope.() -> Unit = {}) =
    Box(modifier.size(tam).clip(CircleShape).background(color), contentAlignment = Alignment.Center, content = contenido)
