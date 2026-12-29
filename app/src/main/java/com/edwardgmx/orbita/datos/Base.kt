package com.edwardgmx.orbita.datos

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface OrbitaDao {
    @Query("SELECT * FROM habitos")
    fun habitos(): Flow<List<Habito>>

    @Query("SELECT * FROM horarios")
    fun horarios(): Flow<List<Horario>>

    @Query("SELECT * FROM registros")
    fun registros(): Flow<List<Registro>>

    @Query("SELECT * FROM cambios")
    fun cambios(): Flow<List<CambioDia>>

    @Query("SELECT * FROM tareas")
    fun tareas(): Flow<List<Tarea>>

    @Query("SELECT * FROM listas")
    fun listas(): Flow<List<ListaTareas>>

    @Upsert
    suspend fun poner(h: Habito): Long

    @Insert
    suspend fun agregarHorarios(l: List<Horario>)

    @Query("DELETE FROM horarios WHERE habitoId = :habito")
    suspend fun borrarHorarios(habito: Long)

    @Transaction
    suspend fun guardarHabito(h: Habito, horarios: List<Horario>): Long {
        val nuevo = poner(h)
        val id = if (h.id == 0L) nuevo else h.id
        borrarHorarios(id)
        agregarHorarios(horarios.map { it.copy(id = 0, habitoId = id) })
        return id
    }

    @Query("UPDATE habitos SET orden = :orden WHERE id = :id")
    suspend fun ordenar(id: Long, orden: Int)

    @Query("UPDATE habitos SET archivado = :archivado WHERE id = :id")
    suspend fun archivar(id: Long, archivado: Boolean)

    @Query("DELETE FROM habitos WHERE id = :id")
    suspend fun borrarHabito(id: Long)

    @Query("SELECT COALESCE(MAX(orden), -1) + 1 FROM habitos")
    suspend fun siguienteOrden(): Int

    @Insert
    suspend fun agregar(r: Registro): Long

    @Query("DELETE FROM registros WHERE id = :id")
    suspend fun borrarRegistro(id: Long)

    @Query("DELETE FROM registros WHERE habitoId = :habito AND dia = :dia")
    suspend fun borrarRegistros(habito: Long, dia: Long)

    @Query("DELETE FROM registros WHERE habitoId = :habito AND dia = :dia AND tramo = :tramo")
    suspend fun borrarTramo(habito: Long, dia: Long, tramo: Int)

    @Query("UPDATE registros SET meta = :meta, necesarios = :necesarios WHERE habitoId = :habito AND dia = :dia")
    suspend fun anotarPedido(habito: Long, dia: Long, meta: Double, necesarios: Int)

    @Query("DELETE FROM cambios WHERE habitoId = :habito AND dia = :dia AND tramo = :tramo")
    suspend fun borrarCambio(habito: Long, dia: Long, tramo: Int)

    @Insert
    suspend fun agregar(c: CambioDia)

    @Transaction
    suspend fun ponerCambio(c: CambioDia) {
        borrarCambio(c.habitoId, c.dia, c.tramo)
        if (c.omitido || c.inicio != null) agregar(c.copy(id = 0))
    }

    @Transaction
    suspend fun fijarDia(habito: Long, dia: Long, r: Registro?) {
        borrarRegistros(habito, dia)
        if (r != null) agregar(r)
    }

    /** Cambia de una vez todo lo registrado en un día. */
    @Transaction
    suspend fun corregirDia(habito: Long, dia: Long, l: List<Registro>) {
        borrarRegistros(habito, dia)
        ponerRegistros(l)
    }

    @Upsert
    suspend fun poner(t: Tarea): Long

    @Delete
    suspend fun borrar(t: Tarea)

    @Query("DELETE FROM tareas WHERE hecha = 1 AND listaId = :lista")
    suspend fun limpiarHechas(lista: Long)

    @Query("SELECT COALESCE(MIN(orden), 1) - 1 FROM tareas")
    suspend fun ordenAlInicio(): Int

    @Upsert
    suspend fun poner(l: ListaTareas): Long

    @Query("DELETE FROM listas WHERE id = :id")
    suspend fun borrarLista(id: Long)

    @Query("DELETE FROM tareas WHERE listaId = :id")
    suspend fun borrarTareasDe(id: Long)

    @Insert
    suspend fun ponerHabitos(l: List<Habito>)

    @Insert
    suspend fun ponerRegistros(l: List<Registro>)

    @Insert
    suspend fun ponerCambios(l: List<CambioDia>)

    @Insert
    suspend fun ponerTareas(l: List<Tarea>)

    @Insert
    suspend fun ponerListas(l: List<ListaTareas>)

    @Query("DELETE FROM habitos")
    suspend fun vaciarHabitos()

    @Query("DELETE FROM tareas")
    suspend fun vaciarTareas()

    @Query("DELETE FROM listas")
    suspend fun vaciarListas()

    /** Reemplaza todo por el contenido de un respaldo. Si algo falla, no cambia nada. */
    @Transaction
    suspend fun reemplazarTodo(
        habitos: List<Habito>,
        horarios: List<Horario>,
        registros: List<Registro>,
        cambios: List<CambioDia>,
        tareas: List<Tarea>,
        listas: List<ListaTareas>,
    ) {
        vaciarHabitos()
        vaciarTareas()
        vaciarListas()
        ponerHabitos(habitos)
        agregarHorarios(horarios)
        ponerRegistros(registros)
        ponerCambios(cambios)
        ponerListas(listas)
        ponerTareas(tareas)
    }
}

@Database(
    entities = [Habito::class, Horario::class, Registro::class, CambioDia::class, Tarea::class, ListaTareas::class],
    version = 2,
    exportSchema = true,
)
abstract class Base : RoomDatabase() {
    abstract fun dao(): OrbitaDao

    companion object {
        /** Los horarios que ya existían siguen valiendo para todos los días. */
        private val HORARIOS_POR_DIA = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE horarios ADD COLUMN dia INTEGER NOT NULL DEFAULT -1")
        }

        fun abrir(ctx: Context): Base = Room.databaseBuilder(ctx, Base::class.java, "orbita.db")
            .addMigrations(HORARIOS_POR_DIA)
            .addCallback(object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("INSERT INTO listas (nombre, orden) VALUES ('Mis tareas', 0)")
                }
            })
            .build()
    }
}
