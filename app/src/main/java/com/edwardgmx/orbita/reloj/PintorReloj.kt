package com.edwardgmx.orbita.reloj

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import com.edwardgmx.orbita.dominio.Carril
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Luz
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Sueno
import com.edwardgmx.orbita.dominio.Trazos
import com.edwardgmx.orbita.dominio.Vidrio
import com.edwardgmx.orbita.dominio.carriles
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** COMPLETO lleva duraciones y tiempo libre, MEDIO solo iconos y MINI es para espacios pequeños. */
enum class NivelReloj { COMPLETO, MEDIO, MINI }

data class Centro(val arriba: String, val medio: String = "", val abajo: String = "", val color: Int? = null)

data class EstadoReloj(
    /** Minuto actual, o null cuando se ve otro día. */
    val ahora: Int?,
    /** Minutos contados desde las 0:00 del día. Lo de mañana va de 1440 en adelante. */
    val elementos: List<Elemento>,
    val centro: Centro,
    val modo12: Boolean = false,
    val sueno: Sueno = Sueno(),
    /** Si no está vacío, lo demás se ve tenue. Sirve para previsualizar un hábito al editarlo. */
    val destacados: Set<String> = emptySet(),
    val numeros: Map<String, String> = emptyMap(),
    val elegido: String? = null,
    /** Los widgets ponen la hora con un reloj del sistema para que nunca se atrase. */
    val sinHora: Boolean = false,
) {
    /** En la vista de 12 horas, el primer minuto que se ve: una hora antes de la actual. */
    val desde12: Int get() = if (ahora == null) 7 * 60 else ((ahora / 60 - 1) * 60).coerceAtLeast(0)
}

/** Las capas del reloj de vidrio. [disco] va debajo de todo y [nucleo] flota al centro. */
data class VidrioReloj(val luz: Luz, val disco: Int, val nucleo: Int, val brillo: Int, val sol: Int)

data class ColoresReloj(
    val oscuro: Boolean, val fondo: Int, val linea: Int, val tinta: Int, val pista: Int, val noche: Int, val gris: Int,
    /** Cuánto se acercan a la tinta las líneas y los nombres de color, cuando el fondo deja ver lo de atrás. */
    val refuerzo: Float = 0f,
    /** Con esto el reloj se dibuja en capas de vidrio y su sol da luz. */
    val vidrio: VidrioReloj? = null,
) {
    /** Color del bloque. Siempre pastel, porque encima lleva tinta oscura. */
    fun bloque(e: Elemento): Int = when {
        e.origen == Origen.TAREA -> if (oscuro) tinta else 0xFFC4CFCB.toInt()
        e.dePaleta -> Paleta.de(e.color).pastel
        else -> Paleta.pastel(e.color)
    }

    /** El mismo color, pero legible como línea o texto sobre el fondo. */
    fun marca(e: Elemento): Int = when {
        e.origen == Origen.TAREA -> tinta
        e.dePaleta -> reforzar(Paleta.visible(e.color, oscuro))
        oscuro -> reforzar(Paleta.pastel(e.color))
        else -> reforzar(Paleta.mezclar(Paleta.pastel(e.color), 0xFF000000.toInt(), 0.45f))
    }

    private fun reforzar(color: Int): Int = if (refuerzo > 0f) Paleta.mezclar(color, tinta, refuerzo) else color

    companion object {
        val OSCURO = ColoresReloj(
            true, 0xFF101415.toInt(), 0xFF39454A.toInt(), 0xFFF1F5F3.toInt(), 0xFF1D2427.toInt(), 0xFF2C363A.toInt(), 0xFFA3AFAD.toInt(),
        )
        val CLARO = ColoresReloj(
            false, 0xFFF3F6F4.toInt(), 0xFFC3CDC9.toInt(), 0xFF14201C.toInt(), 0xFFE3E9E6.toInt(), 0xFFCBD5D1.toInt(), 0xFF55625E.toInt(),
        )

        fun de(oscuro: Boolean) = if (oscuro) OSCURO else CLARO

        fun deVidrio(oscuro: Boolean, luz: Luz, fondo: Int, gris: Int, disco: Int = Vidrio.superficie(oscuro, 1)): ColoresReloj = ColoresReloj(
            oscuro, fondo, Vidrio.velo(oscuro, 0.16f, 0.16f), if (oscuro) 0xFFF7FAFB.toInt() else 0xFF101D1B.toInt(),
            if (oscuro) Paleta.conAlfa(0x000000, 0.24f) else Paleta.conAlfa(0x14323C, 0.09f), Vidrio.velo(oscuro, 0.13f, 0.14f), gris,
            vidrio = VidrioReloj(
                luz, disco, Vidrio.nucleo(oscuro), Paleta.mezclar(luz.brillo, 0xFFFFFFFF.toInt(), if (oscuro) 0.45f else 0f),
                if (oscuro) 0xFFFFFFFF.toInt() else 0xFFE08A00.toInt(),
            ),
        )
    }
}

