package com.edwardgmx.orbita.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Restantes
import com.edwardgmx.orbita.dominio.Sueno
import com.edwardgmx.orbita.reloj.Centro
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.reloj.EstadoReloj
import com.edwardgmx.orbita.reloj.LetrasPintor
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.reloj.PintorReloj
import com.edwardgmx.orbita.ui.tema.Orbita
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb

@Composable
fun RelojVista(
    estado: EstadoReloj,
    nivel: NivelReloj,
    modifier: Modifier = Modifier,
    descripcion: String = "",
    alTocar: ((Elemento?) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val letra = Orbita.ajustes.letra
    val pintor = remember(letra) { PintorReloj(LetrasPintor.de(ctx, letra)) }
    val c = Orbita.colores
    val colores = remember(c) {
        c.luz?.let { ColoresReloj.deVidrio(c.oscuro, it, c.fondo.toArgb(), c.gris.toArgb()) } ?: ColoresReloj.de(c.oscuro).copy(fondo = c.fondo.toArgb())
    }
    val actual by rememberUpdatedState(estado)
    val tocar by rememberUpdatedState(alTocar)
    val m = if (alTocar == null) modifier else modifier.pointerInput(nivel) {
        detectTapGestures { p -> tocar?.invoke(pintor.elementoEn(p.x, p.y, size.width.toFloat(), nivel, actual)) }
    }
    Canvas(m.aspectRatio(1f).semantics { contentDescription = descripcion.ifEmpty { "Reloj del día. ${estado.centro.medio} ${estado.centro.abajo}" } }) {
        drawIntoCanvas { pintor.pintar(it.nativeCanvas, 0f, 0f, size.minDimension, nivel, estado, colores) }
    }
}

/** El reloj de hoy con la hora, lo que sigue y cuánto falta. */
fun relojDeHoy(elementos: List<Elemento>, ahora: Int, modo12: Boolean, sueno: Sueno, oscuro: Boolean, sinHora: Boolean = false, elegido: String? = null, faltan: Restantes = Restantes(), unaLinea: Boolean = false, soloHora: Boolean = false): EstadoReloj {
    val m = Dia.momento(elementos, ahora, faltan)
    val marca = m.elemento?.let { ColoresReloj.de(oscuro).marca(it) }
    return EstadoReloj(
        ahora = ahora, elementos = elementos, modo12 = modo12, sueno = sueno, sinHora = sinHora, elegido = elegido, unaLinea = unaLinea, soloHora = soloHora,
        centro = Centro(Fechas.horaSola(ahora), m.linea, m.titulo, marca),
    )
}
