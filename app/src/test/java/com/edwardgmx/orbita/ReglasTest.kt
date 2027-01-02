package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.CambioDia
import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Conversion
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.dominio.Fechas
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReglasTest {
    /** Lunes 28 de diciembre de 2026. */
    private val hoy = LocalDate.of(2026, 12, 28).toEpochDay()

    private val cursos = Habito(
        id = 1, nombre = "Estudiar cursos", tipo = TipoHabito.MEDIBLE, unidad = "h", meta = 2.0, paso = 0.5,
        modo = ModoHorario.EXACTA, creado = hoy - 27,
    )
    private val tresHorarios = listOf(
        Horario(1, 1, 600, 60), Horario(2, 1, 735, 30), Horario(3, 1, 1170, 30),
    )

    private fun datos(
        h: Habito,
        registros: List<Registro> = emptyList(),
        horarios: List<Horario> = emptyList(),
        cambios: List<CambioDia> = emptyList(),
    ) = Datos.de(listOf(h), horarios, registros, cambios, emptyList(), emptyList())

    private fun reg(dia: Long, valor: Double = 1.0, tramo: Int = -1, habito: Long = 1, meta: Double = 0.0, seg: Long = 0) =
        Registro(habitoId = habito, dia = dia, valor = valor, tramo = tramo, meta = meta, segundos = seg)

    @Test
    fun `los dias de la semana empiezan en lunes`() {
        val soloLunes = Habito(id = 1, nombre = "x", dias = 1)
        assertTrue(Reglas.toca(soloLunes, hoy))
        assertFalse(Reglas.toca(soloLunes, hoy + 1))
        assertTrue(Reglas.toca(Habito(id = 1, nombre = "x", dias = 64), hoy - 1))
    }

    @Test
    fun `varios horarios comparten la meta`() {
        val d = datos(cursos, listOf(reg(hoy, 1.0, 0), reg(hoy, 0.5, 1)), tresHorarios)
        val e = Reglas.evaluar(d, cursos, hoy)
        assertEquals(1.5, e.valor)
        assertEquals(2, e.hechos)
        assertEquals(1170, e.siguiente?.inicio)
        assertEquals(0.75f, e.progreso)
        assertFalse(e.cumplido)
    }

    @Test
    fun `con la regla de meta cuenta aunque se salte un horario`() {
        val d = datos(cursos, listOf(reg(hoy, 2.0)), tresHorarios)
        val e = Reglas.evaluar(d, cursos, hoy)
        assertTrue(e.cumplido)
        assertEquals(0, e.hechos)
    }

    @Test
    fun `con la regla de todos hacen falta todos`() {
        val h = cursos.copy(regla = ReglaDia.TODOS)
        val dos = datos(h, listOf(reg(hoy, 1.0, 0), reg(hoy, 1.0, 1)), tresHorarios)
        assertFalse(Reglas.evaluar(dos, h, hoy).cumplido)
        val omitido = datos(h, listOf(reg(hoy, 1.0, 0), reg(hoy, 1.0, 1)), tresHorarios, listOf(CambioDia(1, 1, hoy, 2, omitido = true)))
        assertTrue(Reglas.evaluar(omitido, h, hoy).cumplido)
    }

    @Test
    fun `al menos dos de tres`() {
        val h = cursos.copy(tipo = TipoHabito.SI_NO, regla = ReglaDia.AL_MENOS, reglaN = 2)
        assertFalse(Reglas.evaluar(datos(h, listOf(reg(hoy, tramo = 0)), tresHorarios), h, hoy).cumplido)
        assertTrue(Reglas.evaluar(datos(h, listOf(reg(hoy, tramo = 0), reg(hoy, tramo = 2)), tresHorarios), h, hoy).cumplido)
    }

    @Test
    fun `mover un horario solo cambia ese dia`() {
        val d = datos(cursos, horarios = tresHorarios, cambios = listOf(CambioDia(1, 1, hoy, 0, inicio = 1300)))
        assertEquals(listOf(735, 1170, 1300), Reglas.evaluar(d, cursos, hoy).tramos.map { it.inicio })
        assertEquals(listOf(600, 735, 1170), Reglas.evaluar(d, cursos, hoy + 1).tramos.map { it.inicio })
    }

    @Test
    fun `cada dos horas de ocho a ocho son siete veces`() {
        val agua = Habito(id = 1, nombre = "Agua", tipo = TipoHabito.MEDIBLE, unidad = "L", meta = 2.5, modo = ModoHorario.CADA)
        val base = Reglas.horariosBase(agua, emptyList())
        assertEquals(7, base.size)
        assertEquals(2.5 / 7, Reglas.porcion(agua, base, 3))
        val todos = datos(agua, base.indices.map { reg(hoy, Reglas.porcion(agua, base, it), it) })
        assertTrue(Reglas.evaluar(todos, agua, hoy).cumplido)
    }

    @Test
    fun `la porcion con tiempo usa la duracion`() {
        val base = Reglas.horariosBase(cursos, tresHorarios)
        assertEquals(1.0, Reglas.porcion(cursos, base, 0))
        assertEquals(0.5, Reglas.porcion(cursos, base, 1))
        assertEquals(30.0, Reglas.porcion(cursos.copy(unidad = "min", meta = 120.0), base, 1))
    }

    @Test
    fun `la racha no se rompe hoy ni en dias de descanso`() {
        val h = Habito(id = 1, nombre = "x", creado = hoy - 10, dias = 0b0011111)
        // Lunes a viernes de la semana pasada, sin marcar el fin de semana ni hoy.
        val d = datos(h, (hoy - 7..hoy - 3).map { reg(it) })
        val r = Reglas.racha(d, h, hoy)
        assertEquals(5, r.actual)
        assertEquals(6, Reglas.racha(datos(h, (hoy - 7..hoy - 3).map { reg(it) } + reg(hoy)), h, hoy).actual)
    }

    @Test
    fun `un dia perdido rompe la racha y se recuerda la mejor`() {
        val h = Habito(id = 1, nombre = "x", creado = hoy - 10)
        val d = datos(h, listOf(hoy - 8, hoy - 7, hoy - 6, hoy - 5, hoy - 2, hoy - 1).map { reg(it) })
        val r = Reglas.racha(d, h, hoy)
        assertEquals(2, r.actual)
        assertEquals(4, r.mejor)
    }

    @Test
    fun `omitir un dia no rompe la racha`() {
        val h = Habito(id = 1, nombre = "x", creado = hoy - 4)
        val d = datos(h, listOf(hoy - 4, hoy - 3, hoy - 1).map { reg(it) }, cambios = listOf(CambioDia(1, 1, hoy - 2, -1, omitido = true)))
        assertEquals(3, Reglas.racha(d, h, hoy).actual)
    }

    @Test
    fun `veces por semana cuenta semanas`() {
        val h = Habito(id = 1, nombre = "Ejercicio", frecuencia = Frecuencia.VECES_SEMANA, vecesSemana = 3, creado = hoy - 21)
        val dias = listOf(-21, -19, -17, -14, -13, -12, -7, -5, -3).map { reg(hoy + it) }
        val r = Reglas.racha(datos(h, dias), h, hoy)
        assertEquals(3, r.actual)
        assertTrue(r.enSemanas)
        assertEquals(2, Reglas.racha(datos(h, dias.drop(1)), h, hoy).actual)
    }

    @Test
    fun `cambiar los dias no altera el pasado`() {
        val antes = Habito(id = 1, nombre = "x", creado = hoy - 14, dias = 0b0011111)
        val despues = Reglas.conHistoria(antes, antes.copy(dias = 127), hoy)
        assertFalse(Reglas.toca(despues, hoy - 1))
        assertTrue(Reglas.toca(despues, hoy + 6))
        val registros = (hoy - 14..hoy - 1).filter { Reglas.toca(antes, it) }.map { reg(it) }
        assertEquals(10, Reglas.racha(datos(despues, registros), despues, hoy).actual)
    }

    @Test
    fun `cambiar la meta no altera dias ya cumplidos`() {
        val h = cursos.copy(modo = ModoHorario.LIBRE, meta = 4.0)
        val d = datos(h, listOf(reg(hoy - 1, 2.0, meta = 2.0)))
        assertTrue(Reglas.evaluar(d, h, hoy - 1).cumplido)
    }

    @Test
    fun `el cumplimiento no castiga el dia que aun no termina`() {
        val h = Habito(id = 1, nombre = "x", creado = hoy - 3)
        assertEquals(1f, Reglas.cumplimiento(datos(h, (hoy - 3..hoy - 1).map { reg(it) }), h, hoy - 27, hoy, hoy))
        assertEquals(2f / 3, Reglas.cumplimiento(datos(h, (hoy - 3..hoy - 2).map { reg(it) }), h, hoy - 27, hoy, hoy))
        assertNull(Reglas.cumplimiento(datos(h.copy(creado = hoy)), h.copy(creado = hoy), hoy - 27, hoy, hoy))
    }

    @Test
    fun `los de veces por semana dejan de pedirse al cumplir`() {
        val h = Habito(id = 1, nombre = "x", frecuencia = Frecuencia.VECES_SEMANA, vecesSemana = 2, creado = hoy - 7)
        val jueves = hoy + 3
        assertTrue(Reglas.cuentaHoy(datos(h, listOf(reg(hoy))), h, jueves))
        assertFalse(Reglas.cuentaHoy(datos(h, listOf(reg(hoy), reg(hoy + 1))), h, jueves))
    }

    @Test
    fun `el horario mas cercano para el cronometro`() {
        val e = Reglas.evaluar(datos(cursos, listOf(reg(hoy, 1.0, 0)), tresHorarios), cursos, hoy)
        assertEquals(1, Reglas.tramoCercano(e, 740))
        assertEquals(2, Reglas.tramoCercano(e, 1150))
        assertEquals(-1, Reglas.tramoCercano(e, 300))
    }

    @Test
    fun `el boton suma cuando ya no quedan horarios pero falta para la meta`() {
        val antes = Reglas.evaluar(datos(cursos, listOf(reg(hoy, 0.5, 0)), tresHorarios), cursos, hoy)
        assertFalse(antes.suma)
        assertFalse(antes.lleno)
        val sinPendientes = Reglas.evaluar(datos(cursos, listOf(reg(hoy, 0.2, 0), reg(hoy, 0.2, 1), reg(hoy, 0.2, 2)), tresHorarios), cursos, hoy)
        assertTrue(sinPendientes.suma)
        assertFalse(sinPendientes.porTramos)
        val completo = Reglas.evaluar(datos(cursos, listOf(reg(hoy, 1.0, 0), reg(hoy, 1.0, 1), reg(hoy, 1.0, 2)), tresHorarios), cursos, hoy)
        assertTrue(completo.lleno)
        assertFalse(completo.suma)
    }

    @Test
    fun `singular y plural de lo que falta`() {
        assertEquals("Falta 1 h", Unidades.conVerbo("Falta", 1.0, "h"))
        assertEquals("Falta 1 h 15 min", Unidades.conVerbo("Falta", 1.25, "h"))
        assertEquals("Faltan 45 min", Unidades.conVerbo("Falta", 45.0, "min"))
        assertEquals("Faltan 750 ml", Unidades.conVerbo("Falta", 0.75, "L"))
        assertEquals("Queda 1 min", Fechas.conVerbo("Queda", 1))
        assertEquals("Quedan 2 h", Fechas.conVerbo("Queda", 120))
    }

    @Test
    fun `un toque marca lo mas reciente que ya tocaba`() {
        val vacio = Reglas.evaluar(datos(cursos, emptyList(), tresHorarios), cursos, hoy)
        val horas = vacio.tramos.map { it.inicio }
        assertEquals(horas[0], Reglas.queMarcar(vacio, 0)?.inicio)
        assertEquals(horas[1], Reglas.queMarcar(vacio, horas[1] + 40)?.inicio)
        assertEquals(horas[2], Reglas.queMarcar(vacio, horas[2] - 20)?.inicio)
        assertEquals(horas[0], Reglas.queMarcar(vacio, null)?.inicio)
        assertEquals(horas[1], Reglas.proximo(vacio, 700)?.inicio)
        assertNull(Reglas.proximo(vacio, 1439))
    }

    @Test
    fun `partir un habito en varios horarios no rompe la racha`() {
        val entero = Habito(id = 1, nombre = "Ejercicio", creado = hoy - 9, modo = ModoHorario.EXACTA, regla = ReglaDia.TODOS)
        val pasados = (hoy - 9..hoy - 1).map { reg(it, meta = 1.0).copy(necesarios = Registro.POR_CANTIDAD) }
        val d = datos(entero, pasados, tresHorarios)
        assertEquals(9, Reglas.racha(d, entero, hoy).actual)
        assertFalse(Reglas.evaluar(d, entero, hoy).cumplido)
        // Un día que ya pedía tres horarios y solo tuvo dos sigue sin cumplirse aunque hoy pida menos.
        val dos = listOf(reg(hoy - 1, tramo = 0), reg(hoy - 1, tramo = 1)).map { it.copy(necesarios = 3) }
        assertFalse(Reglas.evaluar(datos(entero, dos, tresHorarios.take(2)), entero, hoy - 1).cumplido)
        assertEquals(2f / 3, Reglas.evaluar(datos(entero, dos, tresHorarios), entero, hoy - 1).progreso)
    }

    @Test
    fun `sin meta cualquier cantidad cuenta y ponerle una no cambia el pasado`() {
        val libre = Habito(id = 1, nombre = "Correr", tipo = TipoHabito.MEDIBLE, unidad = "km", meta = 0.0, creado = hoy - 3)
        val ayer = reg(hoy - 1, 0.5, meta = Reglas.metaDe(libre))
        val e = Reglas.evaluar(datos(libre, listOf(ayer)), libre, hoy - 1)
        assertTrue(e.cumplido)
        assertEquals(0.0, e.meta)
        // Sin meta se puede seguir sumando con cada toque.
        assertTrue(e.suma)
        val conMeta = libre.copy(meta = 5.0)
        assertTrue(Reglas.evaluar(datos(conMeta, listOf(ayer)), conMeta, hoy - 1).cumplido)
        assertFalse(Reglas.evaluar(datos(conMeta, listOf(reg(hoy, 0.5))), conMeta, hoy).cumplido)
    }

    // --- Cambiar la forma de medir ---

    private val ejercicio = Habito(id = 7, nombre = "Hacer ejercicio", creado = hoy - 10)
    private val enMinutos = ejercicio.copy(tipo = TipoHabito.MEDIBLE, unidad = "min", meta = 60.0, paso = 5.0)

    /** Una marca de sí o no, con o sin cronómetro. */
    private fun marca(id: Long, dia: Long, minutos: Int = 0) =
        Registro(id, 7, dia, 1.0, meta = 1.0, necesarios = Registro.POR_CANTIDAD, momento = 1, segundos = minutos * 60L, inicio = if (minutos > 0) 1 else 0)

    private fun minutos(d: Datos, h: Habito, dia: Long) = Estadisticas.segundosDe(d, h, dia) / 60

    @Test
    fun `de si o no a minutos se conserva el tiempo medido`() {
        val antes = datos(ejercicio, listOf(marca(1, hoy - 2, 30), marca(2, hoy - 2, 20), marca(3, hoy - 1, 67), marca(4, hoy, 72)))
        val cambian = Conversion.alEditar(ejercicio, enMinutos, antes.registros[7]!!.values.flatten(), hoy)
        assertEquals(4, cambian.size)
        // Lo de hoy pide la meta nueva, como lo anota el repositorio.
        val d = datos(enMinutos, cambian.map { if (it.dia == hoy) it.copy(meta = 60.0) else it })
        assertEquals(listOf(50L, 67L, 72L), (hoy - 2..hoy).map { minutos(d, enMinutos, it) })
        val dias = (hoy - 2..hoy).map { Reglas.evaluar(d, enMinutos, it) }
        assertTrue(dias.all { it.cumplido })
        assertEquals(listOf(0.0, 0.0, 60.0), dias.map { it.meta })
        assertEquals(3, Reglas.racha(d, enMinutos, hoy).actual)
    }

    @Test
    fun `lo que ya se habia cambiado mal se lee bien`() {
        // Así quedó guardado con la versión anterior: los minutos siguen ahí, pero el valor es 1.
        val d = datos(enMinutos, listOf(marca(1, hoy - 1, 30), marca(2, hoy - 1, 20), marca(3, hoy, 72).copy(meta = 60.0)))
        assertEquals(listOf(50L, 72L), (hoy - 1..hoy).map { minutos(d, enMinutos, it) })
        assertTrue(Reglas.evaluar(d, enMinutos, hoy - 1).cumplido)
        assertTrue(Reglas.evaluar(d, enMinutos, hoy).cumplido)
        assertEquals(72.0, Reglas.evaluar(d, enMinutos, hoy).valor)
    }

    @Test
    fun `una marca sin tiempo queda hecha sin inventar minutos`() {
        val cambian = Conversion.alEditar(ejercicio, enMinutos, listOf(marca(1, hoy - 1)), hoy)
        val d = datos(enMinutos, cambian)
        assertTrue(Reglas.evaluar(d, enMinutos, hoy - 1).cumplido)
        assertEquals(0L, minutos(d, enMinutos, hoy - 1))
        assertEquals("0 min", Unidades.avance(Math.round(Reglas.evaluar(d, enMinutos, hoy - 1).valor * 100) / 100.0, 0.0, "min"))
    }

    @Test
    fun `de minutos a horas y de regreso a si o no`() {
        val l = listOf(
            Registro(1, 7, hoy - 1, 90.0, meta = 60.0, necesarios = -1, segundos = 5400, inicio = 1),
            Registro(2, 7, hoy, 30.0, meta = 60.0, necesarios = -1),
        )
        val conversion = Conversion
        val enHoras = enMinutos.copy(unidad = "h", meta = 1.0)
        val horas = conversion.alEditar(enMinutos, enHoras, l, hoy)
        assertEquals(listOf(1.5, 0.5), horas.map { it.valor })
        assertEquals(listOf(1.0, 1.0), horas.map { it.meta })
        // Como sí o no se sigue viendo cuánto duró, y al volver a minutos queda igual.
        val si = conversion.alEditar(enHoras, ejercicio, horas, hoy)
        assertEquals(listOf(30L), si.map { it.segundos / 60 })
        val otraVez = conversion.alEditar(ejercicio, enMinutos, listOf(horas[0], si[0]), hoy)
        assertEquals(listOf(90.0, 30.0), otraVez.map { it.valor })
    }

    @Test
    fun `lo que ya estaba en minutos no cambia`() {
        val l = listOf(
            Registro(1, 7, hoy, 25.5, meta = 60.0, segundos = 1530, inicio = 1), Registro(2, 7, hoy, 1.0, meta = 1.0),
            Registro(3, 7, hoy, 1.0, meta = 1.0, segundos = 60, inicio = 1),
        )
        assertEquals(l, datos(enMinutos, l).registrosDe(7, hoy))
        assertTrue(Conversion.alEditar(enMinutos, enMinutos.copy(nombre = "Gimnasio"), l, hoy).isEmpty())
    }
}
