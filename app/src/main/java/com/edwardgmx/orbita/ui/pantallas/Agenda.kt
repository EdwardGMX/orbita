package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.dominio.Agenda
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.LugarPasado
import com.edwardgmx.orbita.dominio.LugarSinHora
import com.edwardgmx.orbita.dominio.OpcionesAgenda
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Renglon
import com.edwardgmx.orbita.dominio.Suelto
import com.edwardgmx.orbita.dominio.Sueltos
import com.edwardgmx.orbita.dominio.Vidrio
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.tinte
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

/** Lo que se puede hacer desde la agenda. [ahora] es null si no se ve el día de hoy. */
class ManosAgenda(
    val ahora: Int?,
    val abrir: (Elemento) -> Unit,
    val seMarca: (Elemento) -> Boolean,
    val suma: (Elemento) -> Boolean,
    val marcar: (Elemento) -> Unit,
    val agregar: (Int) -> Unit,
    val verTareas: () -> Unit,
)

fun claveDe(r: Renglon): String = when (r) {
    is Renglon.Encabezado -> "titulo-${r.texto}"
    is Renglon.Cosa -> r.e.clave
    is Renglon.Juntos -> r.clave
    is Renglon.Zona -> r.e.clave
    is Renglon.Ahora -> "ahora"
    is Renglon.MasTareas -> "mas"
}

@Composable
fun RenglonAgenda(r: Renglon, m: ManosAgenda, modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth()) {
    when (r) {
        is Renglon.Encabezado -> Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Titulo(r.texto, 18, Modifier.weight(1f))
            if (r.nota.isNotEmpty()) Gris(r.nota, tam = 13, lineas = 1)
        }
        is Renglon.Cosa -> FilaCosa(r, m)
        is Renglon.Juntos -> FilaJuntos(r, m)
        is Renglon.Zona -> BloqueZona(r, m)
        is Renglon.Ahora -> FilaAhora(r, m)
        is Renglon.MasTareas -> BotonSuave(if (r.cuantas == 1) "Ver 1 tarea más" else "Ver ${r.cuantas} tareas más", m.verTareas, Modifier.fillMaxWidth(), tam = 15)
    }
}

@Composable
fun HoraAgenda(texto: String, modifier: Modifier = Modifier) = Texto(
    texto, modifier.width(68.dp).padding(end = 10.dp), tam = 13, peso = FontWeight.Medium, color = Orbita.colores.gris, alineado = TextAlign.End, lineas = 2,
)

/** El color de algo: el suyo, el de su calendario, o tinta si es una tarea. */
@Composable
private fun colorDe(e: Elemento): Color = when {
    e.origen == Origen.TAREA -> Orbita.colores.tinta
    e.dePaleta -> Orbita.colores.tono(e.color)
    else -> Color(ColoresReloj.OSCURO.bloque(e))
}

/** El cuadro de un horario fijo: su icono de color sobre el mismo color, más suave. */
@Composable
fun CuadroFijo(icono: String, color: Color, tam: Int = 40) = Box(
    Modifier.size(tam.dp).clip(Orbita.formas.r(13)).background(color.copy(alpha = if (Orbita.colores.oscuro) 0.24f else 0.16f)), contentAlignment = Alignment.Center,
) { Icono(icono, tam = (tam * 0.54f).dp, color = color) }

@Composable
private fun FilaCosa(r: Renglon.Cosa, m: ManosAgenda) {
    val c = Orbita.colores
    val e = r.e
    val color = colorDe(e)
    val apagado = r.pasado && !r.aunPuedes || e.omitido
    Row(Modifier.fillMaxWidth().alpha(if (apagado) 0.68f else 1f), verticalAlignment = Alignment.CenterVertically) {
        if (r.conHora) HoraAgenda(if (e.forma == Forma.FRANJA) Frases.parteCorta(e.inicio, e.fin) else Fechas.hora(e.inicio))
        Row(
            Modifier.weight(1f).placa(Orbita.formas.r(20), if (e.hecho && e.dePaleta) tinte(e.color) else c.superficie).clickable { m.abrir(e) }.heightIn(min = 60.dp).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (e.origen == Origen.FIJO) CuadroFijo(e.icono, color)
            else Box(Modifier.size(40.dp).clip(Orbita.formas.r(13)).background(color), contentAlignment = Alignment.Center) {
                Icono(e.icono, tam = 21.dp, color = if (e.origen == Origen.TAREA) c.fondo else if (e.dePaleta) c.sobreTono else Color(0xFF101415))
            }
            Column(Modifier.weight(1f)) {
                Texto(e.titulo, peso = FontWeight.SemiBold, lineas = 1, tachado = e.omitido)
                Gris(notaDe(r), tam = 13, lineas = 1)
            }
            if (m.seMarca(e)) {
                val suma = !e.hecho && m.suma(e)
                val lleno = if (e.dePaleta) color else c.acento
                BotonIcono(
                    if (suma) "mas" else "marca", if (e.hecho) "Desmarcar ${e.titulo}" else if (suma) "Sumar a ${e.titulo}" else "Marcar ${e.titulo}", { m.marcar(e) },
                    fondo = if (e.hecho) lleno else c.alta, color = if (!e.hecho) c.tinta else if (e.dePaleta) c.sobreTono else c.sobreAcento, icono = 19.dp, grosor = 2.5f,
                )
            } else if (m.ahora != null && !r.pasado && !e.omitido && r.conHora && e.fin > m.ahora) {
                Texto(Frases.falta(e, m.ahora), Modifier.padding(end = 6.dp), tam = 13, peso = FontWeight.SemiBold, lineas = 1)
            }
        }
    }
}

