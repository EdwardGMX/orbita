package com.edwardgmx.orbita

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import com.edwardgmx.orbita.avisos.Notificaciones
import com.edwardgmx.orbita.avisos.Programador
import com.edwardgmx.orbita.calendario.LectorCalendario
import com.edwardgmx.orbita.datos.AlmacenAjustes
import com.edwardgmx.orbita.datos.Base
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Repositorio
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.tiempo.Cronometro
import com.edwardgmx.orbita.widgets.Widgets
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class OrbitaApp : Application() {
    /** Un error al guardar o al dibujar un widget queda anotado, pero no cierra la app. */
    private val errores = CoroutineExceptionHandler { _, e -> Log.e("Orbita", "Falló un trabajo en segundo plano", e) }
    val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default + errores)

    lateinit var ajustes: AlmacenAjustes
        private set
    lateinit var repo: Repositorio
        private set
    lateinit var calendario: LectorCalendario
        private set
    lateinit var cronometro: Cronometro
        private set
    lateinit var programador: Programador
        private set

    /** Últimos eventos leídos, para no mostrar un hueco mientras se vuelven a consultar. */
    val eventosRecientes = ConcurrentHashMap<Any, List<Evento>>()

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        Fechas.formato24 = android.text.format.DateFormat.is24HourFormat(this)
        ajustes = AlmacenAjustes(this)
        repo = Repositorio(Base.abrir(this).dao(), ambito)
        calendario = LectorCalendario(this)
        cronometro = Cronometro(this, repo, ajustes)
        programador = Programador(this)
        Notificaciones.crearCanales(this)

        // Cada cambio llega a los widgets y a los recordatorios sin que las pantallas tengan que pedirlo.
        ambito.launch {
            combine(repo.datos.filterNotNull(), ajustes.estado, cronometro.estado) { _, _, _ -> }
                .debounce(300)
                .collect {
                    // Por separado: si uno falla, el otro sigue y los próximos cambios se atienden igual.
                    ambito.launch { Widgets.actualizar(this@OrbitaApp) }
                    ambito.launch { programador.procesar() }
                }
        }
    }

    suspend fun borrarHabito(id: Long) {
        if (cronometro.estado.value.habitoId == id) cronometro.cancelar()
        repo.borrarHabito(id)
    }

    /** Los widgets que siguen el tema del teléfono cambian con él. */
    override fun onConfigurationChanged(nueva: Configuration) {
        super.onConfigurationChanged(nueva)
        ambito.launch { Widgets.actualizar(this@OrbitaApp) }
    }
}

val Context.orbita: OrbitaApp get() = applicationContext as OrbitaApp
