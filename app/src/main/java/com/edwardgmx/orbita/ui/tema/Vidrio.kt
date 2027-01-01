package com.edwardgmx.orbita.ui.tema

import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.LuzAmbiental
import com.edwardgmx.orbita.dominio.Luces
import com.edwardgmx.orbita.dominio.Luz
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import com.edwardgmx.orbita.dominio.Paleta
import kotlin.math.roundToInt

/** Tamaño de la pantalla, para que una franja pinte justo su parte del fondo. */
val LocalPantalla = staticCompositionLocalOf<() -> Size> { { Size.Zero } }

/** Los desenfoques de un trazo solo funcionan en pantalla desde Android 9. Antes simplemente no hay sombra. */
private val conSombras = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

/** Un color igual de transparente, pero [cuanto] veces menos visible. */
fun Color.tenue(cuanto: Float): Color = copy(alpha = alpha * cuanto)

/**
 * El cielo y la luz de una pantalla completa. Se pinta una vez en una imagen chica y luego solo se estira:
 * al ser todo difuso se ve igual, y el teléfono no recalcula los degradados en cada cuadro.
 */
class Ambiente private constructor(private val imagen: ImageBitmap, private val pantalla: IntSize) {
    fun DrawScope.pintar() = drawImage(imagen, dstSize = pantalla, filterQuality = FilterQuality.Medium)

    companion object {
        private const val ESCALA = 6f
        private data class Clave(val luz: Luz, val fuerza: Float, val ancho: Int, val alto: Int)

        // La pantalla, la franja de arriba y la barra usan la misma imagen.
        private val recientes = object : LinkedHashMap<Clave, Ambiente>(8, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Clave, Ambiente>?) = size > 4
        }

        @Synchronized
        fun de(luz: Luz, fuerza: Float, pantalla: Size, densidad: Density): Ambiente {
            val clave = Clave(luz, fuerza, pantalla.width.roundToInt().coerceAtLeast(1), pantalla.height.roundToInt().coerceAtLeast(1))
            return recientes.getOrPut(clave) { Ambiente(dibujar(clave, densidad).asImageBitmap(), IntSize(clave.ancho, clave.alto)) }
        }

        private fun dibujar(k: Clave, densidad: Density): Bitmap {
            val w = k.ancho.toFloat()
            val h = k.alto.toFloat()
            val dp = densidad.density
            val b = Bitmap.createBitmap((w / ESCALA).roundToInt().coerceAtLeast(1), (h / ESCALA).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.scale(b.width / w, b.height / h)
            val p = android.graphics.Paint().apply { isDither = true }
            fun capa(s: Shader) {
                p.shader = s
                c.drawRect(0f, 0f, w, h, p)
            }
            capa(LinearGradient(0f, 0f, 0f, h, intArrayOf(k.luz.arriba, k.luz.medio, k.luz.abajo), floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP))
            // El centro queda donde va el reloj en la pantalla Hoy, y la luz en el lugar de su sol.
            val x = w / 2 + k.luz.x * 135 * dp
            val y = 250 * dp + k.luz.y * 135 * dp
            val a = k.luz.arriba
            capa(RadialGradient(w - x, h * 0.97f - y * 0.2f, 380 * dp, intArrayOf(Paleta.conAlfa(a, 0.6f), Paleta.conAlfa(a, 0f)), null, Shader.TileMode.CLAMP))
            if (k.fuerza > 0f) {
                val l = k.luz.brillo
                capa(
                    RadialGradient(
                        x, y, 430 * dp, intArrayOf(Paleta.conAlfa(l, k.fuerza * 0.62f), Paleta.conAlfa(l, k.fuerza * 0.3f), Paleta.conAlfa(l, k.fuerza * 0.1f), Paleta.conAlfa(l, 0f)),
                        floatArrayOf(0f, 0.18f, 0.5f, 1f), Shader.TileMode.CLAMP,
                    ),
                )
            }
            return b
        }
    }
}

/** El fondo de la app: liso, o con el cielo y la luz del momento. */
@Composable
fun Modifier.fondoAmbiental(): Modifier {
    val c = Orbita.colores
    val luz = c.luz ?: return background(c.fondo)
    val pantalla = LocalPantalla.current
    val fuerza by animateFloatAsState(luz.fuerza, tween(600), label = "luz")
    return drawWithCache {
        val total = pantalla().takeIf { it.width > 0f } ?: size
        val ambiente = Ambiente.de(luz, fuerza, total, this)
        onDrawBehind { with(ambiente) { pintar() } }
    }
}

