package com.edwardgmx.orbita.ui.tema

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edwardgmx.orbita.R
import com.edwardgmx.orbita.datos.Ajustes
import com.edwardgmx.orbita.datos.Contorno
import com.edwardgmx.orbita.datos.Letra
import com.edwardgmx.orbita.datos.Tema
import com.edwardgmx.orbita.dominio.Paleta

@Immutable
data class Colores(
    val oscuro: Boolean,
    val fondo: Color,
    val superficie: Color,
    val alta: Color,
    val linea: Color,
    val borde: Color,
    val tinta: Color,
    val media: Color,
    val gris: Color,
    val barra: Color,
    val acento: Color,
    val sobreAcento: Color,
    val acentoSuave: Color,
    val encendido: Color,
    val peligro: Color,
) {
    /** Color de un hábito, ya adaptado al tema. */
    fun tono(indice: Int): Color = Color(Paleta.visible(indice, oscuro))

    /** Para lo que va a medias: el mismo color, más apagado. */
    fun parcial(indice: Int): Color = Color(Paleta.parcial(indice, oscuro))

    /** Texto o icono encima de [tono]. */
    val sobreTono: Color get() = if (oscuro) Color(0xFF101415) else Color.White

    companion object {
        fun de(oscuro: Boolean, acento: Int): Colores {
            val a = Paleta.visible(acento, oscuro)
            val fondo = if (oscuro) 0xFF101415.toInt() else 0xFFF3F6F4.toInt()
            return if (oscuro) Colores(
                oscuro = true, fondo = Color(fondo), superficie = Color(0xFF1A2022), alta = Color(0xFF2A3336),
                linea = Color(0xFF263033), borde = Color(0xFF39454A), tinta = Color(0xFFF1F5F3), media = Color(0xFFD5DDDA),
                gris = Color(0xFFA3AFAD), barra = Color(0xFF151A1C), acento = Color(a), sobreAcento = Color(0xFF0C1F18),
                acentoSuave = Color(Paleta.mezclar(a, fondo, 0.84f)), encendido = Color(Paleta.mezclar(a, 0xFF000000.toInt(), 0.32f)),
                peligro = Color(0xFFFF8F78),
            ) else Colores(
                oscuro = false, fondo = Color(fondo), superficie = Color.White, alta = Color(0xFFE6ECE9),
                linea = Color(0xFFDDE4E1), borde = Color(0xFFC3CDC9), tinta = Color(0xFF14201C), media = Color(0xFF33413C),
                gris = Color(0xFF55625E), barra = Color.White, acento = Color(a), sobreAcento = Color.White,
                acentoSuave = Color(Paleta.mezclar(a, 0xFFFFFFFF.toInt(), 0.86f)), encendido = Color(a),
                peligro = Color(0xFFB5371F),
            )
        }
    }
}

@Immutable
data class Letras(val titulo: FontFamily, val cuerpo: FontFamily) {
    fun titulo(tam: Int, color: Color = Color.Unspecified) =
        TextStyle(fontFamily = titulo, fontWeight = FontWeight.Medium, fontSize = tam.sp, lineHeight = (tam * 1.22f).sp, color = color)

    fun texto(tam: Int = 16, peso: FontWeight = FontWeight.Normal, color: Color = Color.Unspecified) =
        TextStyle(fontFamily = cuerpo, fontWeight = peso, fontSize = tam.sp, lineHeight = (tam * 1.35f).sp, color = color)

    companion object {
        private val figtree = FontFamily(
            Font(R.font.figtree_regular, FontWeight.Normal),
            Font(R.font.figtree_medium, FontWeight.Medium),
            Font(R.font.figtree_semibold, FontWeight.SemiBold),
            Font(R.font.figtree_bold, FontWeight.Bold),
        )
        private val outfit = FontFamily(
            Font(R.font.outfit_regular, FontWeight.Normal),
            Font(R.font.outfit_medium, FontWeight.Medium),
            Font(R.font.outfit_semibold, FontWeight.SemiBold),
        )
        private val lora = FontFamily(
            Font(R.font.lora_medium, FontWeight.Medium),
            Font(R.font.lora_semibold, FontWeight.SemiBold),
        )

        fun familia(l: Letra): FontFamily = when (l) {
            Letra.REDONDA -> outfit
            Letra.CLARA -> figtree
            Letra.CLASICA -> lora
        }

        fun de(l: Letra) = Letras(familia(l), figtree)
    }
}

/** Esquinas de toda la app. Se dan en la medida suave y cambian juntas al elegir otra forma. */
@Immutable
data class Formas(val factor: Float) {
    fun r(base: Int): RoundedCornerShape = RoundedCornerShape((base * factor).dp)

