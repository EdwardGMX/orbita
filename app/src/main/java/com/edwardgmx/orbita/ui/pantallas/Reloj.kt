package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.reloj.Centro
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.reloj.EstadoReloj
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.BotonVista
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.RelojVista
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.componentes.relojDeHoy
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import androidx.compose.foundation.layout.PaddingValues
import com.edwardgmx.orbita.ui.tema.Seccion
import com.edwardgmx.orbita.ui.tema.tenue

@Composable
fun PantallaReloj(ir: Ir) {
    val app = LocalContext.current.orbita
    val d = LocalDatos.current
    val ahora = LocalAhora.current
    val aj = Orbita.ajustes
    val c = Orbita.colores
    var corrido by rememberSaveable { mutableLongStateOf(0) }
    val dia = ahora.dia + corrido
    val esHoy = corrido == 0L
    val eventos = recordarEventos(dia, dia + 1)
    val elementos = remember(d, eventos, dia) { Dia.conManana(d, eventos, dia) }
    val sueno = remember(aj, eventos, dia) { aj.sueno(dia, eventos) }
    var elegida by remember(dia) { mutableStateOf<String?>(null) }

    val faltan = remember(d, ahora, aj.inicioSemana) { Dia.restantes(d, ahora.dia, ahora.minuto, aj.inicioSemana) }
    val pendientes = if (esHoy) Dia.pendientes(elementos, ahora.minuto) else elementos.filter { it.inicio < MINUTOS_DIA }
    val principal = elementos.firstOrNull { it.clave == elegida }
        ?: if (esHoy) Dia.enCurso(elementos, ahora.minuto) ?: Dia.siguiente(elementos, ahora.minuto) else null
    val estado = if (esHoy) relojDeHoy(elementos, ahora.minuto, aj.reloj12, sueno, c.oscuro, elegido = elegida, faltan = faltan, unaLinea = !aj.lineasSeparadas)
    else {
        val n = elementos.count { it.inicio < MINUTOS_DIA && it.forma != Forma.FRANJA }
        EstadoReloj(
            ahora = null, elementos = elementos, modo12 = aj.reloj12, sueno = sueno, elegido = elegida, unaLinea = !aj.lineasSeparadas,
            centro = Centro(Fechas.muyCorta(dia), if (n == 0) "Día libre" else if (n == 1) "1 cosa con hora" else "$n cosas con hora"),
        )
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Encabezado("Reloj del día", ir::atras)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BotonIcono("atras", "Día anterior", { corrido-- }, icono = 18.dp, color = c.gris)
            Box(
                Modifier.widthIn(min = 200.dp).clip(Orbita.formas.r(12)).clickable(enabled = !esHoy) { corrido = 0 }.heightIn(min = 40.dp),
                contentAlignment = Alignment.Center,
            ) { Gris(if (esHoy) "Hoy, ${Fechas.larga(dia).lowercase()}" else Fechas.larga(dia)) }
            BotonIcono("adelante", "Día siguiente", { corrido++ }, icono = 18.dp, color = c.gris)
        }
        Box(Modifier.widthIn(max = minOf(440, LocalConfiguration.current.screenHeightDp * 3 / 4).dp).fillMaxWidth().padding(horizontal = 10.dp)) {
            // El botón va en la esquina que deja libre el círculo, un poco más abajo para no tapar los números.
            RelojVista(estado, NivelReloj.COMPLETO, Modifier.fillMaxWidth().padding(bottom = 14.dp)) { e -> elegida = e?.clave }
            BotonVista(aj.reloj12, { doce -> app.ajustes.cambiar { it.copy(reloj12 = doce) } }, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp))
        }
        val conFranjas = elementos.any { it.forma == Forma.FRANJA }
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 24.dp)) {
            if (conFranjas) Segmentos(
                listOf("Una línea", "Líneas separadas"), if (aj.lineasSeparadas) 1 else 0, { i -> app.ajustes.cambiar { it.copy(lineasSeparadas = i == 1) } },
                Modifier.fillMaxWidth().padding(bottom = 10.dp), fuerte = false,
            )
            if (principal != null) {
                TarjetaSiguiente(
                    principal, elementos, sueno, if (esHoy) ahora.minuto else -1,
                    Modifier.clip(Orbita.formas.r(26)).clickable { abrirElemento(principal, d.habito(principal.refId)?.let { Reglas.evaluar(d, it, dia).varios } == true, d, ir) },
                )
            }
            if (elementos.isEmpty()) Vacio("reloj", "Nada con hora", "Pon hora a un hábito o a una tarea, o conecta tu calendario, y lo verás aquí.", accion = "Conectar calendario", alTocar = { ir.a("calendarios") })
            val resto = pendientes.filter { it.clave != principal?.clave }
            val dormir = sueno.hoy(if (esHoy) ahora.minuto else MINUTOS_DIA / 2)?.inicio
            // Mientras se está en el trabajo no hay tiempo libre, aunque no haya nada anotado.
            val ocupado = if (esHoy) elementos.filter { it.fondo && it.inicio <= ahora.minuto }.maxOfOrNull { it.fin } ?: 0 else 0
            val lista: @Composable () -> Unit = { Seguidos(resto, principal, if (esHoy) ahora.minuto else null, dormir, ocupado) { e ->
                if (e.origen == Origen.EVENTO || e.origen == Origen.FIJO) elegida = e.clave
                else abrirElemento(e, d.habito(e.refId)?.let { Reglas.evaluar(d, it, dia).varios } == true, d, ir)
            } }
            if (resto.isEmpty() && (dormir == null || principal == null)) lista() else Seccion(0.dp, relleno = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { lista() }
            if (conFranjas) Claves()
        }
    }
}

