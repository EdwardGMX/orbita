package com.edwardgmx.orbita.widgets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.edwardgmx.orbita.dominio.DiaHabito
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.reloj.IconosPintor
import com.edwardgmx.orbita.reloj.LetrasPintor
import kotlin.math.min
import com.edwardgmx.orbita.dominio.Luz
import com.edwardgmx.orbita.dominio.Vidrio

/** Colores de un widget según su tema. Las tarjetas de color usan siempre el pastel con tinta oscura. */
class ColoresWidget(val oscuro: Boolean, indiceAcento: Int, private val opacidad: Int, luz: Luz? = null) {
    private fun c(rgb: Long): Int = (0xFF000000 or rgb).toInt()

    /** Mientras más tenue es el fondo, más se cargan las letras hacia la tinta, para que se lean sobre cualquier foto. */
    private val refuerzo = ((100 - opacidad) / 32f + if (luz != null) 0.6f else 0f).coerceIn(0f, 1f)

    /** Con el estilo de vidrio el fondo siempre deja ver algo. Android no permite desenfocar lo que hay detrás de un widget. */
    val vidrio = luz != null

    val fondoPleno = if (vidrio) (if (oscuro) c(0x0E1720) else c(0xF7FAFA)) else if (oscuro) c(0x101415) else c(0xF3F6F4)
    val fondo = if (vidrio) Paleta.conAlfa(fondoPleno, opacidad / 100f * if (oscuro) 0.74f else 0.9f) else velo(fondoPleno)
    val orilla = Vidrio.velo(true, if (oscuro) 0.28f else 0.8f, 0f)
    val alta = if (vidrio) Vidrio.velo(oscuro, 0.18f, 0.12f) else if (oscuro) c(0x2A3336) else c(0xDFE7E3)
    val vacia = if (vidrio) Vidrio.velo(oscuro, 0.1f, 0.09f) else if (oscuro) c(0x232B2E) else c(0xE0E7E4)
    val linea = if (vidrio) Vidrio.velo(oscuro, 0.16f, 0.14f) else if (oscuro) c(0x2F3A3E) else c(0xD3DCD8)
    val tinta = if (vidrio && oscuro) c(0xFFFFFF) else if (oscuro) c(0xF1F5F3) else c(0x14201C)
    val gris = Paleta.mezclar(if (oscuro) c(0xA3AFAD) else c(0x55625E), tinta, refuerzo * 0.7f)
    val urgente = if (oscuro) c(0xFF8F78) else c(0xB5371F)
    val acento = Paleta.visible(indiceAcento, oscuro)
    val acentoPastel = Paleta.de(indiceAcento).pastel
    val sobreTono = Paleta.sobre(oscuro)
    val reloj: ColoresReloj = (luz?.let { ColoresReloj.deVidrio(oscuro, it, fondoPleno, gris, Vidrio.velo(oscuro, 0.05f, 0.04f)) } ?: ColoresReloj.de(oscuro))
        .copy(fondo = fondoPleno, gris = gris, refuerzo = refuerzo * if (vidrio) 0.2f else 0.55f)

    fun tono(i: Int): Int = Paleta.mezclar(Paleta.visible(i, oscuro), tinta, refuerzo * if (vidrio) 0.2f else 0.55f)
    fun parcial(i: Int): Int = Paleta.parcial(i, oscuro)
    fun velo(color: Int): Int = Paleta.conAlfa(color, opacidad / 100f)
}

/** Tinta para escribir sobre un color pastel, con un poco de su tono. */
fun tintaSobre(pastel: Int): Int = Paleta.mezclar(pastel, 0xFF000000.toInt(), 0.87f)

enum class Lado { IZQUIERDA, CENTRO, DERECHA }

/** Dibuja sobre un lienzo medido en dp. */
class Lapiz(val c: Canvas, val letras: LetrasPintor) {
    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trazo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pluma = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
    private val r = RectF()

    fun caja(x: Float, y: Float, w: Float, h: Float, radio: Float, color: Int) {
        if (w <= 0 || h <= 0) return
        r.set(x, y, x + w, y + h)
        relleno.color = color
        val q = min(radio, min(w, h) / 2)
        c.drawRoundRect(r, q, q, relleno)
    }

    fun borde(x: Float, y: Float, w: Float, h: Float, radio: Float, grosor: Float, color: Int) {
        r.set(x + grosor / 2, y + grosor / 2, x + w - grosor / 2, y + h - grosor / 2)
        trazo.color = color
        trazo.strokeWidth = grosor
        val q = min(radio, min(w, h) / 2)
        c.drawRoundRect(r, q, q, trazo)
    }

