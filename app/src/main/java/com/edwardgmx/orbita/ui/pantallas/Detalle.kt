package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BarraVista
import com.edwardgmx.orbita.ui.componentes.Barras
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.IconosDeEstado
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.valorCorto
import com.edwardgmx.orbita.ui.tema.Orbita
import java.time.LocalDate
import com.edwardgmx.orbita.ui.tema.placa
import com.edwardgmx.orbita.ui.tema.Seccion

@Composable
fun PantallaDetalle(ir: Ir, id: Long) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val h = d.habito(id)
    if (h == null) {
        LaunchedEffect(Unit) { ir.atras() }
        return
    }
    val tono = c.tono(h.color)
    // Con vidrio el color del hábito es la luz de la pantalla, no un bloque arriba.
    val sobre = if (c.vidrio) c.tinta else c.sobreTono
    var atras by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var editar by remember { mutableStateOf<Long?>(null) }
    val mes = LocalDate.ofEpochDay(hoy).withDayOfMonth(1).minusMonths(atras.toLong())
    val racha = remember(d, h, hoy) { Reglas.racha(d, h, hoy, aj.inicioSemana) }
    val hoyVa = Reglas.evaluar(d, h, hoy)

    IconosDeEstado(oscuros = c.oscuro != c.vidrio)
    Column(Modifier.fillMaxSize()) {
        // La franja de arriba conserva el color aunque se deslice, para que la hora se siga leyendo.
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(if (c.vidrio) Color.Transparent else tono))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).background(if (c.vidrio) Color.Transparent else tono).padding(start = 20.dp, end = 20.dp, bottom = if (c.vidrio) 0.dp else 22.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BotonIcono("atras", "Volver", ir::atras, Modifier.padding(end = 4.dp), color = sobre)
                    Spacer(Modifier.weight(1f))
                    BotonIcono("editar", "Editar", { ir.editar(h, d.horariosDe(h.id)) }, color = sobre)
                    BotonIcono("menu", "Más opciones", { menu = true }, color = sobre, grosor = 2.6f)
                }
                Titulo(h.nombre, 30, Modifier.padding(top = 4.dp), color = sobre)
                Texto(Frases.resumen(h, d.horariosDe(h.id)), tam = 15, peso = FontWeight.Medium, color = sobre)
                Texto(Frases.cuando(h, d.horariosDe(h.id)), tam = 14, color = sobre.copy(alpha = 0.85f), lineas = 2)
                Seccion(18.dp) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val (total, nombreTotal) = totalDelMes(d, h, mes)
                    val (cumplidos, tocaban) = cumplidosDelMes(d, h, mes, hoy)
                    Dato("${racha.actual}", "${racha.unidad()} de racha", "Mejor: ${racha.mejor}", sobre, Modifier.weight(1f))
                    Dato(total, "$nombreTotal en ${Fechas.mes(mes)}", null, sobre, Modifier.weight(1f))
                    Dato("$cumplidos", if (tocaban > 0) "de $tocaban ${if (tocaban == 1) "día cumplido" else "días cumplidos"}" else if (cumplidos == 1) "día cumplido" else "días cumplidos", null, sobre, Modifier.weight(1f))
                } }
            }

            Column(Modifier.padding(horizontal = 20.dp)) {
                Seccion(14.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Titulo(Fechas.mes(mes).mayuscula() + if (mes.year == LocalDate.ofEpochDay(hoy).year) "" else " ${mes.year}", 18, Modifier.weight(1f))
                    BotonIcono("atras", "Mes anterior", { atras++ }, icono = 18.dp)
                    BotonIcono("adelante", "Mes siguiente", { atras-- }, icono = 18.dp, activo = atras > 0)
                }
                Mes(d, h, mes, hoy, aj.inicioSemana) { dia ->
                    val medido = h.tipo == TipoHabito.MEDIBLE || d.registrosDe(h.id, dia).any { it.segundos > 0 }
                    if (medido && !Reglas.evaluar(d, h, dia).varios) ir.corregir(h.id, dia) else editar = dia
                }
                Gris("Toca un día para corregirlo.", Modifier.padding(top = 8.dp), tam = 13)
                }

                Seccion(20.dp) {
                    Titulo(tituloSemana(d, h, hoy), 18, Modifier.padding(bottom = 8.dp))
                    Barras(barrasSemana(d, h, hoy, tono, c.parcial(h.color)), 122.dp)
                }
                if (Mediciones.medidos(d).any { it.id == h.id }) BotonSuave("Ver mediciones a lo largo del tiempo", { ir.mediciones(h.id) }, Modifier.fillMaxWidth().padding(top = 18.dp))
                Spacer(Modifier.height(20.dp))
            }
        }
        Row(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val porTiempo = Unidades.esTiempo(h.unidad)
            when {
                hoyVa.varios -> BotonGrande("Horarios de hoy", { ir.sesiones(h.id, hoy) }, Modifier.weight(1f), icono = "reloj")
                h.tipo == TipoHabito.MEDIBLE && porTiempo -> BotonGrande("Registrar tiempo", { ir.tiempo(h.id) }, Modifier.weight(1f), icono = "cronometro")
                h.tipo == TipoHabito.MEDIBLE -> BotonGrande("Registrar", { ir.a("cantidad/${h.id}") }, Modifier.weight(1f), icono = "mas")
                hoyVa.cumplido -> BotonGrande("Hecho hoy, quitar", { editar = hoy }, Modifier.weight(1f), fondo = c.superficie, tinta = c.tinta)
                else -> BotonGrande(if (h.tipo == TipoHabito.DEJAR) "Hoy lo evité" else "Marcar hoy", { editar = hoy }, Modifier.weight(1f), icono = "marca")
            }
            when {
                h.tipo == TipoHabito.DEJAR -> Unit
                porTiempo && !hoyVa.varios -> BotonIcono("mas", "Sumar una cantidad", { ir.a("cantidad/${h.id}") }, fondo = c.superficie, tam = 56.dp, forma = Orbita.formas.r(20))
                else -> BotonIcono("cronometro", "Registrar tiempo", { ir.tiempo(h.id) }, fondo = c.superficie, tam = 56.dp, forma = Orbita.formas.r(20))
            }
        }
    }
    if (menu) MenuHabito(h, hoy, ir, conHistorial = false) { menu = false }
    editar?.let { dia -> EditarDia(h, dia, ir) { editar = null } }
}

