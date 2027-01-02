package com.edwardgmx.orbita.datos

import com.edwardgmx.orbita.dominio.Conversion
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Fijos
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Unidades
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime

fun hoy(): Long = LocalDate.now().toEpochDay()
fun minutoActual(): Int = Fechas.minutoDe(LocalTime.now())

/** Único lugar que escribe en la base de datos. */
class Repositorio(private val dao: OrbitaDao, ambito: CoroutineScope) {
    /** Marcar lee y luego escribe. De uno en uno, dos toques seguidos no se pisan. */
    private val turno = Mutex()

    private val todo: Flow<Datos> = combine(
        combine(dao.habitos(), dao.horarios(), dao.registros()) { a, b, c -> Triple(a, b, c) },
        combine(dao.cambios(), dao.tareas(), dao.listas()) { a, b, c -> Triple(a, b, c) },
        combine(dao.fijos(), dao.horasFijas()) { a, b -> a to b },
    ) { (habitos, horarios, registros), (cambios, tareas, listas), (fijos, horasFijas) ->
        Datos.de(habitos, horarios, registros, cambios, tareas, listas, fijos, horasFijas)
    }

    /** null mientras se lee por primera vez. */
    val datos: StateFlow<Datos?> = todo.stateIn(ambito, SharingStarted.Eagerly, null)

    /** Lee directo de la base, para los widgets y avisos que corren sin la app abierta. */
    suspend fun foto(): Datos = todo.first()

    // --- Hábitos ---

    suspend fun guardarHabito(h: Habito, horarios: List<Horario>): Long {
        val hoy = hoy()
        val d = foto()
        val antes = d.habito(h.id)
        val listo = if (antes == null) h.copy(creado = if (h.creado == 0L) hoy else h.creado, orden = dao.siguienteOrden())
        else Reglas.conHistoria(antes, h, hoy)
        // Si cambió la forma de medirlo, lo ya registrado se pasa a la nueva.
        val cambian = if (antes == null) emptyList() else Conversion.alEditar(antes, listo, d.registros[h.id].orEmpty().values.flatten(), hoy)
        val id = dao.guardarHabito(listo, if (h.modo == ModoHorario.EXACTA) horarios else emptyList(), cambian)
        // Lo de hoy sigue las reglas nuevas. Los días anteriores conservan las suyas.
        if (antes != null) anotarPedido(listo.copy(id = id), hoy)
        return id
    }

    suspend fun archivar(id: Long, archivado: Boolean) = dao.archivar(id, archivado)
    suspend fun borrarHabito(id: Long) = dao.borrarHabito(id)
    suspend fun ordenar(ids: List<Long>) = ids.forEachIndexed { i, id -> dao.ordenar(id, i) }

    // --- Registros ---

    private suspend fun registro(h: Habito, dia: Long, valor: Double, tramo: Int) =
        Registro(habitoId = h.id, dia = dia, valor = valor, tramo = tramo, meta = Reglas.metaDe(h, Reglas.delDia(foto().horariosDe(h.id), dia)), necesarios = Registro.POR_CANTIDAD, momento = System.currentTimeMillis())

    /** Escribe en los registros de un día lo que el hábito pide ahora. */
    private suspend fun anotarPedido(h: Habito, dia: Long) {
        val d = foto()
        val horarios = Reglas.delDia(d.horariosDe(h.id), dia)
        dao.anotarPedido(h.id, dia, Reglas.metaDe(h, horarios), Reglas.necesarios(h, horarios, d.registrosDe(h.id, dia), d.cambiosDe(h.id, dia)))
    }

    /** Un día pasado que ya tenía registros conserva lo que pedía entonces. */
    private suspend fun agregar(h: Habito, r: Registro) {
        val previo = if (r.dia < hoy()) foto().registrosDe(h.id, r.dia).lastOrNull { it.necesarios != 0 } else null
        dao.agregar(if (previo == null) r else r.copy(meta = previo.meta, necesarios = previo.necesarios))
        if (previo == null) anotarPedido(h, r.dia)
    }

