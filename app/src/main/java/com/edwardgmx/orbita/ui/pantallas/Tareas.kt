package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.datos.ListaTareas
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.reloj.Centro
import com.edwardgmx.orbita.reloj.EstadoReloj
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.DialogoFecha
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.DialogoNumero
import com.edwardgmx.orbita.ui.componentes.DialogoTexto
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Ficha
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Opcion
import com.edwardgmx.orbita.ui.componentes.RelojVista
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.componentes.coloresCampo
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PantallaTareas(ir: Ir) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val c = Orbita.colores
    val accion = recordarAccion()
    var elegida by rememberSaveable { mutableLongStateOf(d.listas.firstOrNull()?.id ?: 0) }
    val lista = d.listas.firstOrNull { it.id == elegida } ?: d.listas.firstOrNull()
    val tareas = d.tareas.filter { it.listaId == lista?.id }
    val pendientes = tareas.filter { !it.hecha }.sortedWith(compareBy({ it.dia ?: Long.MAX_VALUE }, { it.hora ?: 9999 }, { it.orden }))
    val hechas = tareas.filter { it.hecha }.sortedByDescending { it.hechaEn }
    var texto by rememberSaveable { mutableStateOf("") }
    var nueva by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<ListaTareas?>(null) }
    var limpiar by remember { mutableStateOf(false) }

    fun agregar() {
        val t = texto.trim()
        if (t.isEmpty() || lista == null) return
        texto = ""
        accion(true) { repo.guardar(Tarea(titulo = t, listaId = lista.id)) }
    }

    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = margenPrincipal()) {
        item { CabezaPlan("Tareas", 1, ir) }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                d.listas.forEach { l ->
                    val si = l.id == lista?.id
                    val forma = RoundedCornerShape(22.dp)
                    Box(
                        Modifier.heightIn(min = 44.dp).placa(forma, if (si) c.acento else Color.Transparent)
                            .then(if (si) Modifier else Modifier.border(1.5.dp, c.borde, forma))
                            .combinedClickable(onLongClick = { menu = l }, onLongClickLabel = "Opciones de ${l.nombre}") { elegida = l.id }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Texto(l.nombre, tam = 14, peso = FontWeight.SemiBold, color = if (si) c.sobreAcento else c.media, lineas = 1) }
                }
                BotonIcono("mas", "Nueva lista", { nueva = true }, Modifier.border(1.5.dp, c.borde, CircleShape), color = c.acento, icono = 18.dp, forma = CircleShape)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp).placa(Orbita.formas.r(18), c.superficie).heightIn(min = 56.dp).padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    texto, { if (it.length <= 120) texto = it }, Modifier.weight(1f), singleLine = true,
                    textStyle = Orbita.letras.texto(16, FontWeight.Medium, c.tinta), cursorBrush = SolidColor(c.acento),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { agregar() }),
                    decorationBox = { campo ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (texto.isEmpty()) Gris("Agregar una tarea", tam = 16)
                            campo()
                        }
                    },
                )
                BotonIcono("mas", "Agregar tarea", ::agregar, fondo = c.alta, color = c.acento, icono = 20.dp, grosor = 2.4f)
            }
        }
        if (pendientes.isNotEmpty()) item { Titulo("Pendientes, ${pendientes.size}", 18, Modifier.padding(top = 20.dp, bottom = 2.dp)) }
        items(pendientes, key = { it.id }) { t ->
            FilaTarea(t, hoy, { accion(true) { repo.alternar(t) } }, { ir.tarea(t.id) }, Modifier.animateItem())
        }
        if (tareas.isEmpty()) item { Vacio("tarea", "Sin tareas", "Escribe la primera arriba. Tócala después si quieres ponerle fecha u hora.") }
        if (hechas.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Titulo("Completadas, ${hechas.size}", 18, Modifier.weight(1f), color = c.gris)
                    Box(Modifier.clip(Orbita.formas.r(12)).clickable { limpiar = true }.heightIn(min = 40.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Texto("Limpiar", tam = 14, peso = FontWeight.SemiBold, color = c.peligro)
                    }
                }
            }
            items(hechas.take(50), key = { it.id }) { t ->
                FilaTarea(t, hoy, { accion(true) { repo.alternar(t) } }, { ir.tarea(t.id) }, Modifier.animateItem())
            }
        }
    }

    if (nueva) DialogoTexto("Nueva lista", "", "Por ejemplo, Trabajo", "Crear", { n -> accion(false) { elegida = repo.guardar(ListaTareas(nombre = n, orden = d.listas.size)) } }, { nueva = false }, maximo = 24)
    if (limpiar && lista != null) Confirmar("¿Quitar las completadas?", "Se borran las tareas ya hechas de ${lista.nombre}.", "Quitar", { accion(false) { repo.limpiarHechas(lista.id) } }, { limpiar = false })
    menu?.let { l -> MenuLista(l, d.listas.size > 1) { menu = null } }
}