/**
 * Cambia la luz de una pantalla completa: la de un hábito, o la de otra hora para verla antes.
 * Sin el estilo de vidrio no hace nada.
 */
@Composable
fun ConLuz(color: Color? = null, fuerza: Float = 0.5f, minuto: Int? = null, contenido: @Composable () -> Unit) {
    val c = Orbita.colores
    val actual = c.luz
    if (actual == null || Orbita.ajustes.luz == LuzAmbiental.APAGADA || color == null && minuto == null) {
        contenido()
        return
    }
    val colores = remember(c, color, fuerza, minuto) {
        val luz = if (color != null) Luces.deColor(color.aEntero(), 0, c.oscuro, fuerza).copy(x = actual.x, y = actual.y) else Luces.deHora(minuto ?: 0, c.oscuro)
        c.conLuz(luz)
    }
    ConColores(colores) { Box(Modifier.fillMaxSize().fondoAmbiental()) { contenido() } }
}

/** Si el teléfono sabe desenfocar lo que hay detrás de algo. Antes de Android 12 el vidrio solo es translúcido. */
val puedeDesenfocar = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Guarda en [capa] lo que se dibuja, además de mostrarlo, para poder desenfocarlo detrás de otra pieza. */
fun Modifier.copiarEn(capa: GraphicsLayer?): Modifier = if (capa == null) this else drawWithContent {
    capa.record { this@drawWithContent.drawContent() }
    drawLayer(capa)
}

/** Pinta detrás de esta pieza el fondo y lo que haya en [atras], desenfocados. */
@Composable
fun Modifier.desenfoque(atras: GraphicsLayer?, forma: Shape): Modifier {
    val luz = Orbita.colores.luz
    if (atras == null || luz == null) return this
    val borrosa = rememberGraphicsLayer()
    val pantalla = LocalPantalla.current
    val lugar = remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { lugar.value = it.positionInRoot() }.drawWithCache {
        val total = pantalla().takeIf { it.width > 0f } ?: size
        val ambiente = Ambiente.de(luz, luz.fuerza, total, this)
        val camino = Path().apply { addOutline(forma.createOutline(size, layoutDirection, this@drawWithCache)) }
        val radio = 22.dp.toPx()
        onDrawBehind {
            borrosa.clip = true
            borrosa.renderEffect = BlurEffect(radio, radio, TileMode.Clamp)
            borrosa.record {
                translate(-lugar.value.x, -lugar.value.y) {
                    with(ambiente) { pintar() }
                    drawLayer(atras)
                }
            }
            clipPath(camino) { drawLayer(borrosa) }
        }
    }
}

/** Recorta a [forma] y pinta: de color liso, o como vidrio con la orilla iluminada del lado de la luz. */
@Composable
fun Modifier.placa(forma: Shape, color: Color, sombra: Boolean = false, brillo: Boolean = false): Modifier {
    val c = Orbita.colores
    val luz = c.luz
    if (luz == null || color.alpha == 0f) return clip(forma).background(color)
    return drawWithCache { vidrio(forma, color, luz, c.oscuro, sombra, brillo) }.clip(forma)
}