    companion object {
        fun factor(c: Contorno): Float = when (c) {
            Contorno.SUAVE -> 1f
            Contorno.RECTO -> 0.35f
            Contorno.PILDORA -> 1.45f
        }
    }
}

private val LocalColores = staticCompositionLocalOf { Colores.de(true, 0) }
private val LocalLetras = staticCompositionLocalOf { Letras.de(Letra.REDONDA) }
private val LocalFormas = staticCompositionLocalOf { Formas(1f) }
private val LocalAjustes = staticCompositionLocalOf { Ajustes() }

object Orbita {
    val colores: Colores
        @Composable @ReadOnlyComposable get() = LocalColores.current
    val letras: Letras
        @Composable @ReadOnlyComposable get() = LocalLetras.current
    val formas: Formas
        @Composable @ReadOnlyComposable get() = LocalFormas.current
    val ajustes: Ajustes
        @Composable @ReadOnlyComposable get() = LocalAjustes.current
}

@Composable
fun esOscuro(tema: Tema): Boolean = when (tema) {
    Tema.OSCURO -> true
    Tema.CLARO -> false
    Tema.SISTEMA -> isSystemInDarkTheme()
}

@Composable
fun TemaOrbita(ajustes: Ajustes, contenido: @Composable () -> Unit) {
    val oscuro = esOscuro(ajustes.tema)
    val colores = remember(oscuro, ajustes.acento) { Colores.de(oscuro, ajustes.acento) }
    val letras = remember(ajustes.letra) { Letras.de(ajustes.letra) }
    val formas = remember(ajustes.contorno) { Formas(Formas.factor(ajustes.contorno)) }

    val actividad = LocalContext.current as? ComponentActivity
    DisposableEffect(actividad, oscuro) {
        val transparente = Color.Transparent.toArgb()
        val estilo = if (oscuro) SystemBarStyle.dark(transparente) else SystemBarStyle.light(transparente, transparente)
        actividad?.enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
        onDispose { }
    }

    val base = if (oscuro) darkColorScheme() else lightColorScheme()
    val esquema = base.copy(
        primary = colores.acento, onPrimary = colores.sobreAcento,
        primaryContainer = colores.acentoSuave, onPrimaryContainer = colores.tinta,
        secondary = colores.acento, onSecondary = colores.sobreAcento,
        secondaryContainer = colores.acentoSuave, onSecondaryContainer = colores.tinta,
        tertiaryContainer = colores.acentoSuave, onTertiaryContainer = colores.tinta,
        background = colores.fondo, onBackground = colores.tinta,
        surface = colores.fondo, onSurface = colores.tinta,
        surfaceVariant = colores.alta, onSurfaceVariant = colores.gris,
        surfaceContainerLowest = colores.fondo, surfaceContainerLow = colores.superficie,
        surfaceContainer = colores.superficie, surfaceContainerHigh = colores.superficie, surfaceContainerHighest = colores.alta,
        outline = colores.borde, outlineVariant = colores.linea, error = colores.peligro,
    )
    val b = Typography()
    val tipos = Typography(
        displayLarge = b.displayLarge.copy(fontFamily = letras.titulo),
        displayMedium = b.displayMedium.copy(fontFamily = letras.titulo),
        displaySmall = b.displaySmall.copy(fontFamily = letras.titulo),
        headlineLarge = b.headlineLarge.copy(fontFamily = letras.titulo),
        headlineMedium = b.headlineMedium.copy(fontFamily = letras.titulo),
        headlineSmall = b.headlineSmall.copy(fontFamily = letras.titulo),
        titleLarge = b.titleLarge.copy(fontFamily = letras.titulo),
        titleMedium = b.titleMedium.copy(fontFamily = letras.cuerpo),
        titleSmall = b.titleSmall.copy(fontFamily = letras.cuerpo),
        bodyLarge = b.bodyLarge.copy(fontFamily = letras.cuerpo),
        bodyMedium = b.bodyMedium.copy(fontFamily = letras.cuerpo),
        bodySmall = b.bodySmall.copy(fontFamily = letras.cuerpo),
        labelLarge = b.labelLarge.copy(fontFamily = letras.cuerpo),
        labelMedium = b.labelMedium.copy(fontFamily = letras.cuerpo),
        labelSmall = b.labelSmall.copy(fontFamily = letras.cuerpo),
    )
    CompositionLocalProvider(
        LocalColores provides colores,
        LocalLetras provides letras,
        LocalFormas provides formas,
        LocalAjustes provides ajustes,
    ) {
        MaterialTheme(colorScheme = esquema, typography = tipos, content = contenido)
    }
}
