package com.edwardgmx.orbita.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.edwardgmx.orbita.OrbitaApp
import com.edwardgmx.orbita.orbita
import kotlinx.coroutines.launch

/** Android pide una clase por widget. Todas hacen lo mismo: pedir que se vuelva a dibujar. */
abstract class BaseWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, am: AppWidgetManager, ids: IntArray) = hacer(ctx) { Widgets.actualizar(it) }

    override fun onAppWidgetOptionsChanged(ctx: Context, am: AppWidgetManager, id: Int, opciones: Bundle) = hacer(ctx) { Widgets.actualizar(it) }

    override fun onDeleted(ctx: Context, ids: IntArray) = OpcionesWidget.borrar(ctx, ids)

    private fun hacer(ctx: Context, f: suspend (OrbitaApp) -> Unit) {
        val app = ctx.orbita
        val espera = goAsync()
        app.ambito.launch {
            try {
                f(app)
            } finally {
                espera?.finish()
            }
        }
    }
}

class WidgetReloj : BaseWidget()
class WidgetRelojChico : BaseWidget()
class WidgetRelojSiguiente : BaseWidget()
class WidgetSiguiente : BaseWidget()
class WidgetAgenda : BaseWidget()
class WidgetLista : BaseWidget()
class WidgetAvance : BaseWidget()
class WidgetSemana : BaseWidget()
class WidgetTarjeta : BaseWidget()
class WidgetSiNo : BaseWidget()
class WidgetMedible : BaseWidget()
class WidgetRapido : BaseWidget()
class WidgetRacha : BaseWidget()
class WidgetMes : BaseWidget()
class WidgetAvances : BaseWidget()
class WidgetTiempo : BaseWidget()
class WidgetCronometro : BaseWidget()
class WidgetIniciar : BaseWidget()
class WidgetAgregar : BaseWidget()
class WidgetTareas : BaseWidget()
class WidgetAgendaHora : BaseWidget()
class WidgetSinHora : BaseWidget()
class WidgetHorario : BaseWidget()
class WidgetProxima : BaseWidget()
class WidgetConstancia : BaseWidget()
class WidgetCambios : BaseWidget()
class WidgetEnQue : BaseWidget()
class WidgetMedicion : BaseWidget()
class WidgetPartes : BaseWidget()
