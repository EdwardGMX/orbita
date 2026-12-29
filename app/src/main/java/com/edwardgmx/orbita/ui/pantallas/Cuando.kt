package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.reloj.Centro
import com.edwardgmx.orbita.reloj.EstadoReloj
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.Ajustador
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Ficha
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.RelojVista
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Ventana
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import kotlin.math.abs

/** Cómo quedaría el hábito en el reloj, con lo demás del día en tenue. */
@Composable
private fun VistaPrevia(h: Habito, horarios: List<Horario>, centro: Centro, modifier: Modifier = Modifier) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val eventos = recordarEventos(hoy, hoy)
    val aj = Orbita.ajustes
    val otros = remember(d, eventos, h.id) { Dia.elementos(d, eventos, hoy).filter { it.origen != Origen.HABITO || it.refId != h.id } }
    val base = Reglas.horariosBase(h, Reglas.delDia(horarios, hoy))
    val mios = when {
        h.modo == ModoHorario.PARTE -> listOf(Elemento("mio", Origen.HABITO, Forma.FRANJA, h.nombre, h.parteInicio, h.parteFin, h.color, true, h.icono))
        else -> base.mapIndexed { i, (a, dur) -> Elemento("mio$i", Origen.HABITO, if (dur > 0) Forma.BLOQUE else Forma.PUNTO, h.nombre, a, a + dur, h.color, true, h.icono) }
    }
    RelojVista(
        EstadoReloj(
            ahora = null, elementos = otros + mios, centro = centro, sueno = aj.sueno(hoy, eventos),
            destacados = if (mios.isEmpty()) setOf("ninguno") else mios.map { it.clave }.toSet(),
            numeros = if (mios.size > 1 && h.modo == ModoHorario.EXACTA) mios.mapIndexed { i, e -> e.clave to "${i + 1}" }.toMap() else emptyMap(),
        ),
        NivelReloj.MEDIO, modifier,
    )
}

