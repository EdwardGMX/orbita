package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.DialogoFecha
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.DialogoNumero
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Opcion
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import com.edwardgmx.orbita.ui.tema.placa
import com.edwardgmx.orbita.dominio.Vidrio
import com.edwardgmx.orbita.ui.tema.ConLuz
import com.edwardgmx.orbita.ui.tema.disco
import com.edwardgmx.orbita.ui.tema.resplandor

private const val REGRESIVA = 1
private const val MANUAL = 2

/** Registrar tiempo con cronómetro, cuenta regresiva o a mano. */
@Composable
fun PantallaTiempo(ir: Ir, habito: Long, tramo: Int, modo: Int) {
    val app = LocalContext.current.orbita
    val d = LocalDatos.current
    val c = Orbita.colores
    val est by app.cronometro.estado.collectAsStateWithLifecycle()
    val posibles = d.activos.filter { it.tipo != TipoHabito.DEJAR }
    var elegido by rememberSaveable { mutableLongStateOf(if (habito > 0) habito else if (est.activo) est.habitoId else sugerido(d, posibles)) }
    var modoActual by rememberSaveable { mutableIntStateOf(if (est.activo && est.habitoId == elegido) (if (est.regresiva) REGRESIVA else 0) else modo) }
    var elegir by remember { mutableStateOf(false) }
    var sesiones by remember { mutableStateOf(false) }
    val h = d.habito(elegido)

    if (h == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Encabezado("Registrar tiempo", ir::atras)
            Vacio("cronometro", "Primero crea un hábito", "El tiempo se guarda en un hábito, por ejemplo Estudiar o Leer.", accion = "Crear hábito", alTocar = ir::nuevoHabito)
        }
        return
    }

    val hoy = LocalAhora.current.dia
    val mia = est.activo && est.habitoId == h.id
    val ahora by produceState(System.currentTimeMillis(), est) {
        value = System.currentTimeMillis()
        while (est.corriendo) {
            delay(1000 - est.transcurrido() % 1000 + 6)
            value = System.currentTimeMillis()
        }
    }
    LaunchedEffect(ahora, est) {
        if (est.corriendo && est.regresiva && est.restante(ahora) <= 0) app.cronometro.alLlegarACero()
    }
    val vista = LocalView.current
    val despierta = est.corriendo && Orbita.ajustes.pantallaEncendida
    DisposableEffect(vista, despierta) {
        vista.keepScreenOn = despierta
        onDispose { vista.keepScreenOn = false }
    }

    // La luz toma el color del hábito, y baja cuando no corre.
    ConLuz(c.tono(h.color), if (mia && est.corriendo) 0.7f else 0.3f) { Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(Orbita.formas.r(18)).clickable(onClickLabel = "Elegir otro hábito") { elegir = true }.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CuadroIcono(h, 48)
                Column(Modifier.weight(1f, fill = false)) {
                    Titulo(h.nombre, 22, lineas = 1)
                    Gris(llevas(d, h, hoy, 0), lineas = 1)
                }
                Icono("abajo", tam = 20.dp, color = c.gris)
            }
            BotonIcono("cerrar", "Cerrar", ir::atras, fondo = c.superficie, forma = CircleShape, icono = 20.dp)
        }
        Segmentos(listOf("Cronómetro", "Regresiva", "Manual"), modoActual, { modoActual = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 14.dp))

        if (est.activo && !mia) d.habito(est.habitoId)?.let { otro ->
            Tarjeta(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp),
                alTocar = { elegido = otro.id; modoActual = if (est.regresiva) REGRESIVA else 0 },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val s = (if (est.regresiva) est.restante(ahora) else est.transcurrido(ahora)) / 1000
                    Column(Modifier.weight(1f)) {
                        Texto("${otro.nombre} sigue en marcha, ${Fechas.cronometro(s)}", tam = 15, peso = FontWeight.SemiBold)
                        Gris("Si inicias otro, este se guarda primero")
                    }
                    Texto("Ver", peso = FontWeight.Bold, color = c.acento)
                }
            }
        }

        if (modoActual == MANUAL) Manual(d, h, tramo, hoy, Modifier.weight(1f)) { ir.atras() }
        else EnVivo(d, h, tramo, modoActual == REGRESIVA, ahora, hoy, Modifier.weight(1f), { sesiones = true }) { ir.a("recordatorios") }
    } }

    if (elegir) Hoja({ elegir = false }, "¿A qué le dedicas tiempo?") {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
            posibles.forEach { x -> Opcion(x.icono, x.nombre, { elegir = false; elegido = x.id }, color = c.tono(x.color)) }
            Opcion("mas", "Nuevo hábito", { elegir = false; ir.nuevoHabito() }, color = c.acento)
        }
    }
    if (sesiones) HojaSesiones(d, h, hoy) { sesiones = false }
}

