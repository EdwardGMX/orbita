package com.edwardgmx.orbita.widgets

import android.app.PendingIntent
import android.content.Context
import com.edwardgmx.orbita.avisos.Acciones
import com.edwardgmx.orbita.avisos.abrirEn
import com.edwardgmx.orbita.datos.Ajustes
import com.edwardgmx.orbita.datos.Contorno
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.DiaHabito
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.ParteDia
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.dominio.mayuscula
import com.edwardgmx.orbita.reloj.ColoresReloj
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.reloj.PintorReloj
import com.edwardgmx.orbita.tiempo.EstadoTiempo
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.dominio.Restantes
import com.edwardgmx.orbita.ui.componentes.relojDeHoy
import java.time.LocalDate
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Lo que va encima del dibujo: zonas que se tocan, y textos que el sistema mueve solo. */
sealed interface Capa {
    class Toque(val x: Float, val y: Float, val w: Float, val h: Float, val descripcion: String, val intento: (Context) -> PendingIntent) : Capa
    class Hora(val cx: Float, val cy: Float, val tam: Float, val color: Int) : Capa
    class Tiempo(val x: Float, val cy: Float, val tam: Float, val color: Int, val estado: EstadoTiempo) : Capa
}

/** Foto de todo lo que un widget puede necesitar. Se calcula una vez aunque haya varios. */
class DatosWidget(val datos: Datos, val eventos: List<Evento>, val dia: Long, val minuto: Int, val aj: Ajustes, val tiempo: EstadoTiempo) {
    val elementos: List<Elemento> by lazy { Dia.conManana(datos, eventos, dia) }
    val faltan: Restantes by lazy { Dia.restantes(datos, dia, minuto, aj.inicioSemana) }
    val hoy: List<DiaHabito> by lazy { datos.activos.map { Reglas.evaluar(datos, it, dia) }.filter { it.toca || it.cumplido } }

    /** Hábitos para medir tiempo: primero los últimos usados y luego los que se miden en minutos u horas. */
    val conTiempo: List<Habito> by lazy {
        val usados = datos.activos.filter { it.tipo != TipoHabito.DEJAR }.associateWith { h -> datos.registros[h.id]?.values?.maxOfOrNull { l -> l.maxOf { if (it.segundos > 0) it.dia * 100_000 + it.id else 0L } } ?: 0L }
        usados.keys.sortedWith(compareByDescending<Habito> { usados.getValue(it) }.thenByDescending { Unidades.esTiempo(it.unidad) }.thenBy { it.orden })
    }
}

