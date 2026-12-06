package com.example.app_induztek.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.app_induztek.data.local.entities.EmpresaAsignadaEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class EmpresaAsignadaDao {

    @Query("SELECT * FROM empresa_asignada WHERE id_tecnico = :idTecnico ORDER BY nombre ASC")
    abstract fun deTecnico(idTecnico: Int): Flow<List<EmpresaAsignadaEntity>>

    @Query("DELETE FROM empresa_asignada WHERE id_tecnico = :idTecnico")
    abstract suspend fun borrarDeTecnico(idTecnico: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertar(empresas: List<EmpresaAsignadaEntity>)

    @Transaction
    open suspend fun reemplazarDeTecnico(idTecnico: Int, empresas: List<EmpresaAsignadaEntity>) {
        borrarDeTecnico(idTecnico)
        insertar(empresas)
    }
}