private fun CacheDrawScope.vidrio(forma: Shape, color: Color, luz: Luz, oscuro: Boolean, sombra: Boolean, brillo: Boolean) = run {
    val contorno = forma.createOutline(size, layoutDirection, this)
    val camino = Path().apply { addOutline(contorno) }
    val lleno = color.alpha > 0.95f
    val relleno = if (lleno) SolidColor(color) else haciaLaLuz(luz, size, color.tenue(1.25f), color.tenue(0.78f))
    val grosor = 1.2.dp.toPx()
    val filo = orilla(contorno, size, grosor / 2)
    val borde = orillaDeLuz(luz, size, oscuro, lleno)
    val dy = 6.dp.toPx()
    val pincel = if (!conSombras || !(sombra || brillo)) null else Paint().apply {
        val capa = asFrameworkPaint()
        capa.isAntiAlias = true
        capa.color = (if (brillo) color.copy(alpha = if (oscuro) 0.34f else 0.22f) else Color.Black.copy(alpha = if (oscuro) 0.2f else 0.08f)).aEntero()
        capa.maskFilter = BlurMaskFilter((if (brillo) 9 else 12).dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    onDrawBehind {
        if (pincel != null) clipPath(camino, ClipOp.Difference) {
            // La sombra cae del lado contrario a la luz. El brillo rodea a la pieza.
            translate(if (brillo) 0f else -luz.x * dy, if (brillo) 0f else -luz.y * dy) { drawIntoCanvas { it.drawPath(camino, pincel) } }
        }
        drawPath(camino, relleno)
        drawPath(filo, borde, style = Stroke(grosor))
    }
}

/**
 * La sombra de una pieza redondeada, difuminada una sola vez en una imagen chica. Se pinta como un marco:
 * las esquinas tal cual y los lados estirados, así que cuesta lo mismo en una tarjeta que en el día completo.
 */
private class SombraHecha private constructor(private val b: Bitmap, private val margen: Int, private val esquina: Float) {
    private val origen = android.graphics.Rect()
    private val destino = android.graphics.RectF()
    private val pincel = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

    fun DrawScope.pintar() = drawIntoCanvas { c ->
        val lado = b.width
        // En algo bajito las esquinas se cortan a la mitad, para que no se encimen.
        val nx = ((margen + minOf(esquina, size.width / 2)) * ESCALA).toInt()
        val ny = ((margen + minOf(esquina, size.height / 2)) * ESCALA).toInt()
        fun parte(x: Int, y: Int) {
            origen.set(de(x, nx, lado), de(y, ny, lado), a(x, nx, lado), a(y, ny, lado))
            destino.set(borde(x, nx, size.width), borde(y, ny, size.height), borde(x + 1, nx, size.width), borde(y + 1, ny, size.height))
            if (destino.width() > 0f && destino.height() > 0f) c.nativeCanvas.drawBitmap(b, origen, destino, pincel)
        }
        for (y in 0..2) for (x in 0..2) if (x != 1 || y != 1) parte(x, y)
    }

    private fun de(i: Int, n: Int, lado: Int) = when (i) { 0 -> 0; 1 -> lado / 2 - 1; else -> lado - n }
    private fun a(i: Int, n: Int, lado: Int) = when (i) { 0 -> n; 1 -> lado / 2 + 1; else -> lado }
    private fun borde(i: Int, n: Int, largo: Float) = when (i) { 0 -> -margen.toFloat(); 1 -> n / ESCALA - margen; 2 -> largo + margen - n / ESCALA; else -> largo + margen }

    companion object {
        private const val ESCALA = 0.5f
        private data class Clave(val radio: Int, val alcance: Int, val color: Int)

        private val recientes = object : LinkedHashMap<Clave, SombraHecha>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Clave, SombraHecha>?) = size > 16
        }

        @Synchronized
        fun de(radio: Float, alcance: Float, color: Int): SombraHecha = recientes.getOrPut(Clave(radio.roundToInt(), alcance.roundToInt().coerceAtLeast(1), color)) {
            val margen = (alcance * 1.9f).roundToInt() + 2
            val esquina = radio + margen
            val lado = ((2 * (margen + esquina) + 8) * ESCALA).roundToInt()
            val b = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
            val pincel = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                maskFilter = BlurMaskFilter(alcance * ESCALA, BlurMaskFilter.Blur.NORMAL)
            }
            val m = margen * ESCALA
            Canvas(b).drawRoundRect(m, m, lado - m, lado - m, radio * ESCALA, radio * ESCALA, pincel)
            SombraHecha(b, margen, esquina)
        }
    }
}