/** Caminos de los iconos, ya convertidos para dibujarse. */
object IconosPintor {
    private val caminos = ConcurrentHashMap<String, Path>()

    fun camino(clave: String): Path = caminos.getOrPut(clave) {
        PathParser().parsePathString(Trazos.de(clave)).toPath().asAndroidPath()
    }

    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    @Synchronized
    fun pintar(c: Canvas, clave: String, cx: Float, cy: Float, tam: Float, color: Int, grosor: Float = 2f, alfa: Float = 1f) {
        c.save()
        c.translate(cx - tam / 2, cy - tam / 2)
        c.scale(tam / 24f, tam / 24f)
        pincel.color = color
        pincel.alpha = (alfa * 255).toInt()
        pincel.strokeWidth = grosor
        c.drawPath(camino(clave), pincel)
        c.restore()
    }
}

/** Dibuja el reloj del día en un cuadro de 360 por 360 que se escala a donde haga falta. */
class PintorReloj(private val letras: LetrasPintor) {

    fun pintar(c: Canvas, x: Float, y: Float, lado: Float, nivel: NivelReloj, e: EstadoReloj, t: ColoresReloj) {
        c.save()
        c.translate(x, y)
        c.scale(lado / 360f, lado / 360f)
        Trazado(c, nivel, e, t).todo()
        c.restore()
    }

    /** Qué hay en el punto que se tocó, medido en el mismo cuadro donde se dibujó. */
    fun elementoEn(x: Float, y: Float, lado: Float, nivel: NivelReloj, e: EstadoReloj): Elemento? {
        val dx = x / lado * 360 - 180
        val dy = y / lado * 360 - 180
        val r = hypot(dx, dy)
        val m = Medidas.de(nivel)
        if (r < m.radio - m.ancho / 2 - 14 || r > m.radio + m.ancho / 2 + 22) return null
        val grados = ((atan2(dx.toDouble(), -dy.toDouble()) * 180 / PI).toFloat() + 360) % 360
        val desde = if (e.modo12) e.desde12 else 0
        var minuto = if (e.modo12) grados * 2 else (grados * 4 + 720) % MINUTOS_DIA
        while (minuto < desde) minuto += if (e.modo12) 720 else MINUTOS_DIA
        val margen = if (e.modo12) 14 else 28
        fun distancia(i: Elemento): Float = when {
            minuto < i.inicio -> i.inicio - minuto
            minuto > i.fin -> minuto - i.fin
            else -> 0f
        }
        val punto = e.elementos.filter { it.forma == Forma.PUNTO && distancia(it) <= margen / 2 }.minByOrNull(::distancia)
        if (punto != null && r > m.radio + m.ancho / 5) return punto
        return e.elementos.filter { it.forma != Forma.FRANJA && !it.fondo && distancia(it) <= margen }.minByOrNull(::distancia)
            ?: e.elementos.firstOrNull { it.fondo && distancia(it) <= 0f }
            ?: e.elementos.firstOrNull { it.forma == Forma.FRANJA && minuto >= it.inicio && minuto <= it.fin }
    }

