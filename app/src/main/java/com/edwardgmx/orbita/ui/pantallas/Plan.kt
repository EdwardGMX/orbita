package com.edwardgmx.orbita.ui.pantallas

import android.content.ContentUris
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import java.time.LocalDate
import com.edwardgmx.orbita.ui.tema.placa

/** Título de Plan y Tareas con el cambio entre una vista y otra. */
@Composable
fun CabezaPlan(titulo: String, elegida: Int, ir: Ir) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Titulo(titulo, 28, Modifier.weight(1f))
        Segmentos(listOf("Agenda", "Tareas"), elegida, { i -> if (i != elegida) ir.principal(if (i == 0) "plan" else "tareas") }, llenar = false, fuerte = false)
    }
}

@Composable
fun PantallaPlan(ir: Ir) {
    val app = LocalContext.current.orbita
    val d = LocalDatos.current
    val ahora = LocalAhora.current
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val accion = recordarAccion()
    var dia by rememberSaveable { mutableLongStateOf(ahora.dia) }
    // Si pasa la medianoche con la app abierta, "hoy" avanza junto con la pantalla.
    var hoyVisto by rememberSaveable { mutableLongStateOf(ahora.dia) }
    LaunchedEffect(ahora.dia) {
        if (dia == hoyVisto) dia = ahora.dia
        hoyVisto = ahora.dia
    }
    var quitarTiempo by remember { mutableStateOf<Habito?>(null) }
    val eventos = recordarEventos(dia, dia)
    val elementos = remember(d, eventos, dia) { Dia.elementos(d, eventos, dia, conDormir = true) }
    val completos = remember(eventos, dia) { Dia.todoElDia(eventos, dia) }
    var evento by remember { mutableStateOf<Elemento?>(null) }
    val esHoy = dia == ahora.dia
    val colores = ColoresReloj.OSCURO

    LazyColumn(Modifier.fillMaxSize(), contentPadding = margenPrincipal(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item { CabezaPlan("Plan", 0, ir) }
        item { Semana(dia, ahora.dia, aj.inicioSemana) { dia = it } }
        item {
            Row(Modifier.fillMaxWidth().clip(Orbita.formas.r(12)).clickable { ir.a("calendarios") }.heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                val listo = aj.calendario && app.calendario.permitido()
                Icono(if (listo) "marca" else "calendario", tam = 16.dp, color = c.acento, grosor = 2.4f)
                Spacer(Modifier.width(8.dp))
                Gris(if (listo) "Eventos leídos de tu teléfono" else "Conecta el calendario de tu teléfono", tam = 13)
                Spacer(Modifier.width(4.dp))
                Icono("adelante", tam = 14.dp, color = c.gris)
            }
        }
        items(completos, key = { "todo-${it.id}" }) { e ->
            Row(Modifier.fillMaxWidth()) {
                Hora("Todo el día", false)
                Row(
                    Modifier.weight(1f).placa(Orbita.formas.r(16), c.superficie).heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(12.dp).clip(Orbita.formas.r(6)).background(Color(Paleta.pastel(e.color))))
                    Texto(e.titulo.ifBlank { "Sin título" }, peso = FontWeight.SemiBold, lineas = 1)
                }
            }
        }
        if (elementos.isEmpty() && completos.isEmpty()) item {
            Vacio(
                "calendario", if (esHoy) "Nada con hora hoy" else "Día libre", "Agrega una tarea con hora o ponle horario a un hábito.",
                accion = "Agregar tarea", alTocar = { ir.tarea(dia = dia) },
            )
        }
        val corte = if (esHoy) elementos.indexOfFirst { it.inicio > ahora.minuto }.let { if (it < 0) elementos.size else it } else -1
        elementos.forEachIndexed { i, e ->
            if (i == corte) item(key = "ahora") { FilaAhora(ahora.minuto, elementos, ir, ahora.dia) }
            item(key = e.clave) {
                Row(Modifier.fillMaxWidth()) {
                    Hora(if (e.forma == Forma.FRANJA) Frases.parteCorta(e.inicio, e.fin) else Fechas.hora(e.inicio), esHoy && e.inicio <= ahora.minuto && e.fin > ahora.minuto && e.forma == Forma.BLOQUE)
                    TarjetaPlan(
                        e, Color(colores.bloque(e)), Modifier.weight(1f),
                        alAbrir = {
                            if (e.origen == Origen.EVENTO) evento = e
                            else abrirElemento(e, d.habito(e.refId)?.let { Reglas.evaluar(d, it, dia).varios } == true, d, ir)
                        },
                        alMarcar = if (e.origen == Origen.EVENTO || dia > ahora.dia && e.origen == Origen.HABITO) null else {
                            {
                                accion(true) {
                                    if (e.origen == Origen.TAREA) repo.foto().tareas.firstOrNull { it.id == e.refId }?.let { repo.alternar(it) }
                                    else repo.foto().habito(e.refId)?.let { h ->
                                        if (Reglas.evaluar(repo.foto(), h, dia).varios) repo.marcarTramo(h, dia, e.tramo) else if (!repo.completar(h, dia)) quitarTiempo = h
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
        if (corte == elementos.size && elementos.isNotEmpty()) item(key = "ahora") { FilaAhora(ahora.minuto, elementos, ir, ahora.dia) }
    }
    evento?.let { e -> HojaEvento(e) { evento = null } }
    quitarTiempo?.let { h -> ConfirmarQuitarTiempo(h, dia) { quitarTiempo = null } }
}

/** Una semana por página. Se desliza hacia los lados para ver otras. */
@Composable
private fun Semana(dia: Long, hoy: Long, inicio: Int, alElegir: (Long) -> Unit) {
    val c = Orbita.colores
    val base = Reglas.inicioDeSemana(hoy, inicio)
    fun pagina(d: Long) = 500 + ((Reglas.inicioDeSemana(d, inicio) - base) / 7).toInt()
    val estado = rememberPagerState(initialPage = pagina(dia)) { 1000 }
    LaunchedEffect(dia) { if (estado.currentPage != pagina(dia)) estado.animateScrollToPage(pagina(dia)) }
    Column {
        val visible = LocalDate.ofEpochDay(base + (estado.currentPage - 500) * 7L + 3)
        if (estado.currentPage != 500) Gris("${Fechas.mes(visible)} ${visible.year}".replaceFirstChar { it.uppercaseChar() }, Modifier.padding(bottom = 6.dp), tam = 13)
        HorizontalPager(estado, pageSpacing = 12.dp) { p ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0..6) {
                    val x = base + (p - 500) * 7L + i
                    val si = x == dia
                    Column(
                        Modifier.weight(1f).heightIn(min = 66.dp).placa(Orbita.formas.r(18), if (si) c.acento else c.superficie)
                            .selectable(selected = si, role = Role.Tab) { alElegir(x) }.semantics { contentDescription = Fechas.larga(x) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        val tinta = if (si) c.sobreAcento else if (x == hoy) c.acento else c.tinta
                        Texto(Fechas.diaCorto(x), tam = 12, peso = FontWeight.Medium, color = tinta, lineas = 1)
                        Titulo("${LocalDate.ofEpochDay(x).dayOfMonth}", 20, color = tinta, lineas = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Hora(texto: String, fuerte: Boolean) = Texto(
    texto, Modifier.width(68.dp).padding(end = 10.dp, top = 20.dp), tam = 13, peso = FontWeight.Medium,
    color = if (fuerte) Orbita.colores.tinta else Orbita.colores.gris, alineado = TextAlign.End, lineas = 2,
)

@Composable
private fun TarjetaPlan(e: Elemento, color: Color, modifier: Modifier, alAbrir: () -> Unit, alMarcar: (() -> Unit)?) {
    val c = Orbita.colores
    Row(
        modifier.placa(Orbita.formas.r(18), c.superficie).clickable(onClick = alAbrir).heightIn(min = 60.dp).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(Orbita.formas.r(14)).background(color), contentAlignment = Alignment.Center) {
            Icono(e.icono, tam = 22.dp, color = Color(0xFF101415))
        }
        Column(Modifier.weight(1f)) {
            Texto(e.titulo, peso = FontWeight.SemiBold, lineas = 1, color = if (e.hecho) c.gris else c.tinta)
            Gris(notaPlan(e), tam = 13, lineas = 1)
        }
        if (alMarcar != null) {
            val tono = if (e.dePaleta) c.tono(e.color) else c.acento
            BotonIcono(
                "marca", if (e.hecho) "Desmarcar ${e.titulo}" else "Marcar ${e.titulo}", alMarcar,
                fondo = if (e.hecho) Color.Transparent else c.alta, color = if (e.hecho) tono else c.tinta, icono = if (e.hecho) 24.dp else 18.dp, grosor = 2.5f,
            )
        }
    }
}

private fun notaPlan(e: Elemento): String = when {
    e.origen == Origen.EVENTO -> listOf(if (e.duracion > 0) Fechas.duracion(e.duracion) else "", e.nota.ifEmpty { "de tu calendario" }).filter { it.isNotEmpty() }.joinToString(", ")
    e.forma == Forma.FRANJA -> listOf(e.nota, "sin hora fija").filter { it.isNotEmpty() }.joinToString(", ")
    e.origen == Origen.TAREA -> if (e.duracion > 0) "Tarea, ${Fechas.duracion(e.duracion)}" else "Tarea"
    e.duracion > 0 -> Fechas.duracion(e.duracion)
    else -> e.nota.ifEmpty { "Hábito" }
}

@Composable
private fun FilaAhora(minuto: Int, elementos: List<Elemento>, ir: Ir, dia: Long) {
    val c = Orbita.colores
    val sigue = elementos.filter { it.forma != Forma.FRANJA && it.inicio > minuto }.minOfOrNull { it.inicio }
    val ocupado = Dia.enCurso(elementos, minuto) != null
    val libre = sigue?.let { it - minuto }
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(Fechas.hora(minuto), Modifier.width(68.dp).padding(end = 10.dp), tam = 13, peso = FontWeight.SemiBold, alineado = TextAlign.End, lineas = 1)
        Box(Modifier.size(12.dp).clip(Orbita.formas.r(6)).background(c.tinta))
        Box(Modifier.weight(1f).padding(start = 8.dp).height(2.dp).background(c.tinta))
        if (!ocupado && (libre == null || libre >= 15)) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.placa(Orbita.formas.r(15), c.acentoSuave).clickable { ir.tarea(dia = dia, hora = (minuto + 4) / 5 * 5) }.heightIn(min = 44.dp).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Texto(if (libre == null) "Agregar algo más" else "Usar ${Fechas.duracion(libre)} libres", tam = 14, peso = FontWeight.SemiBold, color = c.acento, lineas = 1) }
        }
    }
}

@Composable
fun HojaEvento(e: Elemento, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    Hoja(alCerrar, e.titulo) {
        Texto(if (e.duracion > 0) "${Fechas.rango(e.inicio, e.fin)}, dura ${Fechas.duracion(e.duracion)}" else Fechas.hora(e.inicio), tam = 17)
        if (e.nota.isNotEmpty()) Gris(e.nota, Modifier.padding(top = 4.dp), tam = 15)
        Gris("Viene del calendario de tu teléfono. Para cambiarlo, ábrelo allá.", Modifier.padding(top = 12.dp))
        BotonGrande(
            "Abrir en el calendario",
            {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.refId)
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW).setData(uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                alCerrar()
            },
            Modifier.fillMaxWidth().padding(top = 18.dp), icono = "calendario",
        )
    }
}
