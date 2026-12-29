package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Contorno
import com.edwardgmx.orbita.datos.Letra
import com.edwardgmx.orbita.datos.Seccion
import com.edwardgmx.orbita.datos.Tema
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Division
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Interruptor
import com.edwardgmx.orbita.ui.componentes.RelojVista
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.relojDeHoy
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Formas
import com.edwardgmx.orbita.ui.tema.Letras
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.widgets.TipoWidget
import com.edwardgmx.orbita.ui.tema.placa
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edwardgmx.orbita.datos.Estilo
import com.edwardgmx.orbita.datos.Grosor
import com.edwardgmx.orbita.datos.LuzAmbiental
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.ui.componentes.tinte
import com.edwardgmx.orbita.ui.tema.ConLuz
import kotlin.math.roundToInt

private val NOMBRES_SECCION = mapOf(
    Seccion.RELOJ to "Reloj del día", Seccion.HABITOS to "Tus hábitos", Seccion.SIGUIENTE to "Lo que sigue", Seccion.TAREAS to "Tareas de hoy",
)

@Composable
fun PantallaPersonalizar(ir: Ir) {
    val aj = Orbita.ajustes
    val ahora = LocalAhora.current.minuto
    // Mover la hora solo cambia la luz de esta pantalla, para verla antes.
    var otra by rememberSaveable { mutableIntStateOf(-1) }
    val porHora = aj.estilo == Estilo.VIDRIO && aj.luz == LuzAmbiental.HORA
    ConLuz(minuto = otra.takeIf { it >= 0 && porHora }) { Opciones(ir, if (porHora && otra >= 0) otra else ahora, porHora) { otra = it } }
}

