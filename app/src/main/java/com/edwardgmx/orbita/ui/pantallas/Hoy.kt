package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.Seccion
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.DiaHabito
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Sueno
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonVista
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Opcion
import com.edwardgmx.orbita.ui.componentes.RelojVista
import com.edwardgmx.orbita.ui.componentes.TarjetaHabito
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.componentes.relojDeHoy
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa
import androidx.compose.ui.graphics.toArgb
import com.edwardgmx.orbita.dominio.Vidrio

/** Margen para que la barra de estado y la inferior no tapen el contenido. */
@Composable
fun margenPrincipal(lados: Int = 20): PaddingValues = PaddingValues(
    start = lados.dp, end = lados.dp,
    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 14.dp,
    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 100.dp,
)

@Composable
fun PantallaHoy(ir: Ir) {
    val app = LocalContext.current.orbita
    val d = LocalDatos.current
    val ahora = LocalAhora.current
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val accion = recordarAccion()
    val eventos = recordarEventos(ahora.dia, ahora.dia + 1)
    val elementos = remember(d, eventos, ahora.dia) { Dia.conManana(d, eventos, ahora.dia) }
    val hoy = remember(d, ahora.dia) { d.activos.map { Reglas.evaluar(d, it, ahora.dia) }.filter { it.toca || it.cumplido } }
    val (hechos, total) = remember(d, ahora.dia, aj.inicioSemana) { Estadisticas.conteoHoy(d, ahora.dia, aj.inicioSemana) }
    val faltan = remember(d, ahora, aj.inicioSemana) { Dia.restantes(d, ahora.dia, ahora.minuto, aj.inicioSemana) }
    var menu by remember { mutableStateOf<Habito?>(null) }
    var quitarTiempo by remember { mutableStateOf<Habito?>(null) }

    fun marcar(h: Habito) = accion(true) { if (!repo.tocar(h, ahora.dia)) quitarTiempo = h }

    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = margenPrincipal(),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ancho("encabezado") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Titulo("Hoy", 28)
                    Gris(Fechas.larga(ahora.dia))
                }
                BotonIcono("ajustes", "Personalizar", { ir.a("personalizar") }, fondo = c.superficie, forma = CircleShape)
            }
        }
        for (s in aj.secciones) {
            if (s in aj.ocultas) continue
            when (s) {
                Seccion.RELOJ -> ancho("reloj") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        RelojVista(
                            relojDeHoy(elementos, ahora.minuto, aj.reloj12, aj.sueno(ahora.dia, eventos), c.oscuro, faltan = faltan, unaLinea = !aj.lineasSeparadas), NivelReloj.MEDIO,
                            Modifier.widthIn(max = 300.dp).fillMaxWidth(0.84f).then(if (c.vidrio) Modifier else Modifier.clip(CircleShape)), alTocar = { ir.a("reloj") },
                        )
                        BotonVista(aj.reloj12, { doce -> app.ajustes.cambiar { it.copy(reloj12 = doce) } }, Modifier.align(Alignment.BottomEnd))
                    }
                }
                Seccion.HABITOS -> {
                    ancho("titulo") {
                        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
                            Titulo("Tus hábitos", 18, Modifier.weight(1f))
                            if (total > 0) Gris(if (hechos == total) "Todos listos" else "$hechos de $total listos")
                        }
                    }
                    if (hoy.isEmpty()) ancho("vacio") {
                        if (d.activos.isEmpty()) Vacio("orbita", "Empieza con un hábito", "Elige algo pequeño que quieras hacer cada día.", accion = "Crear hábito", alTocar = ir::nuevoHabito)
                        else Vacio("sol", "Hoy descansas", "Ninguno de tus hábitos toca este día.")
                    } else items(hoy, key = { it.habito.id }) { e ->
                        TarjetaHabito(e, { marcar(e.habito) }, { ir.habito(e.habito, e.varios) }, { menu = e.habito }, Modifier.animateItem())
                    }
                }
                Seccion.SIGUIENTE -> Dia.siguiente(elementos, ahora.minuto)?.let { sig ->
                    ancho("siguiente") { TarjetaSiguiente(sig, elementos, aj.sueno(ahora.dia, eventos), ahora.minuto, Modifier.clip(Orbita.formas.r(26)).clickable { ir.a("reloj") }) }
                }
                Seccion.TAREAS -> {
                    val pendientes = d.tareas.filter { !it.hecha && it.dia != null && it.dia <= ahora.dia }
                        .sortedWith(compareBy({ it.dia }, { it.hora ?: 9999 }, { it.orden }))
                    ancho("tareas") {
                        Column {
                            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Titulo("Tareas de hoy", 18, Modifier.weight(1f))
                                Box(Modifier.clip(Orbita.formas.r(12)).clickable { ir.principal("tareas") }.heightIn(min = 40.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                                    Texto("Ver todas", tam = 14, peso = FontWeight.SemiBold, color = c.acento)
                                }
                            }
                            if (pendientes.isEmpty()) Gris("Nada pendiente para hoy.", Modifier.padding(vertical = 8.dp), tam = 15)
                            pendientes.take(6).forEach { t ->
                                FilaTarea(t, ahora.dia, { accion(true) { repo.alternar(t) } }, { ir.tarea(t.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    menu?.let { h -> MenuHabito(h, ahora.dia, ir) { menu = null } }
    quitarTiempo?.let { h -> ConfirmarQuitarTiempo(h, ahora.dia) { quitarTiempo = null } }
}

/** Quitar una marca puede borrar una sesión del cronómetro, así que se pregunta antes. */
@Composable
fun ConfirmarQuitarTiempo(h: Habito, dia: Long, alCerrar: () -> Unit) {
    val accion = recordarAccion()
    Confirmar(
        "¿Quitar el último tiempo?", "Se borrará la última sesión que registraste ese día en ${h.nombre}.", "Quitar",
        { accion(true) { repo.tocar(h, dia, borrarTiempo = true) } }, alCerrar,
    )
}

private fun LazyGridScope.ancho(clave: String, contenido: @Composable () -> Unit) =
    item(key = clave, span = { GridItemSpan(maxLineSpan) }) { contenido() }

/** Lo que sigue, con cuánto falta, cuánto dura y el rato libre que queda después. */
@Composable
fun TarjetaSiguiente(e: Elemento, todos: List<Elemento>, sueno: Sueno, ahora: Int, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    val vivo = Color(ColoresReloj.OSCURO.bloque(e))
    // Con vidrio la tarjeta solo se tiñe del color de lo que sigue.
    val fondo = if (c.vidrio) if (c.oscuro) Color(Vidrio.tinte(vivo.toArgb(), true)) else vivo.copy(alpha = 0.5f) else vivo
    val tinta = if (c.vidrio) c.tinta else Color(0xFF0B1720)
    val libre = Dia.libreDespues(todos, e, sueno)
    Column(modifier.fillMaxWidth().placa(Orbita.formas.r(26), fondo, sombra = true).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Titulo(e.titulo, 22, Modifier.weight(1f), color = tinta, lineas = 1)
            Texto(Frases.horario(e), tam = 14, peso = FontWeight.SemiBold, color = tinta, lineas = 1)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val enCurso = e.inicio <= ahora && e.fin > ahora
            Dato(if (enCurso) "Queda" else if (e.inicio > ahora) "Falta" else "Terminó hace", Fechas.duracion(if (enCurso) e.fin - ahora else if (e.inicio > ahora) e.inicio - ahora else ahora - e.fin), tinta, Modifier.weight(1f))
            Dato("Dura", if (e.duracion > 0) Fechas.duracion(e.duracion) else "Un momento", tinta, Modifier.weight(1f))
            Dato("Libre después", if (libre == null) "El resto" else if (libre <= 0) "Nada" else Fechas.duracion(libre), tinta, Modifier.weight(1.15f))
        }
    }
}

@Composable
private fun Dato(nombre: String, valor: String, color: Color, modifier: Modifier) = Column(modifier) {
    Texto(nombre, tam = 13, peso = FontWeight.Medium, color = color, lineas = 1)
    Texto(valor, tam = 16, peso = FontWeight.Bold, color = color, lineas = 1)
}

@Composable
fun FilaTarea(t: Tarea, hoy: Long, alMarcar: () -> Unit, alAbrir: () -> Unit, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    Row(modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).toggleable(value = t.hecha, role = Role.Checkbox) { alMarcar() }
                .semantics { contentDescription = if (t.hecha) "Reabrir ${t.titulo}" else "Completar ${t.titulo}" },
            contentAlignment = Alignment.Center,
        ) {
            if (t.hecha) Box(Modifier.size(24.dp).placa(CircleShape, c.acento), contentAlignment = Alignment.Center) {
                Icono("marca", tam = 15.dp, color = c.sobreAcento, grosor = 3f)
            } else Box(Modifier.size(24.dp).border(2.dp, c.gris, CircleShape))
        }
        Row(
            Modifier.weight(1f).clip(Orbita.formas.r(12)).clickable(onClick = alAbrir).heightIn(min = 50.dp).padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Texto(t.titulo, Modifier.weight(1f), peso = if (t.hecha) FontWeight.Normal else FontWeight.Medium, color = if (t.hecha) c.gris else c.tinta, lineas = 2, tachado = t.hecha)
            val cuando = cuandoTarea(t, hoy)
            if (cuando.isNotEmpty() && !t.hecha) {
                val urge = t.dia != null && t.dia <= hoy
                Texto(cuando, tam = 13, peso = FontWeight.SemiBold, color = if (urge) c.peligro else c.gris, lineas = 1)
            }
        }
    }
}

fun cuandoTarea(t: Tarea, hoy: Long): String {
    val dia = t.dia?.let { Fechas.relativa(it, hoy) } ?: return ""
    return if (t.hora != null) "$dia, ${Fechas.hora(t.hora)}" else dia
}

/** Menú al mantener presionado un hábito. */
@Composable
fun MenuHabito(h: Habito, dia: Long, ir: Ir, conHistorial: Boolean = true, alCerrar: () -> Unit) {
    val d = LocalDatos.current
    val accion = recordarAccion()
    val e: DiaHabito = Reglas.evaluar(d, h, dia)
    var borrar by remember { mutableStateOf(false) }
    if (borrar) {
        Confirmar(
            "¿Borrar ${h.nombre}?", "Se borra todo su historial y no se puede recuperar. Si solo quieres dejar de verlo, archívalo.", "Borrar",
            { accion(false) { borrarHabito(h.id) } }, alCerrar,
        )
        return
    }
    Hoja(alCerrar, h.nombre) {
        fun y(f: () -> Unit): () -> Unit = { alCerrar(); f() }
        if (conHistorial) Opcion("barras", "Ver historial", y { ir.detalle(h.id) })
        if (h.tipo == TipoHabito.MEDIBLE) Opcion("mas", "Registrar otra cantidad", y { ir.a("cantidad/${h.id}") })
        if (h.tipo != TipoHabito.DEJAR) Opcion("cronometro", "Registrar tiempo", y { ir.tiempo(h.id) })
        if (e.valor > 0) Opcion("deshacer", "Deshacer lo último", y { accion(true) { repo.deshacer(h, dia) } })
        if (!e.cumplido) Opcion(
            "omitir", if (e.omitido) "Volver a contar hoy" else "Omitir por hoy", y { accion(false) { repo.omitir(h, dia, Registro.SIN_TRAMO, !e.omitido) } },
            if (e.omitido) null else "No rompe tu racha",
        )
        Opcion("editar", "Editar", y { ir.editar(h, d.horariosDe(h.id)) })
        Opcion("archivar", "Archivar", y { accion(false) { repo.archivar(h.id, true) } }, "Deja de verse, pero guarda su historial")
        Opcion("basura", "Borrar", { borrar = true }, peligro = true)
    }
}