/** Dibuja un widget en un espacio de [w] por [h] dp. Con [vista] la hora también se dibuja, para las muestras dentro de la app. */
class Escena(
    internal val tipo: TipoWidget,
    internal val l: Lapiz,
    internal val w: Float,
    internal val h: Float,
    internal val x: DatosWidget,
    internal val op: OpcionesWidget,
    internal val t: ColoresWidget,
    internal val vista: Boolean = false,
    /** El número que le puso Android, para los botones que cambian solo este widget. */
    private val id: Int = 0,
) {
    val capas = mutableListOf<Capa>()

    /** Pantalla que se abre al tocar fuera de los botones. [CONFIGURAR] abre las opciones del widget. */
    var abrir = "hoy"
        internal set
    var descripcion = tipo.nombre
        internal set

    internal val factor = when (x.aj.contorno) {
        Contorno.SUAVE -> 1f
        Contorno.RECTO -> 0.4f
        Contorno.PILDORA -> 1.35f
    }
    internal val titulo get() = l.letras.titulo
    internal val cuerpo get() = l.letras.cuerpo
    internal val fuerte get() = l.letras.fuerte
    internal val inicioSemana get() = x.aj.inicioSemana

    fun pintar() = when (tipo) {
        TipoWidget.RELOJ, TipoWidget.RELOJ_CHICO -> soloReloj()
        TipoWidget.RELOJ_SIGUIENTE -> relojYSiguiente()
        TipoWidget.SIGUIENTE -> siguiente()
        TipoWidget.AGENDA -> agenda()
        TipoWidget.AGENDA_HORA -> agendaConHora()
        TipoWidget.PARTES -> mananaTardeNoche()
        TipoWidget.SIN_HORA -> sinHora()
        TipoWidget.HORARIO -> horarioDeLaSemana()
        TipoWidget.PROXIMA -> proximaClase()
        TipoWidget.LISTA -> lista()
        TipoWidget.AVANCE -> avance()
        TipoWidget.SEMANA -> semana()
        TipoWidget.TARJETA -> conHabito(this::historial)
        TipoWidget.SI_NO -> conHabito(this::siONo)
        TipoWidget.MEDIBLE -> conHabito(this::medible)
        TipoWidget.RAPIDO -> conHabito(this::rapido)
        TipoWidget.RACHA -> conHabito(this::racha)
        TipoWidget.MES -> conHabito(this::mes)
        TipoWidget.AVANCES -> avances()
        TipoWidget.CONSTANCIA -> constancia()
        TipoWidget.CAMBIOS -> cambios()
        TipoWidget.EN_QUE -> enQueSeFue()
        TipoWidget.MEDICION -> conHabito { hb, _ -> medicion(hb) }
        TipoWidget.TIEMPO -> tiempoDeLaSemana()
        TipoWidget.CRONOMETRO -> cronometro()
        TipoWidget.INICIAR -> iniciar()
        TipoWidget.AGREGAR -> agregar()
        TipoWidget.TAREAS -> tareas()
    }

    // --- Piezas ---

    internal fun tarjeta(color: Int = t.fondo) {
        l.caja(0f, 0f, w, h, 28 * factor, color)
        if (t.vidrio) l.borde(0f, 0f, w, h, 28 * factor, 1.2f, t.orilla)
    }

    internal fun toque(x0: Float, y0: Float, an: Float, al: Float, descripcion: String, intento: (Context) -> PendingIntent) {
        capas += Capa.Toque(x0.coerceAtLeast(0f), y0.coerceAtLeast(0f), min(an, w - x0), min(al, h - y0), descripcion, intento)
    }

    internal fun boton(icono: String, x0: Float, y0: Float, lado: Float, fondo: Int, tinta: Int, descripcion: String, grosor: Float = 2.5f, redondo: Boolean = false, intento: (Context) -> PendingIntent) {
        l.caja(x0, y0, lado, lado, if (redondo) lado / 2 else lado * 0.34f * factor, fondo)
        l.icono(icono, x0 + lado / 2, y0 + lado / 2, lado * 0.43f, tinta, grosor)
        toque(x0 - 5, y0 - 5, lado + 10, lado + 10, descripcion, intento)
    }

    /** Título a la izquierda y un dato a la derecha. Regresa dónde empieza el contenido. */
    internal fun encabezado(izquierda: String, derecha: String, color: Int = t.gris, y: Float = 15f): Float {
        val d = l.texto(derecha, w - 18, y, 26f, 14f, color, if (color == t.gris) cuerpo else fuerte, Lado.DERECHA, w * 0.55f, 11f)
        l.texto(izquierda, 18f, y, 26f, 20f, t.tinta, titulo, maximo = w - 46 - d, minimo = 14f)
        return y + 26
    }

    internal fun aviso(icono: String, a: String, b: String) {
        tarjeta()
        descripcion = "$a. $b"
        if (h < 115) {
            l.icono(icono, 36f, h / 2, 26f, t.acento)
            l.texto(a, 62f, h / 2 - 20, 21f, 16f, t.tinta, fuerte, maximo = w - 78, minimo = 11f)
            l.texto(b, 62f, h / 2 + 1, 18f, 13f, t.gris, maximo = w - 78, minimo = 10f)
            return
        }
        l.icono(icono, w / 2, h / 2 - 32, 34f, t.acento)
        l.texto(a, w / 2, h / 2 - 6, 24f, 18f, t.tinta, titulo, Lado.CENTRO, w - 28, 12f)
        l.texto(b, w / 2, h / 2 + 18, 20f, 14f, t.gris, lado = Lado.CENTRO, maximo = w - 28, minimo = 10f)
    }

    /** El hábito elegido, o el primero que sirva si todavía no se elige. */
    private fun conHabito(f: (Habito, DiaHabito) -> Unit) {
        val hb = if (op.habito > 0) x.datos.habito(op.habito)?.takeIf { !it.archivado } else x.datos.activos.firstOrNull(tipo::sirve)
        if (hb == null) {
            val hay = x.datos.activos.any(tipo::sirve)
            abrir = if (hay) CONFIGURAR else "nuevo"
            aviso("circulo_marca", if (hay) "Elige un hábito" else "Crea un hábito", if (tipo == TipoWidget.MEDIBLE || tipo == TipoWidget.RAPIDO || tipo == TipoWidget.MEDICION) "Que se mida" else "Toca aquí")
            return
        }
        val e = Reglas.evaluar(x.datos, hb, x.dia)
        abrir = "detalle/${hb.id}"
        descripcion = "${hb.nombre}: ${Frases.estado(e)}"
        f(hb, e)
    }

    private fun colorDia(hb: Habito, dia: Long): Int {
        val e = Reglas.evaluar(x.datos, hb, dia)
        return if (e.cumplido) t.tono(hb.color) else if (e.progreso > 0) t.parcial(hb.color) else t.vacia
    }

    // --- Reloj y agenda ---

    private val doce: Boolean get() = op.reloj12 ?: x.aj.reloj12

    /** Lo que se toca es más grande que lo que se ve, para no fallar. */
    private fun tocarVista(x0: Float, y0: Float, an: Float, al: Float) {
        if (!vista) toque(x0 - 9, y0 - 9, an + 18, al + 18, if (doce) "Ver en 24 horas" else "Ver en 12 horas") { Acciones.cambiarVista(it, id) }
    }

    /** Los dos números, con el que se está viendo encendido. */
    private fun botonVista(x0: Float, y0: Float) {
        l.caja(x0, y0, 66f, 30f, 15f, t.alta)
        listOf("12" to doce, "24" to !doce).forEachIndexed { i, (texto, si) ->
            if (si) l.caja(x0 + 3 + i * 30, y0 + 3, 30f, 24f, 12f, t.acento)
            l.texto(texto, x0 + 18 + i * 30, y0, 30f, 12.5f, if (si) t.sobreTono else t.tinta, fuerte, Lado.CENTRO)
        }
        tocarVista(x0, y0, 66f, 30f)
    }

    /** Cuando no caben los dos, un círculo con la vista que se tiene. */
    private fun circuloVista(cx: Float, cy: Float, d: Float) {
        l.caja(cx - d / 2, cy - d / 2, d, d, d / 2, t.alta)
        l.texto(if (doce) "12" else "24", cx, cy - d / 2, d, d * 0.44f, t.tinta, fuerte, Lado.CENTRO)
        tocarVista(cx - d / 2, cy - d / 2, d, d)
    }

    /** Con [soloHora] el reloj lleva iconos aunque sea chico, y lo que sigue se dice a un lado. */
    private fun esfera(x0: Float, y0: Float, lado: Float, soloHora: Boolean = false) {
        val nivel = if (lado >= 250) NivelReloj.COMPLETO else if (lado >= if (soloHora) 130 else 178) NivelReloj.MEDIO else NivelReloj.MINI
        val e = relojDeHoy(
            x.elementos, x.minuto, doce, x.aj.sueno(x.dia, x.eventos), t.oscuro, sinHora = !vista, faltan = x.faltan,
            unaLinea = !(op.lineasSeparadas ?: x.aj.lineasSeparadas), soloHora = soloHora,
        )
        PintorReloj(l.letras).pintar(l.c, x0, y0, lado, nivel, e, t.reloj)
        descripcion = "Reloj del día. ${e.centro.medio} ${e.centro.abajo}".trim()
        if (vista) return
        val u = lado / 360
        val conLineas = PintorReloj.conLineas(e)
        val (cy, tam) = when {
            nivel == NivelReloj.MINI -> 180f to 58f
            soloHora -> 180f to if (conLineas) 50f else 55f
            nivel == NivelReloj.COMPLETO -> if (conLineas) 166f to 38f else 165.5f to 40f
            else -> if (conLineas) 166f to 42f else 164.5f to 47f
        }
        capas += Capa.Hora(x0 + 180 * u, y0 + cy * u, tam * u, t.tinta)
    }

    private fun soloReloj() {
        tarjeta()
        val lado = min(w, h) - if (min(w, h) > 220) 14 else 12
        esfera((w - lado) / 2, (h - lado) / 2, lado)
        abrir = "reloj"
        if (min(w, h) < 120) return
        // En la esquina que deja libre el círculo. Los dos números solo si no tapan las horas de la orilla.
        val libre = hypot(w / 2 - 76, h / 2 - 40)
        if (lado >= 250 && libre >= lado * 0.49f) botonVista(w - 76, h - 40)
        else (lado * 0.18f).coerceIn(23f, 30f).let { d -> circuloVista(w - 7 - d / 2, h - 7 - d / 2, d) }
    }

    private val actual: Elemento? by lazy { Dia.momento(x.elementos, x.minuto, x.faltan).elemento }

    /** Cuando ya no sigue nada con hora: lo que falta de hoy, o que no hay nada. */
    private val sinNada: Pair<String, String> by lazy {
        val n = x.faltan.cuantos
        if (n == 0) "Nada más por hoy" to "Tu tiempo es libre" else (if (n == 1) "Falta 1 pendiente" else "Faltan $n pendientes") to if (x.faltan.sinHora) "Sin hora fija" else "Para hoy"
    }
    private val luego: Elemento? by lazy {
        actual?.let { a -> x.elementos.firstOrNull { it.forma != Forma.FRANJA && !it.hecho && it.clave != a.clave && it.inicio > x.minuto && it.inicio >= a.inicio } }
    }

    private fun relojYSiguiente() {
        tarjeta()
        val lado = min(h - 18, w * 0.48f)
        esfera(9f, (h - lado) / 2, lado, soloHora = true)
        abrir = "reloj"
        val x0 = lado + 24
        val an = w - x0 - 14
        // Arriba a la derecha. El primer renglón le deja su lugar si llegan a la misma altura.
        val boton = h >= 110 && w >= 230
        if (boton) circuloVista(w - 23, 23f, 28f)
        val e = actual
        val rato = if (h >= 100 && w >= 230) deEsteRato() else emptyList()
        val parte = ParteDia.de(x.minuto)
        if (e == null && rato.any { !it.hecho }) {
            // Ya no sigue nada con hora: se ven los hábitos que todavía se pueden hacer.
            val al = 44f
            val caben = ((h - 46) / al).toInt().coerceIn(1, rato.size)
            val y0 = (h - 28 - caben * al) / 2
            l.texto(parte.nombre, x0, y0, 24f, 18f, parte.letra(t.oscuro), titulo, maximo = an - 30)
            rato.take(caben).forEachIndexed { i, hb ->
                val y = y0 + 28 + i * al
                suelto(hb, x0 + 11, y + al / 2, 22f)
                l.texto(hb.titulo, x0 + 33, y, al, 15f, if (hb.hecho) t.gris else t.tinta, fuerte, maximo = an - 33, minimo = 11.5f)
                toque(x0 - 4, y, an + 8, al, if (hb.hecho) "Desmarcar ${hb.titulo}" else "Marcar ${hb.titulo}", marcar(hb))
            }
            return
        }
        if (e == null) {
            val alto = l.parrafo(sinNada.first, x0, h / 2 - 34, an, 20f, t.tinta, titulo)
            l.texto(sinNada.second, x0, h / 2 - 28 + alto, 18f, 14f, t.gris, maximo = an, minimo = 11f)
            return
        }
        val lineas = if (h >= 150) 2 else 1
        val altoTitulo = l.parrafo(e.titulo, 0f, 0f, an, 20f, t.tinta, titulo, lineas, medir = true)
        val conRato = rato.isNotEmpty() && h >= 135
        val extra = luego?.takeIf { h >= 135 && !conRato }?.let { "Luego, ${it.titulo} a ${Fechas.conArticulo(it.inicio)}" }
        val altoExtra = if (conRato) 50f else if (extra == null) 0f else 21 + l.parrafo(extra, 0f, 0f, an, 13.5f, t.tinta, medir = true)
        var y = (h - 18 - altoTitulo - 20 - altoExtra) / 2
        l.texto(Frases.falta(e, x.minuto).mayuscula(), x0, y, 18f, 14f, t.reloj.marca(e), fuerte, maximo = if (boton && y < 40) an - 28 else an, minimo = 11f)
        y += 19 + l.parrafo(e.titulo, x0, y + 19, an, 20f, t.tinta, titulo, lineas)
        l.texto(if (e.duracion > 0) "Dura ${Fechas.duracion(e.duracion)}" else "A ${Fechas.conArticulo(e.inicio)}", x0, y + 1, 18f, 14f, t.gris, maximo = an, minimo = 11f)
        if (conRato) {
            val caben = ((an - 48) / 38).toInt().coerceIn(1, 4)
            val lista = rato.take(caben)
            val celda = min(44f, (an - 48) / lista.size)
            l.texto(parte.nombre, x0, y + 26, 40f, 14f, parte.letra(t.oscuro), fuerte, maximo = an - celda * lista.size - 4, minimo = 11f)
            lista.forEachIndexed { i, hb ->
                val cx = w - 14 - celda * (lista.size - i - 0.5f)
                suelto(hb, cx, y + 46, 24f)
                toque(cx - celda / 2, y + 24, celda, 44f, if (hb.hecho) "Desmarcar ${hb.titulo}" else "Marcar ${hb.titulo}", marcar(hb))
            }
        }
        if (extra != null) {
            l.caja(x0, y + 29, an, 1f, 0f, t.linea)
            l.parrafo(extra, x0, y + 39, an, 13.5f, t.tinta)
        }
    }

    private fun siguiente() {
        abrir = "reloj"
        val e = actual
        if (e == null) {
            aviso(if (x.faltan.cuantos == 0) "sol" else "lista", sinNada.first, sinNada.second)
            return
        }
        val ahora = x.minuto
        val color = ColoresReloj.OSCURO.bloque(e)
        val tinta = tintaSobre(color)
        tarjeta(t.velo(color))
        val enCurso = e.inicio <= ahora
        val falta = if (enCurso) Fechas.conVerbo("Queda", e.fin - ahora) else Fechas.conVerbo("Falta", e.inicio - ahora)
        descripcion = "${e.titulo}. $falta"
        val hora = Frases.horario(e.copy(fin = e.inicio))
        val chico = h < 95
        val y0 = if (chico) 9f else 15f
        val an = l.texto(hora, w - 18, y0, 28f, 15f, tinta, fuerte, Lado.DERECHA, w * 0.45f, 11f)
        l.texto(e.titulo, 18f, y0, 28f, if (chico) 20f else 24f, tinta, titulo, maximo = w - 48 - an, minimo = 14f)
        val abajo = h - if (chico) 10 else 18
        val dura = if (e.duracion > 0) l.texto("Dura ${Fechas.duracion(e.duracion)}", w - 18, abajo - 38, 20f, 15f, tinta, fuerte, Lado.DERECHA, w * 0.45f, 11f) else 0f
        l.texto(falta, 18f, abajo - 38, 20f, 15f, tinta, fuerte, maximo = w - 46 - dura, minimo = 11f)
        // En curso avanza con lo que ya pasó; si no, con lo que se acorta la espera desde lo último que terminó.
        val desde = if (enCurso) e.inicio else max(e.inicio - 360, x.elementos.filter { it.forma != Forma.FRANJA && it.fin <= ahora }.maxOfOrNull { it.fin } ?: 0)
        val hasta = if (enCurso) e.fin else e.inicio
        val avance = ((ahora - desde).toFloat() / (hasta - desde).coerceAtLeast(1)).coerceIn(0.03f, 1f)
        l.caja(18f, abajo - 10, w - 36, 10f, 5f, Paleta.mezclar(color, 0xFFFFFFFF.toInt(), 0.38f))
        l.caja(18f, abajo - 10, (w - 36) * avance, 10f, 5f, tinta)
    }

    private fun agenda() {
        val ahora = x.minuto
        abrir = "reloj"
        val dormir = listOfNotNull(x.aj.sueno(x.dia, x.eventos).hoy(ahora)?.let { Elemento("dormir", Origen.SUENO, Forma.BLOQUE, "Dormir", it.inicio, it.fin) })
        val lista = (listOfNotNull(Dia.enCurso(x.elementos, ahora)) + Dia.pendientes(x.elementos, ahora) + dormir).distinctBy { it.clave }.sortedWith(compareBy({ it.inicio }, { it.fin }))
        if (lista.isEmpty()) {
            aviso(if (x.faltan.cuantos == 0) "sol" else "lista", sinNada.first, sinNada.second)
            return
        }
        tarjeta()
        val y0 = encabezado("Lo que sigue hoy", Fechas.muyCorta(x.dia)) + 5
        val alto = 54f
        val caben = ((h - y0 - 8) / alto).toInt().coerceAtLeast(1)
        descripcion = "Lo que sigue: " + lista.take(caben).joinToString { it.titulo }
        lista.take(caben).forEachIndexed { i, e ->
            val y = y0 + i * alto
            val cy = y + alto / 2
            marca(e, 27f, cy)
            val manana = e.inicio >= MINUTOS_DIA && e.origen != Origen.SUENO
            val derecha = if (e.forma == Forma.FRANJA) Frases.parteCorta(e.inicio % MINUTOS_DIA, (e.fin - 1) % MINUTOS_DIA + 1) else Fechas.hora(e.inicio)
            val an = l.texto(derecha, w - 18, y, alto, 14f, t.tinta, fuerte, Lado.DERECHA, w * 0.34f, 11f)
            val nota = when {
                e.duracion > 0 && e.forma == Forma.BLOQUE -> if (e.inicio <= ahora) Fechas.conVerbo("Queda", e.fin - ahora) else "Dura ${Fechas.duracion(e.duracion)}"
                e.origen == Origen.TAREA -> "Tarea"
                e.nota.isNotEmpty() -> e.nota
                e.forma == Forma.FRANJA -> "Sin hora fija"
                else -> if (e.origen == Origen.HABITO) "Hábito" else "Evento"
            }
            l.texto(e.titulo, 48f, cy - 20, 21f, 16f, t.tinta, fuerte, maximo = w - 78 - an, minimo = 13f)
            l.texto(if (manana) "Mañana, ${nota.replaceFirstChar { it.lowercaseChar() }}" else nota, 48f, cy + 1, 18f, 14f, t.gris, maximo = w - 78 - an, minimo = 11f)
            val ruta = if (e.origen == Origen.HABITO) "habito/${e.refId}" else if (e.origen == Origen.TAREA) "tarea?id=${e.refId}" else if (e.origen == Origen.FIJO) "plan" else "reloj"
            toque(0f, y, w, alto, "${e.titulo}, $derecha") { abrirEn(it, ruta) }
        }
    }

    private fun marca(e: Elemento, cx: Float, cy: Float) {
        val color = if (e.origen == Origen.SUENO) (if (t.oscuro) 0xFF55636A.toInt() else 0xFFAEBBB6.toInt()) else t.reloj.marca(e)
        when {
            e.forma == Forma.FRANJA -> {
                // Una línea con su icono en medio, como en el reloj.
                l.caja(cx - 2, cy - 20, 4f, 8f, 2f, color)
                l.icono(e.icono, cx, cy, 17f, color, 2.2f)
                l.caja(cx - 2, cy + 12, 4f, 8f, 2f, color)
            }
            e.forma == Forma.BLOQUE -> l.caja(cx - 7, cy - 18, 14f, 36f, 7 * factor, color)
            else -> l.borde(cx - 9, cy - 9, 18f, 18f, if (e.origen == Origen.TAREA) 5f else 9f, 2.5f, color)
        }
    }

    // --- Todos los hábitos ---

    private fun lista() {
        val todos = x.hoy
        if (todos.isEmpty()) {
            val nada = x.datos.activos.isEmpty()
            abrir = if (nada) "nuevo" else "hoy"
            aviso(if (nada) "circulo_marca" else "sol", if (nada) "Crea tu primer hábito" else "Hoy descansas", if (nada) "Toca aquí para empezar" else "Ningún hábito toca este día")
            return
        }
        tarjeta()
        val (hechos, total) = Estadisticas.conteoHoy(x.datos, x.dia, inicioSemana)
        val y0 = encabezado("Hoy", if (hechos == total) "Todos listos" else "$hechos de $total listos") + 5
        descripcion = "Hábitos de hoy, $hechos de $total listos"
        val alto = ((h - y0 - 8) / todos.size).coerceIn(50f, 66f)
        val caben = ((h - y0 - 7) / alto).toInt().coerceAtLeast(1)
        val visibles = if (todos.size <= caben) todos else (todos.filter { !it.cumplido } + todos.filter { it.cumplido }).take(caben)
        visibles.forEachIndexed { i, e ->
            val y = y0 + i * alto
            val cy = y + alto / 2
            val bx = w - 14 - 44
            l.anillo(e, 38f, cy, 20f, t)
            l.texto(e.habito.nombre, 70f, cy - 20, 21f, 16f, t.tinta, fuerte, maximo = bx - 80, minimo = 12f)
            l.texto(Frases.estado(e), 70f, cy + 1, 18f, 14f, t.gris, maximo = bx - 80, minimo = 11f)
            toque(0f, y, bx - 6, alto, "Abrir ${e.habito.nombre}") { abrirEn(it, "habito/${e.habito.id}") }
            marcar(e, bx, cy - 22, 44f)
        }
    }

    /** El mismo botón de las tarjetas de la app: marca, suma o quita lo último. */
    private fun marcar(e: DiaHabito, x0: Float, y0: Float, lado: Float) {
        val lleno = e.lleno
        val suma = e.suma
        boton(
            if (suma) "mas" else "marca", x0, y0, lado, if (lleno) t.tono(e.habito.color) else t.alta, if (lleno) t.sobreTono else t.tinta,
            if (lleno) "Quitar lo último de ${e.habito.nombre}" else if (suma) "Sumar a ${e.habito.nombre}" else "Marcar ${e.habito.nombre}",
        ) { Acciones.tocar(it, e.habito.id) }
    }

    private fun avance() {
        val fondo = t.acentoPastel
        val tinta = tintaSobre(fondo)
        val (hechos, total) = Estadisticas.conteoHoy(x.datos, x.dia, inicioSemana)
        tarjeta(t.velo(fondo))
        descripcion = "Hábitos de hoy, $hechos de $total"
        val p = min(18f, w * 0.11f)
        l.texto(if (total > 0 && hechos == total) "Todo listo hoy" else "Hábitos de hoy", p, p - 2, 20f, 15f, tinta, fuerte, maximo = w - 2 * p, minimo = 11f)
        val yBarra = h - p - 10
        l.texto(if (total == 0) "Libre" else "$hechos de $total", p, yBarra - 62, 52f, min(46f, h * 0.27f), tinta, titulo, maximo = w - 2 * p, minimo = 22f)
        if (total == 0) return
        val apagado = Paleta.mezclar(fondo, 0xFF000000.toInt(), 0.24f)
        if (total <= 10) {
            val an = (w - 2 * p - 5 * (total - 1)) / total
            repeat(total) { i -> l.caja(p + i * (an + 5), yBarra, an, 10f, 5f, if (i < hechos) tinta else apagado) }
        } else {
            l.caja(p, yBarra, w - 2 * p, 10f, 5f, apagado)
            if (hechos > 0) l.caja(p, yBarra, (w - 2 * p) * hechos / total, 10f, 5f, tinta)
        }
    }

    private fun semana() {
        val todos = x.datos.activos
        abrir = if (todos.isEmpty()) "nuevo" else "habitos"
        if (todos.isEmpty()) {
            aviso("circulo_marca", "Crea tu primer hábito", "Toca aquí para empezar")
            return
        }
        tarjeta()
        val nombre = (w * 0.29f).coerceIn(70f, 130f)
        val x0 = 18 + nombre + 6
        val an = (w - x0 - 18 - 36) / 7
        l.texto("7 días", 18f, 15f, 26f, 20f, t.tinta, titulo, maximo = nombre)
        val dias = (x.dia - 6..x.dia).toList()
        dias.forEachIndexed { i, d -> l.texto(Fechas.letra(d), x0 + i * (an + 6) + an / 2, 15f, 26f, 13f, if (d == x.dia) t.tinta else t.gris, fuerte, Lado.CENTRO) }
        val y0 = 47f
        val alto = ((h - y0 - 12) / todos.size).coerceIn(24f, 48f)
        val caben = ((h - y0 - 10) / alto).toInt().coerceAtLeast(1)
        todos.take(caben).forEachIndexed { f, hb ->
            val y = y0 + f * alto
            l.texto(hb.nombre, 18f, y, alto, 15f, t.tinta, fuerte, maximo = nombre, minimo = 12f)
            dias.forEachIndexed { i, d ->
                val al = min(alto - 6, 36f)
                val e = Reglas.evaluar(x.datos, hb, d)
                val cx = x0 + i * (an + 6)
                val cy = y + (alto - al) / 2
                if (!e.toca && e.progreso == 0f) l.caja(cx + an / 2 - 2, y + alto / 2 - 2, 4f, 4f, 2f, t.alta)
                else l.caja(cx, cy, an, al, 10 * factor, colorDia(hb, d))
            }
            toque(0f, y, w, alto, hb.nombre) { abrirEn(it, "detalle/${hb.id}") }
        }
    }

    // --- Un hábito ---

    private fun textoRacha(hb: Habito): String {
        val r = Reglas.racha(x.datos, hb, x.dia, inicioSemana)
        return if (r.actual == 0) "Mejor racha: ${r.mejor}" else "Racha de ${r.actual} ${r.unidad()}"
    }

    private fun historial(hb: Habito, e: DiaHabito) {
        tarjeta()
        val y0 = encabezado(hb.nombre, textoRacha(hb), t.tono(hb.color)) + 9
        val sep = 4f
        val alto = ((h - y0 - 16 - 6 * sep) / 7).coerceIn(4f, 24f)
        val columnas = ((w - 36 + sep) / (alto + sep)).toInt().coerceIn(4, 53)
        val an = (w - 36 - (columnas - 1) * sep) / columnas
        val ultima = Reglas.inicioDeSemana(x.dia, inicioSemana)
        for (k in 0 until columnas) for (d in 0..6) {
            val dia = ultima - 7L * (columnas - 1 - k) + d
            if (dia <= x.dia) l.caja(18 + k * (an + sep), y0 + d * (alto + sep), an, alto, min(5f, alto * 0.32f) * factor, colorDia(hb, dia))
        }
        descripcion = "${hb.nombre}. ${textoRacha(hb)}. Hoy: ${Frases.estado(e)}"
    }

    private fun siONo(hb: Habito, e: DiaHabito) {
        val pastel = Paleta.de(hb.color).pastel
        val tinta = if (e.cumplido) tintaSobre(pastel) else t.tinta
        tarjeta(if (e.cumplido) t.velo(pastel) else t.fondo)
        val p = min(18f, w * 0.11f)
        val ic = min(44f, h * 0.28f)
        l.icono(hb.icono, p + ic / 2, p + ic / 2, ic, if (e.cumplido) tinta else t.tono(hb.color), 1.8f)
        val r = 13f
        if (e.cumplido) {
            l.caja(w - p - 2 * r, p, 2 * r, 2 * r, r, tinta)
            l.icono("marca", w - p - r, p + r, 15f, pastel, 3.2f)
        } else l.arco(w - p - r, p + r, r - 1.2f, 2.4f, t.gris)
        l.texto(hb.nombre, p, h - p - 50, 30f, 25f, tinta, titulo, maximo = w - 2 * p, minimo = 14f)
        val nota = when {
            e.cumplido -> if (hb.tipo == TipoHabito.DEJAR) "Lo evitaste hoy" else "Hecho hoy"
            e.varios -> "${e.hechos} de ${e.tramos.size} hechos"
            e.omitido -> "Omitido por hoy"
            hb.tipo == TipoHabito.DEJAR -> "¿Lo evitaste?"
            else -> "Toca al hacerlo"
        }
        l.texto(nota, p, h - p - 20, 20f, 15f, if (e.cumplido) tinta else t.gris, if (e.cumplido) fuerte else cuerpo, maximo = w - 2 * p, minimo = 11f)
        toque(0f, 0f, w, h, "${hb.nombre}, $nota") { Acciones.tocar(it, hb.id) }
    }

    private fun medible(hb: Habito, e: DiaHabito) {
        tarjeta()
        val p = min(16f, w * 0.1f)
        val lado = min(50f, h * 0.3f)
        abrir = "habito/${hb.id}"
        l.anillo(e, p + lado / 2, p + lado / 2, lado * 0.48f, t)
        boton("mas", w - p - lado, p, lado, Paleta.de(hb.color).pastel, tintaSobre(Paleta.de(hb.color).pastel), "Sumar ${Unidades.amable(hb.paso, hb.unidad)} a ${hb.nombre}", 2.6f) { Acciones.sumar(it, hb.id, hb.paso) }
        l.texto(hb.nombre, p, h - p - 49, 28f, 23f, t.tinta, titulo, maximo = w - 2 * p, minimo = 14f)
        l.texto(Unidades.avance(Math.round(e.valor * 100) / 100.0, e.meta, hb.unidad), p, h - p - 21, 20f, 15f, if (e.cumplido) t.tono(hb.color) else t.gris, if (e.cumplido) fuerte else cuerpo, maximo = w - 2 * p, minimo = 11f)
    }

    private fun rapido(hb: Habito, e: DiaHabito) {
        val tono = Paleta.de(hb.color)
        tarjeta(t.velo(Paleta.mezclar(tono.parcial, 0xFF000000.toInt(), 0.2f)))
        abrir = "habito/${hb.id}"
        val u = Unidades.de(hb.unidad)
        val cantidades = (if (u in Unidades.BASE) u.rapidos.take(2).map { it.valor } else listOf(hb.paso, hb.paso * 2)).take(if (w < 240) 1 else 2)
        val alto = min(52f, h - 24)
        var xb = w - 12
        for (v in cantidades.reversed()) {
            val s = Unidades.suma(v, hb.unidad)
            val an = max(58f, l.ancho(s, 15f, fuerte) + 28)
            xb -= an
            l.caja(xb, (h - alto) / 2, an, alto, 18 * factor, tono.pastel)
            l.texto(s, xb + an / 2, (h - alto) / 2, alto, 15f, tintaSobre(tono.pastel), fuerte, Lado.CENTRO)
            toque(xb - 3, 0f, an + 6, h, "Sumar ${Unidades.amable(v, hb.unidad)} a ${hb.nombre}") { Acciones.sumar(it, hb.id, v) }
            xb -= 8
        }
        val claro = Paleta.mezclar(tono.pastel, 0xFFFFFFFF.toInt(), 0.62f)
        l.texto(hb.nombre, 18f, h / 2 - 25, 19f, 14f, claro, fuerte, maximo = xb - 22, minimo = 11f)
        l.texto(Unidades.avance(Math.round(e.valor * 100) / 100.0, e.meta, hb.unidad), 18f, h / 2 - 5, 30f, 23f, 0xFFF1F5F3.toInt(), titulo, maximo = xb - 22, minimo = 13f)
    }

    private fun racha(hb: Habito, e: DiaHabito) {
        val r = Reglas.racha(x.datos, hb, x.dia, inicioSemana)
        val pastel = Paleta.de(hb.color).pastel
        val tinta = tintaSobre(pastel)
        tarjeta(t.velo(pastel))
        val p = min(18f, w * 0.11f)
        l.texto(hb.nombre, p, p - 2, 20f, 15f, tinta, fuerte, maximo = w - 2 * p - 26, minimo = 11f)
        l.icono("fuego", w - p - 10, p + 8, 20f, tinta, 2.2f)
        l.texto("${r.actual}", p, h - p - 86, 64f, min(62f, h * 0.36f), tinta, titulo, maximo = w - 2 * p, minimo = 30f)
        l.texto("${r.unidad()} de racha", p, h - p - 20, 20f, 15f, tinta, fuerte, maximo = w - 2 * p, minimo = 11f)
        descripcion = "${hb.nombre}: ${r.actual} ${r.unidad()} de racha" + if (e.cumplido) "" else ", hoy sin marcar"
    }

    private fun mes(hb: Habito, e: DiaHabito) {
        tarjeta()
        val hoy = LocalDate.ofEpochDay(x.dia)
        val uno = hoy.withDayOfMonth(1).toEpochDay()
        val primero = Reglas.primerDia(x.datos, hb)
        val pasados = (max(uno, primero)..x.dia).map { Reglas.evaluar(x.datos, hb, it) }
        val hechos = pasados.count { it.cumplido }
        val tocaban = pasados.count { it.cumplido || it.toca && !it.omitido && it.dia != x.dia }
        val y0 = encabezado(hb.nombre, "${Fechas.mes(hoy).mayuscula()}, $hechos de $tocaban", t.tono(hb.color)) + 8
        descripcion = "${hb.nombre} en ${Fechas.mes(hoy)}: $hechos de $tocaban días. Hoy: ${Frases.estado(e)}"
        val huecos = Math.floorMod(Fechas.diaSemana(uno) - inicioSemana, 7)
        val filas = (huecos + hoy.lengthOfMonth() + 6) / 7
        val sep = 5f
        val an = (w - 36 - 6 * sep) / 7
        val alto = ((h - y0 - 15 - (filas - 1) * sep) / filas).coerceIn(8f, 46f)
        for (n in 1..hoy.lengthOfMonth()) {
            val dia = uno + n - 1
            val k = huecos + n - 1
            val cx = 18 + (k % 7) * (an + sep)
            val cy = y0 + (k / 7) * (alto + sep)
            val d = Reglas.evaluar(x.datos, hb, dia)
            val visible = dia in primero..x.dia && (d.toca && !d.omitido || d.progreso > 0)
            if (visible) l.caja(cx, cy, an, alto, min(11f, alto * 0.32f) * factor, colorDia(hb, dia))
            if (dia == x.dia) l.borde(cx, cy, an, alto, min(11f, alto * 0.32f) * factor, 2f, t.tinta)
            if (alto >= 15) l.texto("$n", cx + an / 2, cy, alto, min(14f, alto * 0.52f), if (d.cumplido) t.sobreTono else if (d.progreso > 0 || dia == x.dia) t.tinta else t.gris, fuerte, Lado.CENTRO)
        }
    }

    // --- Avances y tiempo ---

    private fun avances() {
        abrir = "avances"
        val r = Estadisticas.resumen(x.datos, Periodo.MES, x.dia, 0, inicioSemana)
        val total = r.porcentaje
        if (total == null) {
            aviso("barras", "Aún no hay avances", "Marca un hábito para empezar")
            return
        }
        tarjeta()
        descripcion = "$total% de tus metas de ${Fechas.mes(LocalDate.ofEpochDay(x.dia))}"
        val lado = min(h - 32, w * 0.46f)
        val u = lado / 198
        val cx = 17 + lado / 2
        val pista = if (t.vidrio) t.alta else if (t.oscuro) 0xFF1F282B.toInt() else t.vacia
        r.habitos.take(6).forEachIndexed { i, a ->
            val radio = (93 - i * 13.5f) * u
            l.arco(cx, h / 2, radio, 9 * u, pista)
            if (a.porcentaje > 0) l.arco(cx, h / 2, radio, 9 * u, t.tono(a.habito.color), giro = 3.6f * a.porcentaje, redondo = true)
        }
        val x0 = lado + 38
        val an = w - x0 - 14
        l.texto("$total%", x0, h / 2 - 50, 54f, 50f, t.tinta, titulo, maximo = an, minimo = 26f)
        l.parrafo("de tus metas de ${Fechas.mes(LocalDate.ofEpochDay(x.dia))}", x0, h / 2 + 6, an, 15f, t.gris)
    }

    private fun tiempoDeLaSemana() {
        val hb = x.datos.habito(op.habito)?.takeIf { op.habito > 0 }
        abrir = if (hb != null) "detalle/${hb.id}" else "avances"
        val deQuienes = if (hb != null) listOf(hb) else x.datos.activos
        val dias = (x.dia - 6..x.dia).toList()
        val segundos = dias.map { d -> deQuienes.sumOf { Estadisticas.segundosDe(x.datos, it, d) } }
        val total = segundos.sum()
        tarjeta()
        val color = if (hb != null) t.tono(hb.color) else t.acento
        val y0 = encabezado("${Estadisticas.horas(total)} en 7 días", hb?.nombre ?: "Todo tu tiempo", color) + 8
        descripcion = "${hb?.nombre ?: "Todos los hábitos"}: ${Estadisticas.horas(total)} en 7 días"
        val maximo = segundos.max().coerceAtLeast(1)
        val yLetras = h - 30
        val an = (w - 36 - 6 * 10) / 7
        dias.forEachIndexed { i, d ->
            val cx = 18 + i * (an + 10)
            val al = if (segundos[i] == 0L) 4f else ((yLetras - 4 - y0) * segundos[i] / maximo).coerceAtLeast(7f)
            val fuerza = if (segundos[i] == 0L) t.alta else if (segundos[i] * 2 >= maximo) color else Paleta.mezclar(color, t.fondoPleno, 0.45f)
            l.caja(cx, yLetras - 4 - al, an, al, 9 * factor, fuerza)
            l.texto(Fechas.letra(d), cx + an / 2, yLetras, 18f, 13f, if (d == x.dia) t.tinta else t.gris, fuerte, Lado.CENTRO)
        }
    }

    private fun cronometro() {
        val e = x.tiempo
        val activo = x.datos.habito(e.habitoId)?.takeIf { e.activo }
        val hb = activo ?: x.conTiempo.firstOrNull()
        if (hb == null) {
            abrir = "nuevo"
            aviso("cronometro", "Crea un hábito", "para medir tu tiempo")
            return
        }
        tarjeta()
        abrir = "tiempo?habito=${hb.id}"
        val lado = min(52f, h - 22)
        val y = (h - lado) / 2
        val x2 = w - 14 - lado
        val fin = if (activo != null) x2 - lado - 10 else x2
        l.texto(hb.nombre, 18f, h / 2 - 27, 19f, 14f, t.tono(hb.color), fuerte, maximo = fin - 28, minimo = 11f)
        if (activo == null) {
            descripcion = "Cronómetro listo para ${hb.nombre}"
            l.texto("00:00", 18f, h / 2 - 9, 36f, 30f, t.tinta, titulo)
            boton("play", x2, y, lado, t.acento, t.sobreTono, "Iniciar ${hb.nombre}", redondo = true) { Acciones.iniciar(it, hb.id) }
            return
        }
        descripcion = "${hb.nombre}, tiempo ${if (e.corriendo) "en marcha" else "en pausa"}"
        if (e.corriendo && !vista) capas += Capa.Tiempo(18f, h / 2 + 9, 30f, t.tinta, e)
        else l.texto(Fechas.cronometro((if (e.regresiva) e.restante() else e.transcurrido()) / 1000), 18f, h / 2 - 9, 36f, 30f, if (e.corriendo) t.tinta else t.gris, titulo, maximo = fin - 28, minimo = 18f)
        boton(if (e.corriendo) "pausa" else "play", fin, y, lado, t.alta, t.tinta, if (e.corriendo) "Pausar" else "Continuar", redondo = true) { Acciones.tiempo(it, if (e.corriendo) "pausar" else "continuar") }
        boton("marca", x2, y, lado, t.acento, t.sobreTono, "Terminar y guardar", 2.8f, redondo = true) { Acciones.tiempo(it, "terminar") }
    }

    /** Tres botones iguales a lo ancho. */
    private fun tresBotones(n: Int, dibujar: (Int, Float, Float, Float, Float) -> Unit) {
        val margen = min(14f, h * 0.17f)
        val an = (w - 2 * margen - 8 * (n - 1)) / n
        repeat(n) { i -> dibujar(i, margen + i * (an + 8), margen, an, h - 2 * margen) }
    }

    private fun iniciar() {
        val lista = x.conTiempo.take(3)
        if (lista.isEmpty()) {
            abrir = "nuevo"
            aviso("cronometro", "Crea un hábito", "para medir tu tiempo")
            return
        }
        tarjeta()
        abrir = "tiempo"
        tresBotones(lista.size) { i, x0, y0, an, al ->
            val hb = lista[i]
            val corre = x.tiempo.corriendo && x.tiempo.habitoId == hb.id
            val pastel = Paleta.de(hb.color).pastel
            val tinta = tintaSobre(pastel)
            l.caja(x0, y0, an, al, 18 * factor, pastel)
            val s = if (corre) "En marcha" else hb.nombre
            val conIcono = al >= 50
            if (conIcono) l.icono(if (corre) "cronometro" else "play", x0 + an / 2, y0 + al / 2 - 10, 16f, tinta, 2.4f)
            l.texto(s, x0 + an / 2, if (conIcono) y0 + al / 2 else y0, if (conIcono) 20f else al, 14f, tinta, fuerte, Lado.CENTRO, an - 12, 10f)
            toque(x0, 0f, an, h, if (corre) "${hb.nombre} en marcha" else "Iniciar ${hb.nombre}") { if (corre) abrirEn(it, "tiempo?habito=${hb.id}") else Acciones.iniciar(it, hb.id) }
        }
    }

    private fun agregar() {
        tarjeta()
        val opciones = listOf(Triple("Hábito", "circulo_marca", "nuevo"), Triple("Tarea", "tarea", "tarea?id=0&dia=${x.dia}"), Triple("Tiempo", "cronometro", "tiempo"))
        tresBotones(3) { i, x0, y0, an, al ->
            val (nombre, icono, ruta) = opciones[i]
            l.caja(x0, y0, an, al, 18 * factor, t.alta)
            val conIcono = al >= 50
            if (conIcono) l.icono(icono, x0 + an / 2, y0 + al / 2 - 10, 18f, t.acento, 2.2f)
            l.texto(if (conIcono) nombre else "+ $nombre", x0 + an / 2, if (conIcono) y0 + al / 2 + 1 else y0, if (conIcono) 20f else al, 14f, t.tinta, fuerte, Lado.CENTRO, an - 10, 10f)
            toque(x0, 0f, an, h, "Agregar $nombre") { abrirEn(it, ruta) }
        }
    }

    private fun tareas() {
        tarjeta()
        abrir = "tareas"
        val elegida = x.datos.listas.firstOrNull { it.id == op.lista }
        val lista = x.datos.tareas.filter { !it.hecha && (elegida == null || it.listaId == elegida.id) }
            .sortedWith(compareBy({ it.dia ?: Long.MAX_VALUE }, { it.hora ?: 9999 }, { it.orden }))
        val nombre = elegida?.nombre ?: "Pendientes"
        l.texto(if (lista.isEmpty()) nombre else "$nombre, ${lista.size}", 18f, 15f, 36f, 20f, t.tinta, titulo, maximo = w - 90, minimo = 14f)
        boton("mas", w - 14 - 38, 14f, 38f, t.acento, t.sobreTono, "Agregar tarea") { abrirEn(it, "tarea?id=0&dia=${x.dia}") }
        descripcion = "$nombre, ${lista.size} pendientes"
        val y0 = 57f
        if (lista.isEmpty()) {
            l.texto("Sin pendientes", w / 2, y0, h - y0 - 20, 16f, t.gris, lado = Lado.CENTRO, maximo = w - 30)
            return
        }
        val alto = 46f
        val caben = ((h - y0 - 6) / alto).toInt().coerceAtLeast(1)
        lista.take(caben).forEachIndexed { i, tarea ->
            val y = y0 + i * alto
            val cy = y + alto / 2
            l.arco(29f, cy, 10f, 2f, t.gris)
            val cuando = cuando(tarea)
            val urge = tarea.dia != null && tarea.dia <= x.dia
            val an = l.texto(cuando, w - 18, y, alto, 14f, if (urge) t.urgente else t.gris, fuerte, Lado.DERECHA, w * 0.4f, 11f)
            l.texto(tarea.titulo, 51f, y, alto, 16f, t.tinta, cuerpo, maximo = w - 79 - an, minimo = 13f)
            toque(48f, y, w - 48, alto, tarea.titulo) { abrirEn(it, "tarea?id=${tarea.id}") }
            toque(0f, y, 48f, alto, "Completar ${tarea.titulo}") { Acciones.tareaHecha(it, tarea.id) }
        }
    }

    private fun cuando(tarea: Tarea): String {
        val dia = tarea.dia ?: return ""
        if (dia == x.dia && tarea.hora != null) return Fechas.hora(tarea.hora)
        return Fechas.relativa(dia, x.dia)
    }

    companion object {
        const val CONFIGURAR = "configurar"
    }
}