    suspend fun sumar(h: Habito, dia: Long, valor: Double, tramo: Int = Registro.SIN_TRAMO) {
        if (valor > 0) agregar(h, registro(h, dia, valor, tramo))
    }

    /**
     * El botón principal de la tarjeta: marca, suma o completa el siguiente horario. Si ya estaba listo, quita lo último.
     * Regresa false sin cambiar nada cuando quitarlo borraría tiempo registrado y no se confirmó.
     */
    suspend fun tocar(h: Habito, dia: Long, borrarTiempo: Boolean = false): Boolean = turno.withLock {
        val d = foto()
        val e = Reglas.evaluar(d, h, dia)
        val pendiente = if (e.varios) Reglas.queMarcar(e, if (dia == hoy()) minutoActual() else null) else null
        when {
            pendiente != null -> marcar(h, dia, pendiente.indice)
            e.lleno || e.varios && !e.medible -> {
                val ultimo = d.registrosDe(h.id, dia).maxByOrNull { it.id } ?: return@withLock true
                if (ultimo.segundos > 0 && !borrarTiempo) return@withLock false
                dao.borrarRegistro(ultimo.id)
            }
            h.tipo == TipoHabito.MEDIBLE -> sumar(h, dia, h.paso)
            else -> agregar(h, registro(h, dia, 1.0, Registro.SIN_TRAMO))
        }
        dao.borrarCambio(h.id, dia, Registro.SIN_TRAMO)
        true
    }

    /** Como [tocar], pero en los medibles suma de una vez lo que falta para la meta. Es la palomita del plan. */
    suspend fun completar(h: Habito, dia: Long): Boolean {
        val e = Reglas.evaluar(foto(), h, dia)
        if (e.cumplido || !e.medible || e.meta <= 0) return tocar(h, dia)
        sumar(h, dia, e.meta - e.valor)
        return true
    }

    /**
     * Marca o desmarca algo desde la agenda: su horario si tiene varios, un paso más si es libre, o completo si tiene una parte del día.
     * Regresa false si quitarlo borraría tiempo registrado.
     */
    suspend fun marcarEnAgenda(h: Habito, dia: Long, tramo: Int): Boolean {
        if (Reglas.evaluar(foto(), h, dia).varios) marcarTramo(h, dia, tramo)
        else return if (h.modo == ModoHorario.LIBRE) tocar(h, dia) else completar(h, dia)
        return true
    }

    /** Marca o desmarca un horario. */
    suspend fun marcarTramo(h: Habito, dia: Long, tramo: Int) = turno.withLock { marcar(h, dia, tramo) }

    private suspend fun marcar(h: Habito, dia: Long, tramo: Int) {
        val d = foto()
        val horarios = Reglas.delDia(d.horariosDe(h.id), dia)
        val base = Reglas.horariosBase(h, horarios)
        val meta = if (h.meta > 0) Reglas.metaDe(h, horarios) else 0.0
        if (d.registrosDe(h.id, dia).any { it.tramo == tramo }) dao.borrarTramo(h.id, dia, tramo)
        else agregar(h, registro(h, dia, Reglas.porcion(h, base, tramo, meta), tramo))
    }

    /** Pone el total de un día. Sirve para corregir días pasados. */
    suspend fun fijar(h: Habito, dia: Long, valor: Double) {
        dao.fijarDia(h.id, dia, if (valor > 0) registro(h, dia, valor, Registro.SIN_TRAMO) else null)
        dao.borrarCambio(h.id, dia, Registro.SIN_TRAMO)
    }

    /** Guarda los ratos y cantidades de un día tal como quedaron al corregirlos a mano. */
    suspend fun corregirDia(h: Habito, dia: Long, l: List<Registro>) = turno.withLock {
        val previo = if (dia < hoy()) foto().registrosDe(h.id, dia).lastOrNull { it.necesarios != 0 } else null
        val meta = previo?.meta ?: Reglas.metaDe(h, Reglas.delDia(foto().horariosDe(h.id), dia))
        dao.corregirDia(h.id, dia, l.map { it.copy(habitoId = h.id, dia = dia, meta = meta, necesarios = previo?.necesarios ?: Registro.POR_CANTIDAD) })
        if (previo == null) anotarPedido(h, dia)
        if (l.isNotEmpty()) dao.borrarCambio(h.id, dia, Registro.SIN_TRAMO)
    }

