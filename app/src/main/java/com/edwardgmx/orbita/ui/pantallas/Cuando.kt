package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Duraciones
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.HorasHabito
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.Ajustador
import com.edwardgmx.orbita.ui.componentes.AjusteTiempo
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.DialogoDuracion
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Interruptor
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa
import kotlin.math.abs

private val MODOS = listOf(ModoHorario.LIBRE, ModoHorario.PARTE, ModoHorario.EXACTA)
private val RAPIDAS = listOf(0, 15, 30, 45, 60, 90, 120)

/** Todo lo de cuándo toca un hábito, en una sola pantalla. Cada pestaña conserva lo que se puso en ella. */
@Composable
fun PantallaCuando(ir: Ir, vm: EditorVM) {
    val c = Orbita.colores
    val h = vm.borrador.h
    val tono = c.tono(h.color)
    val ctx = LocalContext.current
    val pedirAvisos = recordarPermisoAvisos { }
    var avisar by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Cuándo", ir::atras, nota = h.nombre.ifBlank { "Tu hábito" })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Resumen(vm)
            Segmentos(listOf("Libre", "Parte del día", "Hora exacta"), if (vm.exacta) 2 else MODOS.indexOf(h.modo), { vm.ponerModo(MODOS[it]) }, Modifier.fillMaxWidth())
            if (vm.exacta) Segmentos(listOf("Misma hora", "Por día", "Cada tanto"), vm.reparto.ordinal, { vm.repartir(Reparto.entries[it]) }, Modifier.fillMaxWidth())

            when {
                h.modo == ModoHorario.LIBRE -> Bloque { Texto("Lo marcas cuando quieras. Es lo mejor para hábitos que no dependen de la hora.", Modifier.padding(vertical = 6.dp)) }
                h.modo == ModoHorario.PARTE -> PartesDelDia(h, vm)
                vm.reparto == Reparto.IGUAL -> Bloque { Horas(vm.horas.iguales, tono) { vm.ponerHoras(null, it) }; UsarComoMeta(h, vm) }
                vm.reparto == Reparto.POR_DIA -> PorDia(vm, tono)
                else -> CadaTanto(h, vm, tono)
            }
            if (vm.reparto != Reparto.POR_DIA || !vm.exacta) Bloque { DiasDeLaSemana(h, vm) }
            if (vm.veces > 1) Bloque { ReglaDelDia(h, vm) }

            Bloque {
                if (h.modo != ModoHorario.LIBRE) FilaConInterruptor("Mostrar en el reloj", h.enReloj, { si -> vm.cambiar { it.copy(enReloj = si) } })
                FilaConInterruptor(
                    "Recordatorio", h.aviso,
                    { si ->
                        vm.cambiar { it.copy(aviso = si) }
                        if (si && !Notificaciones.permitidas(ctx)) pedirAvisos()
                    },
                    nota = if (!h.aviso) null else when (h.modo) {
                        ModoHorario.PARTE -> "Al empezar esa parte del día"
                        ModoHorario.LIBRE -> "Solo si todavía no lo cumples"
                        else -> if (vm.veces > 1) "En cada hora que falte" else null
                    },
                )
                if (h.aviso) when (h.modo) {
                    ModoHorario.LIBRE -> Fila("Avisarme a las", alTocar = { avisar = true }) { Texto(Fechas.hora(h.avisoHora), peso = FontWeight.SemiBold, color = c.acento) }
                    ModoHorario.EXACTA, ModoHorario.CADA -> FichasAntes(h.avisoAntes) { m -> vm.cambiar { it.copy(avisoAntes = m) } }
                    ModoHorario.PARTE -> Unit
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        BotonGrande("Listo", ir::atras, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }
    if (avisar) DialogoHora("¿A qué hora te aviso?", h.avisoHora, { m -> vm.cambiar { it.copy(avisoHora = m) } }, { avisar = false })
}

@Composable
private fun Bloque(contenido: @Composable ColumnScope.() -> Unit) =
    Tarjeta(Modifier.fillMaxWidth(), radio = 24, relleno = PaddingValues(start = 14.dp, end = 12.dp, top = 6.dp, bottom = 8.dp), contenido = contenido)

// --- Lo elegido, en una frase y en un reloj chico ---

@Composable
private fun Resumen(vm: EditorVM) {
    val h = vm.borrador.h
    val horarios = vm.borrador.horarios
    val hoy = LocalAhora.current.dia
    val base = Reglas.horariosBase(h, Reglas.delDia(horarios, hoy))
    val porDia = vm.exacta && vm.reparto == Reparto.POR_DIA
    val uno = base.singleOrNull()
    val veces = if (base.size == 1) "1 vez" else "${base.size} veces"
    val centro = when {
        h.modo == ModoHorario.LIBRE -> "Libre"
        h.modo == ModoHorario.PARTE -> Frases.parteCorta(h.parteInicio, h.parteFin)
        uno != null -> Fechas.horaSola(uno.first)
        base.isEmpty() -> "Hoy no"
        else -> veces
    }
    val nota = when {
        h.modo == ModoHorario.LIBRE -> "A cualquier hora. Sale en Hoy, pero no en el reloj."
        h.modo == ModoHorario.PARTE -> "Entre ${Fechas.conArticulo(h.parteInicio)} y ${Fechas.conArticulo(h.parteFin)}, sin hora fija"
        porDia -> {
            val dia = "Hoy, ${Fechas.nombreDia(Fechas.diaSemana(hoy))}"
            if (base.isEmpty()) "$dia, no toca" else "$dia: ${base.joinToString(" y ") { Fechas.hora(it.first) }}" + base.sumOf { it.second }.let { if (it > 0) ", ${Fechas.duracion(it)}" else "" }
        }
        h.modo == ModoHorario.CADA -> "Cada ${Fechas.duracion(h.cadaMin)}, de ${Fechas.hora(h.cadaDesde)} a ${Fechas.hora(h.cadaHasta)}"
        uno == null -> base.joinToString(", ") { Fechas.hora(it.first) }
        uno.second > 0 -> "Termina a ${Fechas.conArticulo(uno.first + uno.second)}"
        else -> "Sin duración, solo a esa hora"
    }
    val comoSeVe = when {
        h.modo == ModoHorario.LIBRE || porDia || h.modo == ModoHorario.CADA || base.size > 1 -> if (h.modo != ModoHorario.LIBRE && !h.enReloj) ". Solo sale en Hoy" else ""
        !h.enReloj -> ". Solo sale en Hoy"
        h.modo == ModoHorario.PARTE -> ". Se ve como una franja en la orilla"
        uno != null && uno.second > 0 -> ". Se ve como un bloque de ${Fechas.duracion(uno.second)}"
        else -> ". Se ve como un punto"
    }
    val titulo = Frases.dias(h).mayuscula() + when {
        !vm.exacta || porDia -> ""
        uno != null -> ", ${Fechas.hora(uno.first).replace(' ', '\u00A0')}"
        else -> ", $veces al día"
    }
    Tarjeta(Modifier.fillMaxWidth(), radio = 26, relleno = PaddingValues(start = 10.dp, end = 14.dp, top = 9.dp, bottom = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val ratos = if (h.modo == ModoHorario.PARTE) listOf(h.parteInicio to h.parteFin - h.parteInicio) else base
            RelojChico(h, ratos, centro)
            Column(Modifier.weight(1f)) {
                Titulo(titulo, 18, lineas = 3)
                Gris(nota + comoSeVe, Modifier.padding(top = 3.dp), tam = 13)
            }
        }
    }
}

/** El día completo en un anillo: lo de este hábito con su color y lo demás en tenue. */
@Composable
private fun RelojChico(h: Habito, ratos: List<Pair<Int, Int>>, centro: String, tam: Dp = 96.dp) {
    val c = Orbita.colores
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val eventos = recordarEventos(hoy, hoy)
    val aj = Orbita.ajustes
    val otros = remember(d, eventos, h.id, hoy) {
        Dia.elementos(d, eventos, hoy).filter { (it.origen != Origen.HABITO || it.refId != h.id) && it.forma == Forma.BLOQUE && !it.fondo }.map { it.inicio to it.duracion }
    }
    val noches = remember(aj, eventos, hoy) { listOfNotNull(aj.sueno(hoy, eventos).anterior, aj.sueno(hoy, eventos).esta) }
    val tono = c.tono(h.color)
    Box(Modifier.size(tam).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.minDimension / 96
            fun arco(a: Int, b: Int, color: Color, ancho: Float) {
                val desde = a.coerceIn(0, MINUTOS_DIA)
                val hasta = b.coerceIn(0, MINUTOS_DIA)
                if (hasta <= desde) return
                val r = 37 * u
                drawArc(color, (desde - 720) * 0.25f - 90, (hasta - desde) * 0.25f, false, center - Offset(r, r), Size(r * 2, r * 2), style = Stroke(ancho * u, cap = StrokeCap.Butt))
            }
            arco(0, MINUTOS_DIA, c.tinta.copy(alpha = 0.09f), 15f)
            noches.forEach { arco(it.inicio, it.fin, c.tinta.copy(alpha = 0.1f), 15f) }
            otros.forEach { (a, dura) -> arco(a, a + dura, c.tinta.copy(alpha = 0.26f), 13f) }
            ratos.forEach { (a, dura) ->
                if (dura > 0) arco(a, a + maxOf(dura, 16), tono, 15f)
                else {
                    val g = Math.toRadians((a - 720) * 0.25)
                    drawCircle(tono, 7.5f * u, center + Offset((37 * u * kotlin.math.sin(g)).toFloat(), (-37 * u * kotlin.math.cos(g)).toFloat()))
                }
            }
        }
        // El texto mide lo mismo aunque la letra del teléfono sea grande, porque va dentro del anillo.
        val letra = with(LocalDensity.current) { (if (centro.length > 5) 13.dp else 17.dp).toSp() }
        Text(centro, style = Orbita.letras.titulo(17).copy(fontSize = letra), maxLines = 1)
    }
}

// --- Horas exactas ---

/** Una o varias horas del mismo día, con lo que dura cada una. */
@Composable
private fun Horas(l: List<Horario>, tono: Color, dia: String = "", alCambiar: (List<Horario>) -> Unit) {
    var pregunta by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    fun cambiar(i: Int, x: Horario) = alCambiar(l.mapIndexed { k, y -> if (k == i) x else y })
    l.forEachIndexed { i, x ->
        if (l.size > 1) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("Hora ${i + 1}", Modifier.weight(1f), tam = 14, peso = FontWeight.SemiBold, color = tono)
            BotonIcono("cerrar", "Quitar hora ${i + 1}", { alCambiar(l.filterIndexed { k, _ -> k != i }) }, icono = 16.dp, color = Orbita.colores.gris, grosor = 2.4f)
        }
        AjusteTiempo("Empieza", Fechas.hora(x.inicio), 15, { n -> cambiar(i, x.copy(inicio = Math.floorMod(x.inicio + n, MINUTOS_DIA))) }, { pregunta = i to true }, tono = tono)
        AjusteTiempo("Dura", if (x.duracion > 0) Fechas.duracion(x.duracion) else "Sin", 15, { n -> cambiar(i, x.copy(duracion = (x.duracion + n).coerceIn(0, Duraciones.MEDIO_DIA))) }, { pregunta = i to false }, tono = tono)
    }
    if (l.size < HorasHabito.MAXIMO) BotonSuave("Agregar otra hora", { alCambiar(l + HorasHabito.otra(l)) }, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), tam = 15)
    pregunta?.let { (i, inicio) ->
        val x = l.getOrNull(i) ?: return@let
        if (inicio) DialogoHora("¿A qué hora empieza$dia?", x.inicio, { m -> cambiar(i, x.copy(inicio = m)) }, { pregunta = null })
        else DialogoDuracion(
            "¿Cuánto dura?", x.duracion, { m -> cambiar(i, x.copy(duracion = m)) }, { pregunta = null }, RAPIDAS, minimo = 0,
            detalle = { m -> ", termina a ${Fechas.conArticulo(x.inicio + m)}" },
        )
    }
}

