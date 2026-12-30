package com.edwardgmx.orbita.ui.pantallas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.datos.EnReloj
import com.edwardgmx.orbita.datos.Fijo
import com.edwardgmx.orbita.datos.HoraFija
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Fijos
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.AjusteTiempo
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.DialogoFecha
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Interruptor
import com.edwardgmx.orbita.ui.componentes.Opcion
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.ConLuz
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

data class Rato(val inicio: Int, val duracion: Int) {
    val fin: Int get() = inicio + duracion
}

/** Todo lo que se edita de un horario fijo. Guarda por separado las horas iguales y las de cada día, para poder ir y venir. */
data class BorradorFijo(
    val f: Fijo = Fijo(nombre = ""),
    val distintas: Boolean = false,
    val dias: Set<Int> = emptySet(),
    val comunes: List<Rato> = listOf(Rato(7 * 60, 90)),
    val porDia: Map<Int, List<Rato>> = emptyMap(),
) {
    fun ratos(dia: Int): List<Rato> = if (distintas) porDia[dia] ?: comunes else comunes

    fun horas(): List<HoraFija> = dias.sorted().flatMap { dia -> ratos(dia).map { HoraFija(dia = dia, inicio = it.inicio, duracion = it.duracion) } }
}

class HorarioVM : ViewModel() {
    private var original: BorradorFijo? = null
    var b by mutableStateOf(BorradorFijo())
        private set
    private var iconoAMano = false
    private var horasAMano = false
    private var relojAMano = false
    val hayCambios: Boolean get() = b != original

    fun abrir(f: Fijo?, horas: List<HoraFija>, usados: Set<Int>) {
        if (original != null) return
        if (f != null) {
            iconoAMano = true
            horasAMano = true
            relojAMano = true
            val porDia = horas.groupBy { it.dia }.mapValues { (_, l) -> l.map { Rato(it.inicio, it.duracion) } }
            b = BorradorFijo(f, !Fijos.iguales(horas), porDia.keys, porDia.toSortedMap().values.firstOrNull() ?: b.comunes, porDia)
        } else b = b.copy(f = b.f.copy(color = COLORES.firstOrNull { it !in usados } ?: COLORES.random()))
        original = b
    }

    fun cambiar(g: (Fijo) -> Fijo) {
        b = b.copy(f = g(b.f))
    }

    fun nombrar(t: String) = cambiar { it.copy(nombre = t, icono = if (iconoAMano) it.icono else sugerir(t, it.tipo)) }

    fun ponerIcono(i: String) {
        iconoAMano = true
        cambiar { it.copy(icono = i) }
    }

    fun ponerEnReloj(r: EnReloj) {
        relojAMano = true
        cambiar { it.copy(enReloj = r) }
    }

    /** Al elegir el tipo se proponen las horas y la forma más comunes, si todavía no se tocan. */
    fun ponerTipo(t: TipoFijo) {
        cambiar {
            it.copy(
                tipo = t, icono = if (iconoAMano) it.icono else sugerir(it.nombre, t),
                enReloj = if (relojAMano) it.enReloj else if (t == TipoFijo.TRABAJO) EnReloj.FONDO else EnReloj.BLOQUE,
            )
        }
        if (!horasAMano) b = when (t) {
            TipoFijo.CLASE -> b.copy(dias = emptySet(), comunes = listOf(Rato(7 * 60, 90)))
            TipoFijo.TRABAJO -> b.copy(dias = setOf(0, 1, 2, 3, 4), comunes = listOf(Rato(9 * 60, 9 * 60)))
            TipoFijo.OTRO -> b.copy(dias = emptySet(), comunes = listOf(Rato(16 * 60, 60)))
        }
    }

    fun alternarDia(dia: Int) {
        horasAMano = true
        b = b.copy(dias = if (dia in b.dias) b.dias - dia else b.dias + dia)
    }

    fun ponerRatos(dia: Int?, l: List<Rato>) {
        horasAMano = true
        b = if (dia == null) b.copy(comunes = l) else b.copy(porDia = b.porDia + (dia to l))
    }

    fun ponerDistintas(si: Boolean) {
        if (si == b.distintas) return
        horasAMano = true
        b = if (si) b.copy(distintas = true, porDia = (0..6).associateWith { b.comunes })
        else b.copy(distintas = false, comunes = b.ratos(b.dias.minOrNull() ?: 0))
    }

