package com.edwardgmx.orbita.avisos

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.edwardgmx.orbita.datos.hoy
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.widgets.OpcionesWidget
import com.edwardgmx.orbita.widgets.Widgets
import kotlinx.coroutines.launch

/** Botones de widgets y notificaciones: hacen su trabajo sin abrir la app. */
object Acciones {
    private fun hacer(ctx: Context, ruta: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, AccionReceiver::class.java).setData(Uri.parse("orbita://hacer/$ruta")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun tocar(ctx: Context, habito: Long) = hacer(ctx, "tocar/$habito")
    fun marcar(ctx: Context, habito: Long, dia: Long, tramo: Int) = hacer(ctx, "marcar/$habito/$dia/$tramo")
    fun sumar(ctx: Context, habito: Long, valor: Double) = hacer(ctx, "sumar/$habito/$valor")
    fun tareaHecha(ctx: Context, id: Long) = hacer(ctx, "tarea/$id")
    /** Los botones de los widgets de la agenda, que también desmarcan. */
    fun enAgenda(ctx: Context, habito: Long, dia: Long, tramo: Int) = hacer(ctx, "agenda/$habito/$dia/$tramo")
    fun alternarTarea(ctx: Context, id: Long) = hacer(ctx, "alternar/$id")
    fun iniciar(ctx: Context, habito: Long, tramo: Int = -1) = hacer(ctx, "iniciar/$habito/$tramo")
    fun tiempo(ctx: Context, orden: String) = hacer(ctx, "tiempo/$orden")

    /** El botón de 12 o 24 horas de un widget. Cambia solo ese. */
    fun cambiarVista(ctx: Context, widget: Int) = hacer(ctx, "vista/$widget")
    fun posponer(ctx: Context, esTarea: Boolean, ref: Long, tramo: Int, dia: Long) =
        hacer(ctx, "posponer/${if (esTarea) 1 else 0}/$ref/$tramo/$dia")
}

class AccionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val p = intent.data?.pathSegments ?: return
        val app = ctx.orbita
        val espera = goAsync()
        app.ambito.launch {
            try {
                ejecutar(app.applicationContext, p)
                Widgets.actualizar(app)
                app.programador.procesar()
            } finally {
                espera.finish()
            }
        }
    }

    private suspend fun ejecutar(ctx: Context, p: List<String>) {
        val app = ctx.orbita
        val repo = app.repo
        when (p[0]) {
            "tocar" -> repo.foto().habito(p[1].toLong())?.let { repo.tocar(it, hoy()) }
            "marcar" -> {
                val h = repo.foto().habito(p[1].toLong()) ?: return
                val dia = p[2].toLong()
                val tramo = p[3].toInt()
                // Una notificación vieja no debe desmarcar algo que ya se hizo desde la app.
                val e = Reglas.evaluar(repo.foto(), h, dia)
                val hecho = if (tramo >= 0) e.tramos.any { it.indice == tramo && it.hecho } else e.cumplido
                // En los de tiempo el botón dice Hecho, así que completa la meta en vez de sumar un poco.
                if (!hecho) when {
                    tramo >= 0 -> repo.marcarTramo(h, dia, tramo)
                    Unidades.esTiempo(h.unidad) -> repo.completar(h, dia)
                    else -> repo.tocar(h, dia)
                }
                Notificaciones.quitarAviso(ctx, false, h.id, tramo)
            }
            "agenda" -> repo.foto().habito(p[1].toLong())?.let { repo.marcarEnAgenda(it, p[2].toLong(), p[3].toInt()) }
            "alternar" -> repo.foto().tareas.firstOrNull { it.id == p[1].toLong() }?.let { repo.alternar(it) }
            "sumar" -> repo.foto().habito(p[1].toLong())?.let { repo.sumar(it, hoy(), p[2].toDouble()) }
            "tarea" -> {
                val id = p[1].toLong()
                repo.foto().tareas.firstOrNull { it.id == id && !it.hecha }?.let { repo.alternar(it) }
                Notificaciones.quitarAviso(ctx, true, id, -1)
            }
            "iniciar" -> {
                app.cronometro.iniciar(p[1].toLong(), p[2].toInt())
                Notificaciones.quitarAviso(ctx, false, p[1].toLong(), p[2].toInt())
            }
            "tiempo" -> when (p[1]) {
                "pausar" -> app.cronometro.pausar()
                "continuar" -> app.cronometro.continuar()
                "terminar" -> app.cronometro.terminar()
            }
            "vista" -> {
                val id = p[1].toInt()
                val op = OpcionesWidget.leer(ctx, id)
                OpcionesWidget.guardar(ctx, id, op.copy(reloj12 = !(op.reloj12 ?: app.ajustes.valor.reloj12)))
            }
            "posponer" -> {
                val esTarea = p[1] == "1"
                app.programador.posponer(esTarea, p[2].toLong(), p[3].toInt(), p[4].toLong())
                Notificaciones.quitarAviso(ctx, esTarea, p[2].toLong(), p[3].toInt())
            }
        }
    }
}
