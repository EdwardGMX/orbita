package com.edwardgmx.orbita.ui

import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.componentes.BarraInferior
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Opcion
import com.edwardgmx.orbita.ui.pantallas.EditorVM
import com.edwardgmx.orbita.ui.pantallas.PantallaArchivados
import com.edwardgmx.orbita.ui.pantallas.PantallaAvances
import com.edwardgmx.orbita.ui.pantallas.PantallaBienvenida
import com.edwardgmx.orbita.ui.pantallas.PantallaCalendarios
import com.edwardgmx.orbita.ui.pantallas.PantallaCantidad
import com.edwardgmx.orbita.ui.pantallas.PantallaCorregir
import com.edwardgmx.orbita.ui.pantallas.PantallaCuando
import com.edwardgmx.orbita.ui.pantallas.PantallaDetalle
import com.edwardgmx.orbita.ui.pantallas.PantallaEditor
import com.edwardgmx.orbita.ui.pantallas.PantallaHabitos
import com.edwardgmx.orbita.ui.pantallas.PantallaHorario
import com.edwardgmx.orbita.ui.pantallas.PantallaHorarios
import com.edwardgmx.orbita.ui.pantallas.PantallaHoy
import com.edwardgmx.orbita.ui.pantallas.PantallaMediciones
import com.edwardgmx.orbita.ui.pantallas.PantallaOpcionesAgenda
import com.edwardgmx.orbita.ui.pantallas.PantallaPersonalizar
import com.edwardgmx.orbita.ui.pantallas.PantallaPlan
import com.edwardgmx.orbita.ui.pantallas.PantallaPorDia
import com.edwardgmx.orbita.ui.pantallas.PantallaRecordatorios
import com.edwardgmx.orbita.ui.pantallas.PantallaRegistros
import com.edwardgmx.orbita.ui.pantallas.PantallaReloj
import com.edwardgmx.orbita.ui.pantallas.PantallaRespaldo
import com.edwardgmx.orbita.ui.pantallas.PantallaSemana
import com.edwardgmx.orbita.ui.pantallas.PantallaSesiones
import com.edwardgmx.orbita.ui.pantallas.PantallaSueno
import com.edwardgmx.orbita.ui.pantallas.PantallaTarea
import com.edwardgmx.orbita.ui.pantallas.PantallaTareas
import com.edwardgmx.orbita.ui.pantallas.PantallaTiempo
import com.edwardgmx.orbita.ui.pantallas.PantallaWidgets
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.TemaOrbita
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize
import com.edwardgmx.orbita.ui.tema.ConLuz
import com.edwardgmx.orbita.ui.tema.LocalPantalla
import com.edwardgmx.orbita.ui.tema.copiarEn
import com.edwardgmx.orbita.ui.tema.fondoAmbiental
import com.edwardgmx.orbita.ui.tema.puedeDesenfocar

/** Atajos para moverse entre pantallas sin escribir rutas a mano. */
class Ir(private val nav: NavHostController, private val editor: EditorVM) {
    fun atras() {
        if (nav.previousBackStackEntry != null) nav.popBackStack()
    }

    fun a(ruta: String) = nav.navigate(ruta) { launchSingleTop = true }

    /** Las cinco pantallas de abajo. Al llegar desde un widget se muestran limpias, sin lo que hubiera abierto encima. */
    fun principal(ruta: String, desdeFuera: Boolean = false) = nav.navigate(ruta) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = !desdeFuera }
        launchSingleTop = true
        restoreState = !desdeFuera
    }

    fun nuevoHabito() {
        editor.abrir(null, emptyList())
        a("editor")
    }

    fun editar(h: Habito, horarios: List<Horario>) {
        editor.abrir(h, horarios)
        a("editor")
    }

    fun tarea(id: Long = 0, dia: Long? = null, hora: Int? = null) = a("tarea?id=$id&dia=${dia ?: -1}&hora=${hora ?: -1}")
    fun horario(id: Long = 0) = a("horario?id=$id")
    fun detalle(id: Long) = a("detalle/$id")
    fun sesiones(id: Long, dia: Long) = a("sesiones/$id?dia=$dia")
    fun corregir(id: Long, dia: Long) = a("corregir/$id?dia=$dia")
    fun mediciones(id: Long = 0) = a("mediciones?habito=$id")
    fun registros(id: Long = 0) = a("registros?habito=$id")
    fun tiempo(habito: Long = 0, tramo: Int = -1, modo: Int = 0) = a("tiempo?habito=$habito&tramo=$tramo&modo=$modo")

    /** Regresa al inicio de una pila de pantallas, por ejemplo al guardar un hábito desde un paso interior. */
    fun cerrarHasta(ruta: String) {
        nav.popBackStack(ruta, inclusive = true)
    }

    /** La mejor pantalla para un hábito: sus horarios de hoy, registrar una cantidad o su detalle. */
    fun habito(h: Habito, varios: Boolean) = a(
        when {
            varios -> "sesiones/${h.id}"
            h.tipo == TipoHabito.MEDIBLE && !Unidades.esTiempo(h.unidad) -> "cantidad/${h.id}"
            else -> "detalle/${h.id}"
        },
    )
}

