package com.edwardgmx.orbita.ui.pantallas

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Correcciones
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Rato
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.AjusteTiempo
import com.edwardgmx.orbita.ui.componentes.Ajustador
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.DialogoDuracion
import com.edwardgmx.orbita.ui.componentes.DialogoNumero
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.LineaDeTiempo
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

/** Todo lo registrado de un hábito en un día: a qué hora empezó cada rato, cuándo terminó y cuánto fue. */
@Composable
fun PantallaCorregir(ir: Ir, id: Long, diaPedido: Long?) {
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
    val minutoHoy = if (dia == ahora.dia) ahora.minuto else null
    val guardados = d.registrosDe(h.id, dia)
    val e = Reglas.evaluar(d, h, dia)
    // Se trabaja sobre una copia: nada cambia hasta tocar Guardar.
    val original = remember(h.id, dia) { Correcciones.ratos(h, dia, guardados, e.tramos) }
    var ratos by remember(h.id, dia) { mutableStateOf(original) }
    var abierto by remember(h.id, dia) { mutableIntStateOf(if (original.size == 1) 0 else -1) }
    var pregunta by remember { mutableStateOf("") }
    val hayCambios = ratos != original
    val enTiempo = Correcciones.mideTiempo(h)
    val soloTiempo = Mediciones.esTiempo(h)

    fun cambiar(i: Int, f: (Rato) -> Rato) {
        ratos = ratos.mapIndexed { k, r -> if (k == i) f(r) else r }
    }
    fun agregar(r: Rato) {
        ratos = ratos + r
        abierto = ratos.lastIndex
    }
    fun salir() {
        if (hayCambios) pregunta = "salir" else ir.atras()
    }
    fun guardar() {
        val momento = System.currentTimeMillis()
        val l = ratos.map { Correcciones.registro(h, dia, it, momento) }
        accion(true) { repo.corregirDia(h, dia, l) }
        ir.atras()
    }
    BackHandler { salir() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado(h.nombre, ::salir, nota = Fechas.larga(dia))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            val segundos = ratos.filter { it.deTiempo }.sumOf { it.segundos }
            val cantidad = ratos.sumOf { it.valor }
            val meta = e.meta
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Titulo(if (soloTiempo) Fechas.sesion(segundos) else Unidades.cantidad(Math.round(cantidad * 100) / 100.0, h.unidad), 40, lineas = 1)
                Gris(resumen(h, segundos, cantidad, meta, ratos.size), Modifier.weight(1f).padding(bottom = 7.dp), lineas = 2)
            }
            val conHora = ratos.withIndex().filter { it.value.deTiempo && it.value.inicio != null }
            if (conHora.isNotEmpty()) {
                val tono = c.tono(h.color)
                LineaDeTiempo(
                    conHora.map { (i, r) -> Triple(r.inicio ?: 0, r.fin ?: 0, if (i == abierto || abierto < 0) tono else tono.copy(alpha = 0.6f)) },
                    0, maxOf(MINUTOS_DIA, conHora.maxOf { it.value.fin ?: 0 }), Modifier.padding(top = 14.dp), alto = 34.dp,
                )
                Row(Modifier.fillMaxWidth().padding(top = 3.dp)) { for (k in 0..3) Gris(Mediciones.hora(k * 6), Modifier.weight(1f), tam = 12, lineas = 1) }
            }
            if (ratos.isEmpty()) Gris("No hay nada registrado este día.", Modifier.padding(top = 18.dp), tam = 15)

            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ratos.forEachIndexed { i, r ->
                    FilaRato(
                        h, dia, r, i == abierto, { abierto = if (abierto == i) -1 else i },
                        { ratos = ratos.filterIndexed { k, _ -> k != i }; abierto = -1 }, { f -> cambiar(i, f) }, { q -> abierto = i; pregunta = q },
                    )
                }
                if (h.tipo != TipoHabito.DEJAR) {
                    if (!soloTiempo) BotonSuave("Agregar cantidad", { agregar(Correcciones.nuevaCantidad(h, dia, h.paso)) }, Modifier.fillMaxWidth())
                    BotonSuave(if (soloTiempo) "Agregar otro rato" else "Agregar un rato medido", { agregar(Correcciones.nuevoRato(h, dia, ratos, minutoHoy)) }, Modifier.fillMaxWidth())
                }
                if (h.tipo == TipoHabito.MEDIBLE) Box(
                    Modifier.fillMaxWidth().clip(Orbita.formas.r(14)).clickable { pregunta = "total" }.heightIn(min = 44.dp), contentAlignment = Alignment.Center,
                ) { Texto("Escribir solo el total del día", tam = 15, peso = FontWeight.SemiBold, color = c.media) }
            }
            Spacer(Modifier.height(16.dp))
        }
        BotonGrande("Guardar", ::guardar, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), activo = hayCambios)
    }

    val cerrar = { pregunta = "" }
    val r = ratos.getOrNull(abierto)
    when (pregunta) {
        "salir" -> Confirmar("¿Salir sin guardar?", "Se pierden los cambios que hiciste en este día.", "Salir", { ir.atras() }, cerrar)
        "total" -> DialogoNumero(
            "Total del día", (if (enTiempo) ratos.sumOf { it.segundos }.toDouble() / Unidades.de(h.unidad).segundos else ratos.sumOf { it.valor }).takeIf { it > 0 }, h.unidad, "Usar",
            { v -> ratos = if (v > 0) listOf(unSoloTotal(h, dia, v)) else emptyList(); abierto = -1 }, cerrar,
            nota = if (ratos.isEmpty()) null else "Reemplaza lo que ya está anotado.", permiteCero = true,
        )
        "inicio" -> r?.inicio?.let { a -> DialogoHora("¿A qué hora empezaste?", a, { m -> cambiar(abierto) { x -> Correcciones.mover(x, m) } }, cerrar) }
        "fin" -> r?.fin?.let { b ->
            DialogoHora("¿A qué hora terminaste?", b % MINUTOS_DIA, { m -> cambiar(abierto) { x -> Correcciones.terminar(x, if (m <= (x.inicio ?: 0)) m + MINUTOS_DIA else m) } }, cerrar)
        }
        "cantidad" -> r?.let { DialogoNumero("¿Cuánto fue?", it.valor, h.unidad, "Usar", { v -> cambiar(abierto) { x -> Correcciones.cantidad(x, v) } }, cerrar) }
        "minutos" -> r?.let { DialogoDuracion("¿Cuánto duró?", it.minutos, { m -> cambiar(abierto) { x -> Correcciones.durar(x, m) } }, cerrar, maximo = MINUTOS_DIA) }
    }
}