@Composable
fun PantallaCuando(ir: Ir, vm: EditorVM) {
    val c = Orbita.colores
    val h = vm.borrador.h
    val horarios = vm.borrador.horarios
    val tono = c.tono(h.color)
    val ctx = LocalContext.current
    val pedirAvisos = recordarPermisoAvisos { }
    var hora by remember { mutableStateOf("") }
    val porDia = vm.porDia
    val varios = porDia || h.modo == ModoHorario.CADA || h.modo == ModoHorario.EXACTA && horarios.size > 1
    val hoy = LocalAhora.current.dia
    val uno = horarios.firstOrNull() ?: Horario(inicio = 7 * 60, duracion = 30)
    val nombre = h.nombre.ifBlank { "Tu hábito" }

    fun poner(inicio: Int = uno.inicio, duracion: Int = uno.duracion) = vm.ponerHorarios(listOf(uno.copy(inicio = inicio, duracion = duracion)))

    fun elegir(i: Int) {
        val modo = listOf(ModoHorario.LIBRE, ModoHorario.PARTE, ModoHorario.EXACTA)[i]
        if (modo == ModoHorario.EXACTA && horarios.isEmpty()) poner()
        vm.cambiar { it.copy(modo = modo) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Cuándo", ir::atras)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            VistaPrevia(
                h, horarios,
                when {
                    porDia -> Reglas.delDia(horarios, hoy).let { l ->
                        Centro(l.firstOrNull()?.let { Fechas.horaSola(it.inicio) } ?: "Descanso", l.firstOrNull()?.let { "Hoy, ${Fechas.nombreDia(Fechas.diaSemana(hoy))}" } ?: "Hoy no toca", nombre, tonoPintor(h))
                    }
                    varios -> Centro(Reglas.horariosBase(h, horarios).size.let { "$it veces" }, "al día", nombre, tonoPintor(h))
                    h.modo == ModoHorario.LIBRE -> Centro("Libre", "Sin horario", nombre, tonoPintor(h))
                    h.modo == ModoHorario.PARTE -> Centro(Frases.parteCorta(h.parteInicio, h.parteFin), "Sin hora fija", nombre, tonoPintor(h))
                    else -> Centro(Fechas.horaSola(uno.inicio), listOf(Fechas.sufijo(uno.inicio), if (uno.duracion > 0) Fechas.duracion(uno.duracion) else "").filter { it.isNotEmpty() }.joinToString(", "), nombre, tonoPintor(h))
                },
                Modifier.size(256.dp),
            )
            Gris(
                when {
                    h.modo == ModoHorario.LIBRE -> "Aparece en Hoy, pero no en el reloj"
                    !h.enReloj -> "Solo aparece en Hoy"
                    porDia -> "Se ve a la hora que toca cada día"
                    varios -> "Se ve varias veces en el reloj"
                    h.modo == ModoHorario.PARTE -> "Se ve como una franja delgada en la orilla"
                    uno.duracion > 0 -> "Se ve como un bloque de ${Fechas.duracion(uno.duracion)}"
                    else -> "Se ve como un punto a esa hora"
                },
                Modifier.padding(top = 4.dp),
            )
            Segmentos(listOf("Libre", "Parte del día", "Hora exacta"), if (h.modo == ModoHorario.LIBRE) 0 else if (h.modo == ModoHorario.PARTE) 1 else 2, ::elegir, Modifier.fillMaxWidth().padding(top = 12.dp))

            when {
                h.modo == ModoHorario.LIBRE -> Tarjeta(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Texto("Lo marcas cuando quieras. Es lo mejor para hábitos que no dependen de la hora.")
                }
                h.modo == ModoHorario.PARTE -> PartesDelDia(h, vm) { hora = it }
                varios -> Tarjeta(Modifier.fillMaxWidth().padding(top = 14.dp), alTocar = { ir.a(if (porDia) "pordia" else "horarios") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Texto(Frases.cuando(h, horarios), Modifier.weight(1f), peso = FontWeight.SemiBold)
                        Icono("adelante", tam = 20.dp, color = c.gris)
                    }
                }
                else -> Column(Modifier.fillMaxWidth()) {
                    SelectorHora("Empieza", uno.inicio, { poner(inicio = it) }, { hora = "inicio" })
                    Etiqueta("Duración", Modifier.padding(top = 12.dp, bottom = 8.dp))
                    RejillaDuracion(uno.duracion, tono, c.sobreTono) { poner(duracion = it) }
                    BotonSuave("Agregar otro horario", {
                        val otro = (uno.inicio + uno.duracion + 180).coerceAtMost(1410)
                        vm.ponerHorarios(listOf(uno, Horario(inicio = otro, duracion = uno.duracion)))
                        vm.cambiar { it.copy(regla = reglaInicial(it, 2), reglaN = 1) }
                        ir.a("horarios")
                    }, Modifier.fillMaxWidth().padding(top = 12.dp))
                }
            }

            if (h.modo == ModoHorario.EXACTA) FilaConInterruptor(
                "Horas distintas cada día", porDia, { si -> vm.separarDias(si); if (si) ir.a("pordia") }, Modifier.padding(top = 10.dp),
                nota = if (porDia) null else "Por ejemplo, el lunes a las 10 y el martes a las 7",
            )
            // Con horas distintas, los días se eligen en esa misma pantalla.
            if (!porDia) DiasDeLaSemana(h, vm)

            if (h.modo != ModoHorario.LIBRE) FilaConInterruptor("Mostrar en el reloj", h.enReloj, { si -> vm.cambiar { it.copy(enReloj = si) } }, Modifier.padding(top = 6.dp))
            FilaConInterruptor(
                "Recordatorio", h.aviso,
                { si ->
                    vm.cambiar { it.copy(aviso = si) }
                    if (si && !Notificaciones.permitidas(ctx)) pedirAvisos()
                },
                nota = if (!h.aviso) null else when (h.modo) {
                    ModoHorario.PARTE -> "Al empezar esa parte del día"
                    ModoHorario.LIBRE -> "Solo si todavía no lo cumples"
                    else -> if (varios) "En cada horario que falte" else null
                },
            )
            if (h.aviso) when (h.modo) {
                ModoHorario.LIBRE -> Fila("Avisarme a las", alTocar = { hora = "aviso" }) { Texto(Fechas.hora(h.avisoHora), peso = FontWeight.SemiBold, color = c.acento) }
                ModoHorario.EXACTA, ModoHorario.CADA -> FichasAntes(h.avisoAntes) { m -> vm.cambiar { it.copy(avisoAntes = m) } }
                ModoHorario.PARTE -> Unit
            }
            Spacer(Modifier.height(20.dp))
        }
        BotonGrande("Listo", ir::atras, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }
    val cerrar = { hora = "" }
    when (hora) {
        "inicio" -> DialogoHora("¿A qué hora empieza?", uno.inicio, { poner(inicio = it) }, cerrar)
        "aviso" -> DialogoHora("¿A qué hora te aviso?", h.avisoHora, { m -> vm.cambiar { it.copy(avisoHora = m) } }, cerrar)
        "desde" -> DialogoHora("Desde", h.parteInicio, { m -> vm.cambiar { it.copy(parteInicio = m, parteFin = maxOf(it.parteFin, m + 30).coerceAtMost(1439)) } }, cerrar)
        "hasta" -> DialogoHora("Hasta", h.parteFin, { m -> vm.cambiar { it.copy(parteFin = m, parteInicio = minOf(it.parteInicio, m - 30).coerceAtLeast(0)) } }, cerrar)
    }
}

