package com.example.app_induztek.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.app_induztek.data.local.entities.VisitaEntity

@Dao
interface VisitaDao {

    @Upsert
    suspend fun upsertVisitas(visitas: List<VisitaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisitas(visitas: List<VisitaEntity>): List<Long>

    @Query("SELECT id_visita FROM visitas WHERE id_instalacion = :instalacionId ORDER BY id_visita DESC LIMIT 1")
    suspend fun getUltimaVisitaId(instalacionId: Int): Int?

    @Query("SELECT id_visita FROM visitas WHERE id_instalacion = :instalacionId AND id_tecnico = :tecnicoId ORDER BY id_visita DESC LIMIT 1")
    suspend fun getUltimaVisitaIdDeTecnico(instalacionId: Int, tecnicoId: Int): Int?

    @Query("""
        SELECT v.id_visita FROM visitas v
        INNER JOIN instalaciones i ON i.id_instalacion = v.id_instalacion
        WHERE i.id_usuario_cliente = :clienteId
    """)
    suspend fun getIdsVisitasByCliente(clienteId: Int): List<Int>

    @Query("SELECT id_visita FROM visitas WHERE id_tecnico = :tecnicoId")
    suspend fun getIdsVisitasByTecnico(tecnicoId: Int): List<Int>

    @Query("""
        DELETE FROM visitas
        WHERE id_visita IN (:ids)
        AND id_visita NOT IN (SELECT id_visita FROM protocolos WHERE sincronizado = 0)
    """)
    suspend fun borrarVisitasSinPendientes(ids: List<Int>)
}
