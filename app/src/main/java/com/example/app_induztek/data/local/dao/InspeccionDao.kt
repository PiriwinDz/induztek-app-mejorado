package com.example.app_induztek.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.app_induztek.data.local.entities.EstadoInspeccion
import com.example.app_induztek.data.local.entities.InspeccionEntity
import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InspeccionDao {

    @Query("""
        SELECT * FROM inspeccion
        WHERE id_tecnico = :idTecnico AND estado = '${EstadoInspeccion.BORRADOR}'
        ORDER BY id_inspeccion DESC
        LIMIT 1
    """)
    fun borradorDe(idTecnico: Int): Flow<InspeccionEntity?>

    @Query("SELECT * FROM inspeccion WHERE id_inspeccion = :id")
    suspend fun obtener(id: Int): InspeccionEntity?

    @Query("SELECT * FROM inspeccion WHERE id_inspeccion = :id")
    fun observar(id: Int): Flow<InspeccionEntity?>

    @Query("SELECT * FROM inspeccion_equipo WHERE id_inspeccion = :idInspeccion ORDER BY orden ASC")
    fun equiposDe(idInspeccion: Int): Flow<List<InspeccionEquipoEntity>>

    @Query("SELECT * FROM inspeccion_equipo WHERE id_inspeccion = :idInspeccion ORDER BY orden ASC")
    suspend fun listaEquipos(idInspeccion: Int): List<InspeccionEquipoEntity>

    @Query("SELECT COUNT(*) FROM inspeccion WHERE id_tecnico = :idTecnico AND estado = :estado")
    fun contar(idTecnico: Int, estado: String): Flow<Int>

    @Query("""
        SELECT * FROM inspeccion
        WHERE id_tecnico = :idTecnico AND estado = '${EstadoInspeccion.CON_ERROR}'
        ORDER BY id_inspeccion DESC
    """)
    fun conError(idTecnico: Int): Flow<List<InspeccionEntity>>

    @Query("SELECT * FROM inspeccion WHERE estado = '${EstadoInspeccion.POR_ENVIAR}' ORDER BY id_inspeccion ASC")
    suspend fun porEnviar(): List<InspeccionEntity>

    @Insert
    suspend fun insertar(i: InspeccionEntity): Long

    @Update
    suspend fun actualizar(i: InspeccionEntity)

    @Insert
    suspend fun insertarEquipo(e: InspeccionEquipoEntity): Long

    @Update
    suspend fun actualizarEquipo(e: InspeccionEquipoEntity)

    @Query("DELETE FROM inspeccion_equipo WHERE id = :id")
    suspend fun borrarEquipo(id: Int)

    @Query("DELETE FROM inspeccion WHERE id_inspeccion = :id")
    suspend fun borrar(id: Int)
}
