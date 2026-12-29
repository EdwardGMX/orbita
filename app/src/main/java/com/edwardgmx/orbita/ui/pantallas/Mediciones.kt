package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.BarraMedida
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Division
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Ficha
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Opcion
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.Seccion

/** Cuánto se midió de un hábito a lo largo del tiempo. */
@Composable
fun PantallaMediciones(ir: Ir, habito: Long) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val c = Orbita.colores
    val medidos = remember(d) { Mediciones.medidos(d) }
    var elegido by rememberSaveable { mutableLongStateOf(habito) }
    var periodo by rememberSaveable { mutableIntStateOf(Periodo.MES.ordinal) }
    var atras by rememberSaveable { mutableIntStateOf(0) }
    val h = medidos.firstOrNull { it.id == elegido } ?: medidos.firstOrNull()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Mediciones", ir::atras)
        if (h == null) {
            Vacio("cronometro", "Todavía no mides nada", "Usa el cronómetro o registra una cantidad, y aquí verás cómo cambia con el tiempo.", accion = "Medir tiempo", alTocar = { ir.tiempo() })
            return@Column
        }
        val p = Periodo.entries[periodo]
        val m = remember(d, h, p, hoy, atras) { Mediciones.de(d, h, p, hoy, atras) }
        val vivas = m.barras.count { !it.futura }
        var tocada by remember(h.id, p, atras) { mutableIntStateOf(-1) }
        val elegida = if (tocada in 0 until vivas) tocada else vivas - 1
        val tono = c.tono(h.color)

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            FichasDeHabitos(medidos, h.id, todos = false) { elegido = it; atras = 0 }
            Column(Modifier.padding(horizontal = 20.dp)) {
                Segmentos(listOf("Semana", "Mes", "Año"), periodo, { periodo = it; atras = 0 }, Modifier.fillMaxWidth().padding(top = 10.dp), fuerte = false)
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Titulo(Mediciones.texto(h, m.total), 46, lineas = 1)
                        Gris(m.titulo, tam = 15, lineas = 1)
                    }
                    BotonIcono("atras", "Periodo anterior", { atras++ }, icono = 18.dp, activo = m.desde > Reglas.primerDia(d, h))
                    BotonIcono("adelante", "Periodo siguiente", { atras-- }, icono = 18.dp, activo = atras > 0)
                }
                if (m.comparacion.isNotEmpty()) Texto(m.comparacion, Modifier.padding(top = 2.dp), tam = 14, peso = FontWeight.SemiBold)

                Seccion(16.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Texto(m.barras.getOrNull(elegida)?.lectura.orEmpty(), Modifier.weight(1f), tam = 14, peso = FontWeight.SemiBold, lineas = 1)
                    Gris(if (m.meta > 0) "Meta: ${Mediciones.texto(h, m.meta)}" else if (p == Periodo.ANIO) "Toca un mes" else "Toca un día", lineas = 1)
                }
                GraficaMedida(m.barras, m.meta, elegida, tono, c.parcial(h.color), Modifier.padding(top = 8.dp), "${h.nombre} ${m.titulo}: ${Mediciones.texto(h, m.total)}") { tocada = it }
                }

                Row(Modifier.fillMaxWidth().padding(top = if (c.vidrio) 12.dp else 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val anio = p == Periodo.ANIO
                    Cuadro(Mediciones.texto(h, m.promedio), if (anio) "por mes" else "por día activo", Modifier.weight(1f))
                    Cuadro(Mediciones.texto(h, m.mejor), if (anio) "mejor mes" else "mejor día", Modifier.weight(1f))
                    Cuadro("${m.activos} de ${m.posibles}", if (anio) "meses medidos" else "días medidos", Modifier.weight(1f))
                }

                Seccion(22.dp) {
                Titulo("A qué hora lo haces", 18)
                Gris(m.frase, Modifier.padding(top = 2.dp))
                Horas(m.horas, tono, c.parcial(h.color), Modifier.padding(top = 8.dp), m.frase)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        BotonGrande("Ver cada registro", { ir.registros(h.id) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }
}

@Composable
private fun FichasDeHabitos(l: List<Habito>, elegido: Long, todos: Boolean, alElegir: (Long) -> Unit) {
    val c = Orbita.colores
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (todos) Ficha("Todo", elegido == 0L, { alElegir(0) }, color = c.tinta, sobre = c.fondo)
        l.forEach { h -> Ficha(h.nombre, h.id == elegido, { alElegir(h.id) }, color = c.tono(h.color), sobre = c.sobreTono) }
    }
}

@Composable
private fun Cuadro(valor: String, nombre: String, modifier: Modifier) = Tarjeta(modifier.heightIn(min = 66.dp), radio = 18, relleno = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
    Titulo(valor, if (valor.length > 8) 16 else 20, lineas = 1)
    Gris(nombre, tam = 13, lineas = 2)
}

/** Barras que se pueden recorrer con el dedo. La línea punteada es la meta diaria. */
@Composable
private fun GraficaMedida(barras: List<BarraMedida>, meta: Double, elegida: Int, tono: Color, parcial: Color, modifier: Modifier, descripcion: String, alto: Dp = 150.dp, alElegir: (Int) -> Unit) {
    val c = Orbita.colores
    val elegir by rememberUpdatedState(alElegir)
    val n = barras.size
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(alto).semantics { contentDescription = descripcion }
                .pointerInput(n) { detectTapGestures { p -> elegir((p.x / size.width * n).toInt().coerceIn(0, n - 1)) } }
                .pointerInput(n) { detectHorizontalDragGestures { cambio, _ -> elegir((cambio.position.x / size.width * n).toInt().coerceIn(0, n - 1)) } },
        ) {
            val tope = maxOf(barras.maxOfOrNull { it.valor } ?: 0.0, meta).takeIf { it > 0 } ?: 1.0
            val util = size.height - 2.dp.toPx()
            val paso = size.width / n
            val hueco = if (n > 12) 3.dp.toPx() else paso * 0.2f
            barras.forEachIndexed { i, b ->
                if (b.futura) return@forEachIndexed
                val h = if (b.valor > 0) (b.valor / tope * util).toFloat().coerceAtLeast(4.dp.toPx()) else 2.dp.toPx()
                barra(i * paso + hueco / 2, size.height - h, paso - hueco, h, if (b.valor <= 0) c.borde else if (i == elegida) c.tinta else if (b.cumplida) tono else parcial)
            }
            if (meta > 0) {
                val y = size.height - (meta / tope * util).toFloat()
                drawLine(c.gris, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borde))
        // En un mes solo caben algunos números, cada uno debajo de su barra.
        if (n > 12) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            barras.chunked(7).forEach { semana -> Gris(semana.first().etiqueta, Modifier.weight(semana.size.toFloat()), tam = 12, lineas = 1) }
        } else Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            barras.forEach { Gris(it.etiqueta, Modifier.weight(1f), tam = 12, lineas = 1, alineado = TextAlign.Center) }
        }
    }
}

