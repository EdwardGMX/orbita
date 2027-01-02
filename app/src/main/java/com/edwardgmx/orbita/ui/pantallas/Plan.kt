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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.dominio.Acomodo
import com.edwardgmx.orbita.dominio.Agenda
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.LugarSinHora
import com.edwardgmx.orbita.dominio.MedidasDia
import com.edwardgmx.orbita.dominio.Medidos
import com.edwardgmx.orbita.dominio.MomentoAgenda
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.orbita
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

/** Título de Plan con sus tres vistas. */
@Composable
fun CabezaPlan(elegida: Int, ir: Ir) {
    val c = Orbita.colores
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Titulo("Plan", 28, Modifier.weight(1f))
            BotonIcono("ajustes", "Opciones de la agenda", { ir.a("agenda") }, fondo = c.superficie, forma = CircleShape)
        }
        Segmentos(listOf("Agenda", "Semana", "Tareas"), elegida, { i -> if (i != elegida) ir.principal(listOf("plan", "semana", "tareas")[i]) }, Modifier.fillMaxWidth(), fuerte = false)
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
    var evento by remember { mutableStateOf<Elemento?>(null) }
    var fijo by remember { mutableStateOf<Elemento?>(null) }
    val eventos = recordarEventos(dia, dia)
    val completos = remember(eventos, dia) { Dia.todoElDia(eventos, dia) }
    val esHoy = dia == ahora.dia
    val minuto = ahora.minuto.takeIf { esHoy }
    val medidas = MedidasDia.conLetra(LocalDensity.current.fontScale)
    // Al entrar, lo que ya pasó siempre está junto.
    var abierto by remember(dia) { mutableStateOf(false) }
    val cronometro by app.cronometro.estado.collectAsStateWithLifecycle()
    val planeado = remember(d, eventos, dia, ahora.dia, aj.inicioSemana) { Agenda.conHora(d, eventos, dia, ahora.dia, aj.inicioSemana) }
    // Lo que se midió se ve cuando de verdad pasó, también lo que el cronómetro lleva hasta este minuto.
    val medida = remember(d, planeado, minuto, cronometro, aj.agendaMedido, aj.agendaSinHora) {
        Medidos.aplicar(d, planeado, dia, minuto, aj.agendaMedido, cronometro.registro(), aj.agendaSinHora != LugarSinHora.OCULTAR)
    }
    val conHora = medida.elementos
    val sueltos = remember(d, medida, dia, ahora.dia, aj.inicioSemana) { medida.sueltos(Agenda.sueltos(d, dia, ahora.dia, aj.inicioSemana)) }
    val horario = remember(d, conHora, minuto, abierto, medidas) {
        Acomodo.armar(conHora, minuto, !abierto, medidas, dura = { Agenda.dura(d, it) }, hechoA = { Agenda.hechoA(d, it) })
    }
    val (omitidos, van) = remember(conHora) { conHora.partition { it.omitido } }

    fun libre(e: Elemento) = e.origen == Origen.HABITO && d.habito(e.refId)?.modo == ModoHorario.LIBRE
    val manos = ManosAgenda(
        ahora = minuto,
        abrir = { e ->
            when {
                e.medido?.vivo == true -> ir.tiempo(e.refId)
                e.medido != null -> ir.corregir(e.refId, dia)
                e.origen == Origen.EVENTO -> evento = e
                e.origen == Origen.FIJO -> fijo = e
                else -> abrirElemento(e, d.habito(e.refId)?.let { Reglas.evaluar(d, it, dia).varios } == true, d, ir)
            }
        },
        // Lo que se marca. Un hábito de otro día que aún no llega solo se puede ver, y los ratos se corrigen al tocarlos.
        seMarca = { e -> (e.medido == null || !e.medido.parcial && !e.medido.vivo && (!e.medido.detalle || e.forma == Forma.PUNTO)) && (e.origen == Origen.TAREA || e.origen == Origen.HABITO && dia <= ahora.dia) },
        suma = { e -> libre(e) && d.habito(e.refId)?.let { Reglas.evaluar(d, it, dia).suma } == true },
        marcar = { e ->
            accion(true) {
                val foto = repo.foto()
                if (e.origen == Origen.TAREA) foto.tareas.firstOrNull { it.id == e.refId }?.let { repo.alternar(it) }
                else foto.habito(e.refId)?.let { h -> if (!repo.marcarEnAgenda(h, dia, e.tramo)) quitarTiempo = h }
            }
        },
        agregar = { m -> ir.tarea(dia = dia, hora = (m + 7) / 15 * 15) },
        verTareas = { ir.principal("tareas") },
    )

    LazyColumn(Modifier.fillMaxSize(), contentPadding = margenPrincipal(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { CabezaPlan(0, ir) }
        item { Semana(dia, ahora.dia, aj.inicioSemana) { dia = it } }
        if (!aj.calendario || !app.calendario.permitido()) item {
            Row(Modifier.fillMaxWidth().clip(Orbita.formas.r(12)).clickable { ir.a("calendarios") }.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Icono("calendario", tam = 16.dp, color = c.acento, grosor = 2.4f)
                Spacer(Modifier.width(8.dp))
                Gris("Conecta el calendario de tu teléfono", tam = 13)
                Spacer(Modifier.width(4.dp))
                Icono("adelante", tam = 14.dp, color = c.gris)
            }
        }
        items(completos, key = { "todo-${it.id}" }) { e ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HoraAgenda("Todo el día")
                Row(
                    Modifier.weight(1f).placa(Orbita.formas.r(16), c.superficie).heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(12.dp).clip(Orbita.formas.r(6)).background(Color(Paleta.pastel(e.color))))
                    Texto(e.titulo.ifBlank { "Sin título" }, peso = FontWeight.SemiBold, lineas = 1)
                }
            }
        }
        if (minuto != null && conHora.isNotEmpty()) item("ahora") {
            val (momento, habitos) = remember(van, minuto, horario.sinHueco) {
                MomentoAgenda.de(van, minuto) to Agenda.paraAhora(van, minuto).filter { it !in horario.sinHueco }.take(6)
            }
            CuadroAhora(momento, habitos, van.any { it.origen == Origen.HABITO && !it.hecho }, minuto, manos)
        }
        if (horario.sinHueco.isNotEmpty()) item("sin hueco") {
            var abierta by rememberSaveable { mutableStateOf(true) }
            SeccionAgenda(if (esHoy) "Sin hueco hoy" else "Sin hueco ese día", horario.sinHueco.count { !it.hecho }, horario.sinHueco, manos, abierta, { abierta = it })
        }
        if (sueltos.lista.isNotEmpty() && aj.agendaSinHora != LugarSinHora.OCULTAR) item("sin hora") {
            SeccionAgenda(
                if (esHoy) "Hoy, sin hora" else "Sin hora", sueltos.pendientes, sueltos.lista.map { it.elemento }, manos,
                !aj.agendaSinHoraCerrada, { si -> app.ajustes.cambiar { it.copy(agendaSinHoraCerrada = !si) } }, sueltos.mas,
            )
        }
        if (van.isNotEmpty()) item("horario") { HorarioDelDia(horario, medidas, abierto, manos) { abierto = it } }
        items(omitidos, key = { it.clave }) { e -> FilaOmitido(e, manos) }
        if (van.isEmpty() && completos.isEmpty()) item {
            Vacio(
                "calendario", if (sueltos.lista.isNotEmpty()) "Nada con hora" else if (esHoy) "Nada para hoy" else "Día libre", "Agrega una tarea, un hábito, o tu horario de clases o de trabajo.",
                accion = "Agregar horario", alTocar = { ir.horario() },
            )
        }
    }
    evento?.let { e -> HojaEvento(e) { evento = null } }
    fijo?.let { e -> HojaFijo(e, ir) { fijo = null } }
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