    private companion object {
        /** En el orden en que se reparten, para que las primeras materias se distingan bien. */
        val COLORES = listOf(1, 4, 0, 2, 3, 5, 6, 8, 10, 7, 9)

        /** Según el nombre, o el de su tipo. Los de dejar algo no van aquí: Redes es una materia. */
        fun sugerir(nombre: String, t: TipoFijo): String {
            val base = when (t) {
                TipoFijo.CLASE -> "graduacion"
                TipoFijo.TRABAJO -> "maletin"
                TipoFijo.OTRO -> "repetir"
            }
            return sugerencias(nombre, base).first().takeUnless { it.startsWith("sin_") } ?: base
        }
    }
}

/** Crear o cambiar una clase, el trabajo, u otra cosa que se repite cada semana. */
@Composable
fun PantallaHorario(ir: Ir, id: Long) {
    val d = LocalDatos.current
    val vm: HorarioVM = viewModel()
    remember(id) { vm.abrir(d.fijo(id), d.horasDe(id), d.fijos.map { it.color }.toSet()) }
    ConLuz(Orbita.colores.tono(vm.b.f.color), 0.4f) { Contenido(ir, vm) }
}

@Composable
private fun Contenido(ir: Ir, vm: HorarioVM) {
    val c = Orbita.colores
    val b = vm.b
    val f = b.f
    val hoy = LocalAhora.current.dia
    val ctx = LocalContext.current
    val accion = recordarAccion()
    val pedirAvisos = recordarPermisoAvisos { }
    val tono = c.tono(f.color)
    var dialogo by remember { mutableStateOf("") }
    var elegido by remember { mutableIntStateOf(-1) }
    val orden = (0..6).map { (Orbita.ajustes.inicioSemana + it) % 7 }

    fun salir() {
        if (vm.hayCambios) dialogo = "salir" else ir.atras()
    }
    BackHandler { salir() }

    fun guardar() {
        val listo = f.copy(nombre = f.nombre.trim(), lugar = f.lugar.trim())
        val horas = b.horas()
        accion(true) { repo.guardar(listo, horas) }
        ir.atras()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Encabezado(if (f.id == 0L) "Horario fijo" else "Editar horario", ::salir) {
            if (f.id != 0L) BotonIcono("basura", "Borrar horario", { dialogo = "borrar" }, color = c.gris)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Tarjeta(Modifier.fillMaxWidth().padding(top = 6.dp), radio = 24, relleno = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(52.dp).placa(Orbita.formas.r(17), tono, brillo = true).clickable(onClickLabel = "Elegir icono y color") { dialogo = "icono" }.semantics { contentDescription = "Icono y color" },
                        contentAlignment = Alignment.Center,
                    ) { Icono(f.icono, tam = 26.dp, color = c.sobreTono) }
                    Column(Modifier.weight(1f)) {
                        Campo(f.nombre, "Nombre", if (f.tipo == TipoFijo.TRABAJO) "Por ejemplo, Trabajo" else "Por ejemplo, Cálculo", Orbita.letras.titulo(20, c.tinta)) { vm.nombrar(it) }
                        Campo(f.lugar, "Lugar", "Salón o lugar, opcional", Orbita.letras.texto(14, FontWeight.Normal, c.media)) { t -> vm.cambiar { it.copy(lugar = t) } }
                    }
                }
            }
            Segmentos(listOf("Clase", "Trabajo", "Otro"), f.tipo.ordinal, { vm.ponerTipo(TipoFijo.entries[it]) }, Modifier.fillMaxWidth().padding(top = 10.dp))
            YaEstaEnElCalendario(f.nombre, hoy)

            Etiqueta("Sus horas, cada semana", Modifier.padding(top = 16.dp, bottom = 8.dp))
            Segmentos(listOf("Misma hora", "Distinta por día"), if (b.distintas) 1 else 0, { vm.ponerDistintas(it == 1) }, Modifier.fillMaxWidth())
            Tarjeta(Modifier.fillMaxWidth().padding(top = 10.dp), radio = 24, relleno = PaddingValues(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)) {
                if (!b.distintas) {
                    Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        orden.forEach { i ->
                            val si = i in b.dias
                            Box(
                                Modifier.weight(1f).height(46.dp).placa(Orbita.formas.r(15), if (si) tono else c.alta, brillo = si)
                                    .toggleable(value = si, role = Role.Checkbox) { vm.alternarDia(i) }.semantics { contentDescription = Fechas.nombreDia(i) },
                                contentAlignment = Alignment.Center,
                            ) { Texto(Fechas.LETRAS[i], tam = 15, peso = FontWeight.Bold, color = if (si) c.sobreTono else c.tinta) }
                        }
                    }
                    Ratos(b.comunes, tono) { vm.ponerRatos(null, it) }
                } else orden.forEach { i ->
                    val si = i in b.dias
                    val nombre = Fechas.nombreDia(i)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).clip(Orbita.formas.r(14)).clickable(enabled = si, onClickLabel = "Cambiar las horas") { elegido = if (elegido == i) -1 else i }.heightIn(min = 46.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Texto(nombre.take(3), Modifier.width(38.dp), tam = 15, peso = FontWeight.SemiBold)
                            Texto(
                                if (si) b.ratos(i).joinToString(" y ") { Fechas.rango(it.inicio, it.fin) } else "Libre",
                                Modifier.weight(1f), tam = 15, color = if (si) c.tinta else c.gris, lineas = 2,
                            )
                            if (si) Icono(if (elegido == i) "subir_uno" else "abajo", tam = 16.dp, color = c.gris)
                        }
                        Spacer(Modifier.width(8.dp))
                        Interruptor(si, { vm.alternarDia(i); elegido = if (si) -1 else i }, nombre)
                    }
                    AnimatedVisibility(si && elegido == i) { Column(Modifier.padding(bottom = 6.dp)) { Ratos(b.ratos(i), tono) { vm.ponerRatos(i, it) } } }
                }
            }

            Tarjeta(Modifier.fillMaxWidth().padding(top = 10.dp), radio = 24, relleno = PaddingValues(start = 14.dp, end = 10.dp, top = 2.dp, bottom = 2.dp)) {
                Fila("Termina", nota = f.hasta.let { if (it == null) "Nunca, se repite siempre" else null }, alTocar = { dialogo = if (f.hasta == null) "fecha" else "termina" }) {
                    if (f.hasta != null) Gris(Fechas.corta(f.hasta) + " " + java.time.LocalDate.ofEpochDay(f.hasta).year, tam = 15, lineas = 1)
                    else Icono("adelante", tam = 18.dp, color = c.gris)
                }
                FilaConInterruptor("Avisarme antes", f.aviso, { si ->
                    vm.cambiar { it.copy(aviso = si) }
                    if (si && !Notificaciones.permitidas(ctx)) pedirAvisos()
                }, nota = if (!f.aviso) null else if (f.avisoAntes == 0) "Justo a la hora" else "${Fechas.duracion(f.avisoAntes)} antes")
                if (f.aviso) FichasAntes(f.avisoAntes) { m -> vm.cambiar { it.copy(avisoAntes = m) } }
                FilaConInterruptor("En pausa", f.pausado, { si -> vm.cambiar { it.copy(pausado = si) } }, nota = "Para vacaciones. No sale ni avisa hasta que lo quites")
            }

            Etiqueta("En el reloj", Modifier.padding(top = 16.dp, bottom = 8.dp))
            Segmentos(listOf("Bloque", "De fondo", "No mostrar"), f.enReloj.ordinal, { vm.ponerEnReloj(EnReloj.entries[it]) }, Modifier.fillMaxWidth())
            Gris(
                when (f.enReloj) {
                    EnReloj.BLOQUE -> "Se ve como un bloque de color. Es lo mejor para clases."
                    EnReloj.FONDO -> "Se ve como una zona suave, con tus otras cosas encima."
                    EnReloj.NO -> "Solo se ve en Plan."
                },
                Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(20.dp))
        }
        if (b.dias.isEmpty()) Gris("Elige al menos un día.", Modifier.padding(horizontal = 24.dp).padding(top = 8.dp))
        BotonGrande("Guardar", ::guardar, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), activo = f.nombre.isNotBlank() && b.dias.isNotEmpty())
    }

    val cerrar = { dialogo = "" }
    when (dialogo) {
        "salir" -> Confirmar("¿Salir sin guardar?", "Se perderán los cambios de este horario.", "Salir", { ir.atras() }, cerrar)
        "borrar" -> Confirmar("¿Borrar ${f.nombre}?", "Se quita de todas las semanas. Si solo son vacaciones, mejor ponlo en pausa.", "Borrar", { accion(false) { repo.borrarFijo(f.id) }; ir.atras() }, cerrar)
        "icono" -> HojaIconos(f.icono, tono, c.sobreTono, vm::ponerIcono, cerrar, f.color) { i -> vm.cambiar { it.copy(color = i) } }
        "fecha" -> DialogoFecha(f.hasta ?: (hoy + 120), { x -> vm.cambiar { it.copy(hasta = x) } }, cerrar)
        "termina" -> Hoja(cerrar, "Termina") {
            Opcion("calendario", "Cambiar la fecha", { dialogo = "fecha" })
            Opcion("repetir", "Que no termine", { vm.cambiar { it.copy(hasta = null) }; cerrar() })
        }
    }
}