/** El último hábito con tiempo, o el primero que se mida en tiempo. */
private fun sugerido(d: Datos, posibles: List<Habito>): Long {
    val ultimo = d.registros.values.asSequence().flatMap { it.values.asSequence().flatten() }.filter { it.segundos > 0 }.maxByOrNull { it.momento }?.habitoId
    return (posibles.firstOrNull { it.id == ultimo } ?: posibles.firstOrNull { Unidades.esTiempo(it.unidad) } ?: posibles.firstOrNull())?.id ?: 0
}

private fun metaEnSegundos(d: Datos, h: Habito, dia: Long): Long = Math.round(Reglas.metaVisible(d, h, dia) * Unidades.de(h.unidad).segundos)

private fun llevas(d: Datos, h: Habito, dia: Long, extra: Long): String {
    val s = Estadisticas.segundosDe(d, h, dia) + extra
    val meta = metaEnSegundos(d, h, dia)
    return when {
        meta > 0 -> "Hoy llevas ${Fechas.sesion(s)} de ${Fechas.sesion(meta)}"
        s > 0 -> "Hoy llevas ${Fechas.sesion(s)}"
        else -> "Hoy no llevas tiempo"
    }
}

@Composable
private fun EnVivo(d: Datos, h: Habito, tramo: Int, regresiva: Boolean, ahora: Long, hoy: Long, modifier: Modifier, alVerSesiones: () -> Unit, alPermitir: () -> Unit) {
    val ctx = LocalContext.current
    val c = Orbita.colores
    val accion = recordarAccion()
    val est by ctx.orbita.cronometro.estado.collectAsStateWithLifecycle()
    val aqui = est.activo && est.habitoId == h.id && est.regresiva == regresiva
    var minutos by rememberSaveable { mutableIntStateOf(25) }
    var otro by remember { mutableStateOf(false) }
    var descartar by remember { mutableStateOf(false) }
    var mensaje by remember(h.id) { mutableStateOf<String?>(null) }

    val pasados = if (aqui) est.transcurrido(ahora) / 1000 else 0
    val total = if (aqui && regresiva) est.total / 1000 else minutos * 60L
    val visible = if (!regresiva) pasados else if (aqui) Math.round(est.restante(ahora) / 1000.0) else total
    val fraccion = if (regresiva) visible.toFloat() / total.coerceAtLeast(1) else (pasados % 3600) / 3600f
    val estado = when {
        !aqui -> if (regresiva) "Toca para cambiarlo" else "Listo para empezar"
        !est.corriendo -> "En pausa"
        regresiva -> "Restante de ${Fechas.sesion(total)}"
        else -> "En marcha"
    }

    Column(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Esfera(
                fraccion, c.tono(h.color), Fechas.cronometro(visible), estado,
                Modifier.padding(top = 18.dp).widthIn(max = 330.dp).fillMaxWidth(0.94f), if (regresiva && !aqui) { { otro = true } } else null,
            )
            if (regresiva && !aqui) Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 15, 25, 45, 60).forEach { n ->
                    val si = n == minutos
                    Column(
                        Modifier.weight(1f).heightIn(min = 70.dp).placa(Orbita.formas.r(20), if (si) c.tono(h.color) else c.superficie)
                            .selectable(selected = si, role = Role.RadioButton) { minutos = n },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        val tinta = if (si) c.sobreTono else c.tinta
                        Titulo("$n", 24, color = tinta, lineas = 1)
                        Texto("min", tam = 13, peso = FontWeight.Medium, color = tinta)
                    }
                }
            }
            val meta = metaEnSegundos(d, h, hoy)
            if (aqui && meta > 0) Tarjeta(Modifier.fillMaxWidth().padding(top = 18.dp)) {
                val antes = Estadisticas.segundosDe(d, h, hoy)
                Row {
                    Texto("Con esta sesión", Modifier.weight(1f), tam = 15, peso = FontWeight.SemiBold)
                    Gris("${Fechas.sesion(antes + pasados)} de ${Fechas.sesion(meta)}", tam = 15)
                }
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(c.alta)) {
                    val a = (antes.toFloat() / meta).coerceIn(0f, 1f)
                    val b = (pasados.toFloat() / meta).coerceIn(0f, 1f - a)
                    if (a > 0) Box(Modifier.weight(a).fillMaxHeight().background(c.parcial(h.color)))
                    if (b > 0) Box(Modifier.weight(b).fillMaxHeight().background(c.tono(h.color)))
                    if (a + b < 1f) Spacer(Modifier.weight(1f - a - b))
                }
            }
            if (h.tipo == TipoHabito.MEDIBLE && !Unidades.esTiempo(h.unidad)) Gris(
                "Se guarda cuánto tardaste. Tu meta de ${Unidades.cantidad(h.meta, h.unidad)} se registra aparte.", Modifier.padding(top = 14.dp), alineado = TextAlign.Center,
            )
            ultimaSesion(d, h.id)?.let { r ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp).placa(Orbita.formas.r(22), c.superficie).clickable(onClickLabel = "Ver las últimas sesiones", onClick = alVerSesiones)
                        .heightIn(min = 60.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Texto("Sesión anterior", tam = 15, peso = FontWeight.SemiBold)
                    Gris(textoSesion(r, hoy), Modifier.weight(1f), tam = 15, lineas = 2, alineado = TextAlign.End)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            mensaje?.let { Texto(it, Modifier.padding(bottom = 10.dp), tam = 15, peso = FontWeight.SemiBold, color = c.acento, alineado = TextAlign.Center) }
            if (!aqui) BotonGrande("Iniciar", {
                mensaje = null
                accion(true) { cronometro.iniciar(h.id, tramo, if (regresiva) minutos * 60_000L else 0) }
            }, Modifier.fillMaxWidth(), icono = "play", alto = 60.dp)
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonGrande(
                    if (est.corriendo) "Pausar" else "Continuar", { accion(true) { if (est.corriendo) cronometro.pausar() else cronometro.continuar() } },
                    Modifier.weight(1f), fondo = c.alta, tinta = c.tinta, alto = 60.dp,
                )
                BotonGrande("Terminar", {
                    accion(true) {
                        val s = cronometro.terminar()
                        mensaje = if (s > 0) "Se guardaron ${Fechas.sesion(s)}" else "Fue muy corto, no se guardó"
                    }
                }, Modifier.weight(1f), alto = 60.dp)
            }
            when {
                aqui -> Box(Modifier.padding(top = 4.dp).clip(Orbita.formas.r(12)).clickable { descartar = true }.heightIn(min = 40.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Texto("Descartar sin guardar", tam = 14, peso = FontWeight.SemiBold, color = c.gris)
                }
                regresiva && !Notificaciones.permitidas(ctx) -> Box(Modifier.padding(top = 4.dp).clip(Orbita.formas.r(12)).clickable(onClick = alPermitir).padding(8.dp)) {
                    Texto("Permite las notificaciones para que suene al terminar", tam = 14, peso = FontWeight.SemiBold, color = c.acento, alineado = TextAlign.Center)
                }
                else -> Gris(if (regresiva) "Al llegar a cero avisa y se guarda solo" else "Sigue contando aunque cierres la app", Modifier.padding(top = 12.dp), alineado = TextAlign.Center)
            }
        }
    }
    if (otro) DialogoNumero("¿Cuántos minutos?", minutos.toDouble(), "min", "Usar", { minutos = it.toInt().coerceIn(1, 720) }, { otro = false }, nota = "Hasta 12 horas")
    if (descartar) Confirmar("¿Descartar este tiempo?", "No se guardará lo que llevas.", "Descartar", { accion(false) { cronometro.cancelar() } }, { descartar = false })
}