private fun unSoloTotal(h: Habito, dia: Long, v: Double): Rato = Rato(
    Registro(habitoId = h.id, dia = dia, valor = v), null, Math.round(v * Unidades.de(h.unidad).segundos), v, Correcciones.mideTiempo(h), tocado = true,
)

private fun resumen(h: Habito, segundos: Long, cantidad: Double, meta: Double, n: Int): String {
    if (h.tipo != TipoHabito.MEDIBLE) return if (n == 1) "en 1 registro" else "en $n registros"
    if (meta <= 0) return "Sin meta fija"
    val lleva = if (Correcciones.mideTiempo(h)) segundos.toDouble() / Unidades.de(h.unidad).segundos else cantidad
    return if (lleva >= meta - 1e-6) "Meta de ${Unidades.amable(meta, h.unidad)} cumplida"
    else "de ${Unidades.amable(meta, h.unidad)}, ${Unidades.conVerbo("falta", Math.round((meta - lleva) * 100) / 100.0, h.unidad)}"
}

@Composable
private fun FilaRato(h: Habito, dia: Long, r: Rato, abierto: Boolean, alAbrir: () -> Unit, alQuitar: () -> Unit, alCambiar: ((Rato) -> Rato) -> Unit, alPreguntar: (String) -> Unit) {
    val c = Orbita.colores
    val forma = Orbita.formas.r(22)
    val inicio = r.inicio
    val fin = r.fin
    val anotado = Correcciones.horaDeMarca(r.registro, dia)?.let { "anotado a ${Fechas.conArticulo(it)}" }
    val dura = if (r.segundos > 0) Fechas.sesion(r.segundos) else "Hecho, sin tiempo"
    // Una marca de sí o no sin tiempo no tiene nada que ajustar, solo se puede quitar.
    val ajustable = r.deTiempo || h.tipo == TipoHabito.MEDIBLE
    Column(Modifier.fillMaxWidth().placa(forma, c.superficie).then(if (abierto && ajustable) Modifier.border(1.5.dp, c.tono(h.color), forma) else Modifier)) {
        Row(Modifier.fillMaxWidth().clickable(enabled = ajustable, onClick = alAbrir).heightIn(min = 62.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Texto(
                    when {
                        r.deTiempo && inicio != null && fin != null -> Fechas.rango(inicio, fin)
                        r.deTiempo -> dura
                        ajustable -> Unidades.amable(Math.round(r.valor * 100) / 100.0, h.unidad)
                        else -> "Hecho"
                    },
                    peso = FontWeight.SemiBold, lineas = 1,
                )
                Gris(if (r.deTiempo && inicio != null) dura + (if (r.pausado >= 60) ", más ${Fechas.sesion(r.pausado)} de pausa" else "") else anotado?.replaceFirstChar { it.uppercaseChar() } ?: "Sin hora", lineas = 1)
            }
            BotonIcono("basura", "Quitar este registro", alQuitar, color = c.peligro, icono = 20.dp)
        }
        if (abierto && ajustable) Column(Modifier.padding(start = 16.dp, end = 14.dp, bottom = 12.dp)) {
            when {
                r.deTiempo && inicio != null && fin != null -> {
                    AjusteTiempo("Empezó", Fechas.hora(inicio), 5, { n -> alCambiar { Correcciones.empezar(it, inicio + n) } }, { alPreguntar("inicio") }, tono = c.tono(h.color))
                    AjusteTiempo("Terminó", Fechas.hora(fin), 5, { n -> alCambiar { Correcciones.terminar(it, fin + n) } }, { alPreguntar("fin") }, tono = c.tono(h.color), nota = if (fin > MINUTOS_DIA) "al otro día" else null)
                }
                r.deTiempo -> {
                    AjusteTiempo("Duró", dura, 5, { n -> alCambiar { Correcciones.durar(it, it.minutos + n) } }, { alPreguntar("minutos") }, tono = c.tono(h.color))
                    BotonSuave("Ponerle hora", { alCambiar { Correcciones.ponerHora(it, dia) } }, Modifier.fillMaxWidth().padding(top = 6.dp))
                }
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Gris("Cantidad", Modifier.weight(1f), tam = 15)
                    Ajustador(
                        Unidades.numero(Math.round(r.valor * 100) / 100.0), { alCambiar { Correcciones.cantidad(it, it.valor - h.paso) } }, { alCambiar { Correcciones.cantidad(it, it.valor + h.paso) } },
                        alTocarValor = { alPreguntar("cantidad") }, ancho = 72.dp, descripcion = "la cantidad",
                    )
                }
            }
        }
    }
}
