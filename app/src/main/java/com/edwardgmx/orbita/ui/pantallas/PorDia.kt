package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Noche
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Suenos
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.componentes.AjusteTiempo
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.EscalaDeDias
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.FilaDia
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Ventana
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita

private val ENTRE_SEMANA = listOf(0, 1, 2, 3, 4)
private val FIN_DE_SEMANA = listOf(5, 6)

/** Un hábito con horas distintas cada día de la semana. */
@Composable
fun PantallaPorDia(ir: Ir, vm: EditorVM) {
    val c = Orbita.colores
    val h = vm.borrador.h
    val horarios = vm.borrador.horarios
    val hoy = LocalAhora.current.dia
    val inicioSemana = Orbita.ajustes.inicioSemana
    var elegido by rememberSaveable { mutableIntStateOf(Fechas.diaSemana(hoy)) }
    var pregunta by remember { mutableStateOf("") }
    var cual by remember { mutableIntStateOf(0) }
    val activo = vm.porDia
    val mios = Reglas.delDiaSemana(horarios, elegido)

    fun cambiar(i: Int, f: (Horario) -> Horario) = vm.ponerDias(listOf(elegido), mios.mapIndexed { k, x -> if (k == i) f(x) else x })
    fun mover(i: Int, minutos: Int) = cambiar(i) { it.copy(inicio = (it.inicio + minutos).coerceIn(0, MINUTOS_DIA - 15)) }
    fun durar(i: Int, minutos: Int) = cambiar(i) { it.copy(duracion = (it.duracion + minutos).coerceIn(0, 12 * 60)) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado(h.nombre.ifBlank { "Tu hábito" }, ir::atras, nota = "Cuándo")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            FilaConInterruptor(
                "Horas distintas cada día", activo, { si -> vm.separarDias(si) }, Modifier.padding(top = 4.dp),
                nota = if (activo) null else "Ahora es igual todos los días",
            )
            if (activo) {
                val desde = minOf(6 * 60, horarios.minOf { it.inicio } / 60 * 60)
                val hasta = maxOf(23 * 60, (horarios.maxOf { it.inicio + it.duracion } + 59) / 60 * 60)
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (k in 0..6) {
                        val i = (inicioSemana + k) % 7
                        val l = Reglas.delDiaSemana(horarios, i)
                        val color = if (i == elegido) c.tono(h.color) else c.tono(h.color).copy(alpha = 0.6f)
                        val total = l.sumOf { it.duracion }
                        FilaDia(
                            Fechas.nombreDia(i).take(3), l.map { Triple(it.inicio, it.inicio + it.duracion, color) }, desde, hasta,
                            when {
                                l.isEmpty() -> "Descanso"
                                l.size > 1 -> "${l.size} horarios" + if (total > 0) ", ${Fechas.duracionCorta(total)}" else ""
                                total > 0 -> "${Fechas.hora(l[0].inicio)}, ${Fechas.duracionCorta(total)}"
                                else -> Fechas.hora(l[0].inicio)
                            },
                            i == elegido, l.isEmpty(),
                        ) { elegido = i }
                    }
                }
                EscalaDeDias(listOf(desde, (desde + hasta) / 2 / 60 * 60, hasta).map { Mediciones.hora(it / 60) })

                Tarjeta(Modifier.fillMaxWidth().padding(top = 14.dp), relleno = PaddingValues(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Titulo(Fechas.nombreDia(elegido).mayuscula(), 18, Modifier.weight(1f))
                        val semana = horarios.sumOf { it.duracion }
                        if (semana > 0) Gris("${Fechas.duracion(semana)} a la semana", lineas = 1)
                    }
                    if (mios.isEmpty()) Gris("Este día no toca. No rompe tu racha.", Modifier.padding(top = 6.dp), tam = 15)
                    mios.forEachIndexed { i, x ->
                        if (mios.size > 1) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Texto("Horario ${i + 1}", Modifier.weight(1f), tam = 15, peso = FontWeight.SemiBold, color = c.tono(h.color))
                            BotonIcono("cerrar", "Quitar horario ${i + 1}", { vm.ponerDias(listOf(elegido), mios.filterIndexed { k, _ -> k != i }) }, icono = 16.dp, color = c.gris, grosor = 2.4f)
                        }
                        AjusteTiempo("Empieza", Fechas.hora(x.inicio), 15, { mover(i, it) }, { cual = i; pregunta = "inicio" })
                        AjusteTiempo("Dura", if (x.duracion > 0) Fechas.duracion(x.duracion) else "Sin duración", 15, { durar(i, it) }, { cual = i; pregunta = "duracion" })
                    }
                    val grupo = if (elegido in ENTRE_SEMANA) ENTRE_SEMANA else FIN_DE_SEMANA
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BotonSuave(
                            if (mios.isEmpty()) "Sí toca" else "Descansar",
                            { vm.ponerDias(listOf(elegido), if (mios.isEmpty()) modelo(horarios) else emptyList()) }, Modifier.weight(1f), tam = 15,
                        )
                        BotonSuave(if (elegido in ENTRE_SEMANA) "Igual de lun a vie" else "Igual sáb y dom", { vm.ponerDias(grupo, mios) }, Modifier.weight(1f), tam = 15)
                    }
                    if (mios.isNotEmpty() && mios.size < 6) BotonSuave("Agregar otro horario", {
                        val ultimo = mios.last()
                        vm.ponerDias(listOf(elegido), mios + ultimo.copy(id = 0, inicio = (ultimo.inicio + ultimo.duracion + 120).coerceAtMost(MINUTOS_DIA - 60)))
                    }, Modifier.fillMaxWidth().padding(top = 8.dp), tam = 15)
                }
                if (Reglas.metaPorHorario(h, horarios) != null) Gris("La meta de cada día es lo que dura ese día.", Modifier.padding(top = 12.dp))
            }
            Spacer(Modifier.height(20.dp))
        }
        BotonGrande("Listo", { ir.cerrarHasta("cuando") }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }

    mios.getOrNull(cual)?.let { x ->
        if (pregunta == "inicio") DialogoHora("¿A qué hora empieza el ${Fechas.nombreDia(elegido)}?", x.inicio, { m -> cambiar(cual) { it.copy(inicio = m) } }, { pregunta = "" })
        if (pregunta == "duracion") Ventana({ pregunta = "" }) {
            Titulo("¿Cuánto dura?", 20, Modifier.padding(bottom = 14.dp))
            RejillaDuracion(x.duracion, c.tono(h.color), c.sobreTono) { m -> cambiar(cual) { it.copy(duracion = m) }; pregunta = "" }
        }
    }
}

