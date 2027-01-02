package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.LugarSinHora
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.MedidasDia
import com.edwardgmx.orbita.dominio.Medido
import com.edwardgmx.orbita.dominio.MomentoAgenda
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Pieza
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa
import com.edwardgmx.orbita.ui.tema.recordarCapas
import com.edwardgmx.orbita.ui.tema.vidrioLleno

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

/** El color de algo, legible sobre el fondo: el suyo, el de su calendario, o tinta si es una tarea. */
@Composable
fun colorDe(e: Elemento): Color = when {
    e.origen == Origen.TAREA -> Orbita.colores.tinta
    e.dePaleta -> Orbita.colores.tono(e.color)
    else -> Color(ColoresReloj.OSCURO.bloque(e))
}

/** El mismo color en pastel, para pintar. */
fun vivo(e: Elemento): Color = Color(ColoresReloj.OSCURO.bloque(if (e.origen == Origen.TAREA) e.copy(origen = Origen.HABITO, dePaleta = true, color = 11) else e))

/** Tinta para el icono que va sobre [colorDe]. */
@Composable
fun sobreColor(e: Elemento): Color = if (e.origen == Origen.TAREA) Orbita.colores.fondo.copy(alpha = 1f) else if (e.dePaleta) Orbita.colores.sobreTono else Color(0xFF101415)

/** El cuadro de un horario fijo: su icono de color sobre el mismo color, más suave. */
@Composable
fun CuadroFijo(icono: String, color: Color, tam: Int = 40) = Box(
    Modifier.size(tam.dp).clip(Orbita.formas.r(13)).background(color.copy(alpha = if (Orbita.colores.oscuro) 0.24f else 0.16f)), contentAlignment = Alignment.Center,
) { Icono(icono, tam = (tam * 0.54f).dp, color = color) }

/** El icono de algo en un cuadro de su color. */
@Composable
private fun Cuadro(e: Elemento, tam: Dp, radio: Int, modifier: Modifier = Modifier) = Box(
    modifier.size(tam).clip(Orbita.formas.r(radio)).background(colorDe(e)), contentAlignment = Alignment.Center,
) { Icono(e.icono, tam = tam * 0.56f, color = sobreColor(e)) }

