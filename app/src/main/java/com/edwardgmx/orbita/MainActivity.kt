package com.edwardgmx.orbita

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.edwardgmx.orbita.ui.AppOrbita
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** Pantalla que pidió un widget o una notificación. */
    private val rutaPedida = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.edwardgmx.orbita.ui.tema.Diagnostico.sin = android.provider.Settings.Global.getString(contentResolver, "orbita_sin").orEmpty()
        if (savedInstanceState == null) rutaPedida.value = intent.getStringExtra(RUTA)
        setContent { AppOrbita(rutaPedida) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        rutaPedida.value = intent.getStringExtra(RUTA)
    }

    companion object {
        const val RUTA = "ruta"
    }
}
