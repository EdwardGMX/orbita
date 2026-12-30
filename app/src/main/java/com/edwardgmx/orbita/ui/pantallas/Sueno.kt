package com.edwardgmx.orbita.ui.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Noche
import com.edwardgmx.orbita.dominio.Suenos
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.componentes.AjusteTiempo
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonSuave
import com.edwardgmx.orbita.ui.componentes.DialogoHora
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.EscalaDeDias
import com.edwardgmx.orbita.ui.componentes.FilaConInterruptor
import com.edwardgmx.orbita.ui.componentes.FilaDia
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarEventos
import com.edwardgmx.orbita.ui.tema.Orbita

/** A qué hora se duerme cada noche de la semana. */
@Composable
fun PantallaSueno(ir: Ir) {
    val app = LocalContext.current.orbita
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val hoy = LocalAhora.current.dia
    var elegido by rememberSaveable { mutableIntStateOf(Fechas.diaSemana(hoy)) }
    var pregunta by remember { mutableStateOf("") }
    val eventos = recordarEventos(hoy - 1, hoy + 7)
    val encontrado = remember(eventos) { eventos.firstOrNull { Suenos.esDormir(it) } }
    val x = aj.noche(elegido)

    fun poner(dias: List<Int>, n: Noche) = app.ajustes.cambiar { a -> a.copy(suenoNoches = (0..6).map { if (it in dias) n else a.noche(it) }) }
    fun mover(inicio: Int, fin: Int) {
        val n = Noche(x.inicio + inicio, x.fin + fin)
        if (n.inicio in Suenos.MEDIODIA until Suenos.MEDIODIA + MINUTOS_DIA && n.duracion in 60..16 * 60) poner(listOf(elegido), n)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Tus horas de sueño", ir::atras)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            FilaConInterruptor(
                "Tomarlas de mi calendario", aj.suenoCalendario, { si -> app.ajustes.cambiar { it.copy(suenoCalendario = si) } }, Modifier.padding(top = 4.dp),
                nota = when {
                    !aj.calendario || !app.calendario.permitido() -> "Primero permite que Órbita lea tu calendario"
                    encontrado != null && aj.suenoCalendario -> "Usa tu evento «${encontrado.titulo}», así se ve una sola vez"
                    encontrado != null -> "Tienes un evento «${encontrado.titulo}»"
                    else -> "Busca eventos con la palabra dormir o sueño"
                },
            )
            if (aj.suenoCalendario) Gris("Las noches sin evento usan estas horas.", Modifier.padding(top = 2.dp, bottom = 6.dp))

            val noches = (0..6).map { aj.noche(it) }
            val desde = minOf(21 * 60, noches.minOf { it.inicio } / 60 * 60)
            val hasta = maxOf(34 * 60, (noches.maxOf { it.fin } + 59) / 60 * 60)
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (k in 0..6) {
                    val i = (aj.inicioSemana + k) % 7
                    val n = noches[i]
                    val color = if (i == elegido) SUENO else SUENO.copy(alpha = 0.6f)
                    FilaDia(Fechas.nombreDia(i).take(3), listOf(Triple(n.inicio, n.fin, color)), desde, hasta, horasCortas(n), i == elegido, false) { elegido = i }
                }
            }
            EscalaDeDias(listOf(desde, (desde + hasta) / 2 / 60 * 60, hasta).map { Mediciones.hora(it / 60) })

            Tarjeta(Modifier.fillMaxWidth().padding(top = 14.dp), relleno = PaddingValues(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Titulo("Noche del ${Fechas.nombreDia(elegido)}", 18, Modifier.weight(1f))
                    Gris(Fechas.duracion(x.duracion), lineas = 1)
                }
                AjusteTiempo("Me duermo", Fechas.hora(x.inicio), 15, { mover(it, 0) }, { pregunta = "inicio" }, tono = SUENO)
                AjusteTiempo("Me despierto", Fechas.hora(x.fin), 15, { mover(0, it) }, { pregunta = "fin" }, tono = SUENO)
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // La noche del domingo ya es de entre semana, y la del viernes ya es de fin de semana.
                    BotonSuave("Igual dom a jue", { poner(listOf(6, 0, 1, 2, 3), x) }, Modifier.weight(1f), tam = 15)
                    BotonSuave("Igual vie y sáb", { poner(listOf(4, 5), x) }, Modifier.weight(1f), tam = 15)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        BotonGrande("Listo", ir::atras, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp))
    }
    when (pregunta) {
        "inicio" -> DialogoHora("¿A qué hora te duermes?", x.inicio % MINUTOS_DIA, { m -> poner(listOf(elegido), Noche.de(m, x.fin)) }, { pregunta = "" })
        "fin" -> DialogoHora("¿A qué hora despiertas?", x.fin % MINUTOS_DIA, { m -> poner(listOf(elegido), Noche.de(x.inicio, m)) }, { pregunta = "" })
    }
}

private val SUENO = Color(0xFF8E9BE0)

/** 11 pm a 7 am, sin minutos cuando son en punto. */
fun horasCortas(n: Noche): String {
    fun corta(m: Int) = if (Fechas.formato24) Fechas.hora(m) else Fechas.hora(m).replace(":00", "")
    val igual = !Fechas.formato24 && Fechas.sufijo(n.inicio) == Fechas.sufijo(n.fin)
    return "${corta(n.inicio).let { if (igual) it.substringBefore(' ') else it }} a ${corta(n.fin)}"
}
