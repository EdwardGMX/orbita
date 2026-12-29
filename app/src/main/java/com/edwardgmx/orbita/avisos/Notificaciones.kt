package com.edwardgmx.orbita.avisos

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.edwardgmx.orbita.MainActivity
import com.edwardgmx.orbita.R
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Aviso
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.tiempo.EstadoTiempo

/** Abre la app en una pantalla concreta desde un widget o una notificación. */
fun abrirEn(ctx: Context, ruta: String): PendingIntent = PendingIntent.getActivity(
    ctx, 0,
    Intent(ctx, MainActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .setData(Uri.parse("orbita://abrir/$ruta"))
        .putExtra(MainActivity.RUTA, ruta)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

@SuppressLint("MissingPermission")
object Notificaciones {
    private const val AVISOS = "avisos"
    private const val TIEMPO = "tiempo"
    private const val FIN = "fin"
    private const val FIN_SILENCIO = "fin_silencio"
    private const val ID_TIEMPO = 1
    private const val ID_FIN = 2
    private const val ID_PRUEBA = 3

    fun crearCanales(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val alarma = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(AVISOS, "Recordatorios", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Hábitos, tareas y horarios a su hora" },
                NotificationChannel(TIEMPO, "Tiempo en marcha", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "El cronómetro o la cuenta regresiva mientras corre" },
                NotificationChannel(FIN, "Fin de la cuenta regresiva", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Suena cuando el tiempo llega a cero"
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), alarma)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 800)
                },
                NotificationChannel(FIN_SILENCIO, "Fin sin sonido", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Avisa que el tiempo terminó, sin sonar"
                    setSound(null, null)
                    enableVibration(true)
                },
            ),
        )
    }

    fun permitidas(ctx: Context): Boolean = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun poner(ctx: Context, etiqueta: String?, id: Int, n: Notification) {
        if (permitidas(ctx)) runCatching { NotificationManagerCompat.from(ctx).notify(etiqueta, id, n) }
    }

    private fun etiqueta(esTarea: Boolean, refId: Long, tramo: Int) = "${if (esTarea) "t" else "h"}$refId-$tramo"

    fun aviso(ctx: Context, a: Aviso, h: Habito?, posponer: Int) {
        val color = Paleta.de(h?.color ?: a.color).hondo
        if (a.esFijo) {
            // Se quita solo un rato después de la hora, porque no hay nada que marcar.
            val b = NotificationCompat.Builder(ctx, AVISOS)
                .setSmallIcon(R.drawable.ic_orbita).setColor(color).setContentTitle(a.titulo).setContentText(a.texto)
                .setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)
                .setTimeoutAfter((a.antes + 30) * 60_000L).setContentIntent(abrirEn(ctx, "plan"))
            poner(ctx, "f${a.refId}-0", 0, b.build())
            return
        }
        val b = NotificationCompat.Builder(ctx, AVISOS)
            .setSmallIcon(R.drawable.ic_orbita)
            .setColor(color)
            .setContentTitle(a.titulo)
            .setContentText(a.texto)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(abrirEn(ctx, if (a.esTarea) "tarea?id=${a.refId}" else "habito/${a.refId}"))
        when {
            a.esTarea -> b.addAction(0, "Hecha", Acciones.tareaHecha(ctx, a.refId))
            h != null && Unidades.esTiempo(h.unidad) -> {
                b.addAction(0, "Iniciar", Acciones.iniciar(ctx, h.id, a.tramo))
                b.addAction(0, "Hecho", Acciones.marcar(ctx, h.id, a.dia, a.tramo))
            }
            h != null -> b.addAction(
                0,
                when {
                    h.tipo == TipoHabito.DEJAR -> "Lo evité"
                    h.tipo == TipoHabito.MEDIBLE && a.tramo < 0 -> Unidades.suma(h.paso, h.unidad)
                    else -> "Hecho"
                },
                Acciones.marcar(ctx, h.id, a.dia, a.tramo),
            )
        }
        b.addAction(0, "En $posponer min", Acciones.posponer(ctx, a.esTarea, a.refId, a.tramo, a.dia))
        poner(ctx, etiqueta(a.esTarea, a.refId, a.tramo), 0, b.build())
    }

    /** Un recordatorio de muestra, para comprobar que el teléfono los deja pasar. */
    fun prueba(ctx: Context) = poner(
        ctx, null, ID_PRUEBA,
        NotificationCompat.Builder(ctx, AVISOS)
            .setSmallIcon(R.drawable.ic_orbita)
            .setColor(Paleta.de(0).hondo)
            .setContentTitle("Así te avisará Órbita")
            .setContentText("Si lees esto, los recordatorios funcionan.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(abrirEn(ctx, "hoy"))
            .build(),
    )

    fun quitarAviso(ctx: Context, esTarea: Boolean, refId: Long, tramo: Int) =
        NotificationManagerCompat.from(ctx).cancel(etiqueta(esTarea, refId, tramo), 0)

    /** Quita los recordatorios de lo que ya se hizo desde la app o un widget. */
    fun limpiar(ctx: Context, datos: Datos, dia: Long) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        for (n in runCatching { nm.activeNotifications }.getOrNull().orEmpty()) {
            val tag = n.tag ?: continue
            val id = tag.drop(1).substringBefore('-').toLongOrNull() ?: continue
            val tramo = tag.drop(1).substringAfter('-').toIntOrNull() ?: continue
            val hecho = if (tag.startsWith("f")) datos.fijos.none { it.id == id } else if (tag.startsWith("t")) datos.tareas.none { it.id == id && !it.hecha }
            else datos.habito(id)?.let { h ->
                val e = Reglas.evaluar(datos, h, dia)
                e.cumplido || e.tramos.any { it.indice == tramo && it.hecho }
            } ?: true
            if (hecho) nm.cancel(tag, n.id)
        }
    }

    fun tiempo(ctx: Context, e: EstadoTiempo, h: Habito?) {
        val ahora = System.currentTimeMillis()
        val b = NotificationCompat.Builder(ctx, TIEMPO)
            .setSmallIcon(R.drawable.ic_orbita)
            .setColor(Paleta.de(h?.color ?: 0).hondo)
            .setContentTitle(h?.nombre ?: "Tiempo")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(abrirEn(ctx, "tiempo"))
        if (e.corriendo) {
            b.setUsesChronometer(true).setShowWhen(true)
            if (e.regresiva) {
                b.setChronometerCountDown(true).setWhen(ahora + e.restante(ahora))
                b.setContentText("Cuenta regresiva de ${Fechas.duracion((e.total / 60000).toInt())}")
            } else {
                b.setWhen(ahora - e.transcurrido(ahora)).setContentText("En marcha")
            }
            b.addAction(0, "Pausar", Acciones.tiempo(ctx, "pausar"))
        } else {
            val s = if (e.regresiva) e.restante(ahora) else e.transcurrido(ahora)
            b.setShowWhen(false).setContentText("En pausa, ${Fechas.cronometro(s / 1000)}")
            b.addAction(0, "Continuar", Acciones.tiempo(ctx, "continuar"))
        }
        b.addAction(0, "Terminar", Acciones.tiempo(ctx, "terminar"))
        poner(ctx, null, ID_TIEMPO, b.build())
    }

    fun quitarTiempo(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID_TIEMPO)

    fun finRegresiva(ctx: Context, h: Habito, segundos: Long, sonar: Boolean) {
        poner(
            ctx, null, ID_FIN,
            NotificationCompat.Builder(ctx, if (sonar) FIN else FIN_SILENCIO)
                .setSmallIcon(R.drawable.ic_orbita)
                .setColor(Paleta.de(h.color).hondo)
                .setContentTitle("Terminó el tiempo")
                .setContentText("${h.nombre}: se guardaron ${Fechas.duracion(Math.round(segundos / 60.0).toInt())}")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setAutoCancel(true)
                .setContentIntent(abrirEn(ctx, "habito/${h.id}"))
                .build(),
        )
    }
}