@Composable
private fun Esfera(fraccion: Float, color: Color, texto: String, nota: String, modifier: Modifier, alTocar: (() -> Unit)?) {
    val c = Orbita.colores
    val pista = c.pista
    val luz = c.luz
    Box(
        modifier.aspectRatio(1f).clip(CircleShape).then(if (alTocar != null) Modifier.clickable(onClickLabel = "Cambiar el tiempo", onClick = alTocar) else Modifier)
            .clearAndSetSemantics { contentDescription = "$texto. $nota" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.minDimension / 330f
            val centro = Offset(size.width / 2, size.height / 2)
            fun punto(f: Float, r: Float) = Offset(centro.x + r * u * sin(f * 2 * PI).toFloat(), centro.y - r * u * cos(f * 2 * PI).toFloat())
            if (luz != null) {
                disco(centro, 164 * u, c.superficie, luz, c.oscuro)
                disco(centro, 113 * u, Color(Vidrio.nucleo(c.oscuro)), luz, c.oscuro)
            }
            drawCircle(pista, 146 * u, centro, style = Stroke(20 * u))
            repeat(12) { i -> drawLine(c.borde, punto(i / 12f, if (luz != null) 121f else 118f), punto(i / 12f, 126f), 2.5f * u, StrokeCap.Round) }
            val f = fraccion.coerceIn(0f, 1f)
            if (luz != null) resplandor(centro, 146 * u, 20 * u, 360f * f, color.copy(alpha = if (c.oscuro) luz.fuerza * 0.8f else 0.25f))
            if (f > 0) drawArc(color, -90f, 360f * f, false, Offset(centro.x - 146 * u, centro.y - 146 * u), Size(292 * u, 292 * u), style = Stroke(20 * u, cap = StrokeCap.Round))
            drawCircle(c.tinta, 15 * u, punto(f, 146f))
            drawCircle(if (luz != null) color else c.fondo, 6.5f * u, punto(f, 146f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(texto, style = Orbita.letras.titulo(if (texto.length > 5) 50 else 64).copy(fontFeatureSettings = "tnum"), maxLines = 1)
            Gris(nota, tam = 16)
        }
    }
}

private fun ultimaSesion(d: Datos, habito: Long): Registro? =
    d.registros[habito]?.values?.flatten()?.filter { it.segundos > 0 }?.maxWithOrNull(compareBy({ it.dia }, { it.inicio }, { it.id }))

/** 10:00 a 11:30 am, con el día si no fue hoy. Si no se sabe la hora, solo cuánto duró. */
private fun textoSesion(r: Registro, hoy: Long): String {
    val horas = if (r.inicio > 0) {
        val a = Fechas.minutoDe(Instant.ofEpochMilli(r.inicio).atZone(ZoneId.systemDefault()).toLocalTime())
        if (r.segundos < 60) "${Fechas.hora(a)}, ${Fechas.sesion(r.segundos)}" else Fechas.rango(a, a + Math.round(r.segundos / 60.0).toInt())
    } else Fechas.sesion(r.segundos)
    return if (r.dia == hoy) horas else "${Fechas.relativa(r.dia, hoy)}, $horas"
}

@Composable
private fun HojaSesiones(d: Datos, h: Habito, hoy: Long, alCerrar: () -> Unit) {
    val c = Orbita.colores
    val accion = recordarAccion()
    val lista = d.registros[h.id].orEmpty().values.flatten().filter { it.segundos > 0 }.sortedWith(compareByDescending<Registro> { it.dia }.thenByDescending { it.inicio }.thenByDescending { it.id }).take(30)
    if (lista.isEmpty()) LaunchedEffect(Unit) { alCerrar() }
    Hoja(alCerrar, "Últimas sesiones") {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            lista.forEach { r ->
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Texto(Fechas.sesion(r.segundos), peso = FontWeight.SemiBold)
                        Gris(if (r.inicio > 0) textoSesion(r, hoy) else Fechas.relativa(r.dia, hoy))
                    }
                    BotonIcono("basura", "Borrar esta sesión", { accion(true) { repo.borrarRegistro(r.id) } }, color = c.gris, icono = 20.dp)
                }
            }
        }
    }
}

