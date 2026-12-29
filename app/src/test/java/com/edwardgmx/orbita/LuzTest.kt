package com.edwardgmx.orbita

import com.edwardgmx.orbita.dominio.Luces
import com.edwardgmx.orbita.dominio.Luz
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Vidrio
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La luz sigue la hora y las letras se leen sobre el vidrio a cualquier hora. */
class LuzTest {
    private fun claridad(color: Int): Double {
        fun canal(d: Int): Double {
            val v = ((color shr d) and 0xFF) / 255.0
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * canal(16) + 0.7152 * canal(8) + 0.0722 * canal(0)
    }

    private fun contraste(a: Int, b: Int): Double {
        val x = claridad(a)
        val y = claridad(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private val gris = mapOf(true to 0xFFDCE4E8.toInt(), false to 0xFF34433F.toInt())
    private val tinta = mapOf(true to 0xFFF7FAFB.toInt(), false to 0xFF101D1B.toInt())

    /** El fondo en varios lugares de la pantalla, también cerca de la luz. */
    private fun fondos(l: Luz) = listOf(l.arriba, l.medio, l.abajo, Paleta.mezclar(l.arriba, l.brillo, l.fuerza * 0.2f), Paleta.mezclar(l.medio, l.brillo, l.fuerza * 0.12f))

    private fun revisar(l: Luz, oscuro: Boolean, donde: String) {
        for (f in fondos(l)) {
            assertTrue(contraste(gris.getValue(oscuro), f) >= 4.5, "gris sobre el fondo, $donde: ${contraste(gris.getValue(oscuro), f)}")
            for (g in 0..2) {
                val placa = Vidrio.encima(f, Vidrio.superficie(oscuro, g))
                assertTrue(contraste(gris.getValue(oscuro), placa) >= 4.5, "gris sobre vidrio $g, $donde: ${contraste(gris.getValue(oscuro), placa)}")
                val boton = Vidrio.encima(placa, Vidrio.velo(oscuro, 0.16f, 0.09f))
                assertTrue(contraste(tinta.getValue(oscuro), boton) >= 4.5, "tinta sobre un botón, $donde")
                for (i in Paleta.TONOS.indices) {
                    val tono = Paleta.visible(i, oscuro)
                    assertTrue(contraste(tono, placa) >= 3.0, "${Paleta.TONOS[i].nombre} sobre vidrio $g, $donde: ${contraste(tono, placa)}")
                    val tenido = Vidrio.encima(f, Vidrio.tinte(tono, oscuro))
                    assertTrue(contraste(gris.getValue(oscuro), tenido) >= 4.5, "gris sobre ${Paleta.TONOS[i].nombre}, $donde: ${contraste(gris.getValue(oscuro), tenido)}")
                }
            }
        }
    }

    @Test
    fun `las letras se leen a cualquier hora`() {
        for (m in 0 until 1440 step 10) for (oscuro in listOf(true, false)) revisar(Luces.deHora(m, oscuro), oscuro, "${m / 60}:${m % 60}, ${if (oscuro) "oscuro" else "claro"}")
    }

    @Test
    fun `las letras se leen con la luz de cualquier color`() {
        for (i in Paleta.TONOS.indices) for (oscuro in listOf(true, false)) {
            revisar(Luces.deColor(Paleta.visible(i, oscuro), 700, oscuro, 0.7f), oscuro, "luz ${Paleta.TONOS[i].nombre}, ${if (oscuro) "oscuro" else "claro"}")
            revisar(Luces.apagada(700, oscuro), oscuro, "apagada")
        }
    }

    @Test
    fun `la luz viene del sol del reloj`() {
        val mediodia = Luces.deHora(720, true)
        assertEquals(-1f, mediodia.y, 0.001f)
        val tarde = Luces.deHora(18 * 60, true)
        assertEquals(1f, tarde.x, 0.001f)
        assertTrue(Luces.deHora(6 * 60, true).x < -0.99f)
        assertEquals(Luces.deHora(605, true), Luces.deHora(609, true))
        assertEquals(Luces.deHora(0, true), Luces.deHora(1440, true))
    }
}