@Composable
private fun Dato(valor: String, nombre: String, nota: String?, color: Color, modifier: Modifier) = Column(modifier) {
    Titulo(valor, if (valor.length > 5) 24 else 32, color = color, lineas = 1)
    Texto(nombre, tam = 13, peso = FontWeight.SemiBold, color = color, lineas = 2)
    if (nota != null) Texto(nota, tam = 13, color = color.copy(alpha = 0.85f), lineas = 1)
}

private fun diasDe(mes: LocalDate): LongRange = mes.toEpochDay()..mes.withDayOfMonth(mes.lengthOfMonth()).toEpochDay()

private fun totalDelMes(d: Datos, h: Habito, mes: LocalDate): Pair<String, String> {
    val dias = diasDe(mes)
    val registros = d.registros[h.id].orEmpty().filterKeys { it in dias }.values.flatten()
    val segundos = registros.sumOf { it.segundos }
    return when {
        h.tipo == TipoHabito.MEDIBLE && Unidades.esTiempo(h.unidad) -> {
            val s = registros.sumOf { it.valor } * Unidades.de(h.unidad).segundos
            tiempoDelMes(Math.round(s))
        }
        h.tipo == TipoHabito.MEDIBLE -> Unidades.numero(registros.sumOf { it.valor }) to h.unidad
        segundos > 0 -> tiempoDelMes(segundos)
        else -> "${registros.size}" to if (registros.size == 1) "vez" else "veces"
    }
}

/** 1 hora, 1.5 horas o 45 minutos. */
private fun tiempoDelMes(segundos: Long): Pair<String, String> {
    val porHoras = segundos >= 3600
    val n = if (porHoras) Math.round(segundos / 360.0) / 10.0 else Math.round(segundos / 60.0).toDouble()
    return Unidades.numero(n) to (if (porHoras) "hora" else "minuto") + if (n == 1.0) "" else "s"
}