    fun arco(cx: Float, cy: Float, radio: Float, grosor: Float, color: Int, desde: Float = -90f, giro: Float = 360f, redondo: Boolean = false) {
        trazo.color = color
        trazo.strokeWidth = grosor
        trazo.strokeCap = if (redondo) Paint.Cap.ROUND else Paint.Cap.BUTT
        r.set(cx - radio, cy - radio, cx + radio, cy + radio)
        c.drawArc(r, desde, giro, false, trazo)
        trazo.strokeCap = Paint.Cap.BUTT
    }

    fun icono(clave: String, cx: Float, cy: Float, tam: Float, color: Int, grosor: Float = 2f) = IconosPintor.pintar(c, clave, cx, cy, tam, color, grosor)

    fun ancho(s: String, tam: Float, tipo: Typeface): Float {
        pluma.typeface = tipo
        pluma.textSize = tam
        return pluma.measureText(s)
    }

    /**
     * Una línea dentro de un renglón de [alto] que empieza en [y]. Si no cabe en [maximo], se achica hasta [minimo] y luego se recorta.
     * Regresa el ancho que ocupó.
     */
    fun texto(
        s: String, x: Float, y: Float, alto: Float, tam: Float, color: Int, tipo: Typeface = letras.cuerpo,
        lado: Lado = Lado.IZQUIERDA, maximo: Float = 0f, minimo: Float = tam,
    ): Float {
        if (s.isEmpty()) return 0f
        pluma.typeface = tipo
        pluma.textSize = tam
        pluma.color = color
        var final = s
        if (maximo > 0) {
            while (pluma.textSize > minimo && pluma.measureText(final) > maximo) pluma.textSize -= 0.5f
            if (pluma.measureText(final) > maximo) final = TextUtils.ellipsize(final, pluma, maximo, TextUtils.TruncateAt.END).toString()
        }
        val w = pluma.measureText(final)
        val m = pluma.fontMetrics
        val base = y + alto / 2 - (m.ascent + m.descent) / 2
        val x0 = when (lado) {
            Lado.IZQUIERDA -> x
            Lado.CENTRO -> x - w / 2
            Lado.DERECHA -> x - w
        }
        c.drawText(final, x0, base, pluma)
        return w
    }

    /** Texto en varias líneas. Regresa lo que mide de alto. Con [medir] solo calcula. */
    fun parrafo(s: String, x: Float, y: Float, ancho: Float, tam: Float, color: Int, tipo: Typeface = letras.cuerpo, lineas: Int = 2, medir: Boolean = false): Float {
        pluma.typeface = tipo
        pluma.textSize = tam
        pluma.color = color
        val d = StaticLayout.Builder.obtain(s, 0, s.length, TextPaint(pluma), ancho.toInt().coerceAtLeast(20))
            .setMaxLines(lineas).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build()
        if (!medir) {
            c.save()
            c.translate(x, y)
            d.draw(c)
            c.restore()
        }
        return d.height.toFloat()
    }

    /** Anillo de avance con el icono del hábito. Con varios horarios se parte en tramos. */
    fun anillo(e: DiaHabito, cx: Float, cy: Float, radio: Float, t: ColoresWidget) {
        val color = t.tono(e.habito.color)
        val pista = if (t.vidrio) t.alta else if (t.oscuro) 0xFF323C3F.toInt() else 0xFFC9D3CF.toInt()
        val g = radio * 0.15f
        if (e.porTramos) {
            val partes = e.tramos.sortedBy { it.indice }.map { it.duracion.coerceAtLeast(1).toFloat() to it.hecho }
            val total = partes.sumOf { it.first.toDouble() }.toFloat()
            val hueco = min(16f, 360f / partes.size * 0.3f)
            var desde = -90f
            for ((peso, hecho) in partes) {
                val giro = 360f * peso / total
                arco(cx, cy, radio - g / 2, g * 1.3f, if (hecho) color else pista, desde + hueco / 2, (giro - hueco).coerceAtLeast(2f))
                desde += giro
            }
        } else {
            arco(cx, cy, radio - g / 2, g, pista)
            if (e.progreso > 0) arco(cx, cy, radio - g / 2, g, color, giro = 360f * e.progreso, redondo = true)
        }
        icono(e.habito.icono, cx, cy, radio * 0.94f, color)
    }
}