/** Si las horas suman otra cosa que la meta, lo más probable es que se quiera esa suma. */
@Composable
private fun UsarComoMeta(h: Habito, vm: EditorVM) {
    val total = vm.horas.iguales.sumOf { it.duracion }
    val enUnidad = if (h.tipo == TipoHabito.MEDIBLE && Unidades.esTiempo(h.unidad)) total * 60.0 / Unidades.de(h.unidad).segundos else 0.0
    if (vm.veces > 1 && enUnidad > 0 && abs(enUnidad - h.meta) > 0.01) BotonSuave("Usar ${Fechas.duracion(total)} como meta", { vm.cambiar { it.copy(meta = enUnidad) } }, Modifier.fillMaxWidth().padding(top = 8.dp), tam = 15)
}

/** La semana en una lista, igual que en los horarios fijos. Al tocar un día se abren sus horas. */
@Composable
private fun PorDia(vm: EditorVM, tono: Color) {
    val c = Orbita.colores
    val h = vm.borrador.h
    val inicioSemana = Orbita.ajustes.inicioSemana
    val hoy = Fechas.diaSemana(LocalAhora.current.dia)
    var elegido by rememberSaveable { mutableIntStateOf(hoy) }
    Bloque {
        for (k in 0..6) {
            val i = (inicioSemana + k) % 7
            val si = (h.dias shr i) and 1 == 1
            val abierto = si && elegido == i
            val nombre = Fechas.nombreDia(i)
            val l = vm.horas.delDia(i).sortedBy { it.inicio }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clip(Orbita.formas.r(14)).clickable(enabled = si, onClickLabel = if (abierto) "Cerrar" else "Cambiar las horas") { elegido = if (abierto) -1 else i }.heightIn(min = 46.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Texto(nombre.take(3), Modifier.width(38.dp), tam = 15, peso = FontWeight.SemiBold)
                    val total = l.sumOf { it.duracion }
                    Texto(
                        if (!si) "Descanso" else l.joinToString(" y ") { Fechas.hora(it.inicio) } + if (total > 0) ", ${Fechas.duracion(total)}" else "",
                        Modifier.weight(1f), tam = 15, color = if (si) c.tinta else c.gris, lineas = 2,
                    )
                    if (si) Texto(if (abierto) "Cerrar" else "Cambiar", tam = 13, peso = FontWeight.SemiBold, color = c.acento, lineas = 1)
                }
                Spacer(Modifier.width(8.dp))
                Interruptor(si, { vm.alternarDia(i); elegido = if (si) -1 else i }, nombre)
            }
            AnimatedVisibility(abierto) {
                Column(Modifier.padding(bottom = 8.dp)) {
                    Horas(vm.horas.delDia(i), tono, " el $nombre") { vm.ponerHoras(i, it) }
                    BotonSuave("Usar estas horas en todos", { vm.copiarATodos(i) }, Modifier.fillMaxWidth().padding(top = 6.dp), tam = 15)
                }
            }
        }
        val semana = vm.borrador.horarios.sumOf { it.duracion }
        if (semana > 0) Gris(
            if (Reglas.metaPorHorario(h, vm.borrador.horarios) != null) "La meta de cada día es lo que dura ese día. Son ${Fechas.duracion(semana)} a la semana."
            else "Son ${Fechas.duracion(semana)} a la semana.",
            Modifier.padding(top = 4.dp, bottom = 4.dp), tam = 13,
        )
    }
}

