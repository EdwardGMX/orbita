package com.edwardgmx.orbita

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.ui.AppOrbita
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** Pantalla que pidió un widget o una notificación. */
    private val rutaPedida = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) rutaPedida.value = intent.getStringExtra(RUTA)
        setContent { AppOrbita(rutaPedida) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        rutaPedida.value = intent.getStringExtra(RUTA)
    }

    override fun onResume() {
        super.onResume()
        Fechas.formato24 = DateFormat.is24HourFormat(this)
    }

    companion object {
        const val RUTA = "ruta"
    }
}
