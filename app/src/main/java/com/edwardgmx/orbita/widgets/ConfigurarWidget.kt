package com.edwardgmx.orbita.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.edwardgmx.orbita.datos.JSON
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Marco
import com.edwardgmx.orbita.ui.pantallas.PantallaConfigurarWidget
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/** Se abre al poner un widget, y también al mantenerlo presionado y elegir editarlo. */
class ConfigurarWidget : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val resultado = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, resultado)
        val tipo = TipoWidget.de(AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider?.className)
        if (tipo == null) {
            finish()
            return
        }
        val inicial = OpcionesWidget.leer(this, id)
        setContent {
            Marco {
                PantallaConfigurarWidget(tipo, inicial, ::finish) { op ->
                    OpcionesWidget.guardar(this, id, op)
                    orbita.ambito.launch { Widgets.actualizar(orbita) }
                    setResult(RESULT_OK, resultado)
                    finish()
                }
            }
        }
    }
}

/** Pide a la pantalla de inicio que agregue un widget. Regresa false si no sabe hacerlo. */
fun fijarWidget(ctx: Context, tipo: TipoWidget, op: OpcionesWidget): Boolean {
    val am = AppWidgetManager.getInstance(ctx) ?: return false
    if (!am.isRequestPinAppWidgetSupported) return false
    // Android agrega aquí el número del widget nuevo, por eso tiene que poder cambiarse.
    val mutable = if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
    val exito = PendingIntent.getBroadcast(
        ctx, tipo.ordinal, Intent(ctx, WidgetFijado::class.java).putExtra(WidgetFijado.OPCIONES, JSON.encodeToString(op)),
        PendingIntent.FLAG_UPDATE_CURRENT or mutable,
    )
    return runCatching { am.requestPinAppWidget(ComponentName(ctx, tipo.clase), null, exito) }.getOrDefault(false)
}

/** Guarda lo que se eligió dentro de la app cuando el widget ya quedó en la pantalla de inicio. */
class WidgetFijado : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val op = intent.getStringExtra(OPCIONES)?.let { runCatching { JSON.decodeFromString<OpcionesWidget>(it) }.getOrNull() } ?: return
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        OpcionesWidget.guardar(ctx, id, op)
        val app = ctx.orbita
        val espera = goAsync()
        app.ambito.launch {
            try {
                Widgets.actualizar(app)
            } finally {
                espera.finish()
            }
        }
    }

    companion object {
        const val OPCIONES = "opciones"
    }
}
