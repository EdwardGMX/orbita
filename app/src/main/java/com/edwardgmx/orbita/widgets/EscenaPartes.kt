package com.edwardgmx.orbita.widgets

import com.edwardgmx.orbita.avisos.abrirEn
import com.edwardgmx.orbita.dominio.Agenda
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.LugarSinHora
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.ParteAgenda
import com.edwardgmx.orbita.dominio.ParteDia
import kotlin.math.max
import kotlin.math.min

// Los widgets que parten el día en mañana, tarde y noche. Los hábitos sin hora exacta van con su icono suelto.

/** El icono solo, con su color. Lo ya hecho es una palomita más tenue. */
internal fun Escena.suelto(e: Elemento, cx: Float, cy: Float, tam: Float) =
    l.icono(if (e.hecho) "marca" else e.icono, cx, cy, tam, if (e.hecho) Paleta.mezclar(colorDe(e), t.fondoPleno, 0.35f) else colorDe(e), if (e.hecho) 3f else 2f)

/** El color de la mañana, la tarde o la noche, para una línea. */
internal fun Escena.lineaDe(p: ParteDia, tenue: Boolean): Int = Paleta.conAlfa(p.color(t.oscuro), if (tenue) 0.4f else 1f)

/** Lo mismo que se ve en la agenda: los elementos de hoy, sin lo que no va. */
private fun Escena.partesDeHoy(): List<ParteAgenda> = Agenda.porPartes(Agenda.conHora(x.datos, x.eventos, x.dia, x.dia, inicioSemana), x.minuto)

/** Los hábitos que se pueden hacer ahora, primero los que faltan. */
internal fun Escena.deEsteRato(): List<Elemento> = Agenda.porPartes(x.elementos, x.minuto).first { it.actual }.sueltos.filter { it.inicio <= x.minuto && x.minuto < it.fin }

/** Tres columnas: los hábitos de la mañana, de la tarde y de la noche, para marcarlos de un toque. */
internal fun Escena.mananaTardeNoche() {
    val partes = Agenda.porPartes(x.elementos, x.minuto)
    abrir = "plan"
    if (partes.all { it.sueltos.isEmpty() }) {
        abrir = "nuevo"
        aviso("sol", "Sin hábitos por partes", "Elige Mañana, Tarde o Noche al crear uno")
        return
    }
    tarjeta()
    val margen = 16f
    val sep = 10f
    val an = (w - 2 * margen - 2 * sep) / 3
    val chico = h < 104
    val y0 = if (chico) 9f else 17f
    descripcion = "Hábitos por parte del día. " + partes.joinToString(". ") { p -> "${p.parte.nombre}: ${p.sueltos.count { !it.hecho }} pendientes" }
    partes.forEachIndexed { i, p ->
        val x0 = margen + i * (an + sep)
        l.caja(x0, y0, an, 4f, 2f, lineaDe(p.parte, p.pasada))
        l.texto(p.parte.nombre, x0 + an / 2, y0 + 8, 20f, 14f, p.parte.letra(t.oscuro), fuerte, Lado.CENTRO, an, 11f)
        val techo = y0 + if (chico) 27 else 31
        val libre = h - techo - 6
        if (p.sueltos.isEmpty()) {
            l.texto("Nada", x0 + an / 2, techo, min(libre, 40f), 13f, t.gris, lado = Lado.CENTRO)
            return@forEachIndexed
        }
        if (libre >= 110) {
            // Con lugar de sobra cada uno lleva su nombre.
            val alto = (libre / p.sueltos.size).coerceIn(36f, 44f)
            p.sueltos.take((libre / alto).toInt().coerceAtLeast(1)).forEachIndexed { k, e ->
                val y = techo + k * alto
                suelto(e, x0 + 10, y + alto / 2, 20f)
                l.texto(e.titulo, x0 + 25, y, alto, 13f, if (e.hecho) t.gris else t.tinta, fuerte, maximo = an - 25, minimo = 10.5f)
                toque(x0 - 4, y, an + 8, alto, if (e.hecho) "Desmarcar ${e.titulo}" else "Marcar ${e.titulo}", marcar(e))
            }
            return@forEachIndexed
        }
        val lado = min(46f, libre)
        val porFila = (an / 40).toInt().coerceIn(1, 4)
        val filas = (libre / lado).toInt().coerceAtLeast(1)
        val visibles = p.sueltos.take(porFila * filas)
        visibles.chunked(porFila).forEachIndexed { f, fila ->
            val celda = an / max(fila.size, min(porFila, 2))
            val inicio = x0 + (an - celda * fila.size) / 2
            fila.forEachIndexed { k, e ->
                val cx = inicio + celda * (k + 0.5f)
                val cy = techo + lado * (f + 0.5f)
                suelto(e, cx, cy, min(25f, lado * 0.6f))
                toque(cx - celda / 2, cy - lado / 2, celda, lado, if (e.hecho) "Desmarcar ${e.titulo}" else "Marcar ${e.titulo}", marcar(e))
            }
        }
    }
}