private fun notaDe(r: Renglon.Cosa): String {
    val e = r.e
    fun juntar(vararg l: String) = l.filter { it.isNotEmpty() }.joinToString(", ")
    val dura = if (e.duracion > 0 && e.forma == Forma.BLOQUE) Fechas.duracion(e.duracion) else ""
    return when {
        e.omitido -> "Este día no va"
        e.origen == Origen.FIJO -> juntar(e.nota, dura)
        e.origen == Origen.EVENTO -> juntar(e.nota.ifEmpty { "Evento" }, dura)
        e.hecho -> if (r.conHora || e.nota.isEmpty()) "Hecho" else e.nota
        e.origen == Origen.TAREA -> juntar(if (e.nota.isEmpty()) "Tarea" else e.nota, dura, if (r.aunPuedes) "aún puedes" else "")
        r.aunPuedes -> juntar("Aún puedes", dura.ifEmpty { e.nota }.replaceFirstChar { it.lowercaseChar() })
        e.forma == Forma.FRANJA && !r.conHora -> juntar(e.nota, "hasta ${Fechas.conArticulo(e.fin)}").mayuscula()
        e.forma == Forma.FRANJA -> juntar(e.nota, "sin hora fija").mayuscula()
        else -> dura.ifEmpty { e.nota.ifEmpty { "Hábito" } }
    }
}

/** Varias cosas que ya pasaron, en una fila que se abre. */
@Composable
private fun FilaJuntos(r: Renglon.Juntos, m: ManosAgenda) {
    var abierto by rememberSaveable(r.clave) { mutableStateOf(false) }
    val c = Orbita.colores
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().placa(Orbita.formas.r(20), c.superficie).clickable(onClickLabel = if (abierto) "Juntar" else "Ver todo") { abierto = !abierto }
                .semantics { stateDescription = if (abierto) "Abierto" else "Cerrado" }.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Texto(r.titulo, tam = 14, peso = FontWeight.SemiBold, lineas = 1)
            Gris(r.resumen, Modifier.weight(1f), tam = 13, lineas = 1, alineado = TextAlign.End)
            Icono(if (abierto) "subir_uno" else "abajo", tam = 18.dp, color = c.tinta)
        }
        AnimatedVisibility(abierto) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { r.lista.forEach { FilaCosa(Renglon.Cosa(it, pasado = true), m) } }
        }
    }
}

/** El trabajo, u otro horario largo, con lo que pasa adentro. */
@Composable
private fun BloqueZona(r: Renglon.Zona, m: ManosAgenda) {
    val c = Orbita.colores
    val e = r.e
    val color = colorDe(e)
    val fondo = if (c.vidrio) Color(Vidrio.tinte(color.toArgb(), c.oscuro)).let { it.copy(alpha = it.alpha * 0.75f) } else color.copy(alpha = 0.13f).compositeOver(c.superficie)
    Column(Modifier.fillMaxWidth().placa(Orbita.formas.r(28), fondo, sombra = true).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(Orbita.formas.r(16)).clickable { m.abrir(e) }.heightIn(min = 48.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CuadroFijo(e.icono, color)
            Column(Modifier.weight(1f)) {
                Titulo(e.titulo, 19, lineas = 1)
                Gris(listOf(Fechas.rango(e.inicio, e.fin), e.nota).filter { it.isNotEmpty() }.joinToString(", "), tam = 13, lineas = 1)
            }
            val falta = m.ahora?.takeIf { it < e.fin }?.let { Frases.falta(e, it).mayuscula() }
            if (falta != null) Texto(falta, tam = 14, peso = FontWeight.Bold, lineas = 1)
        }
        r.dentro.forEach { RenglonAgenda(it, m) }
    }
}