private val PRINCIPALES = listOf("hoy", "plan", "semana", "tareas", "habitos", "avances")

/** Tema, datos y hora para cualquier pantalla de la app, también las que se abren fuera de ella. */
@Composable
fun Marco(contenido: @Composable () -> Unit) {
    val app = LocalContext.current.orbita
    val ajustes by app.ajustes.estado.collectAsStateWithLifecycle()
    val datos by app.repo.datos.collectAsStateWithLifecycle()
    val ahora by recordarAhora()
    val pantalla = remember { mutableStateOf(Size.Zero) }
    TemaOrbita(ajustes, ahora.minuto) {
        CompositionLocalProvider(LocalPantalla provides { pantalla.value }) {
            Box(Modifier.fillMaxSize().onSizeChanged { pantalla.value = it.toSize() }.fondoAmbiental()) {
                val d = datos
                if (d != null) CompositionLocalProvider(LocalContentColor provides Orbita.colores.tinta, LocalDatos provides d, LocalAhora provides ahora, content = contenido)
            }
        }
    }
}

@Composable
fun AppOrbita(rutaPedida: MutableStateFlow<String?>) = Marco {
    if (Orbita.ajustes.bienvenida) PantallaBienvenida() else Pantallas(rutaPedida)
}

@Composable
private fun Pantallas(rutaPedida: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val editor: EditorVM = viewModel(viewModelStoreOwner = LocalContext.current as ComponentActivity)
    val ir = remember(nav, editor) { Ir(nav, editor) }
    val entrada by nav.currentBackStackEntryAsState()
    val ruta = entrada?.destination?.route
    var agregando by rememberSaveable { mutableStateOf(false) }
    val d = LocalDatos.current
    val ahora = LocalAhora.current

    val pedida by rutaPedida.collectAsStateWithLifecycle()
    LaunchedEffect(pedida) {
        val r = pedida ?: return@LaunchedEffect
        rutaPedida.value = null
        when {
            r == "agregar" -> agregando = true
            r == "nuevo" -> ir.nuevoHabito()
            r in PRINCIPALES -> ir.principal(r, desdeFuera = true)
            r.startsWith("habito/") -> d.habito(r.substringAfter('/').toLongOrNull() ?: 0)?.let { ir.habito(it, Reglas.evaluar(d, it, ahora.dia).varios) }
            else -> runCatching { ir.a(r) }
        }
    }

    val c = Orbita.colores
    val copia = rememberGraphicsLayer().takeIf { c.vidrio && puedeDesenfocar }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            nav, startDestination = "hoy", modifier = Modifier.fillMaxSize().copiarEn(copia),
            enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(140)) },
            popEnterTransition = { fadeIn(tween(200)) }, popExitTransition = { fadeOut(tween(140)) },
        ) {
            composable("hoy") { PantallaHoy(ir) }
            composable("reloj") { PantallaReloj(ir) }
            composable("plan") { PantallaPlan(ir) }
            composable("semana") { PantallaSemana(ir) }
            composable("tareas") { PantallaTareas(ir) }
            composable("habitos") { PantallaHabitos(ir) }
            composable("avances") { PantallaAvances(ir) }
            composable(
                "tarea?id={id}&dia={dia}&hora={hora}",
                listOf(numero("id", 0), numero("dia", -1), numero("hora", -1)),
            ) { e -> PantallaTarea(ir, e.largo("id"), e.largo("dia").takeIf { it >= 0 }, e.largo("hora").takeIf { it >= 0 }?.toInt()) }
            composable("horario?id={id}", listOf(numero("id", 0))) { PantallaHorario(ir, it.largo("id")) }
            composable("agenda") { PantallaOpcionesAgenda(ir) }
            composable("editor") { PantallaEditor(ir, editor) }
            composable("cuando") { PantallaCuando(ir, editor) }
            composable("horarios") { PantallaHorarios(ir, editor) }
            composable("pordia") { PantallaPorDia(ir, editor) }
            composable("sueno") { PantallaSueno(ir) }
            composable("corregir/{id}?dia={dia}", listOf(numero("id", 0), numero("dia", -1))) {
                PantallaCorregir(ir, it.largo("id"), it.largo("dia").takeIf { d -> d >= 0 })
            }
            composable("mediciones?habito={habito}", listOf(numero("habito", 0))) { PantallaMediciones(ir, it.largo("habito")) }
            composable("registros?habito={habito}", listOf(numero("habito", 0))) { PantallaRegistros(ir, it.largo("habito")) }
            composable("cantidad/{id}", listOf(numero("id", 0))) { PantallaCantidad(ir, it.largo("id")) }
            composable("detalle/{id}", listOf(numero("id", 0))) { e -> ConLuz(d.habito(e.largo("id"))?.let { c.tono(it.color) }) { PantallaDetalle(ir, e.largo("id")) } }
            composable("sesiones/{id}?dia={dia}", listOf(numero("id", 0), numero("dia", -1))) {
                PantallaSesiones(ir, it.largo("id"), it.largo("dia").takeIf { d -> d >= 0 })
            }
            composable(
                "tiempo?habito={habito}&tramo={tramo}&modo={modo}",
                listOf(numero("habito", 0), numero("tramo", -1), numero("modo", 0)),
            ) { PantallaTiempo(ir, it.largo("habito"), it.largo("tramo").toInt(), it.largo("modo").toInt()) }
            composable("personalizar") { PantallaPersonalizar(ir) }
            composable("calendarios") { PantallaCalendarios(ir) }
            composable("recordatorios") { PantallaRecordatorios(ir) }
            composable("respaldo") { PantallaRespaldo(ir) }
            composable("archivados") { PantallaArchivados(ir) }
            composable("widgets") { PantallaWidgets(ir) }
        }
        // Lo que se desliza no debe encimarse con la hora y la batería.
        if (ruta in PRINCIPALES) Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).then(if (c.vidrio) Modifier.clipToBounds().fondoAmbiental() else Modifier.background(c.fondo.copy(alpha = 0.95f))))
        // Ni con los tres botones de Android, si el teléfono los usa en lugar de los gestos.
        else if (ruta?.startsWith("cantidad") == false) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsBottomHeight(WindowInsets.tappableElement).background(c.fondo.copy(alpha = 0.95f)))
        }
        AnimatedVisibility(
            ruta in PRINCIPALES, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(200)) { it }, exit = slideOutVertically(tween(160)) { it },
        ) { BarraInferior(if (ruta == "tareas" || ruta == "semana") "plan" else ruta.orEmpty(), { ir.principal(it) }, { agregando = true }, copia) }
    }

    if (agregando) Hoja({ agregando = false }, "Agregar") {
        Opcion("circulo_marca", "Hábito", { agregando = false; ir.nuevoHabito() }, "De sí o no, con cantidad, o para dejar algo", color = c.acento)
        Opcion("tarea", "Tarea", { agregando = false; ir.tarea(dia = ahora.dia) }, "La hora es opcional", color = c.acento)
        Opcion("repetir", "Horario fijo", { agregando = false; ir.horario() }, "Clase, trabajo u otro que se repite cada semana", color = c.acento)
        Opcion("cronometro", "Tiempo", { agregando = false; ir.tiempo() }, "Cronómetro, cuenta regresiva o manual", color = c.acento)
    }
}

private fun numero(nombre: String, inicial: Long) = navArgument(nombre) {
    type = NavType.LongType
    defaultValue = inicial
}

private fun NavBackStackEntry.largo(nombre: String): Long = arguments?.getLong(nombre) ?: 0
