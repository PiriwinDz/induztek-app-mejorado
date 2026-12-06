package com.example.app_induztek.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object EstadoInspeccion { const val BORRADOR = "BORRADOR"; const val POR_ENVIAR = "POR_ENVIAR"; const val CON_ERROR = "CON_ERROR" }

@Entity(tableName = "empresa_asignada", indices = [Index("id_tecnico")])
data class EmpresaAsignadaEntity(@PrimaryKey val id_asignacion: Int, val id_cliente: Int, val id_tecnico: Int, val nombre: String, val fecha_visita: String?)

@Entity(tableName = "inspeccion", indices = [Index("id_tecnico")])
data class InspeccionEntity(
    @PrimaryKey(autoGenerate = true) val id_inspeccion: Int = 0,
    val id_tecnico: Int, val id_cliente: Int, val nombre_cliente: String,
    val estado: String = EstadoInspeccion.BORRADOR, val paso_actual: Int = 1,
    val subestacion_nueva: Boolean = false, val id_instalacion_servidor: Int? = null,
    val sub_codigo: String = "", val sub_nombre: String = "", val sub_ubicacion: String = "", val sub_observaciones: String = "",
    val latitud: Double? = null, val longitud: Double? = null, val precision_m: Float? = null,
    val fecha_finalizada: String? = null, val error: String? = null, val paso_error: Int? = null
)

@Entity(tableName = "inspeccion_equipo",
    foreignKeys = [ForeignKey(entity = InspeccionEntity::class, parentColumns = ["id_inspeccion"], childColumns = ["id_inspeccion"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("id_inspeccion")])
data class InspeccionEquipoEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0, val id_inspeccion: Int, val orden: Int,
    val es_nuevo: Boolean, val id_equipo_servidor: Int? = null,
    val id_tipo_equipo: Int, val tag: String, val marca: String, val modelo: String, val numero_serie: String,
    val anio_fabricacion: Int? = null, val potencia_kva: Double? = null, val tension_primaria_kv: Double? = null,
    val tension_secundaria_kv: Double? = null, val corriente_nominal_a: Double? = null, val observaciones_equipo: String = "",
    val v_prim: String = "", val v_sec: String = "", val i_nom: String = "", val r_aisl: String = "", val t_aceite: String = "", val h_rel: String = "",
    val comentario: String = "", val foto_path: String? = null, val id_protocolo_local: Int? = null, val error: String? = null,
    val tipo_nuevo: String? = null
)
