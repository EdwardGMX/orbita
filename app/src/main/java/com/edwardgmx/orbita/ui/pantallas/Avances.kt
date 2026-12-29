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
import androidx.compose.ui.geometry.CornerRadius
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
import com.edwardgmx.orbita.dominio.Cambio
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.dominio.PilasDeTiempo
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BarraVista
import com.edwardgmx.orbita.ui.componentes.Barras
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.tema.Orbita
import java.time.LocalDate
import kotlin.math.abs
import com.edwardgmx.orbita.ui.tema.Seccion
import com.edwardgmx.orbita.ui.tema.resplandor
import com.edwardgmx.orbita.ui.tema.tenue

private const val ANILLOS = 6
private const val SEMANAS = 26

@Composable
fun PantallaAvances(ir: Ir) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val aj = Orbita.ajustes
    val c = Orbita.colores
    var periodo by rememberSaveable { mutableIntStateOf(Periodo.MES.ordinal) }
    var atras by rememberSaveable { mutableIntStateOf(0) }
    val r = remember(d, hoy, periodo, atras, aj.inicioSemana) { Estadisticas.resumen(d, Periodo.entries[periodo], hoy, atras, aj.inicioSemana) }
    val pilas = remember(d, hoy, periodo, atras, aj.inicioSemana) { Estadisticas.pilas(d, Periodo.entries[periodo], hoy, atras, aj.inicioSemana) }
    val cambios = remember(d, hoy, periodo, atras, aj.inicioSemana) { Estadisticas.cambios(d, Periodo.entries[periodo], hoy, atras, aj.inicioSemana) }
    val constancia = remember(d, hoy, aj.inicioSemana) { Estadisticas.constancia(d, hoy, SEMANAS, aj.inicioSemana) }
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
            Seccion(14.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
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
        }

        Row(Modifier.fillMaxWidth().padding(top = if (c.vidrio) 12.dp else 18.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Cifra("${r.logros}", if (r.logros == 1) "meta lograda" else "metas logradas", "circulo_marca", c.acento, Modifier.weight(1f))
            Cifra(mejor?.second?.let { "${it.actual}" } ?: "0", mejor?.let { (_, x) -> "${x.unidad()} de racha" } ?: "días de racha", "fuego", c.tono(mejor?.first?.color ?: 3), Modifier.weight(1f)) {
                mejor?.let { ir.detalle(it.first.id) }
            }
            val total = r.tiempos.sumOf { it.segundos }
            Cifra(Estadisticas.horas(total).substringBefore(' '), if (total < 3600) "minutos medidos" else "horas medidas", "cronometro", c.tono(2), Modifier.weight(1f)) { ir.tiempo() }
        }

        Seccion(24.dp) {
            Titulo("En qué se fue tu tiempo", 18)
            EnQueSeFue(pilas, r.titulo)
        }
        BotonSuave("Ver todas tus mediciones", { ir.mediciones() }, Modifier.fillMaxWidth().padding(top = 14.dp))

        Seccion(26.dp) {
        Titulo("Qué subió y qué bajó", 18)
        val contra = Estadisticas.contraQue(Periodo.entries[periodo], hoy, atras)
        if (cambios.isEmpty()) Gris("Cuando tengas registros de antes, aquí verás qué hábitos mejoran. Todavía no hay con qué comparar.", Modifier.padding(top = 2.dp))
        else {
            Gris("Días cumplidos, contra $contra", Modifier.padding(top = 2.dp, bottom = 4.dp))
            val tope = cambios.maxOf { abs(it.puntos) }.coerceAtLeast(1)
            // Con muchos hábitos bastan los extremos: lo que más subió y lo que más bajó.
            (if (cambios.size <= 6) cambios else cambios.take(3) + cambios.takeLast(3)).forEach { FilaCambio(it, tope) { ir.detalle(it.habito.id) } }
        }
        }

        Seccion(24.dp) {
        Titulo(r.tituloBarras, 18, Modifier.padding(bottom = 8.dp))
        val tope = r.barras.mapNotNull { it.porcentaje }.maxOrNull()
        Barras(
            r.barras.map { b ->
                val p = b.porcentaje
                BarraVista(b.etiqueta, (p ?: 0).toFloat(), if (p == null) "" else if (r.barras.size > 8) "$p" else "$p%", if (p != null && p == tope) c.acento else c.acento.copy(alpha = 0.36f))
            },
            156.dp, tope = 100f,
        )
        }

        Seccion(24.dp) {
        Titulo("Tu constancia", 18)
        Gris(if (c.oscuro) "Cada cuadro es un día. Más claro, más metas cumplidas." else "Cada cuadro es un día. Más oscuro, más metas cumplidas.", Modifier.padding(top = 2.dp))
        Constancia(constancia, Modifier.padding(top = 10.dp))
        }
    }
}