@Composable
private fun tonoPintor(h: Habito): Int = Paleta.visible(h.color, Orbita.colores.oscuro)

@Composable
private fun PartesDelDia(h: Habito, vm: EditorVM, alPedirHora: (String) -> Unit) {
    val c = Orbita.colores
    val otra = Frases.PARTES.none { it.inicio == h.parteInicio && it.fin == h.parteFin }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val opciones = Frases.PARTES.map { Triple(it.nombre, Fechas.rango(it.inicio, it.fin), it) } + Triple("Otro rango", if (otra) Fechas.rango(h.parteInicio, h.parteFin) else "Elige las horas", null)
        opciones.chunked(2).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fila.forEach { (nombre, horas, parte) ->
                    val si = if (parte == null) otra else parte.inicio == h.parteInicio && parte.fin == h.parteFin
                    Tarjeta(
                        Modifier.weight(1f).heightIn(min = 82.dp), color = if (si) c.tono(h.color) else c.superficie, tinta = if (si) c.sobreTono else c.media,
                        alTocar = {
                            if (parte != null) vm.cambiar { it.copy(parteInicio = parte.inicio, parteFin = parte.fin) }
                            else if (!otra) vm.cambiar { it.copy(parteInicio = 9 * 60, parteFin = 14 * 60) }
                        },
                    ) {
                        Titulo(nombre, 20, lineas = 1)
                        Texto(horas, tam = 14, peso = FontWeight.Medium, lineas = 2)
                    }
                }
            }
        }
        if (otra) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Fila("Desde", Modifier.weight(1f), alTocar = { alPedirHora("desde") }) { Texto(Fechas.hora(h.parteInicio), peso = FontWeight.SemiBold, color = c.acento) }
            Fila("Hasta", Modifier.weight(1f), alTocar = { alPedirHora("hasta") }) { Texto(Fechas.hora(h.parteFin), peso = FontWeight.SemiBold, color = c.acento) }
        }
    }
}