private sealed interface Fila {
    val alto: Float

    class Parte(val p: ParteAgenda) : Fila { override val alto = 31f }
    class Ahora(val p: ParteAgenda) : Fila { override val alto = 36f }
    class Cosa(val e: Elemento, val p: ParteAgenda?, val conHora: Boolean, override val alto: Float) : Fila
    class SinHora(val nota: String) : Fila { override val alto = 31f }
}

/** El día en una sola línea de colores: lo que pasó, la hora y lo que sigue en cada parte. */
internal fun Escena.agendaConHora() {
    val partes = partesDeHoy()
    val libres = if (x.aj.agendaSinHora == LugarSinHora.OCULTAR) null else Agenda.sueltos(x.datos, x.dia, x.dia, inicioSemana)
    abrir = "plan"
    if (partes.all { it.sueltos.isEmpty() && it.conHora.isEmpty() } && libres?.lista.orEmpty().isEmpty()) {
        aviso("calendario", "Nada para hoy", "Toca para ver tu plan")
        return
    }
    tarjeta()
    val y0 = 12f
    fun filas(alto: Float): List<Fila> = buildList {
        for (p in partes) {
            val vacia = p.sueltos.isEmpty() && p.conHora.isEmpty()
            if (vacia && !p.actual) continue
            add(Fila.Parte(p))
            if (p.pasada) continue
            val (antes, quedan) = p.conHora.partition { p.actual && Agenda.paso(it, x.minuto) }
            antes.forEach { add(Fila.Cosa(it, p, true, alto)) }
            if (p.actual) add(Fila.Ahora(p))
            val (curso, luego) = quedan.partition { it.inicio <= x.minuto }
            curso.forEach { add(Fila.Cosa(it, p, true, alto)) }
            p.sueltos.forEach { add(Fila.Cosa(it, p, false, alto)) }
            luego.forEach { add(Fila.Cosa(it, p, true, alto)) }
        }
        if (libres != null && libres.lista.isNotEmpty()) {
            add(Fila.SinHora(if (libres.pendientes == 0) "todo listo" else if (libres.pendientes == 1) "1 pendiente" else "${libres.pendientes} pendientes"))
            libres.lista.forEach { add(Fila.Cosa(it.elemento, null, false, alto)) }
        }
    }

    // Cuántas caben, sin dejar un título solo al final y con lugar para decir cuántas faltan.
    fun faltan(l: List<Fila>, n: Int) = l.drop(n).count { it is Fila.Cosa } + (libres?.mas ?: 0)
    fun cuantas(l: List<Fila>): Int {
        var n = 0
        var y = y0
        while (n < l.size && y + l[n].alto <= h - 8) y += l[n++].alto
        if (faltan(l, n) > 0) while (n > 1 && y + 18 > h - 4) y -= l[--n].alto
        while (n > 1 && (l[n - 1] is Fila.Parte && !(l[n - 1] as Fila.Parte).p.pasada || l[n - 1] is Fila.SinHora)) n--
        return n
    }
    val lista = filas(42f).let { holgada -> filas(38f).takeIf { cuantas(it) > cuantas(holgada) } ?: holgada }
    val caben = cuantas(lista)
    val visibles = lista.take(caben)
    val izq = 34f

    // La línea de la izquierda cambia de color con cada parte, y va tenue hasta la hora.
    var y = y0
    for (f in visibles) {
        val p = when (f) { is Fila.Parte -> f.p; is Fila.Ahora -> f.p; is Fila.Cosa -> f.p; is Fila.SinHora -> null }
        if (p != null) {
            val k = visibles.indexOf(f)
            val antes = p.pasada || p.actual && visibles.drop(k + 1).any { it is Fila.Ahora }
            val medio = y + f.alto / 2
            if (f is Fila.Ahora) {
                l.caja(16f, y, 4f, f.alto / 2, 0f, lineaDe(p.parte, true))
                l.caja(16f, medio, 4f, f.alto / 2, 0f, lineaDe(p.parte, false))
            } else l.caja(16f, y, 4f, f.alto, 0f, lineaDe(p.parte, antes))
        }
        y += f.alto
    }
    y = y0
    for (f in visibles) {
        when (f) {
            is Fila.Parte -> {
                val p = f.p
                val nombres = p.faltan.map { it.titulo }.distinct()
                val nota = when {
                    p.pasada -> if (nombres.isEmpty()) "todo listo" else if (nombres.size == 1) "falta ${nombres[0]}" else "faltan ${nombres.size}"
                    p.actual -> (p.parte.fin - x.minuto).let { if (it > 0) Fechas.conVerbo("queda", it, breve = true) else "" }
                    else -> "en ${Fechas.breve(p.parte.inicio - x.minuto)}"
                }
                val an = l.texto(nota, w - 18, y, f.alto, 13f, t.gris, lado = Lado.DERECHA, maximo = w * 0.5f, minimo = 11f)
                l.texto(p.parte.nombre, izq, y, f.alto, 17f, p.parte.letra(t.oscuro), titulo, maximo = w - izq - an - 28, minimo = 13f)
            }
            is Fila.SinHora -> {
                val an = l.texto(f.nota, w - 18, y, f.alto, 13f, t.gris, lado = Lado.DERECHA, maximo = w * 0.45f, minimo = 11f)
                l.texto("Hoy, sin hora", izq, y, f.alto, 17f, t.tinta, titulo, maximo = w - izq - an - 28, minimo = 13f)
            }
            is Fila.Ahora -> {
                val cy = y + f.alto / 2
                val an = l.texto(Fechas.hora(x.minuto), izq, y, f.alto, 14f, t.tinta, fuerte)
                l.caja(18f, cy - 1.25f, izq - 22, 2.5f, 1.2f, t.tinta)
                l.caja(izq + an + 9, cy - 1.25f, w - 18 - izq - an - 9, 2.5f, 1.2f, t.tinta)
                l.caja(10.5f, cy - 7.5f, 15f, 15f, 7.5f, t.tinta)
            }
            is Fila.Cosa -> cosaDelDia(f, izq, y)
        }
        y += f.alto
    }
    val resto = faltan(lista, caben)
    if (resto > 0 && caben > 0) l.texto(if (resto == 1) "y 1 cosa más" else "y $resto cosas más", w / 2, y, 18f, 12.5f, t.gris, lado = Lado.CENTRO, maximo = w - 30)
    descripcion = "Agenda de hoy a ${Fechas.conArticulo(x.minuto)}, ${visibles.count { it is Fila.Cosa && !it.e.hecho }} cosas a la vista"
}