    private class Medidas(val radio: Float, val ancho: Float, val anchoBloque: Float, val franja: Float, val orbita: Boolean) {
        companion object {
            private val completo = Medidas(127f, 54f, 48f, 157f, false)
            private val medio = Medidas(134f, 34f, 26f, 165f, true)
            fun de(n: NivelReloj) = if (n == NivelReloj.COMPLETO) completo else medio
        }
    }

    private inner class Trazado(val c: Canvas, val nivel: NivelReloj, val e: EstadoReloj, val t: ColoresReloj) {
        val m = Medidas.de(nivel)
        val completo = nivel == NivelReloj.COMPLETO
        val mini = nivel == NivelReloj.MINI
        val desde = if (e.modo12) e.desde12 else 0
        val hasta = desde + if (e.modo12) 720 else MINUTOS_DIA
        val gradosPorMinuto = if (e.modo12) 0.5f else 0.25f
        val trazo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val relleno = Paint(Paint.ANTI_ALIAS_FLAG)
        val pluma = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply { textAlign = Paint.Align.CENTER }
        val caja = RectF()
        val visibles = e.elementos.filter { if (it.forma == Forma.PUNTO) it.inicio in desde until hasta else it.inicio < hasta && it.fin > desde }

        fun grados(min: Float): Float = if (e.modo12) min * 0.5f else (min - 720) * 0.25f
        fun rad(min: Float): Double = grados(min) * PI / 180
        fun px(min: Float, r: Float): Float = 180f + r * sin(rad(min)).toFloat()
        fun py(min: Float, r: Float): Float = 180f - r * cos(rad(min)).toFloat()
        fun alfa(i: Elemento): Float = when {
            e.destacados.isNotEmpty() -> if (i.clave in e.destacados) 1f else 0.25f
            i.hecho || (e.ahora != null && i.fin < e.ahora) -> 0.62f
            else -> 1f
        }

        fun arco(a: Float, b: Float, r: Float, ancho: Float, color: Int, alfa: Float = 1f, redondo: Boolean = false, puntos: Boolean = false, margen: Float = 0f) {
            val giro = (b - a) * gradosPorMinuto - margen * 2
            if (giro <= 0) return
            trazo.color = color
            trazo.alpha = (alfa * (color ushr 24)).toInt()
            trazo.strokeWidth = ancho
            trazo.strokeCap = if (redondo) Paint.Cap.ROUND else Paint.Cap.BUTT
            trazo.pathEffect = if (puntos) DashPathEffect(floatArrayOf(1f, 5f), 0f) else null
            caja.set(180 - r, 180 - r, 180 + r, 180 + r)
            c.drawArc(caja, grados(a) - 90 + margen, giro, false, trazo)
        }

        fun texto(s: String, x: Float, y: Float, tam: Float, color: Int, tipo: Typeface, centrado: Boolean = true, maximo: Float = 0f, minimo: Float = tam) {
            if (s.isEmpty()) return
            pluma.typeface = tipo
            pluma.textSize = tam
            pluma.color = color
            var final = s
            if (maximo > 0) {
                while (pluma.measureText(final) > maximo && pluma.textSize > minimo) pluma.textSize -= 1f
                if (pluma.measureText(final) > maximo) final = TextUtils.ellipsize(final, pluma, maximo, TextUtils.TruncateAt.END).toString()
            }
            val base = if (centrado) y - (pluma.ascent() + pluma.descent()) / 2 else y
            c.drawText(final, x, base, pluma)
        }

        fun todo() {
            t.vidrio?.let(::capas)
            pista()
            zonas()
            bloques()
            franjas()
            horas()
            if (completo && e.ahora != null && e.destacados.isEmpty()) tiempoLibre()
            puntos()
            aguja()
            centro()
        }

        /** Un disco grande de vidrio y otro más oscuro que flota encima, con la orilla iluminada del lado de la luz. */
        fun capas(v: VidrioReloj) {
            circulo(m.radio + m.ancho / 2 + 2, v.disco, v)
            relleno.color = Paleta.conAlfa(0x000000, if (t.oscuro) 0.3f else 0.12f)
            relleno.maskFilter = BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL)
            val r = if (completo) 63f else 85f
            c.save()
            c.clipPath(Path().apply { addCircle(180f, 180f, r, Path.Direction.CW) }.let { hueco -> Path().apply { addCircle(180f, 180f, r + 30, Path.Direction.CW); op(hueco, Path.Op.DIFFERENCE) } })
            if (sombras) c.drawCircle(180f - v.luz.x * 4, 180f - v.luz.y * 4, r, relleno)
            c.restore()
            relleno.maskFilter = null
            circulo(r, v.nucleo, v)
        }