@Composable
private fun DiasDeLaSemana(h: Habito, vm: EditorVM) {
    val c = Orbita.colores
    val fijos = h.frecuencia == Frecuencia.DIAS
    val inicio = Orbita.ajustes.inicioSemana
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Texto("Días", Modifier.weight(1f), peso = FontWeight.SemiBold)
            Segmentos(listOf("Fijos", "Veces por semana"), if (fijos) 0 else 1, { i -> vm.cambiar { it.copy(frecuencia = Frecuencia.entries[i]) } }, llenar = false, fuerte = false)
        }
        if (fijos) Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            for (k in 0..6) {
                val i = (inicio + k) % 7
                val si = (h.dias shr i) and 1 == 1
                Box(
                    Modifier.weight(1f).height(48.dp).toggleable(value = si, role = Role.Checkbox) {
                        vm.cambiar { x -> x.copy(dias = (x.dias xor (1 shl i)).let { n -> if (n == 0) x.dias else n }) }
                    }.semantics { contentDescription = Fechas.nombreDia(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(if (si) c.tono(h.color) else c.superficie), contentAlignment = Alignment.Center) {
                        Texto(Fechas.LETRAS[i], tam = 14, peso = FontWeight.SemiBold, color = if (si) c.sobreTono else c.gris)
                    }
                }
            }
        } else Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Gris("Los días de descanso no rompen tu racha", Modifier.weight(1f))
            Ajustador(
                "${h.vecesSemana}", { vm.cambiar { it.copy(vecesSemana = (it.vecesSemana - 1).coerceAtLeast(1)) } },
                { vm.cambiar { it.copy(vecesSemana = (it.vecesSemana + 1).coerceAtMost(7)) } }, ancho = 40.dp, descripcion = "veces por semana",
            )
        }
    }
}

/** Con cantidades conviene contar la meta total; con marcas, dejar uno de margen. */
private fun reglaInicial(h: Habito, n: Int): ReglaDia = when {
    h.tipo == TipoHabito.MEDIBLE && h.meta > 0 -> ReglaDia.META
    n >= 3 -> ReglaDia.AL_MENOS
    else -> ReglaDia.TODOS
}

