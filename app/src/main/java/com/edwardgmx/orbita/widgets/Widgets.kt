package com.edwardgmx.orbita.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.util.TypedValue
import android.widget.RemoteViews
import com.edwardgmx.orbita.OrbitaApp
import com.edwardgmx.orbita.R
import com.edwardgmx.orbita.avisos.AlarmaReceiver
import com.edwardgmx.orbita.avisos.abrirEn
import com.edwardgmx.orbita.avisos.ponerExacta
import com.edwardgmx.orbita.datos.Ajustes
import com.edwardgmx.orbita.datos.Tema
import com.edwardgmx.orbita.datos.hoy
import com.edwardgmx.orbita.datos.minutoActual
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.reloj.LetrasPintor
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min
import kotlin.math.sqrt
import com.edwardgmx.orbita.datos.Estilo
import com.edwardgmx.orbita.dominio.Luces

/** Dibuja los widgets instalados y decide cuándo toca volver a dibujarlos. */
object Widgets {
    /** Tope de puntos por dibujo, para no gastar memoria de la pantalla de inicio. */
    private const val PUNTOS = 1_400_000f
    private val turno = Mutex()

    @Volatile
    private var ultimoDia = 0L

    /** Al pasar el minuto nada se acaba de guardar, así que basta lo que ya está en memoria. */
    suspend fun datos(app: OrbitaApp, enMemoria: Boolean = false): DatosWidget {
        val aj = app.ajustes.valor
        val dia = hoy()
        Fechas.formato24 = android.text.format.DateFormat.is24HourFormat(app)
        val eventos = if (aj.calendario) aj.conSueno(app.calendario.eventos(dia, dia + 1, aj.calendariosOcultos)) else emptyList()
        return DatosWidget(app.repo.datos.value?.takeIf { enMemoria } ?: app.repo.foto(), eventos, dia, minutoActual(), aj, app.cronometro.estado.value)
    }

