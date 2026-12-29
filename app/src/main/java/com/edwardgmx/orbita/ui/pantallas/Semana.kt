package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.dominio.Carril
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Fijos
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.RatoSemana
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.carriles
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.componentes.tinte
import com.edwardgmx.orbita.ui.tema.Orbita
import java.time.LocalDate

/** Los horarios fijos de toda la semana, como un horario de clases. */
@Composable
fun PantallaSemana(ir: Ir) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val c = Orbita.colores
    val ratos = remember(d.fijos, d.horasFijas, hoy) { Fijos.semana(d, hoy) }
    val terminados = d.fijos.filter { Fijos.terminado(it, hoy) }
    var elegido by rememberSaveable { mutableLongStateOf(0) }
    val fijo = d.fijo(elegido)?.takeIf { f -> ratos.any { it.fijo.id == f.id } } ?: ratos.firstOrNull { it.dia == Fechas.diaSemana(hoy) }?.fijo ?: ratos.firstOrNull()?.fijo

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margenPrincipal()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CabezaPlan(1, ir)
        if (ratos.isEmpty()) Vacio(
            "repetir", "Arma tu semana", "Pon tus clases, tu trabajo o lo que se repita cada semana, con las mismas horas o distintas cada día.",
            accion = "Agregar horario", alTocar = { ir.horario() },
        ) else {
            Cuadricula(ratos, hoy, fijo?.id ?: 0) { elegido = it }
            fijo?.let { f ->
                Tarjeta(Modifier.fillMaxWidth(), color = tinte(f.color), radio = 26) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Titulo(f.nombre, 19)
                            Gris(Fijos.resumen(d.horasDe(f.id)), tam = 13)
                            val extra = listOfNotNull(f.lugar.ifEmpty { null }, if (f.pausado) "en pausa" else null, f.hasta?.let { "termina el ${Fechas.corta(it)}" })
                            if (extra.isNotEmpty()) Gris(extra.joinToString(", "), tam = 13)
                        }
                        BotonGrande("Editar", { ir.horario(f.id) }, fondo = c.alta, tinta = c.tinta, alto = 44.dp, tam = 15)
                    }
                }
            }
            BotonSuave("Agregar horario", { ir.horario() }, Modifier.fillMaxWidth(), icono = "mas", tam = 15)
        }
        if (terminados.isNotEmpty()) Column {
            Titulo("Ya terminaron", 18, Modifier.padding(top = 10.dp))
            terminados.forEach { f -> Fila(f.nombre, nota = "Hasta el ${Fechas.corta(f.hasta ?: hoy)}", icono = f.icono, colorIcono = c.gris, alTocar = { ir.horario(f.id) }) { Icono("adelante", tam = 18.dp, color = c.gris) } }
        }
    }
}

@Composable
private fun Cuadricula(ratos: List<RatoSemana>, hoy: Long, elegido: Long, alElegir: (Long) -> Unit) {
    val c = Orbita.colores
    val ahora = LocalAhora.current.minuto
    val inicio = Orbita.ajustes.inicioSemana
    val lunes = Reglas.inicioDeSemana(hoy, inicio)
    // El fin de semana solo ocupa lugar si tiene algo, o si es hoy.
    val dias = (lunes..lunes + 6).filter { x -> Fechas.diaSemana(x).let { i -> i < 5 || ratos.any { it.dia == i } || x == hoy } }
    val desde = minOf(ratos.minOf { it.inicio } / 60, 14)
    val hasta = maxOf((ratos.maxOf { it.fin } + 59) / 60, desde + 9)
    val alto = 38.dp
    val margen = 38.dp

    Tarjeta(Modifier.fillMaxWidth(), radio = 26, relleno = PaddingValues(start = 4.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = margen), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            dias.forEach { x ->
                val si = x == hoy
                Column(
                    Modifier.weight(1f).clip(Orbita.formas.r(12)).background(if (si) c.acento else c.superficie.copy(alpha = 0f)).padding(vertical = 3.dp).semantics(mergeDescendants = true) { },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val tinta = if (si) c.sobreAcento else c.tinta
                    Texto(Fechas.diaCorto(x), tam = 12, peso = FontWeight.SemiBold, color = tinta, lineas = 1)
                    Texto("${LocalDate.ofEpochDay(x).dayOfMonth}", tam = 13, peso = FontWeight.SemiBold, color = tinta, lineas = 1)
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp).height(alto * (hasta - desde) + 8.dp)) {
            val ancho = (maxWidth - margen) / dias.size
            for (h in desde..hasta step if (hasta - desde > 12) 2 else 1) {
                val y = alto * (h - desde)
                Gris(Mediciones.hora(h), Modifier.width(margen - 5.dp).offset(y = y - 8.dp), tam = 11, lineas = 1, alineado = TextAlign.End)
                Box(Modifier.offset(x = margen, y = y).width(maxWidth - margen).height(1.dp).background(c.linea))
            }
            dias.forEachIndexed { k, x ->
                val suyos = ratos.filter { it.dia == Fechas.diaSemana(x) }.mapIndexed { n, r -> Elemento("$n", Origen.FIJO, Forma.BLOQUE, r.fijo.nombre, r.inicio, r.fin) to r }
                val lugares = carriles(suyos.map { it.first })
                suyos.forEach { (e, r) ->
                    val lugar = lugares[e.clave] ?: Carril(0, 1)
                    val w = (ancho - 3.dp) / lugar.total
                    val si = r.fijo.id == elegido
                    val forma = Orbita.formas.r(10)
                    val color = c.tono(r.fijo.color)
                    Box(
                        Modifier.offset(x = margen + ancho * k + w * lugar.indice, y = alto * (r.inicio / 60f - desde)).size(w - if (lugar.total > 1) 1.dp else 0.dp, (alto * ((r.fin - r.inicio) / 60f) - 2.dp).coerceAtLeast(14.dp))
                            .alpha(if (r.fijo.pausado) 0.4f else 1f).clip(forma).background(color.copy(alpha = if (si) 1f else 0.76f))
                            .then(if (si) Modifier.border(2.dp, c.tinta, forma) else Modifier).clickable { alElegir(r.fijo.id) }
                            .semantics { contentDescription = "${r.fijo.nombre}, ${Fechas.nombreDia(r.dia)} ${Fechas.rango(r.inicio, r.fin)}" },
                        contentAlignment = Alignment.TopCenter,
                    ) { Texto(Fijos.corto(r.fijo.nombre), Modifier.padding(top = 5.dp, start = 1.dp, end = 1.dp).heightIn(max = 22.dp), tam = 12, peso = FontWeight.Bold, color = c.sobreTono, lineas = 1) }
                }
                if (x == hoy && ahora in desde * 60..hasta * 60) Box(
                    Modifier.offset(x = margen + ancho * k - 2.dp, y = alto * (ahora / 60f - desde) - 1.5.dp).width(ancho + 1.dp).height(3.dp).clip(Orbita.formas.r(2)).background(c.tinta),
                )
            }
        }
    }
}
