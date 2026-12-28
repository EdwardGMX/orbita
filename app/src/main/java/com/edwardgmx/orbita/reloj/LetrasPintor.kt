package com.edwardgmx.orbita.reloj

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.edwardgmx.orbita.R
import com.edwardgmx.orbita.datos.Letra
import java.util.concurrent.ConcurrentHashMap

/** Tipografías para dibujar en el lienzo del reloj y de los widgets. */
class LetrasPintor(val titulo: Typeface, val cuerpo: Typeface, val fuerte: Typeface) {
    companion object {
        private val guardadas = ConcurrentHashMap<Letra, LetrasPintor>()

        fun de(ctx: Context, letra: Letra): LetrasPintor = guardadas.getOrPut(letra) {
            fun f(id: Int): Typeface = runCatching { ResourcesCompat.getFont(ctx.applicationContext, id) }.getOrNull() ?: Typeface.DEFAULT
            LetrasPintor(
                titulo = f(
                    when (letra) {
                        Letra.REDONDA -> R.font.outfit_medium
                        Letra.CLARA -> R.font.figtree_semibold
                        Letra.CLASICA -> R.font.lora_medium
                    },
                ),
                cuerpo = f(R.font.figtree_medium),
                fuerte = f(R.font.figtree_bold),
            )
        }
    }
}