/** La hora, qué se está haciendo y qué sigue. Abajo, los hábitos que se pueden hacer ahora. [quedan] dice si falta algún hábito de hoy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CuadroAhora(x: MomentoAgenda, habitos: List<Elemento>, quedan: Boolean, ahora: Int, m: ManosAgenda) {
    val c = Orbita.colores
    val capas = recordarCapas()
    val a = x.actual
    val s = x.sigue
    val va = a?.let(::vivo)
    val vs = s?.let(::vivo)
    val fondo = when {
        va != null -> Brush.horizontalGradient(0f to capas.cuadro(va, 0.34f), 0.48f to capas.cuadro(va, 0.29f), 1f to capas.cuadro(vs ?: va, 0.32f))
        vs != null -> Brush.horizontalGradient(0.34f to capas.cuadro(vs, 0f), 0.68f to capas.cuadro(vs, 0.17f), 1f to capas.cuadro(vs, 0.34f))
        else -> SolidColor(capas.neutra())
    }
    Column(Modifier.fillMaxWidth().vidrioLleno(Orbita.formas.r(26), fondo, sombra = true, filo = va?.copy(alpha = 0.55f)).padding(horizontal = 12.dp).padding(top = 9.dp, bottom = if (habitos.isEmpty()) 10.dp else 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.weight(1f).then(if (a != null) Modifier.clip(Orbita.formas.r(15)).clickable { m.abrir(a) } else Modifier.padding(start = 2.dp)),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (a != null) Box(Modifier.padding(end = 2.dp, bottom = 2.dp)) {
                    Cuadro(a, 44.dp, 15)
                    // Algo que pasa dentro de otra cosa, como una llamada en el trabajo, lleva su icono en la esquina.
                    x.afuera?.let { Box(Modifier.align(Alignment.BottomEnd).offset(5.dp, 5.dp).clip(Orbita.formas.r(9)).background(capas.neutra()).padding(2.dp)) { Cuadro(it, 21.dp, 7) } }
                }
                Column(Modifier.weight(1f)) {
                    Titulo(Fechas.hora(ahora), 25, lineas = 1)
                    Texto(a?.titulo ?: if (s == null && !quedan) "Nada más por hoy" else "Libre", tam = 15, peso = FontWeight.Bold, lineas = 1)
                    if (a != null) Texto(
                        if (a.medido?.vivo == true) "${if (a.medido.detenido(ahora)) "En pausa," else "Llevas"} ${a.medido.total}" else Fechas.conVerbo("Queda", a.fin - ahora, breve = true), tam = 13, peso = FontWeight.Medium, lineas = 1)
                }
            }
            if (s != null) Row(Modifier.clip(Orbita.formas.r(13)).clickable { m.abrir(s) }.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.widthIn(max = 124.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)), horizontalAlignment = Alignment.End) {
                    Texto("Sigue", Modifier.heightIn(min = 27.dp).padding(top = 6.dp), tam = 13, peso = FontWeight.Medium, lineas = 1)
                    Texto(s.titulo, tam = 15, peso = FontWeight.Bold, lineas = 1)
                    Texto("En ${Fechas.breve(x.sigueA - ahora)}", tam = 13, peso = FontWeight.Medium, lineas = 1)
                }
                Cuadro(s, 38.dp, 13)
            }
        }
        if (habitos.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            habitos.forEach { e ->
                Row(
                    Modifier.clip(Orbita.formas.r(12)).clickable(role = Role.Checkbox) { m.marcar(e) }.alpha(if (e.hecho) 0.62f else 1f).heightIn(min = 44.dp)
                        .semantics { contentDescription = "${if (e.hecho) "Desmarcar" else "Marcar"} ${e.titulo}, de este momento" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icono(if (e.hecho) "marca" else e.icono, tam = 20.dp, color = colorDe(e), grosor = if (e.hecho) 3f else 2f)
                    Texto(e.titulo, tam = 14, peso = FontWeight.SemiBold, lineas = 1)
                }
            }
        }
    }
}

/** Una tarjeta con varias cosas para marcar. Se abre y se cierra tocando su título. */
@Composable
fun SeccionAgenda(titulo: String, pendientes: Int, lista: List<Elemento>, m: ManosAgenda, abierta: Boolean, alAbrir: (Boolean) -> Unit, mas: Int = 0) {
    val c = Orbita.colores
    Column(Modifier.fillMaxWidth().placa(Orbita.formas.r(24), c.superficie, sombra = true)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = if (abierta) "Cerrar" else "Abrir") { alAbrir(!abierta) }.semantics { stateDescription = if (abierta) "Abierto" else "Cerrado" }
                .heightIn(min = 48.dp).padding(start = 14.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Titulo(titulo, 17, Modifier.weight(1f), lineas = 1)
            Gris(if (pendientes == 0) "Todo listo" else if (pendientes == 1) "1 pendiente" else "$pendientes pendientes", tam = 13, lineas = 1)
            Icono(if (abierta) "subir_uno" else "abajo", tam = 18.dp, color = c.tinta, grosor = 2.2f)
        }
        AnimatedVisibility(abierta) {
            Column(Modifier.padding(start = 6.dp, end = 6.dp, bottom = 7.dp)) {
                lista.forEach { e -> FilaSuelta(e, m) }
                if (mas > 0) BotonSuave(if (mas == 1) "Ver 1 tarea más" else "Ver $mas tareas más", m.verTareas, Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 3.dp), tam = 15)
            }
        }
    }
}

@Composable
private fun FilaSuelta(e: Elemento, m: ManosAgenda) {
    val rango = e.forma == Forma.FRANJA
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(Orbita.formas.r(14)).clickable { m.abrir(e) }.alpha(if (e.hecho) 0.62f else 1f).heightIn(min = 46.dp).padding(start = 8.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (rango) Aro(e, 32.dp) else Cuadro(e, 32.dp, 11)
            Column(Modifier.weight(1f)) {
                Texto(e.titulo, tam = 15, peso = FontWeight.SemiBold, lineas = 1)
                val nota = if (rango && e.hasta > 0) e.nota else if (rango) listOf(e.nota, Frases.parte(e.inicio, e.fin).replaceFirstChar { it.lowercaseChar() }).filter { it.isNotEmpty() }.joinToString(", ").mayuscula() else if (e.hecho && e.nota.isEmpty()) "Hecho" else e.nota
                if (nota.isNotEmpty()) Gris(nota, tam = 13, lineas = 1)
            }
        }
        if (m.seMarca(e)) BotonMarca(e, m, 32.dp, 29.dp, Modifier.size(46.dp))
    }
}