/** Con qué se llena un día que estaba en descanso: lo mismo que el primer día que sí toca. */
private fun modelo(horarios: List<Horario>): List<Horario> = horarios.groupBy { it.dia }.toSortedMap().values.firstOrNull() ?: listOf(Horario(inicio = 10 * 60, duracion = 60))

/** A qué hora se duerme cada noche de la semana. */
@Composable
fun PantallaSueno(ir: Ir) {
    val app = LocalContext.current.orbita
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val hoy = LocalAhora.current.dia
    var elegido by rememberSaveable { mutableIntStateOf(Fechas.diaSemana(hoy)) }
    var pregunta by remember { mutableStateOf("") }
    val eventos = recordarEventos(hoy - 1, hoy + 7)
    val encontrado = remember(eventos) { eventos.firstOrNull { Suenos.esDormir(it) } }
    val x = aj.noche(elegido)

    fun poner(dias: List<Int>, n: Noche) = app.ajustes.cambiar { a -> a.copy(suenoNoches = (0..6).map { if (it in dias) n else a.noche(it) }) }
    fun mover(inicio: Int, fin: Int) {
        val n = Noche(x.inicio + inicio, x.fin + fin)
        if (n.inicio in Suenos.MEDIODIA until Suenos.MEDIODIA + MINUTOS_DIA && n.duracion in 60..16 * 60) poner(listOf(elegido), n)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Tus horas de sueño", ir::atras)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            FilaConInterruptor(
                "Tomarlas de mi calendario", aj.suenoCalendario, { si -> app.ajustes.cambiar { it.copy(suenoCalendario = si) } }, Modifier.padding(top = 4.dp),
                nota = when {
                    !aj.calendario || !app.calendario.permitido() -> "Primero permite que Órbita lea tu calendario"
                    encontrado != null && aj.suenoCalendario -> "Usa tu evento «${encontrado.titulo}», así se ve una sola vez"
                    encontrado != null -> "Tienes un evento «${encontrado.titulo}»"
                    else -> "Busca eventos con la palabra dormir o sueño"
                },
            )
            if (aj.suenoCalendario) Gris("Las noches sin evento usan estas horas.", Modifier.padding(top = 2.dp, bottom = 6.dp))

            val noches = (0..6).map { aj.noche(it) }
            val desde = minOf(21 * 60, noches.minOf { it.inicio } / 60 * 60)
            val hasta = maxOf(34 * 60, (noches.maxOf { it.fin } + 59) / 60 * 60)
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (k in 0..6) {
                    val i = (aj.inicioSemana + k) % 7
                    val n = noches[i]
                    val color = if (i == elegido) SUENO else SUENO.copy(alpha = 0.6f)
                    FilaDia(Fechas.nombreDia(i).take(3), listOf(Triple(n.inicio, n.fin, color)), desde, hasta, horasCortas(n), i == elegido, false) { elegido = i }
                }
            }
            EscalaDeDias(listOf(desde, (desde + hasta) / 2 / 60 * 60, hasta).map { Mediciones.hora(it / 60) })

            Tarjeta(Modifier.fillMaxWidth().padding(top = 14.dp), relleno = PaddingValues(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Titulo("Noche del ${Fechas.nombreDia(elegido)}", 18, Modifier.weight(1f))
                    Gris(Fechas.duracion(x.duracion), lineas = 1)
                }
                AjusteTiempo("Me duermo", Fechas.hora(x.inicio), 15, { mover(it, 0) }, { pregunta = "inicio" })
                AjusteTiempo("Me despierto", Fechas.hora(x.fin), 15, { mover(0, it) }, { pregunta = "fin" })
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // La noche del domingo ya es de entre semana, y la del viernes ya es de fin de semana.
                    BotonSuave("Igual dom a jue", { poner(listOf(6, 0, 1, 2, 3), x) }, Modifier.weight(1f), tam = 15)
                    BotonSuave("Igual vie y sáb", { poner(listOf(4, 5), x) }, Modifier.weight(1f), tam = 15)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        BotonGrande("Listo", ir::atras, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }
    when (pregunta) {
        "inicio" -> DialogoHora("¿A qué hora te duermes?", x.inicio % MINUTOS_DIA, { m -> poner(listOf(elegido), Noche.de(m, x.fin)) }, { pregunta = "" })
        "fin" -> DialogoHora("¿A qué hora despiertas?", x.fin % MINUTOS_DIA, { m -> poner(listOf(elegido), Noche.de(x.inicio, m)) }, { pregunta = "" })
    }
}

private val SUENO = Color(0xFF8E9BE0)

/** 11 pm a 7 am, sin minutos cuando son en punto. */
fun horasCortas(n: Noche): String {
    fun corta(m: Int) = if (Fechas.formato24) Fechas.hora(m) else Fechas.hora(m).replace(":00", "")
    val igual = !Fechas.formato24 && Fechas.sufijo(n.inicio) == Fechas.sufijo(n.fin)
    return "${corta(n.inicio).let { if (igual) it.substringBefore(' ') else it }} a ${corta(n.fin)}"
}