/** Cómo distinguir en el reloj lo que tiene una hora exacta de lo que se puede hacer a cierta parte del día. */
@Composable
private fun Claves() {
    val c = Orbita.colores
    Seccion(14.dp, relleno = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
        @Composable
        fun clave(texto: String, dibujo: @Composable () -> Unit) = Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(62.dp), contentAlignment = Alignment.Center) { dibujo() }
            Texto(texto, tam = 15, peso = FontWeight.SemiBold)
        }

        @Composable
        fun linea(icono: String, color: Color, tenue: Float) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(17.dp, 3.dp).clip(RoundedCornerShape(2.dp)).background(color.copy(alpha = tenue)))
            Icono(icono, tam = 17.dp, color = color, grosor = if (tenue < 1f) 3f else 2.2f)
            Box(Modifier.size(17.dp, 3.dp).clip(RoundedCornerShape(2.dp)).background(color.copy(alpha = tenue)))
        }
        clave("Con hora exacta") { Box(Modifier.size(40.dp, 26.dp).clip(RoundedCornerShape(6.dp)).background(c.tono(0)), contentAlignment = Alignment.Center) { Icono("codigo", tam = 17.dp, color = c.sobreTono, grosor = 2.2f) } }
        clave("En la mañana, tarde o noche") { linea("pesa", c.tono(3), 1f) }
        clave("Ya hecho") { linea("marca", c.tono(5), 0.4f) }
    }
}

fun abrirElemento(e: Elemento, varios: Boolean, d: Datos, ir: Ir) {
    when (e.origen) {
        Origen.HABITO -> d.habito(e.refId)?.let { ir.habito(it, varios) }
        Origen.TAREA -> ir.tarea(e.refId)
        Origen.FIJO -> ir.horario(e.refId)
        else -> Unit
    }
}

