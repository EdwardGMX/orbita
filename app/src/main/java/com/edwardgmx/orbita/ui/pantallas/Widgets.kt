package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Tema
import com.edwardgmx.orbita.dominio.Ejemplo
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Fijos
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.reloj.LetrasPintor
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Ficha
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.widgets.DatosWidget
import com.edwardgmx.orbita.widgets.Escena
import com.edwardgmx.orbita.widgets.Lapiz
import com.edwardgmx.orbita.widgets.OpcionesWidget
import com.edwardgmx.orbita.widgets.Pide
import com.edwardgmx.orbita.widgets.TipoWidget
import com.edwardgmx.orbita.widgets.Widgets
import com.edwardgmx.orbita.widgets.ejemplo
import com.edwardgmx.orbita.widgets.fijarWidget
import com.edwardgmx.orbita.datos.Estilo
import com.edwardgmx.orbita.datos.ModoHorario

/** Lo guardado, o datos de muestra si todavía no hay con qué llenar el widget. */
private fun conMuestra(tipo: TipoWidget, op: OpcionesWidget, d: Datos, hoy: Long): Datos = when {
    tipo == TipoWidget.HORARIO || tipo == TipoWidget.PROXIMA -> if (Fijos.proximo(d, hoy, 0) == null) Ejemplo.conHorarios(d) else d
    d.activos.none(tipo::sirve) -> Ejemplo.datos(hoy)
    tipo == TipoWidget.PARTES -> if (d.activos.none { it.modo == ModoHorario.PARTE }) Ejemplo.conPartes(Ejemplo.datos(hoy), hoy) else d
    tipo == TipoWidget.EN_QUE -> if (Estadisticas.limites(op.periodo ?: Periodo.SEMANA, hoy).let { (a, b) -> Estadisticas.tiempos(d, a, b) }.isEmpty()) Ejemplo.datos(hoy) else d
    tipo == TipoWidget.CAMBIOS -> if (Estadisticas.cambios(d, op.periodo ?: Periodo.MES, hoy).isEmpty()) Ejemplo.datos(hoy) else d
    else -> d
}

/** El widget dibujado igual que en la pantalla de inicio. Si faltan hábitos, usa datos de muestra. */
@Composable
fun MuestraWidget(tipo: TipoWidget, op: OpcionesWidget, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val d = LocalDatos.current
    val ahora = LocalAhora.current
    val aj = Orbita.ajustes
    val eventos = recordarEventos(ahora.dia, ahora.dia + 1)
    val tiempo by ctx.orbita.cronometro.estado.collectAsStateWithLifecycle()
    val datos = remember(d, tipo, ahora.dia, op.periodo) { conMuestra(tipo, op, d, ahora.dia) }
    val x = remember(datos, eventos, ahora, aj, tiempo) { DatosWidget(datos, eventos, ahora.dia, ahora.minuto, aj, tiempo) }
    val letras = remember(aj.letra) { LetrasPintor.de(ctx, aj.letra) }
    val colores = Widgets.colores(ctx, op, aj)
    val (w, h) = tipo.ejemplo()
    Canvas(modifier.aspectRatio(w / h).semantics { contentDescription = "Muestra de ${tipo.nombre}" }) {
        drawIntoCanvas {
            val c = it.nativeCanvas
            c.save()
            c.scale(size.width / w, size.width / w)
            Escena(tipo, Lapiz(c, letras), w, h, x, op, colores, vista = true).pintar()
            c.restore()
        }
    }
}

private val GRUPOS = listOf(
    "Reloj y agenda" to listOf(TipoWidget.RELOJ, TipoWidget.RELOJ_CHICO, TipoWidget.AVANCE, TipoWidget.RELOJ_SIGUIENTE, TipoWidget.SIGUIENTE, TipoWidget.AGENDA_HORA, TipoWidget.PARTES, TipoWidget.AGENDA, TipoWidget.SIN_HORA),
    "Clases y trabajo" to listOf(TipoWidget.HORARIO, TipoWidget.PROXIMA),
    "Todos tus hábitos" to listOf(TipoWidget.LISTA, TipoWidget.SEMANA, TipoWidget.CONSTANCIA, TipoWidget.AVANCES, TipoWidget.CAMBIOS),
    "Un hábito" to listOf(TipoWidget.SI_NO, TipoWidget.MEDIBLE, TipoWidget.RAPIDO, TipoWidget.TARJETA, TipoWidget.MES, TipoWidget.MEDICION, TipoWidget.RACHA),
    "Tiempo, tareas y atajos" to listOf(TipoWidget.CRONOMETRO, TipoWidget.INICIAR, TipoWidget.EN_QUE, TipoWidget.TIEMPO, TipoWidget.TAREAS, TipoWidget.AGREGAR),
)