@Composable
private fun Campo(texto: String, nombre: String, ejemplo: String, estilo: TextStyle, alCambiar: (String) -> Unit) {
    BasicTextField(
        texto, { if (it.length <= 40) alCambiar(it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics { contentDescription = nombre },
        textStyle = estilo, singleLine = true, cursorBrush = SolidColor(Orbita.colores.acento),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        decorationBox = { campo ->
            Box {
                if (texto.isEmpty()) androidx.compose.material3.Text(ejemplo, style = estilo, color = Orbita.colores.gris.copy(alpha = 0.75f), maxLines = 1)
                campo()
            }
        },
    )
}

/** Uno o varios ratos del mismo día, con su hora de entrada y de salida. */
@Composable
private fun Ratos(l: List<Rato>, tono: Color, alCambiar: (List<Rato>) -> Unit) {
    var pregunta by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    fun cambiar(i: Int, r: Rato) = alCambiar(l.mapIndexed { k, x -> if (k == i) r else x })
    l.forEachIndexed { i, r ->
        if (l.size > 1) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Gris("Rato ${i + 1}", Modifier.weight(1f))
            BotonIcono("cerrar", "Quitar rato ${i + 1}", { alCambiar(l.filterIndexed { k, _ -> k != i }) }, icono = 16.dp, color = Orbita.colores.gris, grosor = 2.4f)
        }
        AjusteTiempo("Empieza", Fechas.hora(r.inicio), 15, { n -> cambiar(i, r.copy(inicio = Math.floorMod(r.inicio + n, MINUTOS_DIA))) }, { pregunta = i to true }, tono = tono)
        AjusteTiempo(
            "Termina", Fechas.hora(r.fin), 15, { n -> cambiar(i, r.copy(duracion = (r.duracion + n).coerceIn(15, MINUTOS_DIA - 15))) }, { pregunta = i to false },
            tono = tono, nota = if (r.fin > MINUTOS_DIA) "al día siguiente" else null,
        )
    }
    if (l.size < 4) BotonSuave("Agregar otro rato", {
        val ultimo = l.maxBy { it.fin }
        alCambiar(l + Rato((ultimo.fin + 60).coerceAtMost(MINUTOS_DIA - 60), 60))
    }, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), tam = 15)
    pregunta?.let { (i, entrada) ->
        val r = l.getOrNull(i) ?: return@let
        if (entrada) DialogoHora("¿A qué hora empieza?", r.inicio, { m -> cambiar(i, r.copy(inicio = m)) }, { pregunta = null })
        else DialogoHora("¿A qué hora termina?", r.fin % MINUTOS_DIA, { m -> cambiar(i, r.copy(duracion = Fijos.duracion(r.inicio, m))) }, { pregunta = null })
    }
}

/** Si el calendario del teléfono ya trae algo con ese nombre, saldría dos veces. */
@Composable
private fun YaEstaEnElCalendario(nombre: String, hoy: Long) {
    val eventos = recordarEventos(hoy, hoy + 7)
    val n = nombre.trim()
    if (n.length > 2 && eventos.any { it.titulo.trim().equals(n, ignoreCase = true) }) {
        Gris("Ya tienes «$n» en el calendario de tu teléfono. Si también lo guardas aquí, saldrá dos veces.", Modifier.padding(top = 8.dp, start = 4.dp))
    }
}
