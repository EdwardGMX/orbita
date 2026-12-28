package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.CeldaDia
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.DialogoNumero
import com.edwardgmx.orbita.ui.componentes.Ficha
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita

@Composable
fun PantallaHabitos(ir: Ir) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val accion = recordarAccion()
    var filtro by rememberSaveable { mutableStateOf("") }
    var ordenando by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf<Habito?>(null) }
    var editar by remember { mutableStateOf<Pair<Habito, Long>?>(null) }
    val categorias = d.activos.map { it.categoria }.filter { it.isNotBlank() }.distinct()
    val visibles = d.activos.filter { filtro.isEmpty() || it.categoria == filtro || filtro !in categorias }

    fun mover(h: Habito, pasos: Int) {
        val ids = d.activos.map { it.id }.toMutableList()
        val i = ids.indexOf(h.id)
        val j = i + pasos
        if (j !in ids.indices) return
        ids.removeAt(i)
        ids.add(j, h.id)
        accion(true) { repo.ordenar(ids) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = margenPrincipal(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Titulo("Hábitos", 28, Modifier.weight(1f))
                if (d.activos.size > 1) BotonIcono(
                    if (ordenando) "marca" else "mover", if (ordenando) "Terminar de ordenar" else "Ordenar hábitos", { ordenando = !ordenando },
                    fondo = if (ordenando) c.acento else c.superficie, color = if (ordenando) c.sobreAcento else c.tinta, forma = CircleShape,
                )
            }
        }
        if (categorias.size > 1 && !ordenando) item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ficha("Todos", filtro.isEmpty() || filtro !in categorias, { filtro = "" }, rellena = true)
                categorias.forEach { k -> Ficha(k, filtro == k, { filtro = k }, rellena = true) }
            }
        }
        if (d.activos.isEmpty()) item {
            Vacio("circulo_marca", "Aún no tienes hábitos", "Crea el primero y aquí verás cómo te va cada día.", accion = "Crear hábito", alTocar = ir::nuevoHabito)
        }
        items(if (ordenando) d.activos else visibles, key = { it.id }) { h ->
            if (ordenando) Tarjeta(Modifier.animateItem(), relleno = PaddingValues(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CuadroIcono(h)
                    Texto(h.nombre, Modifier.weight(1f), peso = FontWeight.SemiBold, lineas = 1)
                    BotonIcono("subir_uno", "Subir ${h.nombre}", { mover(h, -1) }, fondo = c.alta, activo = d.activos.first().id != h.id, icono = 18.dp)
                    BotonIcono("abajo", "Bajar ${h.nombre}", { mover(h, 1) }, fondo = c.alta, activo = d.activos.last().id != h.id, icono = 18.dp)
                }
            } else {
                val racha = remember(d, h, hoy) { Reglas.racha(d, h, hoy, aj.inicioSemana) }
                Tarjeta(Modifier.animateItem(), radio = 24, relleno = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp), alTocar = { ir.detalle(h.id) }, alMantener = { menu = h }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CuadroIcono(h)
                        Column(Modifier.weight(1f)) {
                            Texto(h.nombre, peso = FontWeight.SemiBold, lineas = 1)
                            Gris(Frases.resumen(h), tam = 13, lineas = 1)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Titulo("${racha.actual}", 20, color = if (racha.actual > 0) c.tono(h.color) else c.gris)
                            Gris(if (racha.enSemanas) racha.unidad() else if (racha.actual == 1) "día de racha" else "días de racha", tam = 12)
                        }
                    }
                    val primero = Reglas.primerDia(d, h)
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (dia in hoy - 6..hoy) {
                            val e = Reglas.evaluar(d, h, dia)
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Texto(Fechas.letra(dia), tam = 12, peso = FontWeight.SemiBold, color = if (dia == hoy) c.tinta else c.gris)
                                CeldaDia(e, dia == hoy, Modifier.fillMaxWidth().height(40.dp), tenue = !e.toca || dia < primero, alTocar = {
                                    if (e.varios) ir.sesiones(h.id, dia) else editar = h to dia
                                })
                            }
                        }
                    }
                }
            }
        }
        if (d.habitos.any { it.archivado }) item {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Ficha("Ver archivados", false, { ir.a("archivados") }, rellena = true)
            }
        }
    }
    menu?.let { h -> MenuHabito(h, hoy, ir) { menu = null } }
    editar?.let { (h, dia) -> EditarDia(h, dia, ir) { editar = null } }
}

@Composable
fun CuadroIcono(h: Habito, tam: Int = 42) {
    val c = Orbita.colores
    Box(Modifier.size(tam.dp).clip(Orbita.formas.r(14)).background(c.tono(h.color)), contentAlignment = Alignment.Center) {
        Icono(h.icono, tam = (tam * 0.52f).dp, color = c.sobreTono)
    }
}

/** Corrige lo registrado en cualquier día. */
@Composable
fun EditarDia(h: Habito, dia: Long, ir: Ir, alCerrar: () -> Unit) {
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val accion = recordarAccion()
    val e = Reglas.evaluar(d, h, dia)
    when {
        dia > hoy -> LaunchedEffect(Unit) { alCerrar() }
        e.varios -> LaunchedEffect(Unit) {
            alCerrar()
            ir.sesiones(h.id, dia)
        }
        h.tipo == TipoHabito.MEDIBLE -> DialogoNumero(
            h.nombre, e.valor.takeIf { it > 0 }, h.unidad, "Guardar", { v -> accion(true) { repo.fijar(h, dia, v) } }, alCerrar,
            nota = "Total del ${Fechas.larga(dia).lowercase()}" + if (e.segundos > 0) ". Reemplaza las sesiones de tiempo de ese día." else "", permiteCero = true,
        )
        e.cumplido && d.registrosDe(h.id, dia).maxByOrNull { it.id }?.let { it.segundos > 0 } == true -> Confirmar(
            "¿Quitar esta marca?", "Se borra también el tiempo que registraste ese día.", "Quitar", { accion(true) { repo.tocar(h, dia, borrarTiempo = true) } }, alCerrar,
        )
        else -> LaunchedEffect(Unit) {
            accion(true) { repo.tocar(h, dia) }
            alCerrar()
        }
    }
}