/** La línea de la hora. Al tocar lo que queda libre se agrega una tarea a esa hora. */
@Composable
private fun FilaAhora(r: Renglon.Ahora, m: ManosAgenda) {
    val c = Orbita.colores
    val texto = when {
        r.ocupado -> ""
        r.zona != null -> r.libre?.takeIf { it >= 5 }?.let { "${Fechas.duracion(it)} sin ${if (r.zona.tipo == TipoFijo.TRABAJO) "juntas" else "nada"}" }.orEmpty()
        r.libre == null -> "Agregar algo"
        r.libre >= 5 -> Fechas.libre(r.libre)
        else -> ""
    }
    Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(Fechas.hora(r.minuto), Modifier.widthIn(min = 68.dp).padding(end = 10.dp), tam = 14, peso = FontWeight.Bold, alineado = TextAlign.End, lineas = 1)
        Box(Modifier.size(13.dp).clip(Orbita.formas.r(7)).background(c.tinta))
        Box(Modifier.weight(1f).height(3.dp).background(c.tinta))
        if (texto.isNotEmpty()) Box(
            Modifier.clip(Orbita.formas.r(14)).clickable(onClickLabel = "Agregar una tarea a esta hora") { m.agregar(r.minuto) }.heightIn(min = 44.dp).padding(start = 10.dp, end = 2.dp),
            contentAlignment = Alignment.Center,
        ) { Texto(texto, tam = 14, peso = FontWeight.SemiBold, color = c.acento, lineas = 1) }
    }
}

