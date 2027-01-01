package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.Ajustes
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Fijo
import com.edwardgmx.orbita.datos.HoraFija
import com.edwardgmx.orbita.datos.Respaldo
import com.edwardgmx.orbita.datos.Seccion
import com.edwardgmx.orbita.dominio.Ejemplo
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RespaldoTest {
    private val hoy = LocalDate.now().toEpochDay()

    @Test
    fun `lo que se guarda regresa igual`() {
        val clase = Fijo(3, "Cálculo", "Salón 12", hasta = hoy + 90, saltados = "$hoy", aviso = true)
        val d = Ejemplo.datos(hoy).copy(fijos = listOf(clase), horasFijas = mapOf(3L to listOf(HoraFija(1, 3, 1, 420, 90), HoraFija(2, 3, 3, 420, 90))))
        val ajustes = Ajustes(bienvenida = false, acento = 2, secciones = Seccion.entries.reversed(), calendariosOcultos = setOf(4L), unidades = listOf("tazas"))
        val r = assertNotNull(Respaldo.leer(Respaldo.de(d, ajustes).texto()))
        assertEquals(d, Datos.de(r.habitos, r.horarios, r.registros, r.cambios, r.tareas, r.listas, r.fijos, r.horasFijas))
        assertEquals(ajustes, r.ajustes)
    }

    @Test
    fun `rechaza lo que no es un respaldo`() {
        assertNull(Respaldo.leer(""))
        assertNull(Respaldo.leer("{}"))
        assertNull(Respaldo.leer("""{"app":"otra","habitos":[]}"""))
        // Un registro de un hábito que no viene en el archivo rompería la base.
        assertNull(Respaldo.leer("""{"app":"orbita","habitos":[],"registros":[{"habitoId":9,"dia":1,"valor":1.0}]}"""))
        // Lo mismo con las horas de un horario fijo que no viene.
        assertNull(Respaldo.leer("""{"app":"orbita","habitos":[],"horasFijas":[{"fijoId":9,"dia":1,"inicio":420,"duracion":90}]}"""))
    }

    @Test
    fun `un respaldo de antes sigue sirviendo`() {
        val r = assertNotNull(Respaldo.leer("""{"app":"orbita","habitos":[{"id":1,"nombre":"Leer"}]}"""))
        assertEquals(emptyList(), r.fijos)
    }

    /** Deja un archivo con datos de muestra para la prueba en el emulador. */
    @Test
    fun `escribe el archivo de ejemplo`() {
        val todas = Ajustes(bienvenida = false, ocultas = emptySet())
        File("build").mkdirs()
        File("build/orbita-ejemplo.json").writeText(Respaldo.de(Ejemplo.datos(hoy), todas).texto())
        // Otro con hábitos de la mañana, la tarde y la noche, y clases todos los días.
        val clases = listOf(Triple("Cálculo", 420 to 90, 1), Triple("Física", 510 to 90, 4), Triple("Programación", 900 to 90, 0))
        val partes = Ejemplo.conPartes(Ejemplo.datos(hoy), hoy).copy(
            fijos = clases.mapIndexed { i, (n, _, color) -> Fijo(i + 1L, n, "Salón ${i + 4}", color = color, icono = listOf("calculadora", "cohete", "codigo")[i]) },
            horasFijas = clases.indices.associate { i -> i + 1L to (0..6).map { HoraFija(i * 7L + it + 1, i + 1L, it, clases[i].second.first, clases[i].second.second) } },
        )
        File("build/orbita-partes.json").writeText(Respaldo.de(partes, todas).texto())
    }
}
