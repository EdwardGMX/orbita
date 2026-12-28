package com.edwardgmx.orbita.ui.pantallas

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.edwardgmx.orbita.datos.CalendarioTelefono
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.Division
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Fila
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Interruptor
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.tema.Orbita
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PantallaCalendarios(ir: Ir) {
    val ctx = LocalContext.current
    val app = ctx.orbita
    val aj = Orbita.ajustes
    val c = Orbita.colores
    var vuelta by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        vuelta++
        onPauseOrDispose { }
    }
    val permitido = remember(vuelta) { app.calendario.permitido() }
    val calendarios by produceState(emptyList<CalendarioTelefono>(), vuelta) { value = withContext(Dispatchers.IO) { app.calendario.calendarios() } }
    var negado by remember { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { si ->
        vuelta++
        negado = !si
        if (si) app.ajustes.cambiar { it.copy(calendario = true) }
    }
    var hora by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Encabezado("Reloj y calendario", ir::atras)
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 28.dp)) {
            Column(Modifier.fillMaxWidth().clip(Orbita.formas.r(24)).background(Color(0xFF7DB7FF)).padding(horizontal = 18.dp, vertical = 16.dp)) {
                val tinta = Color(0xFF0B1D33)
                Titulo("Solo lectura", 20, color = tinta)
                Spacer(Modifier.height(2.dp))
                Texto("Órbita ve los eventos de tu teléfono, pero nunca los crea ni los cambia.", tam = 15, peso = FontWeight.Medium, color = tinta)
            }
            if (!permitido) {
                Spacer(Modifier.height(16.dp))
                Texto("Para ver tus eventos en el reloj, permite que Órbita lea el calendario. Si usas Google Calendar, aparecerá lo que ya esté sincronizado en este teléfono.", color = c.media)
                BotonGrande("Permitir calendario", { pedir.launch(Manifest.permission.READ_CALENDAR) }, Modifier.fillMaxWidth().padding(top = 14.dp), icono = "calendario")
                if (negado) {
                    Gris("Si ya no aparece la pregunta, actívalo en los ajustes del teléfono.", Modifier.padding(top = 12.dp))
                    BotonGrande(
                        "Abrir ajustes", { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) },
                        Modifier.fillMaxWidth().padding(top = 8.dp), fondo = c.alta, tinta = c.tinta,
                    )
                }
            } else {
                FilaConInterruptor("Mostrar eventos", aj.calendario, { si -> app.ajustes.cambiar { it.copy(calendario = si) } }, Modifier.padding(top = 10.dp))
                if (aj.calendario) {
                    Titulo("Calendarios visibles", 18, Modifier.padding(top = 12.dp, bottom = 2.dp))
                    if (calendarios.isEmpty()) Gris("No hay calendarios en este teléfono. Agrega tu cuenta de Google en los ajustes y vuelve.", Modifier.padding(vertical = 8.dp), tam = 15)
                    calendarios.forEach { k ->
                        val visible = k.id !in aj.calendariosOcultos
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(16.dp).clip(Orbita.formas.r(8)).background(Color(Paleta.pastel(k.color))))
                            Column(Modifier.weight(1f)) {
                                Texto(k.nombre, peso = FontWeight.Medium, lineas = 1)
                                if (k.cuenta.isNotBlank() && k.cuenta != k.nombre) Gris(k.cuenta, tam = 13, lineas = 1)
                            }
                            Interruptor(visible, { si -> app.ajustes.cambiar { it.copy(calendariosOcultos = if (si) it.calendariosOcultos - k.id else it.calendariosOcultos + k.id) } }, "Mostrar ${k.nombre}")
                        }
                        Division()
                    }
                }
            }

            Titulo("Tus horas de sueño", 18, Modifier.padding(top = 24.dp, bottom = 2.dp))
            FilaConInterruptor("Mostrar en el reloj", aj.suenoActivo, { si -> app.ajustes.cambiar { it.copy(suenoActivo = si) } })
            if (aj.suenoActivo) {
                Fila("Me duermo", alTocar = { hora = "inicio" }) { Texto(Fechas.hora(aj.suenoInicio), peso = FontWeight.SemiBold, color = c.acento) }
                Fila("Me despierto", alTocar = { hora = "fin" }) { Texto(Fechas.hora(aj.suenoFin), peso = FontWeight.SemiBold, color = c.acento) }
            }

            Titulo("Qué significa cada marca", 18, Modifier.padding(top = 24.dp, bottom = 8.dp))
            fun e(f: Forma, o: Origen) = Elemento("", o, f, "", 0, 0)
            Leyenda("Bloque", "Evento, hábito o tarea con duración") { Marca(e(Forma.BLOQUE, Origen.EVENTO), Color(0xFF7DB7FF)) }
            Leyenda("Punto", "Hábito a una hora, sin duración") { Marca(e(Forma.PUNTO, Origen.HABITO), c.tono(3)) }
            Leyenda("Cuadrito", "Tarea a una hora, sin duración") { Marca(e(Forma.PUNTO, Origen.TAREA), c.tinta) }
            Leyenda("Franja delgada", "Hábito para una parte del día") { Marca(e(Forma.FRANJA, Origen.HABITO), c.tono(4)) }
            Leyenda("Zona gris", "Tus horas de sueño") { Marca(e(Forma.BLOQUE, Origen.SUENO), c.borde) }
            Leyenda("Línea de color", "Cuánto falta para lo que sigue") { Marca(e(Forma.FRANJA, Origen.EVENTO), c.tono(1)) }
            Leyenda("Línea de puntos", "Tiempo libre entre una cosa y otra") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { repeat(5) { Box(Modifier.size(4.dp).clip(Orbita.formas.r(2)).background(c.gris)) } }
            }
        }
    }
    when (hora) {
        "inicio" -> DialogoHora("¿A qué hora te duermes?", aj.suenoInicio, { m -> app.ajustes.cambiar { it.copy(suenoInicio = m) } }, { hora = null })
        "fin" -> DialogoHora("¿A qué hora despiertas?", aj.suenoFin, { m -> app.ajustes.cambiar { it.copy(suenoFin = m) } }, { hora = null })
    }
}

@Composable
private fun Leyenda(titulo: String, nota: String, muestra: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) { muestra() }
        Spacer(Modifier.width(14.dp))
        Column {
            Texto(titulo, peso = FontWeight.SemiBold)
            Gris(nota)
        }
    }
}