@Composable
fun PantallaHorarios(ir: Ir, vm: EditorVM) {
    val c = Orbita.colores
    val h = vm.borrador.h
    val horarios = vm.borrador.horarios
    val tono = c.tono(h.color)
    val cada = h.modo == ModoHorario.CADA
    val base = Reglas.horariosBase(h, horarios)
    val n = base.size
    var hora by remember { mutableStateOf("") }
    var editando by remember { mutableIntStateOf(-1) }
    var duracion by remember { mutableIntStateOf(-1) }

    fun cambiar(i: Int, f: (Horario) -> Horario) = vm.ponerHorarios(horarios.mapIndexed { k, x -> if (k == i) f(x) else x })

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Varios horarios", ir::atras)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val total = base.sumOf { it.second }
            VistaPrevia(
                h, horarios,
                Centro("$n ${if (n == 1) "vez" else "veces"}", if (cada) "cada ${Fechas.duracion(h.cadaMin)}" else if (total > 0) "${Fechas.duracion(total)} en total" else "al día", h.nombre.ifBlank { "Tu hábito" }, tonoPintor(h)),
                Modifier.size(236.dp),
            )
            Segmentos(
                listOf("Yo elijo las horas", "Cada cierto tiempo"), if (cada) 1 else 0,
                { i ->
                    if (i == 0 && horarios.isEmpty()) vm.ponerHorarios(listOf(Horario(inicio = 9 * 60), Horario(inicio = 14 * 60), Horario(inicio = 19 * 60)))
                    vm.cambiar { x ->
                        val nuevo = x.copy(modo = if (i == 0) ModoHorario.EXACTA else ModoHorario.CADA)
                        val m = Reglas.horariosBase(nuevo, vm.borrador.horarios).size
                        nuevo.copy(regla = reglaInicial(nuevo, m), reglaN = (m - 1).coerceAtLeast(1))
                    }
                },
                Modifier.fillMaxWidth().padding(top = 10.dp),
            )
            if (!cada) {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    horarios.forEachIndexed { i, x ->
                        FilaHorario(
                            i + 1, x, h, { m -> cambiar(i) { it.copy(inicio = (it.inicio + m).coerceIn(0, 1425)) } },
                            { editando = i; hora = "horario" }, { duracion = i },
                            if (horarios.size > 1) { { vm.ponerHorarios(horarios.filterIndexed { k, _ -> k != i }) } } else null,
                        )
                    }
                }
                if (horarios.size < 12) BotonSuave("Agregar otro horario", {
                    val ultimo = horarios.lastOrNull() ?: Horario(inicio = 8 * 60)
                    vm.ponerHorarios(horarios + Horario(inicio = (ultimo.inicio + ultimo.duracion + 60).coerceAtMost(1410), duracion = ultimo.duracion))
                }, Modifier.fillMaxWidth().padding(top = 8.dp))
            } else {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilaCada("Cada", Fechas.duracion(h.cadaMin), { vm.cambiar { it.copy(cadaMin = (it.cadaMin - 30).coerceAtLeast(60)) } }, { vm.cambiar { it.copy(cadaMin = (it.cadaMin + 30).coerceAtMost(480)) } }, null)
                    FilaCada("Desde", Fechas.hora(h.cadaDesde), { vm.cambiar { it.copy(cadaDesde = (it.cadaDesde - 30).coerceAtLeast(0)) } }, { vm.cambiar { it.copy(cadaDesde = (it.cadaDesde + 30).coerceAtMost(it.cadaHasta - 60)) } }) { hora = "desde" }
                    FilaCada("Hasta", Fechas.hora(h.cadaHasta), { vm.cambiar { it.copy(cadaHasta = (it.cadaHasta - 30).coerceAtLeast(it.cadaDesde + 60)) } }, { vm.cambiar { it.copy(cadaHasta = (it.cadaHasta + 30).coerceAtMost(1439)) } }) { hora = "hasta" }
                }
                val porcion = if (h.tipo == TipoHabito.MEDIBLE && h.meta > 0 && n > 0) ", unos ${Unidades.aprox(h.meta / n, h.unidad)} cada una" else ""
                Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(Orbita.formas.r(16)).background(c.parcial(h.color)).heightIn(min = 46.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Texto("$n veces$porcion", tam = 15, peso = FontWeight.SemiBold)
                }
            }

            if (n > 1) {
                Etiqueta("El día cuenta para tu racha si haces", Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val porMeta = h.tipo == TipoHabito.MEDIBLE && h.meta > 0
                    val regla = if (h.regla == ReglaDia.META && !porMeta) ReglaDia.TODOS else h.regla
                    val minimo = h.reglaN.coerceIn(1, n)
                    Ficha("Todos", regla == ReglaDia.TODOS, { vm.cambiar { it.copy(regla = ReglaDia.TODOS) } }, Modifier.weight(1f), color = tono, sobre = c.sobreTono)
                    Ficha("Al menos $minimo", regla == ReglaDia.AL_MENOS, { vm.cambiar { it.copy(regla = ReglaDia.AL_MENOS, reglaN = minimo) } }, Modifier.weight(1.2f), color = tono, sobre = c.sobreTono)
                    if (porMeta) Ficha(Unidades.cantidad(h.meta, h.unidad), regla == ReglaDia.META, { vm.cambiar { it.copy(regla = ReglaDia.META) } }, Modifier.weight(1f), color = tono, sobre = c.sobreTono)
                }
                if (h.regla == ReglaDia.AL_MENOS) Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Gris("Mínimo al día", Modifier.weight(1f))
                    Ajustador("${h.reglaN.coerceIn(1, n)}", { vm.cambiar { it.copy(reglaN = (it.reglaN - 1).coerceIn(1, n)) } }, { vm.cambiar { it.copy(reglaN = (it.reglaN + 1).coerceIn(1, n)) } }, ancho = 40.dp, descripcion = "mínimo")
                }
            }
            // Si las sesiones suman otra cosa que la meta, lo más probable es que se quiera esa suma.
            val enUnidad = if (!cada && h.tipo == TipoHabito.MEDIBLE && Unidades.esTiempo(h.unidad)) total * 60.0 / Unidades.de(h.unidad).segundos else 0.0
            if (enUnidad > 0 && abs(enUnidad - h.meta) > 0.01) BotonSuave(
                "Usar ${Fechas.duracion(total)} como meta", { vm.cambiar { it.copy(meta = enUnidad) } }, Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Spacer(Modifier.height(20.dp))
        }
        BotonGrande("Listo", { ir.cerrarHasta("cuando") }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }

    val cerrar = { hora = "" }
    when (hora) {
        "horario" -> horarios.getOrNull(editando)?.let { x -> DialogoHora("¿A qué hora?", x.inicio, { m -> cambiar(editando) { it.copy(inicio = m) } }, cerrar) }
        "desde" -> DialogoHora("Desde", h.cadaDesde, { m -> vm.cambiar { it.copy(cadaDesde = m.coerceAtMost(it.cadaHasta - 60)) } }, cerrar)
        "hasta" -> DialogoHora("Hasta", h.cadaHasta, { m -> vm.cambiar { it.copy(cadaHasta = m.coerceAtLeast(it.cadaDesde + 60)) } }, cerrar)
    }
    horarios.getOrNull(duracion)?.let { x ->
        Ventana({ duracion = -1 }) {
            Titulo("¿Cuánto dura?", 20, Modifier.padding(bottom = 14.dp))
            RejillaDuracion(x.duracion, tono, c.sobreTono) { m -> cambiar(duracion) { it.copy(duracion = m) }; duracion = -1 }
        }
    }
}