    suspend fun deshacer(h: Habito, dia: Long) {
        foto().registrosDe(h.id, dia).maxByOrNull { it.id }?.let { dao.borrarRegistro(it.id) }
    }

    /** Guarda una sesión de tiempo. Suma a la meta si el hábito se mide en tiempo, y marca los de sí o no. */
    suspend fun guardarTiempo(h: Habito, dia: Long, inicio: Long, segundos: Long, tramo: Int, pausas: String = "") {
        val porUnidad = Unidades.de(h.unidad).segundos
        val valor = when {
            h.tipo != TipoHabito.MEDIBLE -> 1.0
            porUnidad > 0 -> segundos.toDouble() / porUnidad
            else -> 0.0
        }
        // Si se mide en otra cosa, como km, el tiempo se guarda pero no completa ningún horario.
        val lugar = if (h.tipo == TipoHabito.MEDIBLE && porUnidad == 0) Registro.SIN_TRAMO else tramo
        agregar(h, registro(h, dia, valor, lugar).copy(segundos = segundos, inicio = inicio, pausas = pausas))
    }

    suspend fun borrarRegistro(id: Long) = dao.borrarRegistro(id)

    // --- Cambios de un solo día ---

    suspend fun mover(h: Habito, dia: Long, tramo: Int, inicio: Int) {
        dao.ponerCambio(CambioDia(habitoId = h.id, dia = dia, tramo = tramo, inicio = inicio))
        anotarPedido(h, dia)
    }

    suspend fun quitarCambio(h: Habito, dia: Long, tramo: Int) {
        dao.borrarCambio(h.id, dia, tramo)
        anotarPedido(h, dia)
    }

    suspend fun omitir(h: Habito, dia: Long, tramo: Int, omitido: Boolean) {
        val inicio = foto().cambiosDe(h.id, dia).firstOrNull { it.tramo == tramo }?.inicio
        dao.ponerCambio(CambioDia(habitoId = h.id, dia = dia, tramo = tramo, inicio = inicio, omitido = omitido))
        anotarPedido(h, dia)
    }

    // --- Horarios fijos ---

    suspend fun guardar(f: Fijo, horas: List<HoraFija>): Long = dao.guardarFijo(f, horas)

    suspend fun borrarFijo(id: Long) = dao.borrarFijo(id)

    /** Quita o regresa un horario fijo solo por un día, por ejemplo cuando no hay clase. */
    suspend fun saltar(id: Long, dia: Long, si: Boolean) {
        val f = foto().fijo(id) ?: return
        // Los días que ya pasaron hace mucho no hace falta recordarlos.
        val dias = Fijos.saltados(f).filter { it != dia && it >= hoy() - 60 } + if (si) listOf(dia) else emptyList()
        dao.poner(f.copy(saltados = dias.sorted().joinToString(",")))
    }

    // --- Tareas ---

    suspend fun guardar(t: Tarea): Long =
        dao.poner(if (t.id == 0L) t.copy(orden = dao.ordenAlInicio()) else t)

    suspend fun alternar(t: Tarea) = dao.poner(t.copy(hecha = !t.hecha, hechaEn = if (t.hecha) 0 else System.currentTimeMillis()))
    suspend fun borrar(t: Tarea) = dao.borrar(t)
    suspend fun limpiarHechas(lista: Long) = dao.limpiarHechas(lista)

    suspend fun guardar(l: ListaTareas): Long = dao.poner(l)

    suspend fun borrarLista(id: Long) {
        dao.borrarTareasDe(id)
        dao.borrarLista(id)
    }

    suspend fun reemplazarTodo(r: Respaldo) = dao.reemplazarTodo(
        r.habitos, r.horarios, r.registros, r.cambios, r.tareas,
        r.listas.ifEmpty { listOf(ListaTareas(1, "Mis tareas")) }, r.fijos, r.horasFijas,
    )
}
