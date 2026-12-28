package com.edwardgmx.orbita.dominio

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Un color con sus versiones: pastel para tema oscuro, hondo para tema claro y parcial para lo incompleto. */
data class Tono(val nombre: String, val pastel: Int, val hondo: Int, val parcial: Int)

object Paleta {
    private fun c(rgb: Long): Int = (0xFF000000 or rgb).toInt()

    val TONOS = listOf(
        Tono("Menta", c(0x6FDDB0), c(0x0B7A55), c(0x2C6B53)),
        Tono("Azul", c(0x7DB7FF), c(0x1F6FD0), c(0x2F5A8C)),
        Tono("Violeta", c(0xB9A2FF), c(0x7150D6), c(0x5F5296)),
        Tono("Coral", c(0xFF8F78), c(0xC8432A), c(0x8A4033)),
        Tono("Sol", c(0xF5C95F), c(0x946000), c(0x7A6022)),
        Tono("Agua", c(0x5CCFE6), c(0x0C7F97), c(0x1C6271)),
        Tono("Rosa", c(0xFF9CC2), c(0xB83A72), c(0x8A4564)),
        Tono("Lima", c(0xC3E36B), c(0x5B7300), c(0x5D6F2C)),
        Tono("Naranja", c(0xFFB067), c(0xB35A00), c(0x85582B)),
        Tono("Rojo", c(0xFF7A85), c(0xC22B3F), c(0x8B3740)),
        Tono("Índigo", c(0x98A6FF), c(0x4655D9), c(0x48508F)),
        Tono("Plata", c(0xC4CFCB), c(0x55625E), c(0x566360)),
    )

    fun de(indice: Int): Tono = TONOS[Math.floorMod(indice, TONOS.size)]

    fun visible(indice: Int, oscuro: Boolean): Int = de(indice).let { if (oscuro) it.pastel else it.hondo }

    fun parcial(indice: Int, oscuro: Boolean): Int =
        de(indice).let { if (oscuro) it.parcial else mezclar(it.hondo, c(0xFFFFFF), 0.6f) }

    /** Tinta que se lee sobre un color visible de la paleta. */
    fun sobre(oscuro: Boolean): Int = if (oscuro) c(0x101415) else c(0xFFFFFF)

    fun mezclar(a: Int, b: Int, t: Float): Int {
        fun canal(d: Int): Int {
            val x = (a shr d) and 0xFF
            val y = (b shr d) and 0xFF
            return (x + (y - x) * t).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (canal(16) shl 16) or (canal(8) shl 8) or canal(0)
    }

    fun conAlfa(color: Int, alfa: Float): Int = (color and 0x00FFFFFF) or ((alfa * 255).toInt().coerceIn(0, 255) shl 24)

    /** Aclara un color del calendario para que se lea tinta oscura encima, sin perder su tono. */
    fun pastel(argb: Int): Int {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val alto = max(r, max(g, b))
        val bajo = min(r, min(g, b))
        val d = alto - bajo
        val l0 = (alto + bajo) / 2
        val s0 = if (d == 0f) 0f else d / (1 - abs(2 * l0 - 1))
        val h = when {
            d == 0f -> 0f
            alto == r -> ((g - b) / d).mod(6f)
            alto == g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
        val s = if (s0 < 0.12f) s0 else s0.coerceIn(0.5f, 0.95f)
        val l = 0.74f
        val q = (1 - abs(2 * l - 1)) * s
        val x = q * (1 - abs(h.mod(2f) - 1))
        val m = l - q / 2
        val (r1, g1, b1) = when (h.toInt()) {
            0 -> Triple(q, x, 0f)
            1 -> Triple(x, q, 0f)
            2 -> Triple(0f, q, x)
            3 -> Triple(0f, x, q)
            4 -> Triple(x, 0f, q)
            else -> Triple(q, 0f, x)
        }
        fun n(v: Float) = ((v + m) * 255).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (n(r1) shl 16) or (n(g1) shl 8) or n(b1)
    }
}