@Composable
private fun FilaHorario(numero: Int, x: Horario, h: Habito, alMover: (Int) -> Unit, alPedirHora: () -> Unit, alPedirDuracion: () -> Unit, alQuitar: (() -> Unit)?) {
    val c = Orbita.colores
    BoxWithConstraints(Modifier.fillMaxWidth().clip(Orbita.formas.r(18)).background(c.superficie)) {
        val angosto = maxWidth < 330.dp
        Row(Modifier.heightIn(min = 56.dp).padding(start = 10.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(26.dp).clip(Orbita.formas.r(9)).background(c.tono(h.color)), contentAlignment = Alignment.Center) {
                Texto("$numero", tam = 14, peso = FontWeight.Bold, color = c.sobreTono)
            }
            Box(Modifier.weight(1f).clip(Orbita.formas.r(12)).clickable(onClickLabel = "Elegir hora", onClick = alPedirHora).heightIn(min = 44.dp).padding(start = 6.dp), contentAlignment = Alignment.CenterStart) {
                Titulo(Fechas.hora(x.inicio), 18, lineas = 1)
            }
            if (!angosto) {
                Paso("−15", "Quince minutos antes") { alMover(-15) }
                Paso("+15", "Quince minutos después") { alMover(15) }
            }
            Box(Modifier.clip(Orbita.formas.r(12)).clickable(onClickLabel = "Cambiar duración", onClick = alPedirDuracion).padding(vertical = 5.dp)) {
                Box(Modifier.clip(Orbita.formas.r(12)).background(c.alta).heightIn(min = 34.dp).padding(horizontal = 11.dp), contentAlignment = Alignment.Center) {
                    Texto(if (x.duracion == 0) "Punto" else if (x.duracion <= 60) Fechas.duracion(x.duracion) else Fechas.duracionCorta(x.duracion), tam = 14, peso = FontWeight.SemiBold, lineas = 1)
                }
            }
            BotonIcono("cerrar", "Quitar horario $numero", { alQuitar?.invoke() }, color = c.gris, icono = 16.dp, tam = 40.dp, grosor = 2.4f, activo = alQuitar != null)
        }
    }
}

@Composable
private fun Paso(texto: String, descripcion: String, alTocar: () -> Unit) = Box(
    Modifier.size(42.dp, 44.dp).clip(Orbita.formas.r(12)).clickable(onClickLabel = descripcion, onClick = alTocar), contentAlignment = Alignment.Center,
) { Texto(texto, tam = 15, peso = FontWeight.SemiBold, color = Orbita.colores.media) }

@Composable
private fun FilaCada(nombre: String, valor: String, alBajar: () -> Unit, alSubir: () -> Unit, alTocar: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(Orbita.formas.r(18)).background(Orbita.colores.superficie).heightIn(min = 56.dp).padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Texto(nombre, Modifier.weight(1f), peso = FontWeight.SemiBold)
        Ajustador(valor, alBajar, alSubir, alTocarValor = alTocar, ancho = 92.dp, descripcion = nombre.lowercase())
    }
}
