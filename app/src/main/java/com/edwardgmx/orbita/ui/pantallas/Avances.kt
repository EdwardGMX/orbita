package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.dominio.AvanceHabito
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BarraVista
import com.edwardgmx.orbita.ui.componentes.Barras
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.tema.Orbita

private const val ANILLOS = 6

@Composable
fun PantallaAvances(ir: Ir) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val aj = Orbita.ajustes
    val c = Orbita.colores
    var periodo by rememberSaveable { mutableIntStateOf(Periodo.MES.ordinal) }
    var atras by rememberSaveable { mutableIntStateOf(0) }
    val r = remember(d, hoy, periodo, atras, aj.inicioSemana) { Estadisticas.resumen(d, Periodo.entries[periodo], hoy, atras, aj.inicioSemana) }
    val primero = remember(d) { d.activos.minOfOrNull { Reglas.primerDia(d, it) } ?: hoy }
    val mejor = remember(d, hoy, aj.inicioSemana) {
        d.activos.map { it to Reglas.racha(d, it, hoy, aj.inicioSemana) }.filter { (_, x) -> x.actual > 0 }.maxByOrNull { (_, x) -> if (x.enSemanas) x.actual * 7 else x.actual }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margenPrincipal())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Titulo("Avances", 28, Modifier.weight(1f))
            Segmentos(listOf("Semana", "Mes", "Año"), periodo, { periodo = it; atras = 0 }, llenar = false, fuerte = false)
        }
        if (d.activos.isEmpty()) {
            Vacio("barras", "Aquí verás tus avances", "Crea un hábito y márcalo cada día para llenar esta pantalla.", accion = "Crear hábito", alTocar = ir::nuevoHabito)
            return@Column
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Titulo(r.porcentaje?.let { "$it%" } ?: "–", 60, lineas = 1)
            Gris(if (r.porcentaje == null) "Sin registros\n${r.titulo}" else "de tus metas cumplidas\n${r.titulo}", Modifier.weight(1f).padding(start = 12.dp), tam = 15)
            BotonIcono("atras", "Periodo anterior", { atras++ }, icono = 18.dp, activo = r.desde > primero)
            BotonIcono("adelante", "Periodo siguiente", { atras-- }, icono = 18.dp, activo = atras > 0)
        }

        if (r.habitos.isNotEmpty()) {
            val arriba = r.habitos.take(ANILLOS)
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Anillos(arriba, Modifier.widthIn(max = 198.dp).weight(1.25f, fill = false).fillMaxWidth())
                Column(Modifier.weight(1f)) {
                    arriba.forEach { a -> Renglon(a) { ir.detalle(a.habito.id) } }
                }
            }
            r.habitos.drop(ANILLOS).chunked(2).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    fila.forEach { a -> Box(Modifier.weight(1f)) { Renglon(a) { ir.detalle(a.habito.id) } } }
                    if (fila.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 18.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Cifra("${r.logros}", if (r.logros == 1) "meta lograda" else "metas logradas", "circulo_marca", c.acento, Modifier.weight(1f))
            Cifra(mejor?.second?.let { "${it.actual}" } ?: "0", mejor?.let { (_, x) -> "${x.unidad()} de racha" } ?: "días de racha", "fuego", c.tono(mejor?.first?.color ?: 3), Modifier.weight(1f)) {
                mejor?.let { ir.detalle(it.first.id) }
            }
            val total = r.tiempos.sumOf { it.segundos }
            Cifra(Estadisticas.horas(total).substringBefore(' '), if (total < 3600) "minutos medidos" else "horas medidas", "cronometro", c.tono(2), Modifier.weight(1f)) { ir.tiempo() }
        }

        Titulo(r.tituloBarras, 18, Modifier.padding(top = 22.dp, bottom = 8.dp))
        val tope = r.barras.mapNotNull { it.porcentaje }.maxOrNull()
        Barras(
            r.barras.map { b ->
                val p = b.porcentaje
                BarraVista(b.etiqueta, (p ?: 0).toFloat(), if (p == null) "" else if (r.barras.size > 8) "$p" else "$p%", if (p != null && p == tope) c.acento else c.acento.copy(alpha = 0.36f))
            },
            156.dp, tope = 100f,
        )

        Titulo("Tiempo registrado", 18, Modifier.padding(top = 22.dp, bottom = 6.dp))
        if (r.tiempos.isEmpty()) Gris("Aún no mides tiempo ${r.titulo}.", tam = 15)
        val maximo = r.tiempos.firstOrNull()?.segundos ?: 1
        r.tiempos.forEach { t ->
            Row(Modifier.fillMaxWidth().clip(Orbita.formas.r(12)).clickable { ir.detalle(t.habito.id) }.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto(t.habito.nombre, Modifier.width(112.dp), tam = 14, lineas = 1)
                Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(c.superficie)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((t.segundos.toFloat() / maximo).coerceIn(0.03f, 1f)).clip(RoundedCornerShape(7.dp)).background(c.tono(t.habito.color)))
                }
                Texto(Estadisticas.horas(t.segundos), Modifier.width(58.dp), tam = 14, peso = FontWeight.SemiBold, lineas = 1, alineado = TextAlign.End)
            }
        }
    }
}

@Composable
private fun Renglon(a: AvanceHabito, alTocar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Orbita.formas.r(10)).clickable(onClick = alTocar).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Orbita.colores.tono(a.habito.color)))
        Texto(a.habito.nombre, Modifier.weight(1f), tam = 14, lineas = 1)
        Texto("${a.porcentaje}%", tam = 14, peso = FontWeight.Bold, lineas = 1)
    }
}

/** Un anillo por hábito, del primero afuera al último adentro. */
@Composable
private fun Anillos(l: List<AvanceHabito>, modifier: Modifier) {
    val c = Orbita.colores
    val pista = if (c.oscuro) Color(0xFF1F282B) else c.alta
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Cumplimiento por hábito" }) {
        val u = size.minDimension / 198f
        l.forEachIndexed { i, a ->
            val r = (93f - i * 13.5f) * u
            val esquina = Offset(size.width / 2 - r, size.height / 2 - r)
            drawCircle(pista, r, style = Stroke(9 * u))
            if (a.porcentaje > 0) drawArc(c.tono(a.habito.color), -90f, 3.6f * a.porcentaje, false, esquina, Size(r * 2, r * 2), style = Stroke(9 * u, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun Cifra(valor: String, nombre: String, icono: String, color: Color, modifier: Modifier, alTocar: (() -> Unit)? = null) {
    Tarjeta(modifier.fillMaxHeight().heightIn(min = 104.dp), relleno = PaddingValues(12.dp), alTocar = alTocar) {
        Icono(icono, tam = 20.dp, color = color)
        Titulo(valor, 26, Modifier.padding(top = 6.dp), lineas = 1)
        Gris(nombre, tam = 13, lineas = 2)
    }
}