@Composable
private fun Manual(d: Datos, h: Habito, tramo: Int, hoy: Long, modifier: Modifier, alGuardar: () -> Unit) {
    val c = Orbita.colores
    val accion = recordarAccion()
    val ahora = LocalAhora.current.minuto
    var forma by rememberSaveable { mutableIntStateOf(0) }
    var fin by rememberSaveable { mutableIntStateOf(ahora / 5 * 5) }
    var inicio by rememberSaveable { mutableIntStateOf(Math.floorMod(ahora / 5 * 5 - 30, MINUTOS_DIA)) }
    var directa by rememberSaveable { mutableIntStateOf(30) }
    var dia by rememberSaveable { mutableLongStateOf(if (ahora < 30) hoy - 1 else hoy) }
    var pregunta by remember { mutableStateOf("") }

    val porHorario = forma == 0
    val minutos = if (porHorario) Math.floorMod(fin - inicio, MINUTOS_DIA) else directa
    // Lo que se registra ya tiene que haber terminado.
    val futuro = porHorario && (dia - hoy) * MINUTOS_DIA + inicio + minutos > ahora
    val total = Estadisticas.segundosDe(d, h, dia) + minutos * 60L

    fun guardar() {
        val zona = ZoneId.systemDefault()
        val comienzo = if (porHorario) LocalDate.ofEpochDay(dia).atTime(inicio / 60, inicio % 60).atZone(zona).toInstant().toEpochMilli() else 0L
        val e = Reglas.evaluar(d, h, dia)
        val lugar = when {
            tramo >= 0 -> tramo
            porHorario -> Reglas.tramoCercano(e, inicio)
            e.varios -> e.siguiente?.indice ?: Registro.SIN_TRAMO
            else -> Registro.SIN_TRAMO
        }
        accion(true) { repo.guardarTiempo(h, dia, comienzo, minutos * 60L, lugar) }
        alGuardar()
    }

    Column(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(top = 18.dp).placa(Orbita.formas.r(30), c.tono(h.color)).padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Titulo(Fechas.duracion(minutos), 56, color = c.sobreTono, lineas = 1)
                Texto(
                    if (metaEnSegundos(d, h, dia) > 0) "Sumarías ${Fechas.sesion(total)} ${if (dia == hoy) "hoy" else "ese día"}" else "Total del día: ${Fechas.sesion(total)}",
                    tam = 15, peso = FontWeight.SemiBold, color = c.sobreTono,
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Por horario", "Por duración").forEachIndexed { i, texto ->
                    val si = i == forma
                    val f = RoundedCornerShape(24.dp)
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).placa(f, if (si) c.parcial(h.color).copy(alpha = 0.45f) else Color.Transparent)
                            .border(1.5.dp, if (si) c.tono(h.color) else c.borde, f).selectable(selected = si, role = Role.RadioButton) { forma = i },
                        contentAlignment = Alignment.Center,
                    ) { Texto(texto, tam = 15, peso = FontWeight.SemiBold, color = if (si) c.tinta else c.media) }
                }
            }
            if (porHorario) Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Extremo("Inicio", inicio, { inicio = Math.floorMod(inicio + it, MINUTOS_DIA) }) { pregunta = "inicio" }
                Extremo("Final", fin, { fin = Math.floorMod(fin + it, MINUTOS_DIA) }) { pregunta = "fin" }
                if (fin < inicio) Gris("Termina al día siguiente")
            } else Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(5, 15, 30, -5, -15, 60).chunked(3).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        fila.forEach { n ->
                            Box(
                                Modifier.weight(1f).heightIn(min = 70.dp).placa(Orbita.formas.r(22), c.superficie).clickable { directa = (directa + n).coerceIn(5, 960) },
                                contentAlignment = Alignment.Center,
                            ) { Titulo(if (n < 0) "−${-n} min" else "+${Fechas.duracion(n)}", 20, lineas = 1) }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp).placa(Orbita.formas.r(24), c.superficie).clickable { pregunta = "dia" }.heightIn(min = 60.dp).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Texto("Fecha", Modifier.weight(1f), peso = FontWeight.SemiBold)
                Gris(if (dia >= hoy - 1) "${Fechas.relativa(dia, hoy)}, ${Fechas.larga(dia).substringAfter(' ')}" else Fechas.larga(dia), tam = 16)
            }
            if (futuro) Texto("Esa hora todavía no llega. Cambia la hora o la fecha.", Modifier.padding(top = 12.dp), tam = 15, color = c.peligro)
            Spacer(Modifier.height(16.dp))
        }
        BotonGrande("Guardar tiempo", ::guardar, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), activo = minutos > 0 && !futuro, alto = 60.dp)
    }
    val cerrar = { pregunta = "" }
    when (pregunta) {
        "inicio" -> DialogoHora("¿A qué hora empezaste?", inicio, { inicio = it }, cerrar)
        "fin" -> DialogoHora("¿A qué hora terminaste?", fin, { fin = it }, cerrar)
        "dia" -> DialogoFecha(dia, { dia = min(it, hoy) }, cerrar)
    }
}

@Composable
private fun Extremo(nombre: String, minuto: Int, alMover: (Int) -> Unit, alTocar: () -> Unit) {
    val c = Orbita.colores
    Row(
        Modifier.fillMaxWidth().placa(Orbita.formas.r(24), c.superficie).padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f).clip(Orbita.formas.r(16)).clickable(onClickLabel = "Elegir la hora", onClick = alTocar).padding(horizontal = 10.dp, vertical = 2.dp)) {
            Gris(nombre)
            Titulo(Fechas.hora(minuto), 30, lineas = 1)
        }
        listOf(-5 to "−5", 5 to "+5").forEach { (n, texto) ->
            Box(
                Modifier.widthIn(min = 56.dp).heightIn(min = 52.dp).placa(Orbita.formas.r(18), c.alta)
                    .clickable(onClickLabel = if (n < 0) "Cinco minutos antes" else "Cinco minutos después") { alMover(n) },
                contentAlignment = Alignment.Center,
            ) { Texto(texto, peso = FontWeight.SemiBold) }
        }
    }
}