@Composable
private fun MenuLista(l: ListaTareas, sePuedeBorrar: Boolean, alCerrar: () -> Unit) {
    val accion = recordarAccion()
    var paso by remember { mutableStateOf("menu") }
    when (paso) {
        "nombre" -> DialogoTexto("Cambiar nombre", l.nombre, "Nombre de la lista", "Guardar", { n -> accion(false) { repo.guardar(l.copy(nombre = n)) } }, alCerrar, maximo = 24)
        "borrar" -> Confirmar("¿Borrar ${l.nombre}?", "También se borran sus tareas.", "Borrar", { accion(false) { repo.borrarLista(l.id) } }, alCerrar)
        else -> Hoja(alCerrar, l.nombre) {
            Opcion("editar", "Cambiar nombre", { paso = "nombre" })
            if (sePuedeBorrar) Opcion("basura", "Borrar lista", { paso = "borrar" }, peligro = true)
        }
    }
}

private val DURACIONES = listOf(0, 15, 30, 45, 60, 90)

@Composable
fun PantallaTarea(ir: Ir, id: Long, diaInicial: Long?, horaInicial: Int?) {
    val d = LocalDatos.current
    val ahora = LocalAhora.current
    val c = Orbita.colores
    val aj = Orbita.ajustes
    val accion = recordarAccion()
    val ctx = LocalContext.current
    val pedirAvisos = recordarPermisoAvisos { }
    val original = remember(id) { d.tareas.firstOrNull { it.id == id } }
    var titulo by rememberSaveable { mutableStateOf(original?.titulo.orEmpty()) }
    var nota by rememberSaveable { mutableStateOf(original?.nota.orEmpty()) }
    var dia by rememberSaveable { mutableStateOf(if (original != null) original.dia else diaInicial) }
    var hora by rememberSaveable { mutableStateOf(if (original != null) original.hora else horaInicial) }
    var duracion by rememberSaveable { mutableStateOf(original?.duracion ?: 0) }
    var aviso by rememberSaveable { mutableStateOf(original?.aviso ?: false) }
    var antes by rememberSaveable { mutableStateOf(original?.avisoAntes ?: 0) }
    var listaId by rememberSaveable { mutableStateOf(original?.listaId ?: d.listas.firstOrNull()?.id ?: 1L) }
    var eligeFecha by remember { mutableStateOf(false) }
    var eligeHora by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }

    fun ponerHora(h: Int?) {
        hora = h
        if (h != null && dia == null) dia = ahora.dia
        if (h == null) aviso = false
    }

    fun guardar() {
        val base = original ?: Tarea(titulo = "", listaId = listaId)
        val t = base.copy(titulo = titulo.trim(), nota = nota.trim(), dia = dia, hora = hora, duracion = if (hora == null) 0 else duracion, aviso = aviso && hora != null, avisoAntes = antes, listaId = listaId)
        accion(false) { repo.guardar(t) }
        ir.atras()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Encabezado(if (original == null) "Nueva tarea" else "Tarea", ir::atras) {
            if (original != null) BotonIcono("basura", "Borrar tarea", { borrar = true }, color = c.gris)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            OutlinedTextField(
                titulo, { if (it.length <= 120) titulo = it }, Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Gris("Qué hay que hacer", tam = 17) }, shape = Orbita.formas.r(18), colors = coloresCampo(),
                textStyle = Orbita.letras.texto(17, FontWeight.SemiBold), maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val otro = dia?.let { it != ahora.dia && it != ahora.dia + 1 } == true
                Chip("Hoy", dia == ahora.dia) { dia = ahora.dia }
                Chip("Mañana", dia == ahora.dia + 1) { dia = ahora.dia + 1 }
                Chip(if (otro) Fechas.relativa(dia!!, ahora.dia) else "Otro día", otro) { eligeFecha = true }
                Chip("Sin fecha", dia == null) { dia = null; ponerHora(null) }
            }
            FilaConInterruptor(
                "Ponerle hora", hora != null, { si -> ponerHora(if (si) ((ahora.minuto / 30 + 1) * 30).coerceAtMost(1410) else null) }, Modifier.padding(top = 8.dp),
                nota = if (hora == null) "Solo aparece en tu lista" else if (duracion > 0) "Ocupa un bloque en el reloj" else "Se ve como un cuadrito en el reloj",
            )
            hora?.let { h ->
                val muestra = Elemento("nueva", Origen.TAREA, if (duracion > 0) Forma.BLOQUE else Forma.PUNTO, titulo, h, h + duracion, icono = "tarea")
                val diaVisto = dia ?: ahora.dia
                val eventos = recordarEventos(diaVisto, diaVisto)
                val otros = remember(d, eventos, diaVisto, id) { Dia.elementos(d, eventos, diaVisto).filter { it.clave != "t$id" } }
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                    RelojVista(
                        EstadoReloj(
                            ahora = null, elementos = otros + muestra, sueno = aj.sueno(diaVisto, eventos), destacados = setOf("nueva"),
                            centro = Centro(Fechas.horaSola(h), if (duracion > 0) "${Fechas.sufijo(h)} ${Fechas.duracion(duracion)}".trim() else Fechas.sufijo(h), titulo.ifBlank { "Tu tarea" }),
                        ),
                        NivelReloj.MEDIO, Modifier.size(236.dp),
                    )
                }
                SelectorHora("Hora", h, { ponerHora(it) }, { eligeHora = true })
                Etiqueta("Duración, opcional", Modifier.padding(top = 14.dp, bottom = 8.dp))
                RejillaDuracion(duracion, c.tinta, c.fondo) { duracion = it }
                FilaConInterruptor("Recordarme", aviso, { aviso = it; if (it && !Notificaciones.permitidas(ctx)) pedirAvisos() }, Modifier.padding(top = 10.dp))
                if (aviso) FichasAntes(antes) { antes = it }
            }
            if (d.listas.size > 1) {
                Etiqueta("Lista", Modifier.padding(top = 16.dp, bottom = 8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    d.listas.forEach { l -> Chip(l.nombre, l.id == listaId) { listaId = l.id } }
                }
            }
            OutlinedTextField(
                nota, { if (it.length <= 500) nota = it }, Modifier.fillMaxWidth().padding(top = 16.dp),
                placeholder = { Gris("Nota, opcional", tam = 16) }, shape = Orbita.formas.r(18), colors = coloresCampo(),
                textStyle = Orbita.letras.texto(16), minLines = 2, maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Spacer(Modifier.height(20.dp))
        }
        BotonGrande("Guardar tarea", ::guardar, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), activo = titulo.isNotBlank())
    }

    if (eligeFecha) DialogoFecha(dia ?: ahora.dia, { dia = it }, { eligeFecha = false })
    if (eligeHora) DialogoHora("Hora de la tarea", hora ?: 720, { ponerHora(it) }, { eligeHora = false })
    if (borrar && original != null) Confirmar("¿Borrar esta tarea?", "No se puede deshacer.", "Borrar", { accion(false) { repo.borrar(original) }; ir.atras() }, { borrar = false })
}