@Composable
private fun CadaTanto(h: Habito, vm: EditorVM, tono: Color) {
    var pregunta by remember { mutableStateOf("") }
    val n = vm.veces
    Bloque {
        AjusteTiempo("Cada", Fechas.duracion(h.cadaMin), 30, { m -> vm.cambiar { it.copy(cadaMin = (it.cadaMin + m).coerceIn(30, 480)) } }, { pregunta = "cada" }, tono = tono)
        AjusteTiempo("Desde", Fechas.hora(h.cadaDesde), 30, { m -> vm.cambiar { it.copy(cadaDesde = (it.cadaDesde + m).coerceIn(0, it.cadaHasta - 60)) } }, { pregunta = "desde" }, tono = tono)
        AjusteTiempo("Hasta", Fechas.hora(h.cadaHasta), 30, { m -> vm.cambiar { it.copy(cadaHasta = (it.cadaHasta + m).coerceIn(it.cadaDesde + 60, MINUTOS_DIA - 1)) } }, { pregunta = "hasta" }, tono = tono)
        val porcion = if (h.tipo == TipoHabito.MEDIBLE && h.meta > 0 && n > 0) ", unos ${Unidades.aprox(h.meta / n, h.unidad)} cada una" else ""
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(Orbita.formas.r(14)).background(tono.copy(alpha = 0.16f)).heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Texto((if (n == 1) "1 vez al día" else "$n veces al día") + porcion, tam = 14, peso = FontWeight.SemiBold)
        }
    }
    val cerrar = { pregunta = "" }
    when (pregunta) {
        "cada" -> DialogoDuracion("¿Cada cuánto?", h.cadaMin, { m -> vm.cambiar { it.copy(cadaMin = m) } }, cerrar, listOf(60, 90, 120, 180, 240), minimo = 15, maximo = 480)
        "desde" -> DialogoHora("Desde", h.cadaDesde, { m -> vm.cambiar { it.copy(cadaDesde = m.coerceAtMost(it.cadaHasta - 60)) } }, cerrar)
        "hasta" -> DialogoHora("Hasta", h.cadaHasta, { m -> vm.cambiar { it.copy(cadaHasta = m.coerceAtLeast(it.cadaDesde + 60)) } }, cerrar)
    }
}