        fun circulo(r: Float, color: Int, v: VidrioReloj) {
            relleno.color = color
            c.drawCircle(180f, 180f, r, relleno)
            trazo.pathEffect = null
            trazo.color = -1
            trazo.strokeWidth = 1.2f
            val dx = v.luz.x * r
            val dy = v.luz.y * r
            trazo.shader = LinearGradient(
                180 + dx, 180 + dy, 180 - dx, 180 - dy, Paleta.conAlfa(0xFFFFFF, if (t.oscuro) 0.42f else 0.95f), Paleta.conAlfa(0xFFFFFF, if (t.oscuro) 0.07f else 0.5f), Shader.TileMode.CLAMP,
            )
            c.drawCircle(180f, 180f, r - 0.6f, trazo)
            trazo.shader = null
        }

        /** Los desenfoques de un trazo se ignoran en pantalla antes de Android 9. */
        val sombras = !c.isHardwareAccelerated || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        fun pista() {
            if (m.orbita) arco(0f, 360f / gradosPorMinuto, 165f, 1.5f, t.linea)
            e.ahora?.let { ahora ->
                val inicio = when {
                    e.modo12 -> desde
                    else -> e.sueno.despertar(ahora) ?: 0
                }
                arco(inicio.toFloat(), ahora.toFloat(), if (completo) 96f else 165f, if (t.vidrio != null) 3f else 2.5f, if (t.oscuro && t.vidrio != null) t.vidrio.brillo else t.tinta, redondo = true)
            }
            arco(0f, 360f / gradosPorMinuto, m.radio, m.ancho, t.pista)
            for (n in e.sueno.noches) arco(max(n.inicio, desde).toFloat(), min(n.fin, hasta).toFloat(), m.radio, m.ancho, t.noche)
        }

        /** El trabajo y lo que se le parezca: un color suave detrás, con la orilla marcada. */
        fun zonas() {
            for (i in visibles.filter { it.fondo }) {
                val a = max(i.inicio, desde).toFloat()
                val b = min(i.fin, hasta).toFloat()
                val color = t.marca(i)
                val fuerza = alfa(i)
                arco(a, b, m.radio, m.ancho, color, (if (t.oscuro) 0.26f else 0.2f) * fuerza)
                arco(a, b, m.radio + m.ancho / 2 - 1.5f, if (i.clave == e.elegido) 5f else 3f, color, 0.9f * fuerza)
                if (!mini) hueco(i, a, b)?.let { IconosPintor.pintar(c, i.icono, px(it, m.radio), py(it, m.radio), 17f, color, 2f, fuerza) }
            }
        }

        /** El primer lugar libre a lo largo de una zona o franja, para poner su icono. */
        fun hueco(i: Elemento, a: Float, b: Float, corrido: Float = 0f): Float? =
            floatArrayOf(0.5f, 0.35f, 0.65f, 0.2f, 0.8f).map { a + (b - a) * (it + corrido).coerceAtMost(0.95f) }.firstOrNull { x ->
                val espacio = 9 / (m.radio * PI.toFloat() / 180) / gradosPorMinuto
                visibles.none { it.clave != i.clave && it.forma != Forma.FRANJA && !it.fondo && it.inicio - espacio < x && x < it.fin + espacio } &&
                    (e.ahora == null || abs(e.ahora - x) > espacio)
            }