    fun oscuro(ctx: Context, op: OpcionesWidget, aj: Ajustes): Boolean = when (op.tema ?: aj.tema) {
        Tema.OSCURO -> true
        Tema.CLARO -> false
        Tema.SISTEMA -> ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    fun colores(ctx: Context, op: OpcionesWidget, aj: Ajustes) = oscuro(ctx, op, aj).let { oscuro ->
        ColoresWidget(oscuro, aj.acento, op.opacidad, if (aj.estilo == Estilo.VIDRIO) Luces.deHora(minutoActual(), oscuro) else null)
    }

    suspend fun actualizar(app: OrbitaApp, soloReloj: Boolean = false) = turno.withLock {
        val am = AppWidgetManager.getInstance(app) ?: return@withLock
        val instalados = TipoWidget.entries.associateWith { am.getAppWidgetIds(ComponentName(app, it.clase)) }.filterValues { it.isNotEmpty() }
        val pedidos = instalados.filterKeys { !soloReloj || it.reloj }
        if (pedidos.isNotEmpty()) {
            val x = datos(app, enMemoria = soloReloj)
            for ((tipo, ids) in pedidos) for (id in ids) runCatching { am.updateAppWidget(id, montar(app, am, tipo, id, x)) }
            if (!soloReloj) ultimoDia = x.dia
        }
        programar(app, instalados.keys)
    }

    suspend fun alPasarElMinuto(app: OrbitaApp) {
        val otroDia = hoy() != ultimoDia
        val encendida = app.getSystemService(PowerManager::class.java).isInteractive
        if (encendida || otroDia) actualizar(app, soloReloj = !otroDia) else turno.withLock { programar(app, null) }
    }

    /**
     * Con widgets de reloj, el siguiente minuto. Con los demás, la medianoche.
     * La alarma no despierta al teléfono: si está dormido, llega en cuanto se enciende.
     */
    private fun programar(app: OrbitaApp, tipos: Set<TipoWidget>?) {
        val am = app.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            app, 3, Intent(app, AlarmaReceiver::class.java).setAction(AlarmaReceiver.MINUTO),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val ahora = System.currentTimeMillis()
        when {
            tipos == null || tipos.any { it.reloj } -> am.ponerExacta((ahora / 60_000 + 1) * 60_000 + 150, pi, despertar = false)
            tipos.isNotEmpty() -> am.ponerExacta(LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000, pi, despertar = false)
            else -> am.cancel(pi)
        }
    }

    /** Tamaño del widget en dp, según lo que dice la pantalla de inicio. */
    private fun medida(ctx: Context, am: AppWidgetManager, tipo: TipoWidget, id: Int): Pair<Float, Float> {
        val o = am.getAppWidgetOptions(id)
        val acostado = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val w = o.getInt(if (acostado) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h = o.getInt(if (acostado) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return if (w > 0 && h > 0) w.coerceIn(60, 1200).toFloat() to h.coerceIn(40, 1200).toFloat() else tipo.ejemplo()
    }

    private fun montar(app: OrbitaApp, am: AppWidgetManager, tipo: TipoWidget, id: Int, x: DatosWidget): RemoteViews {
        val op = OpcionesWidget.leer(app, id)
        val (w, h) = medida(app, am, tipo, id)
        val densidad = app.resources.displayMetrics.density
        val escala = min(densidad, sqrt(PUNTOS / (w * h)))
        val dibujo = Bitmap.createBitmap((w * escala).toInt().coerceAtLeast(1), (h * escala).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(dibujo).apply { scale(escala, escala) }
        val e = Escena(tipo, Lapiz(lienzo, LetrasPintor.de(app, x.aj.letra)), w, h, x, op, colores(app, op, x.aj), id = id)
        e.pintar()

        val paquete = app.packageName
        val r = RemoteViews(paquete, R.layout.widget)
        r.setImageViewBitmap(R.id.lienzo, dibujo)
        r.setContentDescription(R.id.lienzo, e.descripcion)
        r.setOnClickPendingIntent(R.id.lienzo, if (e.abrir == Escena.CONFIGURAR) configurar(app, id) else abrirEn(app, e.abrir))
        r.removeAllViews(R.id.capas)

        /** Márgenes que dejan a la pieza justo en su lugar. */
        fun ubicar(v: RemoteViews, x0: Float, y0: Float, an: Float, al: Float) = v.setViewPadding(
            R.id.zona, (x0 * densidad).toInt(), (y0 * densidad).toInt(), ((w - x0 - an) * densidad).toInt().coerceAtLeast(0), ((h - y0 - al) * densidad).toInt().coerceAtLeast(0),
        )
        for (capa in e.capas) r.addView(
            R.id.capas,
            when (capa) {
                is Capa.Toque -> RemoteViews(paquete, R.layout.widget_toque).apply {
                    ubicar(this, capa.x, capa.y, capa.w, capa.h)
                    setContentDescription(R.id.toque, capa.descripcion)
                    setOnClickPendingIntent(R.id.toque, capa.intento(app))
                }
                is Capa.Hora -> RemoteViews(paquete, R.layout.widget_hora).apply {
                    ubicar(this, capa.cx - capa.tam * 2, capa.cy - capa.tam, capa.tam * 4, capa.tam * 2)
                    setTextViewTextSize(R.id.hora, TypedValue.COMPLEX_UNIT_PX, capa.tam * densidad)
                    setTextColor(R.id.hora, capa.color)
                }
                is Capa.Tiempo -> RemoteViews(paquete, R.layout.widget_tiempo).apply {
                    ubicar(this, capa.x, capa.cy - capa.tam, capa.tam * 6, capa.tam * 2)
                    setTextViewTextSize(R.id.tiempo, TypedValue.COMPLEX_UNIT_PX, capa.tam * densidad)
                    setTextColor(R.id.tiempo, capa.color)
                    val s = capa.estado
                    val base = if (s.regresiva) SystemClock.elapsedRealtime() + s.restante() else SystemClock.elapsedRealtime() - s.transcurrido()
                    setChronometer(R.id.tiempo, base, null, true)
                    setChronometerCountDown(R.id.tiempo, s.regresiva)
                }
            },
        )
        return r
    }

    private fun configurar(ctx: Context, id: Int): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, ConfigurarWidget::class.java).setData(Uri.parse("orbita://widget/$id")).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Medida aproximada de un widget en un teléfono común, para las muestras. */
fun TipoWidget.ejemplo(): Pair<Float, Float> = when (columnas to filas) {
    4 to 4 -> 352f to 372f
    4 to 3 -> 352f to 276f
    4 to 2 -> 352f to 180f
    4 to 1 -> 352f to 84f
    else -> 168f to 180f
}
