package com.example.app_induztek.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.app_induztek.data.local.entities.InstalacionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InstalacionDao {

    @Query("SELECT * FROM instalaciones WHERE id_usuario_cliente = :clienteId ORDER BY id_instalacion ASC")
    fun getInstalacionesByCliente(clienteId: Int): Flow<List<InstalacionEntity>>

    @Query("""
        SELECT DISTINCT i.* FROM instalaciones i
        INNER JOIN visitas v ON v.id_instalacion = i.id_instalacion
        WHERE v.id_tecnico = :tecnicoId
        ORDER BY i.id_instalacion ASC
    """)
    fun getInstalacionesByTecnico(tecnicoId: Int): Flow<List<InstalacionEntity>>

    @Query("""
        SELECT DISTINCT i.* FROM instalaciones i
        INNER JOIN visitas v ON v.id_instalacion = i.id_instalacion
        WHERE v.id_tecnico = :tecnicoId AND i.id_usuario_cliente = :clienteId
        ORDER BY i.codigo ASC
    """)
    fun getInstalacionesDeEmpresaParaTecnico(clienteId: Int, tecnicoId: Int): Flow<List<InstalacionEntity>>

    @Query("SELECT * FROM instalaciones WHERE id_instalacion = :id LIMIT 1")
    fun getInstalacionById(id: Int): Flow<InstalacionEntity?>

    @Query("SELECT id_instalacion FROM instalaciones WHERE id_usuario_cliente = :clienteId")
    suspend fun getIdsInstalacionesByCliente(clienteId: Int): List<Int>

    @Query("""
        SELECT DISTINCT v.id_instalacion FROM visitas v
        WHERE v.id_tecnico = :tecnicoId
        AND NOT EXISTS (
            SELECT 1 FROM visitas otra
            WHERE otra.id_instalacion = v.id_instalacion
            AND (otra.id_tecnico IS NULL OR otra.id_tecnico != :tecnicoId)
        )
    """)
    suspend fun getIdsInstalacionesExclusivasDeTecnico(tecnicoId: Int): List<Int>

    @Query("""
        DELETE FROM instalaciones
        WHERE id_instalacion IN (:ids)
        AND id_instalacion NOT IN (
            SELECT e.id_instalacion FROM equipos e
            INNER JOIN protocolos p ON p.id_equipo = e.id_equipo
            WHERE p.sincronizado = 0
        )
        AND id_instalacion NOT IN (
            SELECT v.id_instalacion FROM visitas v
            INNER JOIN protocolos p ON p.id_visita = v.id_visita
            WHERE p.sincronizado = 0
        )
    """)
    suspend fun borrarInstalacionesSinPendientes(ids: List<Int>)

    @Upsert
    suspend fun upsertInstalaciones(instalaciones: List<InstalacionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstalaciones(instalaciones: List<InstalacionEntity>): List<Long>
}
