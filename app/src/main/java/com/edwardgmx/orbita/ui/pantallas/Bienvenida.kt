package com.edwardgmx.orbita.ui.pantallas

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.dominio.Ejemplo
import com.edwardgmx.orbita.dominio.Sueno
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.reloj.NivelReloj
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.RelojVista
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.relojDeHoy
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita

/** Tres pasos la primera vez: qué es, permisos opcionales y los primeros hábitos. */
@Composable
fun PantallaBienvenida() {
    val hoy = LocalAhora.current.dia
    val c = Orbita.colores
    val accion = recordarAccion()
    var paso by rememberSaveable { mutableIntStateOf(0) }
    // Un bit por hábito sugerido.
    var elegidos by rememberSaveable { mutableIntStateOf(0) }
    var terminando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    val recuperar = recordarRecuperar { mensaje = it }
    BackHandler(paso > 0) { paso-- }

    fun terminar() {
        if (terminando) return
        terminando = true
        accion(true) {
            Ejemplo.INICIALES.filterIndexed { i, _ -> (elegidos shr i) and 1 == 1 }.forEach { repo.guardarHabito(it.copy(creado = hoy), emptyList()) }
            ajustes.cambiar { it.copy(bienvenida = false) }
        }
    }

    AnimatedContent(paso, Modifier.fillMaxSize(), transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) }, label = "paso") { p ->
        when (p) {
            0 -> Paso("Empezar", { paso = 1 }, pie = {
                Box(Modifier.fillMaxWidth().padding(top = 6.dp).clip(Orbita.formas.r(14)).clickable(onClick = recuperar).heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                    Texto("Ya tengo un respaldo", peso = FontWeight.SemiBold, color = c.acento)
                }
                mensaje?.let { Gris(it, Modifier.fillMaxWidth(), alineado = TextAlign.Center) }
            }) {
                Spacer(Modifier.height(28.dp))
                RelojVista(relojDeHoy(Ejemplo.dia(), 14 * 60 + 34, false, Sueno(), c.oscuro), NivelReloj.MEDIO, Modifier.widthIn(max = 320.dp).fillMaxWidth(0.88f).align(Alignment.CenterHorizontally))
                Titulo("Órbita", 46, Modifier.padding(top = 26.dp))
                Texto("Tus hábitos, tus eventos y tu tiempo en un solo reloj, para ver de un vistazo qué te toca y cuánto falta.", Modifier.padding(top = 6.dp), tam = 18, color = c.media)
            }
            1 -> Paso("Continuar", { paso = 2 }) { Permisos() }
            else -> {
                val n = Integer.bitCount(elegidos)
                Paso(if (n == 0) "Empezar sin hábitos" else if (n == 1) "Empezar con 1 hábito" else "Empezar con $n hábitos", ::terminar) {
                    Titulo("¿Con qué quieres empezar?", 28, Modifier.padding(top = 28.dp))
                    Gris("Elige los que quieras. Después puedes cambiarlos o crear los tuyos.", Modifier.padding(top = 4.dp, bottom = 16.dp), tam = 16)
                    Ejemplo.INICIALES.withIndex().chunked(2).forEach { fila ->
                        Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            fila.forEach { (i, h) -> Sugerido(h, (elegidos shr i) and 1 == 1, Modifier.weight(1f)) { elegidos = elegidos xor (1 shl i) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Paso(boton: String, alSeguir: () -> Unit, pie: @Composable ColumnScope.() -> Unit = {}, contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = contenido)
        BotonGrande(boton, alSeguir, Modifier.fillMaxWidth().padding(top = 12.dp), alto = 58.dp)
        pie()
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ColumnScope.Permisos() {
    val ctx = LocalContext.current
    val app = ctx.orbita
    var vuelta by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        vuelta++
        onPauseOrDispose { }
    }
    val calendario = remember(vuelta) { app.calendario.permitido() }
    val avisos = remember(vuelta) { Notificaciones.permitidas(ctx) }
    val pedirCalendario = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { si ->
        vuelta++
        if (!si) abrirAjustesDeLaApp(ctx)
    }
    val pedirAvisos = recordarPermisoAvisos { vuelta++ }

    Titulo("Dos permisos, si quieres", 28, Modifier.padding(top = 28.dp))
    Gris("Órbita funciona sin ellos. Puedes cambiarlos cuando quieras.", Modifier.padding(top = 4.dp, bottom = 20.dp), tam = 16)
    Permiso("calendario", 1, "Ver tu calendario", "Tus eventos de Google Calendar aparecen en el reloj. Solo se leen, nunca se crean ni se cambian.", calendario) { pedirCalendario.launch(Manifest.permission.READ_CALENDAR) }
    Spacer(Modifier.height(12.dp))
    Permiso("campana", 4, "Avisarte a tiempo", "Recordatorios de hábitos y tareas, y el aviso al terminar una cuenta regresiva.", avisos, pedirAvisos)
}

@Composable
private fun Permiso(icono: String, color: Int, titulo: String, nota: String, listo: Boolean, alPedir: () -> Unit) {
    val c = Orbita.colores
    Column(Modifier.fillMaxWidth().clip(Orbita.formas.r(26)).background(c.superficie).padding(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(46.dp).clip(Orbita.formas.r(15)).background(c.tono(color)), contentAlignment = Alignment.Center) { Icono(icono, color = c.sobreTono) }
            Column(Modifier.weight(1f)) {
                Titulo(titulo, 19)
                Texto(nota, Modifier.padding(top = 2.dp), tam = 15, color = c.media)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (listo) Row(Modifier.heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icono("circulo_marca", color = c.acento)
            Texto("Permitido", peso = FontWeight.SemiBold, color = c.acento)
        } else BotonGrande("Permitir", alPedir, Modifier.fillMaxWidth(), fondo = c.alta, tinta = c.tinta, alto = 48.dp)
    }
}

@Composable
private fun Sugerido(h: Habito, elegido: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = Orbita.colores
    val forma = Orbita.formas.r(22)
    Column(
        modifier.clip(forma).background(if (elegido) c.parcial(h.color).copy(alpha = 0.42f) else c.superficie)
            .border(2.dp, if (elegido) c.tono(h.color) else Color.Transparent, forma)
            .toggleable(value = elegido, role = Role.Checkbox) { alTocar() }.heightIn(min = 112.dp).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CuadroIcono(h, 38)
            Spacer(Modifier.weight(1f))
            if (elegido) Box(Modifier.size(26.dp).clip(CircleShape).background(c.tono(h.color)), contentAlignment = Alignment.Center) { Icono("marca", tam = 15.dp, color = c.sobreTono, grosor = 3.2f) }
        }
        Texto(h.nombre, Modifier.padding(top = 10.dp), peso = FontWeight.SemiBold, lineas = 1)
        Gris(Frases.resumen(h), tam = 13, lineas = 1)
    }
}
