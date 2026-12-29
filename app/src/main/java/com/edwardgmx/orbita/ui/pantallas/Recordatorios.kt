package com.edwardgmx.orbita.ui.pantallas

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Fijos
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.Division
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Ficha
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Interruptor
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita

fun abrirAjustesDeLaApp(ctx: Context) {
    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
}

fun abrirAjustesDeAvisos(ctx: Context) {
    runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
        .onFailure { abrirAjustesDeLaApp(ctx) }
}

/** Pide un permiso. Si Android ya no hace la pregunta porque antes se negó, usa [siYaNoPregunta]. */
@Composable
fun recordarPermiso(permiso: String, siYaNoPregunta: () -> Unit, alCambiar: (Boolean) -> Unit): () -> Unit {
    val actividad = LocalContext.current as? Activity
    var podiaAntes by remember { mutableStateOf(false) }
    fun puedeExplicar() = actividad != null && ActivityCompat.shouldShowRequestPermissionRationale(actividad, permiso)
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { si ->
        alCambiar(si)
        if (!si && !podiaAntes && !puedeExplicar()) siYaNoPregunta()
    }
    return {
        podiaAntes = puedeExplicar()
        pedir.launch(permiso)
    }
}

@Composable
fun recordarPermisoAvisos(alCambiar: (Boolean) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    if (Build.VERSION.SDK_INT < 33) return { abrirAjustesDeAvisos(ctx) }
    return recordarPermiso(Manifest.permission.POST_NOTIFICATIONS, { abrirAjustesDeAvisos(ctx) }, alCambiar)
}

@Composable
fun PantallaRecordatorios(ir: Ir) {
    val ctx = LocalContext.current
    val app = ctx.orbita
    val d = LocalDatos.current
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val accion = recordarAccion()
    var vuelta by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        vuelta++
        onPauseOrDispose { }
    }
    val permitidas = remember(vuelta) { Notificaciones.permitidas(ctx) }
    val exactas = remember(vuelta) { Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() }
    val pedir = recordarPermisoAvisos { vuelta++ }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Encabezado("Recordatorios", ir::atras)
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 28.dp)) {
            if (!permitidas) Tarjeta(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Titulo("Faltan las notificaciones", 18)
                Texto("Sin este permiso, Órbita no puede avisarte ni sonar al terminar una cuenta regresiva.", Modifier.padding(top = 4.dp, bottom = 12.dp), color = c.media)
                BotonGrande("Permitir notificaciones", pedir, Modifier.fillMaxWidth(), icono = "campana")
            }
            if (!exactas && Build.VERSION.SDK_INT >= 31) Tarjeta(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Titulo("Avisos a la hora exacta", 18)
                Texto("Permite las alarmas exactas para que los recordatorios no lleguen tarde.", Modifier.padding(top = 4.dp, bottom = 12.dp), color = c.media)
                BotonGrande("Permitir", {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", ctx.packageName, null))) }.onFailure { abrirAjustesDeLaApp(ctx) }
                }, Modifier.fillMaxWidth())
            }
            FilaConInterruptor("Recordatorios", aj.avisos, { si -> app.ajustes.cambiar { it.copy(avisos = si) } }, nota = "Apágalo para silenciar todos a la vez")
            if (aj.avisos) {
                Etiqueta("El botón de posponer espera", Modifier.padding(top = 10.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { m -> Ficha("$m min", aj.posponer == m, { app.ajustes.cambiar { it.copy(posponer = m) } }, Modifier.weight(1f)) }
                }
            }

            Titulo("Hábitos que te avisan", 18, Modifier.padding(top = 24.dp, bottom = 2.dp))
            if (d.activos.isEmpty()) Gris("Cuando crees un hábito podrás ponerle recordatorio.", Modifier.padding(vertical = 8.dp), tam = 15)
            d.activos.forEach { h ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CuadroIcono(h, 36)
                    Column(Modifier.weight(1f)) {
                        Texto(h.nombre, peso = FontWeight.Medium, lineas = 1)
                        Gris(cuandoAvisa(h, Frases.cuando(h, d.horariosDe(h.id))), tam = 13, lineas = 2)
                    }
                    Interruptor(h.aviso, { si -> accion(false) { repo.guardarHabito(h.copy(aviso = si), d.horariosDe(h.id)) } }, "Recordatorio de ${h.nombre}")
                }
                Division()
            }

            val hoy = LocalAhora.current.dia
            val fijos = d.fijos.filterNot { Fijos.terminado(it, hoy) }
            if (fijos.isNotEmpty()) {
                Titulo("Horarios que te avisan", 18, Modifier.padding(top = 24.dp, bottom = 2.dp))
                fijos.forEach { f ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CuadroFijo(f.icono, c.tono(f.color), 36)
                        Column(Modifier.weight(1f)) {
                            Texto(f.nombre, peso = FontWeight.Medium, lineas = 1)
                            Gris(Fijos.resumen(d.horasDe(f.id)) + if (f.aviso && f.avisoAntes > 0) ", ${Fechas.duracion(f.avisoAntes)} antes" else "", tam = 13, lineas = 2)
                        }
                        Interruptor(f.aviso, { si -> accion(false) { repo.guardar(f.copy(aviso = si), d.horasDe(f.id)) } }, "Recordatorio de ${f.nombre}")
                    }
                    Division()
                }
            }

            Titulo("Al medir tiempo", 18, Modifier.padding(top = 24.dp, bottom = 2.dp))
            FilaConInterruptor("Sonar al terminar", aj.sonarAlTerminar, { si -> app.ajustes.cambiar { it.copy(sonarAlTerminar = si) } }, nota = "Cuando la cuenta regresiva llega a cero")
            FilaConInterruptor("Pantalla encendida", aj.pantallaEncendida, { si -> app.ajustes.cambiar { it.copy(pantallaEncendida = si) } }, nota = "Mientras el tiempo corre y lo estás viendo")

            Titulo("¿No te llegan?", 18, Modifier.padding(top = 24.dp, bottom = 6.dp))
            Gris("Algunos teléfonos detienen las apps para ahorrar batería. En los ajustes de Órbita, entra a Batería y elige Sin restricciones.", tam = 15)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonSuave("Probar aviso", { Notificaciones.prueba(ctx) }, Modifier.weight(1f))
                BotonSuave("Abrir ajustes", { abrirAjustesDeLaApp(ctx) }, Modifier.weight(1f))
            }
        }
    }
}

private fun cuandoAvisa(h: Habito, cuando: String): String = when {
    !h.aviso -> cuando
    h.modo == ModoHorario.LIBRE -> "A ${Fechas.conArticulo(h.avisoHora)}, si aún no lo cumples"
    h.modo == ModoHorario.PARTE -> "A ${Fechas.conArticulo(h.parteInicio)}"
    h.avisoAntes > 0 -> "$cuando, ${Fechas.duracion(h.avisoAntes)} antes"
    else -> cuando
}