/** Un hábito que no tiene hora exacta: su icono en un círculo, lleno cuando ya se hizo. */
@Composable
fun Aro(e: Elemento, tam: Dp) {
    val c = Orbita.colores
    val color = colorDe(e)
    if (e.hecho) Box(Modifier.size(tam).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { Icono("marca", tam = tam * 0.54f, color = sobreColor(e), grosor = 3f) }
    else Box(
        Modifier.size(tam).clip(CircleShape).background(if (c.oscuro) Color(0x590A121A) else Color(0x66FFFFFF)).border(2.dp, color, CircleShape), contentAlignment = Alignment.Center,
    ) { Icono(e.icono, tam = tam * 0.54f, color = color, grosor = 2.1f) }
}

/** La casilla de la agenda. Se toca más de lo que se ve. */
@Composable
fun BotonMarca(e: Elemento, m: ManosAgenda, ancho: Dp, alto: Dp, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    val suma = !e.hecho && m.suma(e)
    Box(
        modifier.clip(Orbita.formas.r(14)).clickable(role = Role.Button) { m.marcar(e) }
            .semantics { contentDescription = "${if (e.hecho) "Desmarcar" else if (suma) "Sumar a" else "Marcar"} ${e.titulo}" },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(ancho, alto).placa(Orbita.formas.r(10), if (e.hecho) (if (e.dePaleta) colorDe(e) else c.acento) else c.alta), contentAlignment = Alignment.Center) {
            Icono(if (suma) "mas" else "marca", tam = alto * 0.58f, color = if (!e.hecho) c.tinta else if (e.dePaleta) c.sobreTono else c.sobreAcento, grosor = 2.6f)
        }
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

/** Una clase o un trabajo que ese día no va. Queda a la mano por si al final sí. */
@Composable
fun FilaOmitido(e: Elemento, m: ManosAgenda) {
    val c = Orbita.colores
    Row(
        Modifier.fillMaxWidth().placa(Orbita.formas.r(20), c.superficie).clickable { m.abrir(e) }.alpha(0.75f).heightIn(min = 52.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        CuadroFijo(e.icono, colorDe(e), 34)
        Column(Modifier.weight(1f)) {
            Texto(e.titulo, tam = 15, peso = FontWeight.SemiBold, lineas = 1, tachado = true)
            Gris("Este día no va", tam = 13, lineas = 1)
        }
        Gris(Fechas.rango(e.inicio, e.fin), tam = 13, lineas = 1)
    }
}

/** Lo que se puede cambiar de la agenda. */
@Composable
fun PantallaOpcionesAgenda(ir: Ir) {
    val app = LocalContext.current.orbita
    val aj = Orbita.ajustes
    val c = Orbita.colores
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Encabezado("Tu agenda", ir::atras)
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 28.dp)) {
            FilaConInterruptor(
                "Lo que no tiene hora", aj.agendaSinHora != LugarSinHora.OCULTAR,
                { si -> app.ajustes.cambiar { it.copy(agendaSinHora = if (si) LugarSinHora.DESPUES else LugarSinHora.OCULTAR) } },
                nota = "Hábitos y tareas para cualquier momento, antes del horario",
            )
            FilaConInterruptor(
                "Mostrar el tiempo medido", aj.agendaMedido, { si -> app.ajustes.cambiar { it.copy(agendaMedido = si) } },
                nota = if (aj.agendaMedido) "Ves tus ratos, sus pausas y lo que llevas" else "Una sola tarjeta por hábito, sin pausas",
            )
            Texto("Así se ve tu día", Modifier.padding(top = 10.dp, bottom = 8.dp), tam = 14, peso = FontWeight.SemiBold)
            MuestraAgenda(aj.agendaMedido)
            Gris("Cambiarlo no borra nada. Toca una tarjeta para ver sus ratos.", Modifier.padding(top = 8.dp), tam = 14)
            Titulo("Cómo se acomoda", 18, Modifier.padding(top = 18.dp, bottom = 4.dp))
            Nota("repetir", "Los hábitos de la mañana, la tarde o la noche se mueven con la hora. Van enfrente si caben, después de lo que sigue si no, y al final se quedan atrás.")
            Nota("pasos", "La línea de color de la derecha dice hasta cuándo puedes hacer cada uno.")
            Nota("historial", "Lo que ya pasó se junta en «Antes». Tócalo para ver el día completo.")
            Nota("mas", "Toca un espacio vacío del horario para agregar una tarea a esa hora.")
            val cuantos = LocalDatos.current.fijos.size
            Titulo("De dónde sale", 18, Modifier.padding(top = 18.dp, bottom = 2.dp))
            Fila("Horarios fijos", nota = if (cuantos == 0) "Clases, trabajo y lo que se repite cada semana" else if (cuantos == 1) "Tienes 1" else "Tienes $cuantos", icono = "repetir", alTocar = { ir.principal("semana") }) {
                Icono("adelante", tam = 18.dp, color = c.gris)
            }
            Fila("Calendario del teléfono", nota = if (aj.calendario && app.calendario.permitido()) "Tus eventos se leen de ahí" else "Aún no está conectado", icono = "calendario", alTocar = { ir.a("calendarios") }) {
                Icono("adelante", tam = 18.dp, color = c.gris)
            }
        }
    }
}

