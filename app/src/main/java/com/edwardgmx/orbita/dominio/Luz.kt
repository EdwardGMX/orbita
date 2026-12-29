package com.edwardgmx.orbita.dominio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Luz de la pantalla: los tres colores del cielo, el color de la luz, cuánta hay y de qué lado viene. */
data class Luz(val arriba: Int, val medio: Int, val abajo: Int, val brillo: Int, val fuerza: Float, val x: Float, val y: Float)

/** La luz sale del sol del reloj de 24 horas: cálida al amanecer, blanca de día, naranja al atardecer y fría en la noche. */
object Luces {
    /** Cada cuántos minutos cambia. Menos no se nota y obligaría a dibujar todo otra vez. */
    const val PASO = 10

    private class Cielo(val hora: Float, val arriba: Int, val medio: Int, val abajo: Int, val brillo: Int, val fuerza: Float)

    private fun c(rgb: Long): Int = (0xFF000000 or rgb).toInt()

    private val CIELOS = listOf(
        Cielo(0f, c(0x10163A), c(0x0A0E22), c(0x06080F), c(0x8EA4FF), 0.32f),
        Cielo(5f, c(0x141A42), c(0x121331), c(0x080A14), c(0x94A2FF), 0.32f),
        Cielo(6.7f, c(0x2B2A5C), c(0x4A2A4C), c(0x14121F), c(0xFFA982), 0.55f),
        Cielo(9f, c(0x1C4662), c(0x1C3648), c(0x0B161E), c(0xFFD9A0), 0.45f),
        Cielo(13f, c(0x184F6A), c(0x12384B), c(0x091A24), c(0xFFF0CC), 0.43f),
        Cielo(16.5f, c(0x1F4962), c(0x24384A), c(0x0D1820), c(0xFFDC9E), 0.45f),
        Cielo(18.2f, c(0x3A2C5E), c(0x55293F), c(0x160F1C), c(0xFF9257), 0.57f),
        Cielo(19.8f, c(0x241F4E), c(0x2A1A38), c(0x0D0B18), c(0xD98CC0), 0.38f),
        Cielo(22f, c(0x10163A), c(0x0B0F26), c(0x06080F), c(0x8EA4FF), 0.32f),
        Cielo(24f, c(0x10163A), c(0x0A0E22), c(0x06080F), c(0x8EA4FF), 0.32f),
    )

    private fun lado(minuto: Int): Pair<Float, Float> {
        val a = (minuto - 720) * 0.25 * PI / 180
        return sin(a).toFloat() to -cos(a).toFloat()
    }

    fun deHora(minuto: Int, oscuro: Boolean): Luz {
        val m = Math.floorMod(minuto, MINUTOS_DIA) / PASO * PASO
        val (x, y) = lado(m)
        if (!oscuro) return Luz(c(0xC4DDEE), c(0xE3EDF0), c(0xF1F5F3), c(0xFFF6DC), 0.95f, x, y)
        val h = m / 60f
        val i = (CIELOS.indexOfLast { it.hora <= h }).coerceIn(0, CIELOS.size - 2)
        val a = CIELOS[i]
        val b = CIELOS[i + 1]
        val k = (h - a.hora) / (b.hora - a.hora)
        fun mezcla(p: Int, q: Int) = Paleta.mezclar(p, q, k)
        return Luz(mezcla(a.arriba, b.arriba), mezcla(a.medio, b.medio), mezcla(a.abajo, b.abajo), mezcla(a.brillo, b.brillo), a.fuerza + (b.fuerza - a.fuerza) * k, x, y)
    }

    /** Todo del mismo color, por ejemplo el de un hábito. */
    fun deColor(color: Int, minuto: Int, oscuro: Boolean, fuerza: Float = 0.5f): Luz {
        val (x, y) = lado(Math.floorMod(minuto, MINUTOS_DIA) / PASO * PASO)
        val blanco = c(0xFFFFFF)
        val negro = c(0x090C14)
        return if (oscuro) Luz(Paleta.mezclar(negro, color, 0.27f), Paleta.mezclar(negro, color, 0.16f), Paleta.mezclar(negro, color, 0.04f), color, fuerza, x, y)
        else Luz(Paleta.mezclar(color, blanco, 0.7f), Paleta.mezclar(color, blanco, 0.85f), c(0xF1F5F3), Paleta.mezclar(color, blanco, 0.5f), fuerza, x, y)
    }

    fun apagada(minuto: Int, oscuro: Boolean): Luz {
        val (x, y) = lado(Math.floorMod(minuto, MINUTOS_DIA) / PASO * PASO)
        return if (oscuro) Luz(c(0x1A2226), c(0x141A1D), c(0x0D1113), c(0xFFFFFF), 0f, x, y) else Luz(c(0xE6EDEE), c(0xEDF2F1), c(0xF3F6F4), c(0xFFFFFF), 0f, x, y)
    }
}

/** Colores del vidrio. Va ahumado, un poco oscuro, para que las letras se lean sobre cualquier luz. */
object Vidrio {
    private val HUMO = (0xFF000000 or 0x060C14).toInt()

    /** Un velo de humo con otro blanco encima, dicho como un solo color con transparencia. */
    fun ahumado(humo: Float, blanco: Float): Int {
        val a = 1 - (1 - humo) * (1 - blanco)
        fun canal(d: Int) = ((((HUMO shr d) and 0xFF) * humo * (1 - blanco) + 255 * blanco) / a).toInt().coerceIn(0, 255)
        return Paleta.conAlfa((canal(16) shl 16) or (canal(8) shl 8) or canal(0), a)
    }

    /** [grosor] va de 0, ligero, a 2, denso. */
    fun superficie(oscuro: Boolean, grosor: Int): Int =
        if (oscuro) when (grosor) { 0 -> ahumado(0.14f, 0.05f); 1 -> ahumado(0.24f, 0.07f); else -> ahumado(0.42f, 0.1f) }
        else Paleta.conAlfa(0xFFFFFF, when (grosor) { 0 -> 0.5f; 1 -> 0.62f; else -> 0.78f })

    /** El centro del reloj y del cronómetro, donde van los números más importantes. */
    fun nucleo(oscuro: Boolean): Int = if (oscuro) ahumado(0.5f, 0.06f) else Paleta.conAlfa(0xFFFFFF, 0.86f)

    /** Blanco o tinta con cierta transparencia, según el tema. */
    fun velo(oscuro: Boolean, conOscuro: Float, conClaro: Float): Int = if (oscuro) Paleta.conAlfa(0xFFFFFF, conOscuro) else Paleta.conAlfa(0x14323C, conClaro)

    /** Vidrio teñido de un color, para lo ya cumplido o lo que sigue. */
    fun tinte(tono: Int, oscuro: Boolean): Int = if (oscuro) Paleta.conAlfa(ahumar(tono, 0.54f), 0.5f) else Paleta.conAlfa(tono, 0.2f)

    fun ahumar(color: Int, cuanto: Float): Int = Paleta.mezclar(color, HUMO, cuanto)

    /** Cómo se ve un color con transparencia puesto sobre otro. */
    fun encima(abajo: Int, arriba: Int): Int = Paleta.mezclar(abajo, arriba, ((arriba ushr 24) and 0xFF) / 255f)
}
