package com.edwardgmx.orbita.ui.tema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.edwardgmx.orbita.dominio.Medido
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.ParteDia

/** Colores llenos para las capas de la agenda. Salen de la luz del momento, así que cambian con la hora. */
@Immutable
class Capas(private val c: Colores) {
    private val luz = c.luz
    private val blanco = 0xFFFFFFFF.toInt()
    private val base = when {
        !c.oscuro -> blanco
        luz != null -> Paleta.mezclar(luz.arriba, 0xFF08141E.toInt(), 0.42f)
        else -> 0xFF1E2528.toInt()
    }
    private val hondo = when {
        !c.oscuro -> blanco
        luz != null -> Paleta.mezclar(luz.medio, 0xFF060E16.toInt(), 0.55f)
        else -> 0xFF14181A.toInt()
    }

    private fun mezcla(fondo: Int, color: Int, oscuro: Float, claro: Float) = Color(Paleta.mezclar(fondo, color, if (c.oscuro) oscuro else claro))

    /** Un hábito, o cualquier cosa que no va pintada. */
    fun neutra(apagada: Boolean = false): Color = if (c.oscuro) mezcla(base, blanco, if (apagada) 0.02f else 0.08f, 0f) else if (apagada) Color(0xFFF0F4F3) else Color.White

    /** Algo con hora, pintado de su color. [vivo] es su tono pastel. */
    fun pintada(vivo: Color, apagada: Boolean = false): Color = mezcla(base, vivo.toArgb(), if (apagada) 0.08f else 0.25f, if (apagada) 0.16f else 0.42f)

    /** El tiempo que se midió de un hábito: más fuerte si sigue en marcha, y más claro si solo se anotó cuánto duró. */
    fun medida(vivo: Color, x: Medido): Color =
        if (x.vivo) mezcla(base, vivo.toArgb(), 0.36f, 0.52f) else if (x.anotado) mezcla(base, vivo.toArgb(), 0.1f, 0.18f) else mezcla(base, vivo.toArgb(), 0.22f, 0.38f)

    /** Lo que lleva otras cosas adentro, como el trabajo. */
    fun zona(vivo: Color): Color = Color(Paleta.mezclar(if (c.oscuro) 0xFF16181C.toInt() else blanco, vivo.toArgb(), 0.33f))

    /** El fondo del horario a esa parte del día. */
    fun parte(p: ParteDia, fuerza: Float = 1f): Color = mezcla(hondo, p.pastel, (if (luz == null) 0.2f else 0.31f) * fuerza, 0.34f * fuerza)

    /** El cuadro de la hora. */
    fun cuadro(vivo: Color, fuerza: Float): Color = mezcla(base, vivo.toArgb(), fuerza, fuerza * 1.5f)
}

@Composable
fun recordarCapas(): Capas = Orbita.colores.let { c -> remember(c) { Capas(c) } }
