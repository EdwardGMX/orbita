package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.DiaHabito
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Tramo
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.reloj.Centro
import com.edwardgmx.orbita.reloj.EstadoReloj
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Opcion
import com.edwardgmx.orbita.ui.componentes.RelojVista
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

/** Los horarios de un hábito en un día: cada uno se marca, se mueve o se omite por separado. */
@Composable
fun PantallaSesiones(ir: Ir, id: Long, diaPedido: Long?) {
    val d = LocalDatos.current
    val ahora = LocalAhora.current
    val c = Orbita.colores
    val accion = recordarAccion()
    val h = d.habito(id)
    if (h == null) {
        LaunchedEffect(Unit) { ir.atras() }
        return
    }
    val dia = diaPedido ?: ahora.dia
    val esHoy = dia == ahora.dia
    val e = Reglas.evaluar(d, h, dia)
    val eventos = recordarEventos(dia, dia)
    val elementos = remember(d, eventos, dia) { Dia.elementos(d, eventos, dia) }
    val mios = elementos.filter { it.origen == Origen.HABITO && it.refId == h.id }
    val orden = e.tramos.withIndex().associate { (i, t) -> t.indice to i + 1 }
    var menu by remember { mutableStateOf<Tramo?>(null) }
    var mover by remember { mutableStateOf<Tramo?>(null) }
    val sigue = Reglas.proximo(e, if (esHoy) ahora.minuto else null) ?: e.siguiente
    val color = Paleta.visible(h.color, c.oscuro)
    val centro = when {
        h.tipo == TipoHabito.MEDIBLE && e.meta > 0 -> Centro(
            Unidades.cantidad(Math.round(e.valor * 100) / 100.0, h.unidad), "de ${Unidades.cantidad(e.meta, h.unidad)}",
            if (e.cumplido) "Meta cumplida" else Unidades.conVerbo("Falta", e.meta - e.valor, h.unidad), color,
        )
        else -> Centro("${e.hechos} de ${e.tramos.size}", if (e.cumplido) "Hoy ya cuenta" else "hechos", h.nombre, color)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado(h.nombre, ir::atras, nota = Fechas.larga(dia)) {
            BotonIcono("historial", "Ver historial", { ir.detalle(h.id) }, icono = 20.dp)
            BotonIcono("editar", "Editar hábito", { ir.editar(h, d.horariosDe(h.id)) }, icono = 20.dp)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RelojVista(
                EstadoReloj(
                    ahora = if (esHoy) ahora.minuto else null, elementos = elementos, centro = centro, sueno = Orbita.ajustes.sueno(dia, eventos), unaLinea = !Orbita.ajustes.lineasSeparadas,
                    destacados = mios.map { it.clave }.toSet().ifEmpty { setOf("ninguno") },
                    numeros = if (e.tramos.any { it.duracion > 0 }) mios.associate { it.clave to "${orden[it.tramo] ?: ""}" } else emptyMap(),
                ),
                NivelReloj.MEDIO, Modifier.size(250.dp),
            )
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                e.tramos.forEach { t ->
                    FilaTramo(e, t, orden[t.indice] ?: 0, if (esHoy) ahora.minuto else null, { menu = t }, { ir.tiempo(h.id, t.indice) }) {
                        accion(true) { repo.marcarTramo(h, dia, t.indice) }
                    }
                }
            }
            if (d.registrosDe(h.id, dia).isNotEmpty()) BotonSuave("Corregir las horas registradas", { ir.corregir(h.id, dia) }, Modifier.fillMaxWidth().padding(top = 12.dp))
            if (e.omitido) Gris("Lo omitiste este día. No rompe tu racha.", Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(16.dp))
        }
        Row(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonGrande("Mover el que sigue", { mover = sigue }, Modifier.weight(1.2f), fondo = c.superficie, tinta = c.tinta, activo = sigue != null, alto = 54.dp)
            BotonGrande(
                if (e.omitido) "Contar este día" else "Omitir", { accion(false) { repo.omitir(h, dia, Registro.SIN_TRAMO, !e.omitido) } },
                Modifier.weight(1f), fondo = c.superficie, tinta = c.tinta, activo = !e.cumplido, alto = 54.dp,
            )
        }
    }

    menu?.let { t ->
        Hoja({ menu = null }, "Horario de ${Fechas.conArticulo(t.inicio)}") {
            Opcion("reloj", "Mover solo por este día", { menu = null; mover = t })
            Opcion("omitir", if (t.omitido) "Volver a contarlo" else "Omitir solo este", { menu = null; accion(false) { repo.omitir(h, dia, t.indice, !t.omitido) } })
            if (t.movido) Opcion("deshacer", "Regresarlo a su hora", { menu = null; accion(false) { repo.quitarCambio(h, dia, t.indice) } })
        }
    }
    mover?.let { t -> DialogoHora("Mover solo por este día", t.inicio, { m -> accion(true) { repo.mover(h, dia, t.indice, m) } }, { mover = null }) }
}

@Composable
private fun FilaTramo(e: DiaHabito, t: Tramo, numero: Int, ahora: Int?, alAbrir: () -> Unit, alIniciar: () -> Unit, alMarcar: () -> Unit) {
    val c = Orbita.colores
    val h = e.habito
    val tono = c.tono(h.color)
    val base = e.tramos.sortedBy { it.indice }.map { it.inicio to it.duracion }
    val cuanto = if (h.tipo == TipoHabito.MEDIBLE) Unidades.aprox(Reglas.porcion(h, base, t.indice, e.meta), h.unidad) else if (t.duracion > 0) Fechas.duracion(t.duracion) else ""
    val nota = when {
        t.hecho -> listOf("Hecho", cuanto).filter { it.isNotEmpty() }.joinToString(", ")
        t.omitido -> "Omitido"
        ahora == null -> cuanto.ifEmpty { "Sin marcar" }
        t.inicio > ahora -> "En ${Fechas.duracion(t.inicio - ahora)}" + if (cuanto.isEmpty()) "" else ", $cuanto"
        t.fin > ahora -> "Es ahora, ${Fechas.conVerbo("queda", t.fin - ahora)}"
        else -> "Pendiente desde hace ${Fechas.duracion(ahora - t.fin)}"
    }
    Row(
        Modifier.fillMaxWidth().placa(Orbita.formas.r(22), c.superficie).clickable(onClickLabel = "Mover u omitir", onClick = alAbrir).heightIn(min = 66.dp).padding(start = 14.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(30.dp).clip(Orbita.formas.r(10)).background(if (t.omitido) c.borde else tono), contentAlignment = Alignment.Center) {
            Texto("$numero", tam = 15, peso = FontWeight.Bold, color = c.sobreTono)
        }
        Column(Modifier.weight(1f)) {
            Texto(if (t.duracion > 0) Fechas.rango(t.inicio, t.fin) else Fechas.hora(t.inicio), peso = FontWeight.SemiBold, lineas = 1, color = if (t.omitido) c.gris else c.tinta)
            Gris(nota, lineas = 1)
        }
        if (!t.hecho && !t.omitido && ahora != null && (t.duracion > 0 || Unidades.esTiempo(h.unidad))) BotonIcono("play", "Iniciar cronómetro", alIniciar, fondo = c.alta, icono = 18.dp)
        BotonIcono(
            "marca", if (t.hecho) "Desmarcar el de ${Fechas.conArticulo(t.inicio)}" else "Marcar el de ${Fechas.conArticulo(t.inicio)}", alMarcar,
            fondo = if (t.hecho) tono else c.alta, color = if (t.hecho) c.sobreTono else c.tinta, icono = 20.dp, grosor = 2.5f,
        )
    }
}