/** Un pedazo de un día inventado, dibujado con las mismas tarjetas de la agenda. */
@Composable
private fun MuestraAgenda(detallada: Boolean) {
    val c = Orbita.colores
    val capas = recordarCapas()
    val medidas = MedidasDia.conLetra(LocalDensity.current.fontScale)
    val letra = medidas.minimo / 36f
    val manos = remember { ManosAgenda(null, {}, { false }, { false }, {}, {}, {}) }
    fun h(hora: Int, min: Int) = hora * 60 + min
    fun hecho(n: String, icono: String, color: Int, x: Medido) = Elemento(n, Origen.HABITO, Forma.BLOQUE, n, x.inicio, x.fin, color, true, icono, hecho = true, medido = x)
    val falta = Elemento("falta", Origen.HABITO, Forma.FRANJA, "Practicar inglés", h(17, 36), h(18, 0), 1, true, "audifonos", nota = "Faltan 10 min", hasta = MINUTOS_DIA)
    val estudiar = Medido(listOf(h(12, 50) to h(13, 20), h(13, 40) to h(14, 10)), 3600, detalle = detallada)
    val ingles = Medido(listOf(h(16, 40) to h(16, 45), h(17, 15) to h(17, 20)), 600, parcial = true)
    val lista = if (detallada) listOf(hecho("Estudiar", "graduacion", 2, estudiar), hecho("Practicar inglés", "audifonos", 1, ingles), falta) else listOf(hecho("Estudiar", "graduacion", 2, estudiar), falta)
    Column(
        Modifier.fillMaxWidth().placa(Orbita.formas.r(26), c.superficie, sombra = true).padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 12.dp).clearAndSetSemantics {
            contentDescription = if (detallada) "Ejemplo: Estudiar, 1 hora en 1 hora 20. Practicar inglés, 10 minutos en 40, y aparte los 10 que faltan."
            else "Ejemplo: Estudiar, 1 hora. Practicar inglés, faltan 10 minutos."
        },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (e in lista) key(e.clave) {
            val alto = if (detallada && e.medido != null) 56 * letra else 38 * letra
            Row(Modifier.fillMaxWidth().height(alto.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Texto(Fechas.horaSola(e.inicio), Modifier.width((46 * letra).dp).padding(top = 9.dp), tam = 13, peso = FontWeight.Medium, color = c.gris, alineado = TextAlign.End, lineas = 1)
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) { TarjetaPieza(Pieza(e, 0f, alto), maxWidth, medidas, letra, capas, manos) }
            }
        }
    }
}

@Composable
private fun Nota(icono: String, texto: String) = Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    Icono(icono, Modifier.padding(top = 1.dp), tam = 20.dp, color = Orbita.colores.acento)
    Texto(texto, Modifier.weight(1f), tam = 15, color = Orbita.colores.media)
}

/** El renglón «Todo el día» del calendario. */
@Composable
fun HoraAgenda(texto: String, modifier: Modifier = Modifier) = Texto(
    texto, modifier.width(68.dp).padding(end = 10.dp), tam = 13, peso = FontWeight.Medium, color = Orbita.colores.gris, alineado = TextAlign.End, lineas = 2,
)