// --- Lo demás ---

@Composable
private fun PartesDelDia(h: Habito, vm: EditorVM) {
    val c = Orbita.colores
    var pregunta by remember { mutableStateOf("") }
    val otra = Frases.PARTES.none { it.inicio == h.parteInicio && it.fin == h.parteFin }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val opciones = Frases.PARTES.map { Triple(it.nombre, Fechas.rango(it.inicio, it.fin), it) } + Triple("Otro rango", if (otra) Fechas.rango(h.parteInicio, h.parteFin) else "Elige las horas", null)
        opciones.chunked(2).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fila.forEach { (nombre, horas, parte) ->
                    val si = if (parte == null) otra else parte.inicio == h.parteInicio && parte.fin == h.parteFin
                    Tarjeta(
                        Modifier.weight(1f).heightIn(min = 78.dp), color = if (si) c.tono(h.color) else c.superficie, tinta = if (si) c.sobreTono else c.media,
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
        if (otra) Bloque {
            fun desde(m: Int) = vm.cambiar { it.copy(parteInicio = m.coerceIn(0, 1409), parteFin = maxOf(it.parteFin, m + 30).coerceAtMost(1439)) }
            fun hasta(m: Int) = vm.cambiar { it.copy(parteFin = m.coerceIn(30, 1439), parteInicio = minOf(it.parteInicio, m - 30).coerceAtLeast(0)) }
            AjusteTiempo("Desde", Fechas.hora(h.parteInicio), 30, { desde(h.parteInicio + it) }, { pregunta = "desde" }, tono = c.tono(h.color))
            AjusteTiempo("Hasta", Fechas.hora(h.parteFin), 30, { hasta(h.parteFin + it) }, { pregunta = "hasta" }, tono = c.tono(h.color))
            if (pregunta == "desde") DialogoHora("Desde", h.parteInicio, ::desde, { pregunta = "" })
            if (pregunta == "hasta") DialogoHora("Hasta", h.parteFin, ::hasta, { pregunta = "" })
        }
    }
}

@Composable
private fun DiasDeLaSemana(h: Habito, vm: EditorVM) {
    val c = Orbita.colores
    val fijos = h.frecuencia == Frecuencia.DIAS
    val inicio = Orbita.ajustes.inicioSemana
    Row(verticalAlignment = Alignment.CenterVertically) {
        Texto("Días", Modifier.weight(1f), tam = 15, peso = FontWeight.SemiBold)
        Segmentos(listOf("Fijos", "Por semana"), if (fijos) 0 else 1, { i -> vm.cambiar { it.copy(frecuencia = Frecuencia.entries[i]) } }, llenar = false, fuerte = false, pista = c.alta)
    }
    if (fijos) Row(Modifier.padding(top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (k in 0..6) {
            val i = (inicio + k) % 7
            val si = (h.dias shr i) and 1 == 1
            Box(
                Modifier.weight(1f).height(46.dp).placa(Orbita.formas.r(15), if (si) c.tono(h.color) else c.alta, brillo = si)
                    .toggleable(value = si, role = Role.Checkbox) { vm.alternarDia(i) }.semantics { contentDescription = Fechas.nombreDia(i) },
                contentAlignment = Alignment.Center,
            ) { Texto(Fechas.LETRAS[i], tam = 15, peso = FontWeight.Bold, color = if (si) c.sobreTono else c.tinta) }
        }
    } else Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Gris("Los días de descanso no rompen tu racha", Modifier.weight(1f).padding(end = 8.dp))
        Ajustador(
            "${h.vecesSemana}", { vm.cambiar { it.copy(vecesSemana = (it.vecesSemana - 1).coerceAtLeast(1)) } },
            { vm.cambiar { it.copy(vecesSemana = (it.vecesSemana + 1).coerceAtMost(7)) } }, ancho = 40.dp, descripcion = "veces por semana",
        )
    }
}

/** Con varias horas al día, cuántas hacen falta para que el día cuente. */
@Composable
private fun ReglaDelDia(h: Habito, vm: EditorVM) {
    val n = vm.veces
    val porMeta = h.tipo == TipoHabito.MEDIBLE && h.meta > 0
    val minimo = h.reglaN.coerceIn(1, n)
    val reglas = listOfNotNull(ReglaDia.TODOS, ReglaDia.AL_MENOS, ReglaDia.META.takeIf { porMeta })
    Texto("El día cuenta para tu racha si haces", Modifier.padding(top = 4.dp, bottom = 8.dp), tam = 15, peso = FontWeight.SemiBold)
    Segmentos(
        reglas.map { if (it == ReglaDia.TODOS) "Todas" else if (it == ReglaDia.AL_MENOS) "Al menos $minimo" else if (Reglas.metaPorHorario(h, vm.borrador.horarios) != null) "La meta" else Unidades.cantidad(h.meta, h.unidad) },
        reglas.indexOf(h.regla).coerceAtLeast(0), { vm.ponerRegla(reglas[it], minimo) }, Modifier.fillMaxWidth(), fuerte = false, pista = Orbita.colores.alta,
    )
    if (h.regla == ReglaDia.AL_MENOS) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Gris("Mínimo al día", Modifier.weight(1f))
        Ajustador("$minimo", { vm.ponerRegla(h.regla, (minimo - 1).coerceIn(1, n)) }, { vm.ponerRegla(h.regla, (minimo + 1).coerceIn(1, n)) }, ancho = 40.dp, descripcion = "mínimo")
    }
}