@Composable
private fun Opciones(ir: Ir, minuto: Int, porHora: Boolean, alMover: (Int) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.orbita
    val aj = Orbita.ajustes
    val c = Orbita.colores

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Encabezado("Personalizar", ir::atras)
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 28.dp)) {
            Muestra(minuto)

            Etiqueta("Estilo", Modifier.padding(top = 18.dp, bottom = 8.dp))
            Segmentos(listOf("Sólido", "Vidrio"), aj.estilo.ordinal, { i -> app.ajustes.cambiar { it.copy(estilo = Estilo.entries[i]) } }, Modifier.fillMaxWidth())
            if (aj.estilo == Estilo.VIDRIO) {
                Etiqueta("Grosor del vidrio", Modifier.padding(top = 14.dp, bottom = 8.dp))
                Segmentos(listOf("Ligero", "Medio", "Denso"), aj.grosor.ordinal, { i -> app.ajustes.cambiar { it.copy(grosor = Grosor.entries[i]) } }, Modifier.fillMaxWidth())
                Etiqueta("Luz ambiental", Modifier.padding(top = 14.dp, bottom = 8.dp))
                Segmentos(listOf("Según la hora", "Mi color", "Apagada"), aj.luz.ordinal, { i -> app.ajustes.cambiar { it.copy(luz = LuzAmbiental.entries[i]) } }, Modifier.fillMaxWidth())
                Gris(
                    when (aj.luz) {
                        LuzAmbiental.HORA -> if (c.oscuro) "Sale del sol de tu reloj: cálida al amanecer, blanca de día y fría en la noche." else "Sale del sol de tu reloj. En el tema claro solo cambia de lado."
                        LuzAmbiental.COLOR -> "Siempre usa tu color principal."
                        LuzAmbiental.APAGADA -> "Fondo neutro, sin color."
                    },
                    Modifier.padding(top = 8.dp),
                )
                if (porHora) {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Texto("Ver la luz de otra hora", Modifier.weight(1f), tam = 15, peso = FontWeight.SemiBold)
                        Texto(Fechas.hora(minuto), tam = 15, peso = FontWeight.SemiBold)
                    }
                    Slider(
                        value = minuto.toFloat(), onValueChange = { alMover((it / 15).roundToInt() * 15) }, valueRange = 0f..1425f,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Hora de la muestra" },
                        colors = SliderDefaults.colors(thumbColor = c.acento, activeTrackColor = c.acento, inactiveTrackColor = c.alta),
                    )
                }
            }

            Etiqueta("Tema", Modifier.padding(top = 18.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val temas = listOf(
                    Triple("Oscuro", Tema.OSCURO, Color(0xFF1A2022) to Color(0xFFF1F5F3)),
                    Triple("Claro", Tema.CLARO, Color(0xFFF3F6F4) to Color(0xFF14201C)),
                    Triple("Automático", Tema.SISTEMA, Color(0xFF39454A) to Color(0xFFF1F5F3)),
                )
                temas.forEach { (nombre, tema, par) ->
                    Cuadro(aj.tema == tema, { app.ajustes.cambiar { it.copy(tema = tema) } }, Modifier.weight(1f), par.first) {
                        Texto(nombre, tam = 14, peso = FontWeight.SemiBold, color = par.second, lineas = 1)
                    }
                }
            }

            Etiqueta("Color principal", Modifier.padding(top = 18.dp, bottom = 2.dp))
            SelectorColor(aj.acento) { i -> app.ajustes.cambiar { it.copy(acento = i) } }

            Etiqueta("Letra y forma", Modifier.padding(top = 14.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Redonda" to Letra.REDONDA, "Clara" to Letra.CLARA, "Clásica" to Letra.CLASICA).forEach { (nombre, l) ->
                    Cuadro(aj.letra == l, { app.ajustes.cambiar { it.copy(letra = l) } }, Modifier.weight(1f)) {
                        Text(nombre, style = Orbita.letras.titulo(17, c.tinta).copy(fontFamily = Letras.familia(l)), maxLines = 1)
                    }
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Suave" to Contorno.SUAVE, "Recta" to Contorno.RECTO, "Píldora" to Contorno.PILDORA).forEach { (nombre, f) ->
                    Cuadro(aj.contorno == f, { app.ajustes.cambiar { it.copy(contorno = f) } }, Modifier.weight(1f), radio = 17 * Formas.factor(f)) {
                        Texto(nombre, tam = 15, peso = FontWeight.SemiBold, lineas = 1)
                    }
                }
            }

            Etiqueta("Qué se ve en Hoy", Modifier.padding(top = 20.dp, bottom = 2.dp))
            aj.secciones.forEachIndexed { i, s ->
                val nombre = NOMBRES_SECCION.getValue(s)
                fun mover(pasos: Int) = app.ajustes.cambiar { a ->
                    val l = a.secciones.toMutableList()
                    val k = l.indexOf(s)
                    if (k + pasos !in l.indices) a else a.copy(secciones = l.apply { removeAt(k); add(k + pasos, s) })
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    BotonIcono("subir_uno", "Subir $nombre", { mover(-1) }, color = c.gris, icono = 18.dp, tam = 40.dp, activo = i > 0)
                    BotonIcono("abajo", "Bajar $nombre", { mover(1) }, color = c.gris, icono = 18.dp, tam = 40.dp, activo = i < aj.secciones.lastIndex)
                    Texto(nombre, Modifier.weight(1f).padding(start = 8.dp), peso = FontWeight.Medium)
                    Interruptor(s !in aj.ocultas, { si -> app.ajustes.cambiar { it.copy(ocultas = if (si) it.ocultas - s else it.ocultas + s) } }, "Mostrar $nombre")
                }
                Division()
            }

            Etiqueta("Reloj y semana", Modifier.padding(top = 20.dp, bottom = 2.dp))
            Fila("Vista del reloj") {
                Segmentos(listOf("12 h", "24 h"), if (aj.reloj12) 0 else 1, { i -> app.ajustes.cambiar { it.copy(reloj12 = i == 0) } }, llenar = false, fuerte = false)
            }
            Fila("La semana empieza en") {
                Segmentos(listOf("Lunes", "Domingo"), if (aj.inicioSemana == 6) 1 else 0, { i -> app.ajustes.cambiar { it.copy(inicioSemana = if (i == 1) 6 else 0) } }, llenar = false, fuerte = false)
            }
            FilaConInterruptor("Vibrar al marcar", aj.vibrar, { si -> app.ajustes.cambiar { it.copy(vibrar = si) } })

            Etiqueta("Más", Modifier.padding(top = 20.dp, bottom = 2.dp))
            Enlace("plan", "Tu agenda", "Dónde va lo que ya pasó y lo que no tiene hora") { ir.a("agenda") }
            Enlace("orbita", "Widgets", "${TipoWidget.entries.size} para tu pantalla de inicio") { ir.a("widgets") }
            Enlace("calendario", "Reloj y calendario", "Calendarios, sueño y qué significa cada marca") { ir.a("calendarios") }
            Enlace("campana", "Recordatorios", "Avisos, sonido y tiempo para posponer") { ir.a("recordatorios") }
            Enlace("archivar", "Hábitos archivados", "Recupera los que guardaste") { ir.a("archivados") }
            Enlace("descargar", "Respaldo", "Guarda o recupera todos tus datos") { ir.a("respaldo") }
            val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
            Gris("Órbita $version. Sin cuentas, sin anuncios y sin internet.", Modifier.padding(top = 18.dp), tam = 13)
        }
    }
}

