package com.edwardgmx.orbita.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

/** Ventana pequeña para una sola pregunta. */
@Composable
fun Ventana(alCerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalContentColor provides Orbita.colores.tinta) {
            Column(
                Modifier.padding(16.dp).widthIn(max = 420.dp).fillMaxWidth().placa(Orbita.formas.r(28), Orbita.colores.panel)
                    .verticalScroll(rememberScrollState()).padding(20.dp),
                content = contenido,
            )
        }
    }
}

@Composable
fun BotonesVentana(aceptar: String, alAceptar: () -> Unit, alCerrar: () -> Unit, peligro: Boolean = false, activo: Boolean = true) {
    val c = Orbita.colores
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = alCerrar) { Texto("Cancelar", peso = FontWeight.SemiBold, color = c.gris) }
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = alAceptar, enabled = activo) {
            Texto(aceptar, peso = FontWeight.Bold, color = if (!activo) c.borde else if (peligro) c.peligro else c.acento)
        }
    }
}

@Composable
fun Confirmar(titulo: String, texto: String, aceptar: String, alAceptar: () -> Unit, alCerrar: () -> Unit, peligro: Boolean = true) {
    Ventana(alCerrar) {
        Titulo(titulo, 20)
        Spacer(Modifier.height(8.dp))
        Texto(texto, color = Orbita.colores.media)
        BotonesVentana(aceptar, { alAceptar(); alCerrar() }, alCerrar, peligro)
    }
}

@Composable
fun coloresCampo() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Orbita.colores.acento,
    unfocusedBorderColor = Orbita.colores.borde,
    cursorColor = Orbita.colores.acento,
    focusedTextColor = Orbita.colores.tinta,
    unfocusedTextColor = Orbita.colores.tinta,
    focusedPlaceholderColor = Orbita.colores.gris,
    unfocusedPlaceholderColor = Orbita.colores.gris,
)

@Composable
fun DialogoTexto(
    titulo: String,
    inicial: String,
    ejemplo: String,
    aceptar: String,
    alGuardar: (String) -> Unit,
    alCerrar: () -> Unit,
    nota: String? = null,
    maximo: Int = 40,
) {
    var texto by remember { mutableStateOf(TextFieldValue(inicial, TextRange(0, inicial.length))) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    val listo = texto.text.isNotBlank()
    fun guardar() {
        if (!listo) return
        alGuardar(texto.text.trim())
        alCerrar()
    }
    Ventana(alCerrar) {
        Titulo(titulo, 20)
        if (nota != null) Gris(nota, Modifier.padding(top = 4.dp))
        OutlinedTextField(
            value = texto, onValueChange = { if (it.text.length <= maximo) texto = it },
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp).focusRequester(foco),
            placeholder = { Gris(ejemplo, tam = 16) }, singleLine = true, shape = Orbita.formas.r(16), colors = coloresCampo(),
            textStyle = Orbita.letras.texto(17, FontWeight.Medium),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { guardar() }),
        )
        BotonesVentana(aceptar, ::guardar, alCerrar, activo = listo)
    }
}

@Composable
fun DialogoNumero(
    titulo: String,
    inicial: Double?,
    unidad: String,
    aceptar: String,
    alGuardar: (Double) -> Unit,
    alCerrar: () -> Unit,
    nota: String? = null,
    permiteCero: Boolean = false,
) {
    val texto0 = inicial?.let { Unidades.numero(it).replace(",", "") }.orEmpty()
    var texto by remember { mutableStateOf(TextFieldValue(texto0, TextRange(0, texto0.length))) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    val valor = Unidades.leer(texto.text)
    val listo = valor != null && (permiteCero || valor > 0)
    fun guardar() {
        if (valor == null || !listo) return
        alGuardar(valor)
        alCerrar()
    }
    Ventana(alCerrar) {
        Titulo(titulo, 20)
        if (nota != null) Gris(nota, Modifier.padding(top = 4.dp))
        OutlinedTextField(
            value = texto, onValueChange = { if (it.text.length <= 12) texto = it },
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp).focusRequester(foco),
            suffix = if (unidad.isBlank()) null else { { Gris(unidad, tam = 17) } },
            singleLine = true, shape = Orbita.formas.r(16), colors = coloresCampo(), textStyle = Orbita.letras.titulo(24),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { guardar() }),
        )
        BotonesVentana(aceptar, ::guardar, alCerrar, activo = listo)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoHora(titulo: String, minuto: Int, alElegir: (Int) -> Unit, alCerrar: () -> Unit) {
    val c = Orbita.colores
    val estado = rememberTimePickerState(initialHour = (minuto / 60) % 24, initialMinute = minuto % 60, is24Hour = Fechas.formato24)
    Ventana(alCerrar) {
        Titulo(titulo, 20)
        Spacer(Modifier.height(16.dp))
        TimePicker(
            state = estado, modifier = Modifier.align(Alignment.CenterHorizontally),
            colors = TimePickerDefaults.colors(
                clockDialColor = c.alta, selectorColor = c.acento, clockDialSelectedContentColor = c.sobreAcento, clockDialUnselectedContentColor = c.tinta,
                timeSelectorSelectedContainerColor = c.acentoSuave, timeSelectorSelectedContentColor = c.acento,
                timeSelectorUnselectedContainerColor = c.alta, timeSelectorUnselectedContentColor = c.tinta,
                periodSelectorSelectedContainerColor = c.acentoSuave, periodSelectorSelectedContentColor = c.acento,
                periodSelectorUnselectedContentColor = c.gris, periodSelectorBorderColor = c.borde,
            ),
        )
        BotonesVentana("Elegir", { alElegir(estado.hour * 60 + estado.minute); alCerrar() }, alCerrar)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoFecha(dia: Long, alElegir: (Long) -> Unit, alCerrar: () -> Unit) {
    val estado = rememberDatePickerState(initialSelectedDateMillis = dia * 86_400_000L)
    DatePickerDialog(
        onDismissRequest = alCerrar,
        confirmButton = {
            TextButton(onClick = {
                estado.selectedDateMillis?.let { alElegir(Math.floorDiv(it, 86_400_000L)) }
                alCerrar()
            }) { Texto("Elegir", peso = FontWeight.Bold, color = Orbita.colores.acento) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Texto("Cancelar", peso = FontWeight.SemiBold, color = Orbita.colores.gris) } },
    ) { DatePicker(state = estado, showModeToggle = false) }
}

/** Panel que sube desde abajo, para menús y listas largas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Hoja(alCerrar: () -> Unit, titulo: String? = null, contenido: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Orbita.colores.panel,
        contentColor = Orbita.colores.tinta,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            if (titulo != null) Titulo(titulo, 22, Modifier.padding(bottom = 10.dp))
            contenido()
        }
    }
}

@Composable
fun Opcion(icono: String, texto: String, alTocar: () -> Unit, nota: String? = null, peligro: Boolean = false, color: Color? = null) {
    val c = if (peligro) Orbita.colores.peligro else Orbita.colores.tinta
    Row(
        Modifier.fillMaxWidth().clip(Orbita.formas.r(16)).clickable(onClick = alTocar).heightIn(min = 54.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icono(icono, color = color ?: c)
        Column(Modifier.weight(1f)) {
            Texto(texto, tam = 17, peso = FontWeight.Medium, color = c)
            if (nota != null) Gris(nota)
        }
    }
}