@Composable
private fun Chip(texto: String, si: Boolean, alTocar: () -> Unit) =
    Ficha(texto, si, alTocar, color = Orbita.colores.tinta, sobre = Orbita.colores.fondo)

/** Hora grande con pasos de 15 minutos. Al tocarla se elige la hora exacta. */
@Composable
fun SelectorHora(nombre: String, minuto: Int, alCambiar: (Int) -> Unit, alTocarHora: () -> Unit, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).clip(Orbita.formas.r(14)).clickable(onClickLabel = "Elegir hora", onClick = alTocarHora).padding(vertical = 2.dp)) {
            Gris(nombre)
            Titulo(Fechas.hora(minuto), 28, lineas = 1)
        }
        PasoHora("−15", "Quince minutos antes") { alCambiar(((minuto - 1).floorDiv(15) * 15).coerceAtLeast(0)) }
        PasoHora("+15", "Quince minutos después") { alCambiar(((minuto / 15 + 1) * 15).coerceAtMost(1425)) }
    }
}

@Composable
fun PasoHora(texto: String, descripcion: String, modifier: Modifier = Modifier, alTocar: () -> Unit) = Box(
    modifier.size(58.dp, 48.dp).placa(Orbita.formas.r(16), Orbita.colores.alta).clickable(onClickLabel = descripcion, onClick = alTocar),
    contentAlignment = Alignment.Center,
) { Texto(texto, peso = FontWeight.SemiBold) }

private fun textoDuracion(m: Int): String = when {
    m == 0 -> "Sin"
    m == -1 -> "Otra"
    m > 60 && m % 30 == 0 -> "${m / 60.0} h".replace(".0", "")
    m > 60 -> Fechas.duracionCorta(m)
    else -> Fechas.duracion(m)
}

@Composable
fun RejillaDuracion(elegida: Int, color: Color, sobre: Color, alElegir: (Int) -> Unit) {
    var otra by remember { mutableStateOf(false) }
    val opciones = if (elegida in DURACIONES) DURACIONES else DURACIONES.dropLast(1) + elegida
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (opciones + -1).chunked(4).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fila.forEach { m ->
                    Ficha(
                        textoDuracion(m), m == elegida,
                        { if (m == -1) otra = true else alElegir(m) }, Modifier.weight(1f), color = color, sobre = sobre,
                    )
                }
                repeat(4 - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    if (otra) DialogoNumero("Otra duración", null, "min", "Usar", { alElegir(it.toInt().coerceIn(1, 720)) }, { otra = false }, nota = "Hasta 12 horas")
}

@Composable
fun FichasAntes(elegida: Int, alElegir: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 5, 10, 15, 30, 60).forEach { m -> Ficha(if (m == 0) "A la hora" else "${Fechas.duracion(m)} antes", m == elegida, { alElegir(m) }) }
    }
}