private fun Escena.cosaDelDia(f: Fila.Cosa, izq: Float, y: Float) {
    val e = f.e
    val cy = y + f.alto / 2
    suelto(e, izq + 11, cy, 21f)
    val conBoton = e.origen == Origen.HABITO || e.origen == Origen.TAREA
    val bx = if (conBoton) w - 16 - 30 else w - 10
    val derecha = when {
        !f.conHora -> if (f.p == null) e.nota.takeIf { e.origen == Origen.HABITO }.orEmpty() else if (ParteDia.exacta(e) == null) "hasta ${Fechas.hora(e.fin)}" else ""
        e.inicio <= x.minuto && x.minuto < e.fin && e.fin < MINUTOS_DIA -> Fechas.conVerbo("queda", e.fin - x.minuto, breve = true)
        else -> Fechas.hora(e.inicio)
    }
    val an = if (w < 210) 0f else l.texto(derecha, bx - 8, y, f.alto, 13.5f, if (f.conHora) t.tinta else t.gris, if (f.conHora) fuerte else cuerpo, Lado.DERECHA, w * 0.34f, 10.5f)
    val x1 = izq + 33
    l.texto(e.titulo, x1, y, f.alto, 15f, if (e.hecho) t.gris else t.tinta, fuerte, maximo = bx - 18 - an - x1, minimo = 12f)
    val ruta = if (e.origen == Origen.HABITO) "habito/${e.refId}" else if (e.origen == Origen.TAREA) "tarea?id=${e.refId}" else "plan"
    toque(0f, y, if (conBoton) bx - 4 else w, f.alto, e.titulo) { abrirEn(it, ruta) }
    if (conBoton) botonMarca(e, bx, cy - 15, 30f)
}