/** Una columna por día, semana o mes, partida por hábito. Al tocarla se ve solo esa. */
@Composable
private fun EnQueSeFue(p: PilasDeTiempo, titulo: String) {
    val c = Orbita.colores
    var elegida by remember(p) { mutableIntStateOf(-1) }
    val total = p.totales.sum()
    if (total == 0L) {
        Gris("Aún no mides tiempo $titulo.", Modifier.padding(top = 2.dp))
        return
    }
    val una = p.pilas.getOrNull(elegida)
    Gris(if (una == null) "${Estadisticas.horas(total)} $titulo. Toca una barra." else "${una.leer}: ${Estadisticas.horas(una.segundos.sum())}", Modifier.padding(top = 2.dp))
    val colores = p.habitos.map { c.tono(it.color) } + if (p.hayOtros) listOf(c.gris) else emptyList()
    val tope = p.pilas.maxOf { it.segundos.sum() }.coerceAtLeast(1)
    val hueco = if (p.pilas.size > 8) 5.dp else 10.dp
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).height(150.dp), horizontalArrangement = Arrangement.spacedBy(hueco), verticalAlignment = Alignment.Bottom) {
        p.pilas.forEachIndexed { i, x ->
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = "Ver solo esta barra") { elegida = if (elegida == i) -1 else i }
                    .semantics { contentDescription = "${x.leer}: ${Estadisticas.horas(x.segundos.sum())}" },
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
            ) {
                // El hábito con más tiempo va abajo, junto a la base.
                x.segundos.withIndex().reversed().forEach { (k, s) ->
                    if (s > 0) Box(
                        Modifier.fillMaxWidth().height((138f * s / tope).coerceAtLeast(3f).dp).clip(RoundedCornerShape(3.dp))
                            .background(colores[k].copy(alpha = if (elegida < 0 || elegida == i) 1f else 0.35f)),
                    )
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.borde))
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(hueco)) {
        p.pilas.forEach { Gris(it.etiqueta, Modifier.weight(1f), tam = if (p.pilas.size > 8) 11 else 12, lineas = 1, alineado = TextAlign.Center) }
    }
    val valores = una?.segundos ?: p.totales
    (p.habitos.map { it.nombre } + if (p.hayOtros) listOf("Otros") else emptyList()).withIndex().chunked(2).forEach { fila ->
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            fila.forEach { (k, nombre) ->
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(colores[k]))
                    Texto(nombre, Modifier.weight(1f), tam = 14, lineas = 1)
                    Texto(Estadisticas.horas(valores[k]), tam = 14, peso = FontWeight.Bold, lineas = 1)
                }
            }
            if (fila.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** A la derecha lo que subió, a la izquierda lo que bajó. */
@Composable
private fun FilaCambio(x: Cambio, tope: Int, alTocar: () -> Unit) {
    val c = Orbita.colores
    val f = abs(x.puntos).toFloat() / tope
    Row(
        Modifier.fillMaxWidth().clip(Orbita.formas.r(12)).clickable(onClick = alTocar).heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Texto(x.habito.nombre, Modifier.width(96.dp), tam = 14, lineas = 1)
        Row(Modifier.weight(1f).height(30.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (x.puntos < 0) Box(Modifier.fillMaxWidth(f.coerceAtLeast(0.05f)).height(14.dp).clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)).background(c.tono(BAJA)))
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(c.gris.copy(alpha = 0.6f)))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (x.puntos > 0) Box(Modifier.fillMaxWidth(f.coerceAtLeast(0.05f)).height(14.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(c.tono(SUBE)))
            }
        }
        val n = abs(x.puntos)
        Texto(
            if (n == 0) "Igual" else "${if (x.puntos > 0) "+" else "−"}$n ${if (n == 1) "punto" else "puntos"}",
            Modifier.width(84.dp), tam = 14, peso = FontWeight.SemiBold, lineas = 1, alineado = TextAlign.End,
        )
    }
}

/** Azul y naranja, que se distinguen aunque no se vean bien el rojo y el verde. */
private const val SUBE = 1
private const val BAJA = 8

/** Medio año en cuadritos, una columna por semana. */
@Composable
private fun Constancia(semanas: List<List<Pair<Long, Int?>>>, modifier: Modifier) {
    val c = Orbita.colores
    val cumplidos = semanas.sumOf { l -> l.count { (_, p) -> p != null && p > 0 } }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(semanas.size / 7f).semantics { contentDescription = "$cumplidos días con metas cumplidas en las últimas ${semanas.size} semanas" }) {
            val paso = size.width / semanas.size
            val lado = paso - 2.dp.toPx()
            semanas.forEachIndexed { s, dias ->
                dias.forEachIndexed { k, (_, p) ->
                    val color = when {
                        p == null || p == 0 -> if (c.vidrio) c.alta.tenue(0.6f) else c.superficie
                        p < 34 -> c.acento.copy(alpha = 0.3f)
                        p < 67 -> c.acento.copy(alpha = 0.5f)
                        p < 100 -> c.acento.copy(alpha = 0.72f)
                        else -> c.acento
                    }
                    drawRoundRect(color, Offset(s * paso, k * paso), Size(lado, lado), CornerRadius(3.dp.toPx()))
                }
            }
        }
        // El nombre de cada mes va donde empieza, si cabe.
        val meses = semanas.map { LocalDate.ofEpochDay(it.first().first).monthValue }
        val cortes = (listOf(0) + (1 until meses.size).filter { meses[it] != meses[it - 1] } + meses.size).distinct()
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            cortes.zipWithNext().forEach { (a, b) -> Gris(if (b - a >= 3) Fechas.mesCorto(meses[a]) else "", Modifier.weight((b - a).toFloat()), tam = 12, lineas = 1) }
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
    val pista = if (c.vidrio) c.alta else if (c.oscuro) Color(0xFF1F282B) else c.alta
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Cumplimiento por hábito" }) {
        val u = size.minDimension / 198f
        l.forEachIndexed { i, a ->
            val r = (93f - i * 13.5f) * u
            val esquina = Offset(size.width / 2 - r, size.height / 2 - r)
            drawCircle(pista, r, style = Stroke(9 * u))
            if (c.vidrio) resplandor(Offset(size.width / 2, size.height / 2), r, 9 * u, 3.6f * a.porcentaje, c.tono(a.habito.color).copy(alpha = if (c.oscuro) 0.4f else 0.2f))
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