/** Un fondo ya mezclado en una imagen chica, que solo se estira. Para lo muy grande, donde cada capa de más se nota. */
class FondoHecho private constructor(private val b: Bitmap) : ShaderBrush() {
    override fun createShader(size: Size): Shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply { setScale(size.width / b.width, size.height / b.height) })
    }

    companion object {
        /** De arriba a abajo por cada color de [paradas], y un poco más claro del lado de la luz. */
        fun vertical(paradas: List<Pair<Float, Color>>, luz: Luz?, brillo: Float): FondoHecho {
            val w = 16
            val h = 256
            val puntos = IntArray(w * h)
            val largo = luz?.let { it.x * it.x + it.y * it.y } ?: 0f
            for (y in 0 until h) {
                val t = y / (h - 1f)
                val i = paradas.indexOfLast { it.first <= t }.coerceAtLeast(0)
                val (t0, c0) = paradas[i]
                val (t1, c1) = paradas.getOrElse(i + 1) { paradas[i] }
                val base = lerp(c0, c1, if (t1 > t0) ((t - t0) / (t1 - t0)).coerceIn(0f, 1f) else 0f)
                for (x in 0 until w) {
                    val u = 2 * x / (w - 1f) - 1
                    val v = 2 * t - 1
                    val lustre = if (luz == null || largo < 0.0001f) 0f else brillo * (0.5f + (u * luz.x + v * luz.y) / (2 * largo)).coerceIn(0f, 1f)
                    puntos[y * w + x] = Color.White.copy(alpha = lustre).compositeOver(base).aEntero()
                }
            }
            return FondoHecho(Bitmap.createBitmap(puntos, w, h, Bitmap.Config.ARGB_8888))
        }
    }
}

/**
 * Vidrio que no deja ver lo de atrás: la misma orilla con luz y la misma sombra, pero con un color lleno.
 * [brillo] es cuánto se aclara del lado de la luz, y [filo] una orilla de color además de la de luz.
 */
@Composable
fun Modifier.vidrioLleno(forma: Shape, color: Color, brillo: Float = 0.12f, filo: Color? = null, recortar: Boolean = true): Modifier {
    val luz = Orbita.colores.luz ?: return vidrioLleno(forma, SolidColor(color), filo = filo, recortar = recortar)
    // El brillo va mezclado en el mismo color para pintar una sola vez.
    return lleno(forma, filo, sombra = false, recortar) { haciaLaLuz(luz, size, Color.White.copy(alpha = brillo).compositeOver(color), color) }
}

/** Igual, pero con un relleno ya hecho. Con [recortar] apagado, lo de adentro puede salirse por las esquinas. */
@Composable
fun Modifier.vidrioLleno(forma: Shape, relleno: Brush, sombra: Boolean = false, filo: Color? = null, recortar: Boolean = true): Modifier {
    if (Orbita.colores.luz == null) return (if (recortar) clip(forma).background(relleno) else background(relleno, forma)).border(1.dp, filo ?: Orbita.colores.linea, forma)
    return lleno(forma, filo, sombra, recortar) { relleno }
}

@Composable
private fun Modifier.lleno(forma: Shape, filo: Color?, sombra: Boolean, recortar: Boolean, pincel: CacheDrawScope.() -> Brush): Modifier {
    val c = Orbita.colores
    val luz = c.luz ?: return this
    return drawWithCache {
        val contorno = forma.createOutline(size, layoutDirection, this)
        val camino = Path().apply { addOutline(contorno) }
        val relleno = pincel()
        val grosor = 1.2.dp.toPx()
        val linea = orilla(contorno, size, grosor / 2)
        val borde = orillaDeLuz(luz, size, c.oscuro, lleno = false)
        val radio = ((contorno as? Outline.Rounded)?.roundRect?.topLeftCornerRadius ?: CornerRadius.Zero).x
        val hecha = SombraHecha.de(radio, (if (sombra) 12 else 6).dp.toPx(), Color.Black.copy(alpha = if (c.oscuro) 0.26f else 0.1f).aEntero())
        val dy = (if (sombra) 6 else 3).dp.toPx()
        onDrawBehind {
            translate(-luz.x * dy, -luz.y * dy) { with(hecha) { pintar() } }
            drawPath(camino, relleno)
            if (filo != null) drawPath(linea, filo, style = Stroke(grosor))
            if (size.height > 200.dp.toPx()) orillaLarga(radio, borde, grosor) else drawPath(linea, borde, style = Stroke(grosor))
        }
    }.then(if (recortar) Modifier.clip(forma) else Modifier)
}

private fun haciaLaLuz(luz: Luz, tam: Size, cerca: Color, lejos: Color): Brush {
    val centro = Offset(tam.width / 2, tam.height / 2)
    val brazo = Offset(luz.x * tam.width / 2, luz.y * tam.height / 2)
    return Brush.linearGradient(listOf(cerca, lejos), start = centro + brazo, end = centro - brazo)
}

private fun orillaDeLuz(luz: Luz, tam: Size, oscuro: Boolean, lleno: Boolean): Brush {
    val cerca = Color.White.copy(alpha = if (!oscuro) 0.95f else if (lleno) 0.55f else 0.42f)
    val lejos = Color.White.copy(alpha = if (!oscuro) 0.5f else 0.08f)
    return haciaLaLuz(luz, tam, cerca, lejos)
}

