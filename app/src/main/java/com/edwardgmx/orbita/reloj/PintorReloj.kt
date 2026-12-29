package com.edwardgmx.orbita.reloj

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import com.edwardgmx.orbita.dominio.Carril
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Sueno
import com.edwardgmx.orbita.dominio.Trazos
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

data class ColoresReloj(
    val oscuro: Boolean, val fondo: Int, val linea: Int, val tinta: Int, val pista: Int, val noche: Int, val gris: Int,
    /** Cuánto se acercan a la tinta las líneas y los nombres de color, cuando el fondo deja ver lo de atrás. */
    val refuerzo: Float = 0f,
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
        return e.elementos.filter { it.forma != Forma.FRANJA && distancia(it) <= margen }.minByOrNull(::distancia)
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
            trazo.alpha = (alfa * 255).toInt()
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
            pista()
            bloques()
            franjas()
            horas()
            if (completo && e.ahora != null && e.destacados.isEmpty()) tiempoLibre()
            puntos()
            aguja()
            centro()
        }

        fun pista() {
            if (m.orbita) arco(0f, 360f / gradosPorMinuto, 165f, 1.5f, t.linea)
            e.ahora?.let { ahora ->
                val inicio = when {
                    e.modo12 -> desde
                    e.sueno.activo && e.sueno.fin < ahora -> e.sueno.fin
                    else -> 0
                }
                arco(inicio.toFloat(), ahora.toFloat(), if (completo) 96f else 165f, 2.5f, t.tinta, redondo = true)
            }
            arco(0f, 360f / gradosPorMinuto, m.radio, m.ancho, t.pista)
            if (!e.sueno.activo) return
            val a = e.sueno.inicio
            val b = if (e.sueno.fin <= a) e.sueno.fin + MINUTOS_DIA else e.sueno.fin
            if (!e.modo12) arco(a.toFloat(), b.toFloat(), m.radio, m.ancho, t.noche)
            else for (d in intArrayOf(-MINUTOS_DIA, 0, MINUTOS_DIA)) {
                arco(max(a + d, desde).toFloat(), min(b + d, hasta).toFloat(), m.radio, m.ancho, t.noche)
            }
        }

        fun bloques() {
            val lista = visibles.filter { it.forma == Forma.BLOQUE }
            val lugares = carriles(lista)
            for (i in lista) {
                val a = max(i.inicio, desde).toFloat()
                val b = min(i.fin, hasta).toFloat()
                val lugar = lugares[i.clave] ?: Carril(0, 1)
                val grosor = m.anchoBloque / lugar.total
                val r = m.radio + m.anchoBloque / 2 - grosor * (lugar.indice + 0.5f)
                val margen = if ((b - a) * gradosPorMinuto > 3) 0.6f else 0f
                arco(a, b, r, grosor - if (lugar.total > 1) 1.5f else 0f, t.bloque(i), alfa(i), margen = margen)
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
                val sitio = floatArrayOf(0.5f, 0.35f, 0.65f, 0.2f, 0.8f).map { a + (b - a) * (it + lugar.indice * 0.12f).coerceAtMost(0.95f) }.firstOrNull { x ->
                    val espacio = 9 / (m.radio * PI.toFloat() / 180) / gradosPorMinuto
                    visibles.none { it.forma != Forma.FRANJA && it.inicio - espacio < x && x < it.fin + espacio } &&
                        (e.ahora == null || abs(e.ahora - x) > espacio)
                } ?: continue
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
                val encima = visibles.any { it.forma == Forma.BLOQUE && it.inicio - margen < i.inicio && i.inicio < it.fin + margen }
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
            val hitos = visibles.filter { it.forma != Forma.FRANJA && it.fin > ahora || it.forma == Forma.PUNTO && it.inicio > ahora }
                .map { Triple(it.inicio, it.fin, it as Elemento?) }.toMutableList()
            if (e.sueno.activo) {
                val dormir = if (e.sueno.inicio > ahora) e.sueno.inicio else e.sueno.inicio + MINUTOS_DIA
                if (dormir < hasta) hitos += Triple(dormir, dormir, null)
            }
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
                if (libre >= if (e.modo12) 20 else 30) {
                    val color = if (primero && i != null) t.marca(i) else t.gris
                    val sep = 1.2f / gradosPorMinuto
                    if (primero && i != null) arco(libreDesde.toFloat(), inicio - sep, 92f, 4f, color, redondo = true)
                    else arco(libreDesde + sep, inicio - sep, 92f, 1.5f, color, redondo = true, puntos = true)
                    val medio = (libreDesde + inicio) / 2f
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