private fun cumplidosDelMes(d: Datos, h: Habito, mes: LocalDate, hoy: Long): Pair<Int, Int> {
    val primero = Reglas.primerDia(d, h)
    val dias = diasDe(mes).filter { it in primero..hoy }.map { Reglas.evaluar(d, h, it) }
    val semanal = h.frecuencia == Frecuencia.VECES_SEMANA
    return dias.count { it.cumplido } to if (semanal) 0 else dias.count { it.cumplido || it.toca && !it.omitido && it.dia != hoy }
}

@Composable
private fun Mes(d: Datos, h: Habito, mes: LocalDate, hoy: Long, inicio: Int, alTocar: (Long) -> Unit) {
    val c = Orbita.colores
    val dias = diasDe(mes)
    val primero = Reglas.primerDia(d, h)
    val huecos = Math.floorMod(Fechas.diaSemana(dias.first) - inicio, 7)
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (k in 0..6) Gris(Fechas.LETRAS[(inicio + k) % 7], Modifier.weight(1f), tam = 12, alineado = TextAlign.Center)
        }
        (List<Long?>(huecos) { null } + dias.toList()).chunked(7).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fila.forEach { dia ->
                    if (dia == null) Spacer(Modifier.weight(1f)) else {
                        val e = Reglas.evaluar(d, h, dia)
                        val pasado = dia in primero..hoy
                        val fondo = when {
                            e.cumplido -> c.tono(h.color)
                            e.progreso > 0 -> c.parcial(h.color)
                            pasado && e.toca && !e.omitido -> c.superficie
                            else -> Color.Transparent
                        }
                        val forma = Orbita.formas.r(12)
                        Box(
                            Modifier.weight(1f).height(40.dp).placa(forma, fondo).then(if (dia == hoy) Modifier.border(2.dp, c.tinta, forma) else Modifier)
                                .clickable(enabled = dia <= hoy) { alTocar(dia) }.semantics { contentDescription = "${Fechas.larga(dia)}: ${Frases.estado(e)}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Texto("${LocalDate.ofEpochDay(dia).dayOfMonth}", tam = 14, peso = FontWeight.SemiBold, color = if (e.cumplido) c.sobreTono else if (e.progreso > 0) c.tinta else c.gris)
                        }
                    }
                }
                repeat(7 - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun midePorDia(d: Datos, h: Habito, hoy: Long) =
    h.tipo == TipoHabito.MEDIBLE || (hoy - 6..hoy).any { dia -> d.registrosDe(h.id, dia).any { it.segundos > 0 } }

private fun tituloSemana(d: Datos, h: Habito, hoy: Long): String = when {
    h.tipo == TipoHabito.MEDIBLE -> "${if (Unidades.esTiempo(h.unidad)) Unidades.de(h.unidad).nombre else h.unidad.mayuscula()} de los últimos 7 días"
    midePorDia(d, h, hoy) -> "Minutos de los últimos 7 días"
    else -> "Veces por semana"
}

private fun barrasSemana(d: Datos, h: Habito, hoy: Long, color: Color, parcial: Color): List<BarraVista> {
    if (midePorDia(d, h, hoy)) return (hoy - 6..hoy).map { dia ->
        val e = Reglas.evaluar(d, h, dia)
        val v = if (h.tipo == TipoHabito.MEDIBLE) e.valor else e.segundos / 60.0
        BarraVista(if (dia == hoy) "hoy" else Fechas.diaCorto(dia), v.toFloat(), if (h.tipo == TipoHabito.MEDIBLE) valorCorto(e) else if (v > 0) "${Math.round(v)}" else "", if (e.cumplido) color else parcial)
    }
    val lunes = Reglas.inicioDeSemana(hoy)
    return (5 downTo 0).map { s ->
        val a = lunes - 7L * s
        val n = (a..a + 6).count { it <= hoy && Reglas.evaluar(d, h, it).cumplido }
        BarraVista(if (s == 0) "esta" else Fechas.corta(a), n.toFloat(), "$n", if (s == 0) color else parcial)
    }
}