private fun DrawScope.barra(x: Float, y: Float, ancho: Float, alto: Float, color: Color) {
    val r = CornerRadius(minOf(4.dp.toPx(), ancho / 2, alto))
    drawPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(x, y), Size(ancho, alto)), topLeft = r, topRight = r)) }, color)
}

@Composable
private fun Horas(horas: List<Float>, tono: Color, parcial: Color, modifier: Modifier, descripcion: String) {
    val c = Orbita.colores
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(56.dp).semantics { contentDescription = descripcion }) {
            val paso = size.width / 24
            horas.forEachIndexed { i, v ->
                val h = if (v > 0) (v * size.height).coerceAtLeast(4.dp.toPx()) else 2.dp.toPx()
                barra(i * paso + 1.dp.toPx(), size.height - h, paso - 2.dp.toPx(), h, if (v <= 0) c.borde else if (v >= 0.5f) tono else parcial)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borde))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) { for (k in 0..3) Gris(Mediciones.hora(k * 6), Modifier.weight(1f), tam = 12, lineas = 1) }
    }
}

/** Todo lo medido, día por día. Tocar un registro permite corregirlo. */
@Composable
fun PantallaRegistros(ir: Ir, habito: Long) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val c = Orbita.colores
    val medidos = remember(d) { Mediciones.medidos(d) }
    var elegido by rememberSaveable { mutableLongStateOf(habito) }
    var agregar by remember { mutableStateOf(false) }
    val dias = remember(d, elegido) { Mediciones.registros(d, elegido.takeIf { it > 0 }) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Registros", ir::atras)
        if (medidos.isNotEmpty()) FichasDeHabitos(medidos, elegido, todos = true) { elegido = it }
        if (dias.isEmpty()) Column(Modifier.weight(1f)) { Vacio("lista", "Aún no hay registros", "Aquí se guarda cada rato y cada cantidad que midas.") }
        else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            dias.forEach { x ->
                item(key = "d${x.dia}") {
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Titulo(if (hoy - x.dia in 0..1) "${Fechas.relativa(x.dia, hoy)}, ${Fechas.larga(x.dia).lowercase()}" else Fechas.larga(x.dia), 18, Modifier.weight(1f), lineas = 1)
                        if (x.segundos > 0) Gris(Fechas.sesion(x.segundos), lineas = 1)
                    }
                }
                items(x.filas, key = { it.registro.id }) { f ->
                    Row(
                        Modifier.fillMaxWidth().clip(Orbita.formas.r(14)).clickable(onClickLabel = "Corregir") { ir.corregir(f.habito.id, x.dia) }.heightIn(min = 58.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CuadroIcono(f.habito, 38)
                        Column(Modifier.weight(1f)) {
                            Texto(f.habito.nombre, peso = FontWeight.SemiBold, lineas = 1)
                            Gris(f.nota, lineas = 1)
                        }
                        Titulo(f.valor, 18, lineas = 1)
                        Icono("adelante", tam = 18.dp, color = c.gris)
                    }
                    Division()
                }
            }
        }
        BotonGrande("Agregar un registro", { if (elegido > 0) ir.corregir(elegido, hoy) else agregar = true }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }
    if (agregar) Hoja({ agregar = false }, "¿De qué hábito?") {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
            d.activos.filter { it.tipo != TipoHabito.DEJAR }.forEach { h -> Opcion(h.icono, h.nombre, { agregar = false; ir.corregir(h.id, hoy) }, color = c.tono(h.color)) }
        }
    }
}