/** Un horario fijo en un día: verlo, cambiarlo, o decir que ese día no va. */
@Composable
fun HojaFijo(e: Elemento, ir: Ir, alCerrar: () -> Unit) {
    val accion = recordarAccion()
    Hoja(alCerrar, e.titulo) {
        Texto("${Fechas.rango(e.inicio, e.fin)}, dura ${Fechas.duracion(e.duracion)}", tam = 17)
        if (e.nota.isNotEmpty()) Gris(e.nota, Modifier.padding(top = 4.dp), tam = 15)
        BotonGrande("Editar horario", { alCerrar(); ir.horario(e.refId) }, Modifier.fillMaxWidth().padding(top = 18.dp), icono = "editar")
        BotonSuave(
            if (e.omitido) "Este día sí va" else "Este día no va", { accion(true) { repo.saltar(e.refId, e.dia, !e.omitido) }; alCerrar() },
            Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Gris(
            when {
                e.omitido || e.tipo == TipoFijo.OTRO -> ""
                e.tipo == TipoFijo.TRABAJO -> "Por ejemplo, si es tu día libre. "
                else -> "Por ejemplo, si no hay clase. "
            } + "Las demás semanas siguen igual.",
            Modifier.padding(top = 8.dp),
        )
    }
}

private object Muestra {
    private fun fijo(clave: String, titulo: String, inicio: Int, color: Int) =
        Elemento(clave, Origen.FIJO, Forma.BLOQUE, titulo, inicio, inicio + 90, color, true, tipo = TipoFijo.CLASE)

    private fun habito(clave: String, titulo: String, a: Int, b: Int, color: Int, hecho: Boolean = false) =
        Elemento(clave, Origen.HABITO, Forma.FRANJA, titulo, a, b, color, true, hecho = hecho, refId = clave.hashCode().toLong())

    val elementos = listOf(
        habito("a", "Practicar inglés", 360, 720, 5, hecho = true), habito("b", "Meditar", 360, 720, 0), fijo("c", "Cálculo", 420, 1), fijo("d", "Física", 510, 4),
        habito("e", "Hacer ejercicio", 720, 1200, 3), fijo("f", "Programación", 900, 0),
    )
    val sueltos = Sueltos(listOf(Suelto(Elemento("g", Origen.HABITO, Forma.PUNTO, "Tomar agua", 0, 0, 5, true), true)))
}

/** Cómo se acomoda la agenda, con un día de muestra que cambia al elegir. */
@Composable
fun PantallaOpcionesAgenda(ir: Ir) {
    val app = LocalContext.current.orbita
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val op = OpcionesAgenda(aj.agendaPasado, aj.agendaJuntar, aj.agendaSinHora)
    val muestra = remember(op) { Agenda.armar(Muestra.elementos, Muestra.sueltos, 14 * 60, op).filter { it !is Renglon.Encabezado } }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Encabezado("Tu agenda", ir::atras)
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 28.dp)) {
            Tarjeta(Modifier.fillMaxWidth().heightIn(min = 356.dp), radio = 26) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    muestra.forEach { r ->
                        when (r) {
                            is Renglon.Ahora -> Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                                Texto(Fechas.hora(r.minuto), Modifier.width(68.dp).padding(end = 10.dp), tam = 13, peso = FontWeight.Bold, alineado = TextAlign.End, lineas = 1)
                                Box(Modifier.size(11.dp).clip(Orbita.formas.r(6)).background(c.tinta))
                                Box(Modifier.weight(1f).height(3.dp).background(c.tinta))
                            }
                            is Renglon.Juntos -> FilaMuestra("Antes", r.resumen, null, true)
                            is Renglon.Cosa -> FilaMuestra(
                                if (!r.conHora && r.e.forma == Forma.PUNTO) "Sin hora" else if (r.e.forma == Forma.FRANJA) Frases.parteCorta(r.e.inicio, r.e.fin) else Fechas.hora(r.e.inicio),
                                r.e.titulo + if (r.aunPuedes) ", aún puedes" else if (r.e.hecho) ", hecho" else "", c.tono(r.e.color), r.pasado && !r.aunPuedes,
                            )
                            else -> Unit
                        }
                    }
                }
            }
            Etiqueta("Lo que ya pasó", Modifier.padding(top = 18.dp, bottom = 8.dp))
            Segmentos(listOf("Arriba", "Al final", "Lo que falta"), aj.agendaPasado.ordinal, { i -> app.ajustes.cambiar { it.copy(agendaPasado = LugarPasado.entries[i]) } }, Modifier.fillMaxWidth())
            Gris(
                when (aj.agendaPasado) {
                    LugarPasado.ARRIBA -> "Va encima de la hora actual."
                    LugarPasado.FINAL -> "Va hasta abajo, para empezar por lo que sigue."
                    LugarPasado.FALTA -> "Solo se ve lo que no has hecho."
                },
                Modifier.padding(top = 6.dp),
            )
            if (aj.agendaPasado != LugarPasado.FALTA) FilaConInterruptor(
                "Juntar lo hecho en una fila", aj.agendaJuntar, { si -> app.ajustes.cambiar { it.copy(agendaJuntar = si) } }, Modifier.padding(top = 8.dp),
                nota = "Lo que te faltó siempre queda a la vista",
            )
            Etiqueta("Lo que no tiene hora", Modifier.padding(top = 18.dp, bottom = 8.dp))
            Segmentos(listOf("Después", "Junto a la línea", "Ocultar"), aj.agendaSinHora.ordinal, { i -> app.ajustes.cambiar { it.copy(agendaSinHora = LugarSinHora.entries[i]) } }, Modifier.fillMaxWidth())
            Gris(
                when (aj.agendaSinHora) {
                    LugarSinHora.DESPUES -> "Va debajo de lo que sí tiene hora."
                    LugarSinHora.JUNTO -> "Queda justo debajo de la hora actual."
                    LugarSinHora.OCULTAR -> "Solo lo verás en Hoy, Hábitos y Tareas."
                },
                Modifier.padding(top = 6.dp),
            )
            val cuantos = LocalDatos.current.fijos.size
            Fila("Horarios fijos", Modifier.padding(top = 14.dp), nota = if (cuantos == 0) "Clases, trabajo y lo que se repite cada semana" else if (cuantos == 1) "Tienes 1" else "Tienes $cuantos", icono = "repetir", alTocar = { ir.principal("semana") }) {
                Icono("adelante", tam = 18.dp, color = c.gris)
            }
            Fila("Calendario del teléfono", nota = if (aj.calendario && app.calendario.permitido()) "Tus eventos se leen de ahí" else "Aún no está conectado", icono = "calendario", alTocar = { ir.a("calendarios") }) {
                Icono("adelante", tam = 18.dp, color = c.gris)
            }
        }
    }
}

@Composable
private fun FilaMuestra(hora: String, texto: String, color: Color?, apagada: Boolean) {
    Row(Modifier.fillMaxWidth().alpha(if (apagada) 0.7f else 1f), verticalAlignment = Alignment.CenterVertically) {
        HoraAgenda(hora)
        Box(Modifier.weight(1f).clip(Orbita.formas.r(13)).background(color?.copy(alpha = 0.22f) ?: Orbita.colores.alta).heightIn(min = 36.dp).padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
            Texto(texto, tam = 14, peso = FontWeight.SemiBold, lineas = 1)
        }
    }
}