/** La misma orilla en partes: dos tapas y dos lados rectos, para no pasar por todo lo que hay en medio. */
private fun DrawScope.orillaLarga(radio: Float, pincel: Brush, grosor: Float) {
    val m = grosor / 2
    val r = (radio - m).coerceAtLeast(0f)
    val derecha = size.width - m
    val abajo = size.height - m
    val trazo = Stroke(grosor)
    val esquina = Size(2 * r, 2 * r)
    drawArc(pincel, 180f, 90f, false, Offset(m, m), esquina, style = trazo)
    drawArc(pincel, 270f, 90f, false, Offset(derecha - 2 * r, m), esquina, style = trazo)
    drawArc(pincel, 0f, 90f, false, Offset(derecha - 2 * r, abajo - 2 * r), esquina, style = trazo)
    drawArc(pincel, 90f, 90f, false, Offset(m, abajo - 2 * r), esquina, style = trazo)
    drawLine(pincel, Offset(m + r, m), Offset(derecha - r, m), grosor)
    drawLine(pincel, Offset(m + r, abajo), Offset(derecha - r, abajo), grosor)
    drawLine(pincel, Offset(m, m + r), Offset(m, abajo - r), grosor)
    drawLine(pincel, Offset(derecha, m + r), Offset(derecha, abajo - r), grosor)
}

/** La línea del borde, metida medio grosor para que no se corte. */
private fun orilla(o: Outline, tam: Size, meter: Float): Path = Path().apply {
    fun r(k: CornerRadius) = CornerRadius((k.x - meter).coerceAtLeast(0f), (k.y - meter).coerceAtLeast(0f))
    val redondo = (o as? Outline.Rounded)?.roundRect ?: RoundRect(0f, 0f, tam.width, tam.height)
    addRoundRect(
        RoundRect(
            redondo.left + meter, redondo.top + meter, redondo.right - meter, redondo.bottom - meter,
            r(redondo.topLeftCornerRadius), r(redondo.topRightCornerRadius), r(redondo.bottomRightCornerRadius), r(redondo.bottomLeftCornerRadius),
        ),
    )
}

/** Un disco de vidrio, como los del cronómetro. */
fun DrawScope.disco(centro: Offset, radio: Float, color: Color, luz: Luz, oscuro: Boolean) {
    val brazo = Offset(luz.x * radio, luz.y * radio)
    drawCircle(Brush.linearGradient(listOf(color.tenue(1.2f), color.tenue(0.85f)), centro + brazo, centro - brazo), radio, centro)
    val cerca = Color.White.copy(alpha = if (oscuro) 0.42f else 0.95f)
    val lejos = Color.White.copy(alpha = if (oscuro) 0.08f else 0.5f)
    drawCircle(Brush.linearGradient(listOf(cerca, lejos), centro + brazo, centro - brazo), radio, centro, style = Stroke(1.2.dp.toPx()))
}

/** El resplandor de un arco de color. */
fun DrawScope.resplandor(centro: Offset, radio: Float, grosor: Float, giro: Float, color: Color) {
    if (!conSombras || giro <= 0f) return
    val pincel = Paint().apply {
        style = PaintingStyle.Stroke
        strokeWidth = grosor
        strokeCap = StrokeCap.Round
        val capa = asFrameworkPaint()
        capa.color = color.aEntero()
        capa.maskFilter = BlurMaskFilter(grosor * 0.55f, BlurMaskFilter.Blur.NORMAL)
    }
    drawIntoCanvas { it.drawArc(centro.x - radio, centro.y - radio, centro.x + radio, centro.y + radio, -90f, giro, false, pincel) }
}

/** Una parte de la pantalla. Con vidrio va dentro de su propia tarjeta. Sin él, solo lleva espacio arriba. */
@Composable
fun Seccion(arriba: Dp, modifier: Modifier = Modifier, relleno: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp), contenido: @Composable ColumnScope.() -> Unit) {
    val c = Orbita.colores
    val m = modifier.fillMaxWidth()
    Column(if (c.vidrio) m.padding(top = 12.dp).placa(Orbita.formas.r(26), c.superficie, sombra = true).padding(relleno) else m.padding(top = arriba), content = contenido)
}