/** El reloj y dos tarjetas de muestra, que cambian con cada opción. */
@Composable
private fun Muestra(minuto: Int) {
    val d = LocalDatos.current
    val ahora = LocalAhora.current
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val eventos = recordarEventos(ahora.dia, ahora.dia + 1)
    val elementos = remember(d, eventos, ahora.dia) { Dia.conManana(d, eventos, ahora.dia) }
    val borde = Orbita.formas.r(28)
    Row(
        Modifier.fillMaxWidth().then(if (c.vidrio) Modifier.placa(borde, c.superficie, sombra = true) else Modifier.clip(borde).background(if (c.oscuro) c.barra else c.fondo).border(1.dp, c.borde, borde)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RelojVista(relojDeHoy(elementos, minuto, aj.reloj12, aj.sueno(ahora.dia, eventos), c.oscuro), NivelReloj.MINI, Modifier.size(136.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple("Ejercicio", "Hecho", true), Triple("Agua", "1.25 de 2.5 L", false)).forEach { (nombre, nota, listo) ->
                Tarjeta(Modifier.fillMaxWidth(), color = if (listo) tinte(3) else c.superficie, radio = 20, relleno = PaddingValues(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(nombre, style = Orbita.letras.titulo(16), maxLines = 1)
                            Gris(nota, tam = 13, lineas = 1)
                        }
                        Box(Modifier.size(38.dp).placa(Orbita.formas.r(14), if (listo) c.acento else c.alta), contentAlignment = Alignment.Center) {
                            Icono(if (listo) "marca" else "mas", tam = 18.dp, color = if (listo) c.sobreAcento else c.tinta, grosor = 2.6f)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cuadro(elegido: Boolean, alTocar: () -> Unit, modifier: Modifier, fondo: Color = Orbita.colores.superficie, radio: Float = 17 * Orbita.formas.factor, contenido: @Composable () -> Unit) {
    val c = Orbita.colores
    val forma = RoundedCornerShape(radio.dp)
    Box(
        modifier.heightIn(min = 50.dp).placa(forma, fondo).border(2.dp, if (elegido) c.acento else if (fondo == c.fondo) c.borde else Color.Transparent, forma)
            .selectable(selected = elegido, role = Role.RadioButton, onClick = alTocar).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { contenido() }
}

@Composable
private fun Enlace(icono: String, titulo: String, nota: String, alTocar: () -> Unit) =
    Fila(titulo, nota = nota, icono = icono, alTocar = alTocar) { Icono("adelante", tam = 18.dp, color = Orbita.colores.gris) }