        fun bloques() {
            val lista = visibles.filter { it.forma == Forma.BLOQUE && !it.fondo }
            val lugares = carriles(lista)
            for (i in lista) {
                val a = max(i.inicio, desde).toFloat()
                val b = min(i.fin, hasta).toFloat()
                val lugar = lugares[i.clave] ?: Carril(0, 1)
                val grosor = m.anchoBloque / lugar.total
                val r = m.radio + m.anchoBloque / 2 - grosor * (lugar.indice + 0.5f)
                val margen = if ((b - a) * gradosPorMinuto > 3) 0.6f else 0f
                if (t.vidrio != null && sombras && alfa(i) == 1f) {
                    // El color del bloque ilumina un poco a su alrededor.
                    trazo.maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL)
                    arco(a, b, r, grosor, t.bloque(i), if (t.oscuro) 0.5f else 0.3f, margen = margen)
                    trazo.maskFilter = null
                }
                arco(a, b, r, grosor - if (lugar.total > 1) 1.5f else 0f, t.bloque(i), if (t.vidrio != null && alfa(i) == 0.62f) 0.74f else alfa(i), margen = margen)
                if (i.clave == e.elegido) arco(a, b, m.radio + m.anchoBloque / 2 + 1.5f, 4f, t.tinta, redondo = true)
                if (!mini) contenido(i, a, b, r, grosor, lugar.total)
            }
        }

        /** Icono y duración, solo si caben dentro del bloque. */
        fun contenido(i: Elemento, a: Float, b: Float, r: Float, grosor: Float, juntos: Int) {
            val medio = (a + b) / 2
            val giro = (b - a) * gradosPorMinuto * PI.toFloat() / 180
            val alfa = alfa(i).coerceAtLeast(0.7f)
            val numero = e.numeros[i.clave]
            if (numero != null) {
                texto(numero, px(medio, r), py(medio, r), min(17f, giro * r * 0.95f).coerceAtLeast(11f), TINTA, letras.titulo)
                return
            }
            if (completo && juntos == 1) {
                val s = Fechas.duracionCorta(i.duracion)
                pluma.typeface = letras.fuerte
                pluma.textSize = 12f
                val w = pluma.measureText(s)
                val th = rad(medio)
                val largo = abs(w * cos(th)) + abs(10 * sin(th))
                val cabeTexto = largo <= giro * 137 - 2
                val cabeIcono = giro * 112 >= 14
                if (cabeTexto && cabeIcono) {
                    texto(s, px(medio, 136f), py(medio, 136f), 12f, TINTA, letras.fuerte)
                    IconosPintor.pintar(c, i.icono, px(medio, 112f), py(medio, 112f), 15f, TINTA, 2.2f, alfa)
                } else if (giro * r >= 9) {
                    IconosPintor.pintar(c, i.icono, px(medio, r), py(medio, r), min(15f, giro * r), TINTA, 2.2f, alfa)
                }
                return
            }
            val tam = min(18f, min(grosor - 4, giro * r - 1))
            if (tam >= 9) IconosPintor.pintar(c, i.icono, px(medio, r), py(medio, r), tam, TINTA, 2.2f, alfa)
        }

        fun franjas() {
            val lista = visibles.filter { it.forma == Forma.FRANJA }
            val lugares = carriles(lista)
            val ancho = if (mini) 9f else if (completo) 5f else 7f
            for (i in lista) {
                val lugar = lugares[i.clave] ?: Carril(0, 1)
                val grosor = ancho / lugar.total
                val r = m.franja + ancho / 2 - grosor * (lugar.indice + 0.5f)
                val a = max(i.inicio, desde) + 6f
                val b = min(i.fin, hasta) - 6f
                val color = t.marca(i)
                val tenue = if (i.hecho) 0.45f else if (e.destacados.isEmpty()) 1f else alfa(i)
                arco(a, b, r, if (lugar.total > 1) grosor * 0.8f else grosor, color, tenue, redondo = true)
                if (mini) continue
                // El icono va en el primer hueco libre a lo largo de la franja.
                val sitio = hueco(i, a, b, lugar.indice * 0.12f) ?: continue
                IconosPintor.pintar(c, i.icono, px(sitio, m.radio), py(sitio, m.radio), 17f, color, 2f, tenue)
            }
        }

        fun puntos() {
            val l = if (mini) 20f else 17f
            for (i in visibles.filter { it.forma == Forma.PUNTO }) {
                val min = i.inicio.toFloat()
                val color = t.marca(i)
                val a = if (e.destacados.isEmpty()) 1f else alfa(i)
                trazo.color = color
                trazo.alpha = (a * 255).toInt()
                trazo.strokeWidth = 2.5f
                trazo.strokeCap = Paint.Cap.ROUND
                trazo.pathEffect = null
                // Sobre un bloque va en la orilla, para no tapar su icono.
                val margen = if (e.modo12) 5 else 9
                val encima = visibles.any { it.forma == Forma.BLOQUE && !it.fondo && it.inicio - margen < i.inicio && i.inicio < it.fin + margen }
                val r2 = m.radio + m.ancho / 2
                val r1 = if (encima) r2 - m.ancho * 0.3f else m.radio - m.ancho / 2
                c.drawLine(px(min, r1), py(min, r1), px(min, r2), py(min, r2), trazo)
                val r = if (encima) r2 else m.radio
                val x = px(min, r)
                val y = py(min, r)
                val esquina = if (i.origen == Origen.TAREA) 4.5f else l / 2
                caja.set(x - l / 2, y - l / 2, x + l / 2, y + l / 2)
                relleno.color = if (i.hecho) color else t.fondo
                relleno.alpha = if (i.hecho) (a * 255).toInt() else 255
                c.drawRoundRect(caja, esquina, esquina, relleno)
                trazo.strokeWidth = if (i.clave == e.elegido) 4.5f else 3f
                c.drawRoundRect(caja, esquina, esquina, trazo)
                if (i.hecho && !mini) IconosPintor.pintar(c, "marca", x, y, 13f, t.fondo, 3.4f, a)
            }
        }

        fun horas() {
            val total = if (e.modo12) 12 else 24
            val paso = when {
                completo -> 1
                mini -> total / 4
                e.modo12 -> 1
                else -> 3
            }
            for (h in 0 until total step paso) {
                val min = h * 60f
                val n = when {
                    e.modo12 -> if (h == 0) 12 else h
                    Fechas.formato24 -> h
                    else -> if (h % 12 == 0) 12 else h % 12
                }
                val fuerte = h % (total / 4) == 0
                texto(
                    "$n", px(min, if (completo) 171f else 100f), py(min, if (completo) 171f else 100f),
                    if (mini) 26f else if (completo && !e.modo12) 14f else 16f, if (fuerte) t.tinta else t.gris, letras.titulo,
                )
            }
        }

        /** Arcos y textos con lo que falta para lo siguiente y los huecos libres. */
        fun tiempoLibre() {
            val ahora = e.ahora ?: return
            val (fondos, cosas) = visibles.filter { it.forma != Forma.FRANJA && it.fin > ahora || it.forma == Forma.PUNTO && it.inicio > ahora }.partition { it.fondo }
            val hitos = cosas.map { Triple(it.inicio, it.fin, it as Elemento?) }.toMutableList()
            // De una zona importan la entrada y la salida. Lo de en medio no es tiempo libre.
            for (f in fondos) {
                if (f.inicio > ahora) hitos += Triple(f.inicio, f.inicio, f)
                if (f.fin <= hasta) hitos += Triple(f.fin, f.fin, f)
            }
            e.sueno.proximo(ahora)?.let { dormir -> if (dormir < hasta) hitos += Triple(dormir, dormir, null) }
            hitos.sortBy { it.first }
            var libreDesde = ahora
            var primero = true
            for ((inicio, fin, i) in hitos) {
                if (primero && i != null && inicio <= ahora) {
                    // En curso: el arco muestra lo que le queda.
                    arco(ahora.toFloat(), min(fin, hasta).toFloat(), 92f, 4f, t.marca(i), redondo = true)
                    libreDesde = fin
                    primero = false
                    continue
                }
                val libre = inicio - libreDesde
                val medio = (libreDesde + inicio) / 2f
                if (libre >= (if (e.modo12) 20 else 30) && (primero || fondos.none { it.inicio < medio && medio < it.fin })) {
                    val color = if (primero && i != null) t.marca(i) else t.gris
                    val sep = 1.2f / gradosPorMinuto
                    if (primero && i != null) arco(libreDesde.toFloat(), inicio - sep, 92f, 4f, color, redondo = true)
                    else arco(libreDesde + sep, inicio - sep, 92f, 1.5f, color, redondo = true, puntos = true)
                    texto(Fechas.duracionCorta(libre), px(medio, 76f), py(medio, 76f), 12.5f, color, letras.fuerte)
                }
                primero = false
                libreDesde = max(libreDesde, fin)
                if (i == null) break
            }
        }

        fun aguja() {
            val ahora = e.ahora?.toFloat() ?: return
            trazo.color = t.tinta
            trazo.alpha = 255
            trazo.strokeWidth = 3f
            trazo.strokeCap = Paint.Cap.ROUND
            trazo.pathEffect = null
            val a = if (completo) 92f else 116f
            val b = if (completo) 156f else 160f
            c.drawLine(px(ahora, a), py(ahora, a), px(ahora, b), py(ahora, b), trazo)
            val r = if (completo) m.radio else 165f
            if (t.vidrio != null) {
                val x = px(ahora, r)
                val y = py(ahora, r)
                val b = t.vidrio.brillo
                relleno.color = -1
                relleno.shader = RadialGradient(x, y, 40f, intArrayOf(Paleta.conAlfa(b, 0.9f), Paleta.conAlfa(b, 0.38f), Paleta.conAlfa(b, 0f)), floatArrayOf(0f, 0.32f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(x, y, 40f, relleno)
                relleno.shader = null
                relleno.color = t.vidrio.sol
                c.drawCircle(x, y, 10f, relleno)
                return
            }
            relleno.color = t.tinta
            relleno.alpha = 255
            c.drawCircle(px(ahora, r), py(ahora, r), 11f, relleno)
            relleno.color = t.fondo
            c.drawCircle(px(ahora, r), py(ahora, r), 5f, relleno)
        }

        fun centro() {
            if (mini) {
                if (!e.sinHora) texto(e.centro.arriba, 180f, 180f, 62f, t.tinta, letras.titulo, maximo = 160f, minimo = 30f)
                return
            }
            val y = if (completo) floatArrayOf(180f, 200f, 218f) else floatArrayOf(182f, 206f, 228f)
            val sube = if (e.centro.medio.isEmpty() && e.centro.abajo.isEmpty()) 16f else 0f
            if (!e.sinHora) texto(e.centro.arriba, 180f, y[0] + sube, if (completo) 42f else 50f, t.tinta, letras.titulo, false, if (completo) 112f else 150f, 22f)
            val chico = if (completo) 14f else 17f
            texto(e.centro.medio, 180f, y[1], chico, t.gris, letras.cuerpo, false, if (completo) 116f else 160f, chico - 3)
            texto(e.centro.abajo, 180f, y[2], chico, e.centro.color ?: t.tinta, letras.fuerte, false, if (completo) 104f else 146f, chico - 3)
        }
    }

    private companion object {
        const val TINTA = 0xFF101415.toInt()
    }
}