/** Junta los de dos columnas para que no quede medio renglón vacío. */
private fun renglones(l: List<TipoWidget>): List<List<TipoWidget>> {
    val salida = mutableListOf<MutableList<TipoWidget>>()
    for (t in l) {
        val ultimo = salida.lastOrNull()
        if (t.columnas <= 2 && ultimo != null && ultimo.size == 1 && ultimo[0].columnas <= 2) ultimo += t else salida += mutableListOf(t)
    }
    return salida
}

@Composable
fun PantallaWidgets(ir: Ir) {
    var elegido by remember { mutableStateOf<TipoWidget?>(null) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Widgets", ir::atras)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item { Texto("Toca uno para elegir cómo se ve y agregarlo a tu pantalla de inicio.", color = Orbita.colores.media) }
            GRUPOS.forEach { (nombre, tipos) ->
                item(key = nombre) { Titulo(nombre, 20, Modifier.padding(top = 10.dp)) }
                renglones(tipos).forEach { fila ->
                    item(key = fila.first().name) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            fila.forEach { t ->
                                Column(Modifier.weight(1f)) {
                                    Escaparate(Modifier.clickable(onClickLabel = "Agregar") { elegido = t }) { MuestraWidget(t, OpcionesWidget(), Modifier.fillMaxWidth()) }
                                    Texto(t.nombre, Modifier.padding(top = 8.dp), tam = 15, peso = FontWeight.SemiBold, lineas = 1)
                                    Gris("${t.nota}, ${t.columnas}×${t.filas}", tam = 13, lineas = 2)
                                }
                            }
                            if (fila.size == 1 && fila[0].columnas <= 2) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    elegido?.let { t -> HojaAgregar(t) { elegido = null } }
}

@Composable
private fun HojaAgregar(tipo: TipoWidget, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    var op by remember { mutableStateOf(OpcionesWidget()) }
    var sinAyuda by remember { mutableStateOf(false) }
    Hoja(alCerrar, tipo.nombre) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            MuestraGrande(tipo, op)
            OpcionesDelWidget(tipo, op, Orbita.colores.alta) { op = it }
        }
        Spacer(Modifier.height(16.dp))
        if (sinAyuda) Texto("Tu pantalla de inicio no deja agregarlo desde aquí. Mantén presionado un espacio vacío, toca Widgets y busca Órbita.", color = Orbita.colores.media)
        else BotonGrande("Agregar a la pantalla de inicio", { if (fijarWidget(ctx, tipo, op)) alCerrar() else sinAyuda = true }, Modifier.fillMaxWidth(), icono = "mas")
    }
}

/** Un fondo como el de una pantalla de inicio, para que se noten las orillas del widget. */
@Composable
private fun Escaparate(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(Orbita.formas.r(30)).background(if (Orbita.colores.oscuro) Color(0xFF2D4A47) else Color(0xFFB9CEC7)).then(modifier).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) { contenido() }
}

@Composable
private fun MuestraGrande(tipo: TipoWidget, op: OpcionesWidget) {
    Escaparate {
        MuestraWidget(tipo, op, Modifier.widthIn(max = if (tipo.columnas <= 2) 172.dp else if (tipo.filas >= 4) 232.dp else 360.dp).fillMaxWidth())
    }
}

