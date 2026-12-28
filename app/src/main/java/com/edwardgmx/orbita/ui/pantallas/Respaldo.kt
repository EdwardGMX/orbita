package com.edwardgmx.orbita.ui.pantallas

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Respaldo
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalAhora
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.Encabezado
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Tarjeta
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.componentes.Vacio
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Los respaldos de años caben de sobra. Un archivo mayor no es de esta app. */
private const val MAXIMO = 40_000_000

private suspend fun leer(ctx: Context, uri: Uri): Respaldo? = withContext(Dispatchers.IO) {
    runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { s ->
            val bytes = leerHasta(s, MAXIMO)
            if (bytes == null) null else Respaldo.leer(bytes.decodeToString())
        }
    }.getOrNull()
}

/** null si pasa del máximo. */
private fun leerHasta(entrada: InputStream, maximo: Int): ByteArray? {
    val salida = ByteArrayOutputStream()
    val trozo = ByteArray(64 * 1024)
    while (true) {
        val n = entrada.read(trozo)
        if (n < 0) return salida.toByteArray()
        if (salida.size() + n > maximo) return null
        salida.write(trozo, 0, n)
    }
}

/** Elige un archivo, lo revisa y pide confirmar antes de reemplazar lo que hay. */
@Composable
fun recordarRecuperar(alTerminar: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val app = ctx.orbita
    val ambito = rememberCoroutineScope()
    val accion = recordarAccion()
    var leido by remember { mutableStateOf<Respaldo?>(null) }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ambito.launch {
            val r = leer(ctx, uri)
            if (r == null) alTerminar("Ese archivo no es un respaldo de Órbita.") else leido = r
        }
    }
    leido?.let { r ->
        val fecha = if (r.fecha > 0) " del ${Fechas.larga(Instant.ofEpochMilli(r.fecha).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()).lowercase()}" else ""
        Confirmar(
            "¿Usar este respaldo?",
            "El respaldo$fecha tiene ${cuantos(r.habitos.size, "hábito")}, ${cuantos(r.registros.size, "registro")} y ${cuantos(r.tareas.size, "tarea")}. Reemplaza todo lo que hay ahora en la app.",
            "Usar respaldo",
            {
                accion(false) {
                    val bien = runCatching {
                        repo.reemplazarTodo(r)
                        cronometro.cancelar()
                        app.ajustes.cambiar { r.ajustes.copy(bienvenida = false) }
                    }.isSuccess
                    alTerminar(if (bien) "Listo, tus datos están de vuelta." else "No se pudo recuperar. Lo que tenías sigue igual.")
                }
            },
            { leido = null },
        )
    }
    return { abrir.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
}

private fun cuantos(n: Int, nombre: String) = "$n $nombre${if (n == 1) "" else "s"}"

@Composable
fun PantallaRespaldo(ir: Ir) {
    val ctx = LocalContext.current
    val app = ctx.orbita
    val d = LocalDatos.current
    val hoy = LocalAhora.current.dia
    val c = Orbita.colores
    val ambito = rememberCoroutineScope()
    var mensaje by remember { mutableStateOf<String?>(null) }
    val crear = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) ambito.launch {
            val texto = Respaldo.de(app.repo.foto(), app.ajustes.valor).texto()
            val bien = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(texto.encodeToByteArray()) } }.isSuccess
            }
            mensaje = if (bien) "Respaldo guardado." else "No se pudo guardar ahí. Prueba en otra carpeta."
        }
    }
    val recuperar = recordarRecuperar { mensaje = it }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Encabezado("Respaldo", ir::atras)
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Texto("Tus datos están en este teléfono y la app no los envía a ningún lado. Guarda una copia de vez en cuando, por ejemplo en Google Drive, para no perderlos si lo cambias.", color = c.media)
            mensaje?.let { m ->
                Tarjeta(Modifier.fillMaxWidth(), color = c.acentoSuave) { Texto(m, peso = FontWeight.SemiBold) }
            }
            Tarjeta(Modifier.fillMaxWidth()) {
                Titulo("Guardar una copia", 18)
                val registros = d.registros.values.sumOf { x -> x.values.sumOf { it.size } }
                Gris("${cuantos(d.habitos.size, "hábito")}, ${cuantos(registros, "registro")}, ${cuantos(d.tareas.size, "tarea")} y tus ajustes", Modifier.padding(top = 2.dp, bottom = 12.dp), tam = 15)
                BotonGrande("Elegir dónde guardar", { crear.launch("orbita-${LocalDate.ofEpochDay(hoy)}.json") }, Modifier.fillMaxWidth(), icono = "descargar")
            }
            Tarjeta(Modifier.fillMaxWidth()) {
                Titulo("Recuperar una copia", 18)
                Gris("Reemplaza lo que hay ahora en la app", Modifier.padding(top = 2.dp, bottom = 12.dp), tam = 15)
                BotonGrande("Elegir archivo", recuperar, Modifier.fillMaxWidth(), fondo = c.alta, tinta = c.tinta, icono = "subir")
            }
        }
    }
}

@Composable
fun PantallaArchivados(ir: Ir) {
    val d = LocalDatos.current
    val c = Orbita.colores
    val accion = recordarAccion()
    val lista = d.habitos.filter { it.archivado }.sortedBy { it.nombre.lowercase() }
    var borrar by remember { mutableStateOf<Habito?>(null) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Encabezado("Hábitos archivados", ir::atras)
        if (lista.isEmpty()) Vacio("archivar", "No hay hábitos archivados", "Al archivar un hábito deja de verse, pero su historial se queda aquí.")
        LazyColumn(Modifier.weight(1f).navigationBarsPadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Spacer(Modifier.height(2.dp)) }
            items(lista, key = { it.id }) { h ->
                Tarjeta(Modifier.fillMaxWidth().animateItem(), alTocar = { ir.detalle(h.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CuadroIcono(h)
                        Column(Modifier.weight(1f)) {
                            Texto(h.nombre, peso = FontWeight.SemiBold, lineas = 1)
                            Gris(cuantos(d.registros[h.id]?.size ?: 0, "día") + " con registro", tam = 13)
                        }
                        BotonIcono("restaurar", "Recuperar ${h.nombre}", { accion(true) { repo.archivar(h.id, false) } }, fondo = c.alta, color = c.acento)
                        BotonIcono("basura", "Borrar ${h.nombre}", { borrar = h }, color = c.gris, icono = 20.dp)
                    }
                }
            }
        }
    }
    borrar?.let { h ->
        Confirmar("¿Borrar ${h.nombre}?", "Se borra todo su historial y no se puede recuperar.", "Borrar", { accion(false) { repo.borrarHabito(h.id) } }, { borrar = null })
    }
}
