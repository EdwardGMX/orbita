package com.edwardgmx.orbita

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.edwardgmx.orbita.datos.Ajustes
import com.edwardgmx.orbita.datos.Contorno
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Letra
import com.edwardgmx.orbita.dominio.Ejemplo
import com.edwardgmx.orbita.reloj.LetrasPintor
import com.edwardgmx.orbita.tiempo.EstadoTiempo
import com.edwardgmx.orbita.widgets.Capa
import com.edwardgmx.orbita.widgets.ColoresWidget
import com.edwardgmx.orbita.widgets.DatosWidget
import com.edwardgmx.orbita.widgets.Escena
import com.edwardgmx.orbita.widgets.Lapiz
import com.edwardgmx.orbita.widgets.OpcionesWidget
import com.edwardgmx.orbita.widgets.TipoWidget
import com.edwardgmx.orbita.widgets.ejemplo
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min
import com.edwardgmx.orbita.dominio.Luces

@RunWith(AndroidJUnit4::class)
class WidgetsTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val hoy = LocalDate.of(2026, 12, 28).toEpochDay()

    private fun ms(minuto: Int) = LocalDate.ofEpochDay(hoy).atTime(minuto / 60, minuto % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val eventos = listOf(
        Evento(1, "Café con Luis", ms(16 * 60), ms(17 * 60 + 30), false, 0xFF039BE5.toInt(), 1),
        Evento(2, "Cena familiar", ms(20 * 60 + 30), ms(22 * 60), false, 0xFFF4511E.toInt(), 1),
    )

    private fun datos(d: Datos, minuto: Int = 14 * 60 + 34, aj: Ajustes = Ajustes(), tiempo: EstadoTiempo = EstadoTiempo()) = DatosWidget(d, eventos, hoy, minuto, aj, tiempo)

    private fun dibujar(t: TipoWidget, w: Float, h: Float, x: DatosWidget, op: OpcionesWidget, oscuro: Boolean, escala: Float, vista: Boolean): Pair<Bitmap, Escena> {
        val b = Bitmap.createBitmap((w * escala).toInt(), (h * escala).toInt(), Bitmap.Config.ARGB_8888)
        val e = Escena(t, Lapiz(Canvas(b).apply { scale(escala, escala) }, LetrasPintor.de(ctx, x.aj.letra)), w, h, x, op, ColoresWidget(oscuro, x.aj.acento, op.opacidad, if (vista) Luces.deHora(x.minuto, oscuro) else null), vista)
        e.pintar()
        return b to e
    }

    /** Ningún widget debe fallar por el tamaño que le dé la pantalla de inicio, ni por falta de datos. */
    @Test
    fun todosAguantanCualquierTamano() {
        val lleno = Ejemplo.datos(hoy)
        val corriendo = EstadoTiempo(activo = true, habitoId = 3, empezo = 1, acumulado = 754_000, desde = System.currentTimeMillis())
        val casos = listOf(
            datos(Datos()), datos(lleno), datos(Ejemplo.conHorarios(lleno)), datos(Ejemplo.conHorarios(Datos()), 1439), datos(Ejemplo.conHorarios(lleno), 480 + 20), datos(Ejemplo.conPartes(lleno, hoy)), datos(Ejemplo.conPartes(lleno, hoy), 17 * 60 + 40, Ajustes(lineasSeparadas = false)), datos(lleno, 0), datos(lleno, 1439, Ajustes(contorno = Contorno.PILDORA, letra = Letra.CLASICA, reloj12 = true)), datos(lleno, tiempo = corriendo),
            datos(lleno.copy(habitos = (1..30).map { Ejemplo.INICIALES[it % 10].copy(id = it.toLong(), nombre = "Un nombre de hábito bastante largo $it", creado = hoy - 3) })),
        )
        for (t in TipoWidget.entries) for (x in casos) for ((w, h) in listOf(60 to 40, 110 to 110, 168 to 180, 250 to 60, 352 to 84, 352 to 180, 352 to 372, 700 to 300, 180 to 600)) {
            val (b, e) = dibujar(t, w.toFloat(), h.toFloat(), x, OpcionesWidget(opacidad = 80), t.ordinal % 2 == 0, 1f, vista = false)
            check(e.abrir.isNotEmpty() && e.descripcion.isNotEmpty()) { "$t sin destino" }
            b.recycle()
        }
    }

    /** Los tres relojes dejan cambiar entre 12 y 24 horas, y el botón queda completo dentro del widget. */
    @Test
    fun losRelojesCambianDeVista() {
        for (t in listOf(TipoWidget.RELOJ, TipoWidget.RELOJ_CHICO, TipoWidget.RELOJ_SIGUIENTE)) for (doce in listOf(true, false)) {
            val (w, h) = t.ejemplo()
            val (_, e) = dibujar(t, w, h, datos(Ejemplo.datos(hoy)), OpcionesWidget(reloj12 = doce), true, 1f, vista = false)
            val b = e.capas.filterIsInstance<Capa.Toque>().single { it.descripcion == if (doce) "Ver en 24 horas" else "Ver en 12 horas" }
            check(b.w >= 40 && b.h >= 40 && b.x + b.w <= w && b.y + b.h <= h) { "$t: ${b.x} ${b.y} ${b.w} ${b.h}" }
        }
    }

    /** Un widget de un hábito borrado pide elegir otro en vez de fallar. */
    @Test
    fun habitoBorradoPideOtro() {
        val (_, e) = dibujar(TipoWidget.RACHA, 168f, 180f, datos(Ejemplo.datos(hoy)), OpcionesWidget(habito = 99), true, 1f, vista = false)
        check(e.abrir == Escena.CONFIGURAR)
    }

    /** Imágenes que muestra el selector de widgets del teléfono. */
    @Test
    fun imagenesParaElSelector() {
        val carpeta = File(ctx.getExternalFilesDir(null), "previas").apply { mkdirs() }
        val lleno = Ejemplo.datos(hoy)
        val corriendo = EstadoTiempo(activo = true, habitoId = 3, empezo = 1, acumulado = 1_458_000, desde = System.currentTimeMillis())
        for (t in TipoWidget.entries) {
            val fijos = t == TipoWidget.HORARIO || t == TipoWidget.PROXIMA || t == TipoWidget.AGENDA_HORA
            val partes = t.conEsfera || t == TipoWidget.PARTES || t == TipoWidget.AGENDA_HORA
            val base = if (partes) Ejemplo.conPartes(lleno, hoy) else lleno
            val x = datos(if (fijos) Ejemplo.conHorarios(base) else base, aj = Ajustes(), tiempo = if (t == TipoWidget.CRONOMETRO) corriendo else EstadoTiempo())
            val (w, h) = t.ejemplo()
            val claro = t == TipoWidget.TAREAS || t == TipoWidget.MES || t == TipoWidget.EN_QUE || t == TipoWidget.SIN_HORA
            val habito = when (t) {
                TipoWidget.TARJETA, TipoWidget.RACHA, TipoWidget.MES -> 3L
                TipoWidget.SI_NO -> 1L
                TipoWidget.MEDIBLE, TipoWidget.RAPIDO, TipoWidget.MEDICION -> 2L
                else -> 0L
            }
            val (b, _) = dibujar(t, w, h, x, OpcionesWidget(habito = habito), !claro, min(2f, 700 / w), vista = true)
            File(carpeta, "previa_${t.name.lowercase()}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