/** Lo que se puede cambiar de un widget. Cada uno guarda lo suyo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpcionesDelWidget(tipo: TipoWidget, op: OpcionesWidget, pista: Color = Orbita.colores.superficie, alCambiar: (OpcionesWidget) -> Unit) {
    val d = LocalDatos.current
    val c = Orbita.colores
    if (tipo.pide == Pide.HABITO || tipo.pide == Pide.HABITO_OPCIONAL) {
        val posibles = d.activos.filter(tipo::sirve)
        Etiqueta("Hábito", Modifier.padding(top = 18.dp, bottom = 8.dp))
        if (posibles.isEmpty()) Gris("Todavía no tienes un hábito que sirva aquí. Créalo y el widget lo tomará.", tam = 15)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tipo.pide == Pide.HABITO_OPCIONAL) Ficha("Todos", op.habito == 0L, { alCambiar(op.copy(habito = 0)) })
            posibles.forEachIndexed { i, h ->
                val si = op.habito == h.id || op.habito == 0L && i == 0 && tipo.pide == Pide.HABITO
                Ficha(h.nombre, si, { alCambiar(op.copy(habito = h.id)) }, color = c.tono(h.color), sobre = c.sobreTono)
            }
        }
    }
    if (tipo.pide == Pide.LISTA && d.listas.size > 1) {
        Etiqueta("Lista", Modifier.padding(top = 18.dp, bottom = 8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Ficha("Todas", op.lista == 0L, { alCambiar(op.copy(lista = 0)) })
            d.listas.forEach { l -> Ficha(l.nombre, op.lista == l.id, { alCambiar(op.copy(lista = l.id)) }) }
        }
    }
    if (tipo.periodo != null) {
        Etiqueta("Periodo", Modifier.padding(top = 18.dp, bottom = 8.dp))
        Segmentos(listOf("Semana", "Mes", "Año"), (op.periodo ?: tipo.periodo).ordinal, { alCambiar(op.copy(periodo = Periodo.entries[it])) }, Modifier.fillMaxWidth(), pista = pista)
    }
    if (tipo.conEsfera) {
        Etiqueta("Hábitos sin hora exacta", Modifier.padding(top = 18.dp, bottom = 8.dp))
        val lineas = listOf(null, false, true)
        Segmentos(listOf("Como la app", "Una línea", "Separadas"), lineas.indexOf(op.lineasSeparadas).coerceAtLeast(0), { alCambiar(op.copy(lineasSeparadas = lineas[it])) }, Modifier.fillMaxWidth(), pista = pista)
    }
    Etiqueta("Tema", Modifier.padding(top = 18.dp, bottom = 8.dp))
    val temas = listOf(null, Tema.OSCURO, Tema.CLARO)
    Segmentos(listOf("Como la app", "Oscuro", "Claro"), temas.indexOf(op.tema).coerceAtLeast(0), { alCambiar(op.copy(tema = temas[it])) }, Modifier.fillMaxWidth(), pista = pista)
    Etiqueta("Fondo", Modifier.padding(top = 18.dp, bottom = 8.dp))
    val fondos = listOf(100, 84, 68)
    Segmentos(if (Orbita.ajustes.estilo == Estilo.VIDRIO) listOf("Denso", "Medio", "Ligero") else listOf("Sólido", "Medio", "Tenue"), fondos.indexOf(op.opacidad).coerceAtLeast(0), { alCambiar(op.copy(opacidad = fondos[it])) }, Modifier.fillMaxWidth(), pista = pista)
}

@Composable
fun PantallaConfigurarWidget(tipo: TipoWidget, inicial: OpcionesWidget, alCancelar: () -> Unit, alGuardar: (OpcionesWidget) -> Unit) {
    val d = LocalDatos.current
    var op by remember { mutableStateOf(inicial) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Encabezado(tipo.nombre, alCancelar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp)) {
            MuestraGrande(tipo, op)
            OpcionesDelWidget(tipo, op) { op = it }
            Spacer(Modifier.height(18.dp))
        }
        BotonGrande("Listo", {
            // Se guarda el hábito que se está viendo aunque no se haya tocado ninguno.
            val elegido = if (op.habito == 0L && tipo.pide == Pide.HABITO) d.activos.firstOrNull(tipo::sirve)?.id ?: 0 else op.habito
            alGuardar(op.copy(habito = elegido))
        }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp))
    }
}
