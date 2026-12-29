package com.edwardgmx.orbita.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import com.edwardgmx.orbita.ui.tema.desenfoque
import androidx.compose.ui.graphics.Brush

/** Barra de abajo. Con vidrio flota sobre lo que se desliza, y [atras] es ese contenido, para desenfocarlo. */
@Composable
fun BarraInferior(activa: String, alIr: (String) -> Unit, alAgregar: () -> Unit, atras: GraphicsLayer? = null) {
    val c = Orbita.colores
    if (c.vidrio) {
        val forma = RoundedCornerShape(36.dp)
        // Debajo de la barra el contenido se desvanece, para que no se encime con los botones de Android.
        val fin = Color(c.luz?.abajo ?: 0)
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to fin.copy(alpha = 0f), 0.75f to fin.copy(alpha = 0.92f), 1f to fin)).navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().desenfoque(atras, forma).placa(forma, if (atras == null) c.barra.copy(alpha = 0.97f) else c.barra, sombra = true)
                    .padding(horizontal = 7.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Destinos(activa, alIr, alAgregar) }
        }
        return
    }
    Column(Modifier.fillMaxWidth().background(c.barra)) {
        Division()
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Destinos(activa, alIr, alAgregar) }
    }
}

@Composable
private fun RowScope.Destinos(activa: String, alIr: (String) -> Unit, alAgregar: () -> Unit) {
    val c = Orbita.colores
    Destino("orbita", "Hoy", activa == "hoy") { alIr("hoy") }
    Destino("plan", "Plan", activa == "plan") { alIr("plan") }
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(56.dp).placa(CircleShape, c.acento, brillo = true).clickable(role = Role.Button, onClick = alAgregar)
                .semantics { contentDescription = "Agregar" },
            contentAlignment = Alignment.Center,
        ) { Icono("mas", tam = 26.dp, color = c.sobreAcento, grosor = 2.4f) }
    }
    Destino("circulo_marca", "Hábitos", activa == "habitos") { alIr("habitos") }
    Destino("barras", "Avances", activa == "avances") { alIr("avances") }
}

@Composable
private fun RowScope.Destino(icono: String, texto: String, activo: Boolean, alTocar: () -> Unit) {
    val color = if (activo) Orbita.colores.acento else Orbita.colores.gris
    val vidrio = Orbita.colores.vidrio
    val forma = RoundedCornerShape(if (vidrio) 28.dp else 16.dp)
    Column(
        Modifier.weight(1f).heightIn(min = 56.dp).clip(forma).background(if (vidrio && activo) Orbita.colores.alta else Color.Transparent).selectable(selected = activo, role = Role.Tab, onClick = alTocar),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icono(icono, color = color)
        Texto(texto, tam = 12, peso = FontWeight.SemiBold, color = color, lineas = 1)
    }
}