/** Lista de lo que viene, con el rato libre entre una cosa y otra. */
@Composable
private fun Seguidos(lista: List<Elemento>, primero: Elemento?, ahora: Int?, dormir: Int?, ocupado: Int, alTocar: (Elemento) -> Unit) {
    val c = Orbita.colores
    val colores = ColoresReloj.de(c.oscuro)
    val (deHoy, manana) = lista.partition { it.inicio < MINUTOS_DIA }
    var fin = (primero?.fin ?: ahora)?.let { maxOf(it, ocupado) }
    for (e in deHoy) {
        val libre = fin?.let { e.inicio - it }
        if (e.forma != Forma.FRANJA && libre != null && libre >= 5) {
            Row(Modifier.height(26.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(2.dp, 24.dp).background(c.borde)) }
                Spacer(Modifier.width(12.dp))
                Gris(Fechas.libre(libre), tam = 13)
            }
        }
        if (e.forma != Forma.FRANJA) fin = maxOf(fin ?: e.fin, e.fin)
        FilaElemento(e, Color(colores.marca(e)), ahora, Modifier.clickable { alTocar(e) })
    }
    if (dormir != null && (lista.isNotEmpty() || primero != null)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(14.dp, 34.dp).clip(RoundedCornerShape(7.dp)).background(c.borde)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Texto("Dormir", peso = FontWeight.SemiBold)
                Gris(Fechas.hora(dormir), tam = 13)
            }
            if (ahora != null) Texto("en ${Fechas.duracion(dormir - ahora)}", tam = 14, peso = FontWeight.SemiBold)
        }
    }
    if (manana.isNotEmpty()) {
        Titulo("Mañana", 18, Modifier.padding(top = 16.dp, bottom = 4.dp))
        for (e in manana.take(6)) {
            val visto = e.copy(inicio = e.inicio - MINUTOS_DIA, fin = e.fin - MINUTOS_DIA)
            FilaElemento(visto, Color(colores.marca(e)), null, Modifier.clickable { alTocar(e) })
        }
    }
}

@Composable
fun FilaElemento(e: Elemento, color: Color, ahora: Int?, modifier: Modifier = Modifier) {
    val c = Orbita.colores
    Row(Modifier.fillMaxWidth().clip(Orbita.formas.r(14)).then(modifier).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { Marca(e, color) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Texto(e.titulo, peso = FontWeight.SemiBold, lineas = 1, color = if (e.hecho) c.gris else c.tinta)
            Gris(descripcion(e), tam = 13, lineas = 1)
        }
        Spacer(Modifier.width(10.dp))
        val derecha = when {
            e.hecho -> "hecho"
            ahora == null -> ""
            e.forma == Forma.FRANJA -> Frases.parte(e.inicio, e.fin).lowercase()
            else -> Frases.falta(e, ahora)
        }
        if (derecha.isNotEmpty()) Texto(derecha, tam = 14, peso = FontWeight.SemiBold, lineas = 1)
    }
}

/** La misma forma que tiene en el reloj: bloque, punto, cuadrito o franja. */
@Composable
fun Marca(e: Elemento, color: Color) {
    if (e.forma == Forma.FRANJA && e.origen == Origen.HABITO && e.icono.isNotEmpty()) {
        // Una línea con el icono en medio, igual que en el reloj.
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val raya = Modifier.size(4.dp, 8.dp).clip(RoundedCornerShape(2.dp)).background(color.tenue(if (e.hecho) 0.45f else 1f))
            Box(raya)
            Icono(if (e.hecho) "marca" else e.icono, tam = 17.dp, color = color, grosor = if (e.hecho) 3f else 2.2f)
            Box(raya)
        }
        return
    }
    val punto = e.forma == Forma.PUNTO
    val forma = when {
        punto && e.origen == Origen.TAREA -> RoundedCornerShape(5.dp)
        punto -> RoundedCornerShape(9.dp)
        else -> RoundedCornerShape(7.dp)
    }
    val base = when {
        punto -> Modifier.size(18.dp)
        e.forma == Forma.FRANJA -> Modifier.size(5.dp, 38.dp)
        else -> Modifier.size(14.dp, 38.dp)
    }
    if (punto && !e.hecho) Box(base.border(2.5.dp, color, forma)) else Box(base.clip(forma).background(color.tenue(if (e.hecho) 0.6f else 1f)))
}

fun descripcion(e: Elemento): String = when {
    e.forma == Forma.FRANJA -> listOf(e.nota, "sin hora fija").filter { it.isNotEmpty() }.joinToString(", ")
    e.origen == Origen.TAREA && e.duracion == 0 -> "${Frases.horario(e)}, tarea"
    e.origen == Origen.FIJO -> listOf(Frases.horario(e), e.nota).filter { it.isNotEmpty() }.joinToString(", ")
    e.duracion > 0 -> "${Frases.horario(e.copy(fin = e.inicio))}, dura ${Fechas.duracion(e.duracion)}"
    e.nota.isNotEmpty() -> "${Frases.horario(e)}, ${e.nota}"
    else -> Frases.horario(e)
}
