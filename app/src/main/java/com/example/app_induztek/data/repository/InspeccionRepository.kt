package com.example.app_induztek.data.repository

import androidx.room.withTransaction
import com.example.app_induztek.data.local.AppDatabase
import com.example.app_induztek.data.local.entities.EmpresaAsignadaEntity
import com.example.app_induztek.data.local.entities.EquipoEntity
import com.example.app_induztek.data.local.entities.EstadoInspeccion
import com.example.app_induztek.data.local.entities.InspeccionEntity
import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import com.example.app_induztek.data.local.entities.InstalacionEntity
import com.example.app_induztek.data.local.entities.TipoEquipoEntity
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class InspeccionRepository(private val db: AppDatabase) {

    private val dao = db.inspeccionDao()
    private val formatoFecha = DateTimeFormatter.ofPattern(
        "dd MMM. yyyy, HH:mm",
        Locale.forLanguageTag("es-CL")
    )

    fun empresas(idTecnico: Int): Flow<List<EmpresaAsignadaEntity>> =
        db.empresaAsignadaDao().deTecnico(idTecnico)

    fun borrador(idTecnico: Int): Flow<InspeccionEntity?> =
        dao.borradorDe(idTecnico)

    fun contarPorEnviar(idTecnico: Int): Flow<Int> =
        dao.contar(idTecnico, EstadoInspeccion.POR_ENVIAR)

    fun conError(idTecnico: Int): Flow<List<InspeccionEntity>> =
        dao.conError(idTecnico)

    fun observar(id: Int): Flow<InspeccionEntity?> = dao.observar(id)

    fun equipos(id: Int): Flow<List<InspeccionEquipoEntity>> = dao.equiposDe(id)

    suspend fun obtener(id: Int): InspeccionEntity? = dao.obtener(id)

    suspend fun listaEquipos(id: Int): List<InspeccionEquipoEntity> = dao.listaEquipos(id)

    fun subestacionesDeEmpresa(idCliente: Int, idTecnico: Int): Flow<List<InstalacionEntity>> =
        db.instalacionDao().getInstalacionesDeEmpresaParaTecnico(idCliente, idTecnico)

    fun equiposDeSubestacion(idInstalacion: Int): Flow<List<EquipoEntity>> =
        db.equipoDao().getEquiposByInstalacion(idInstalacion)

    fun tiposEquipo(): Flow<List<TipoEquipoEntity>> =
        db.tipoEquipoDao().getTiposEquipo()

    fun subestacionesDelTecnico(idTecnico: Int): Flow<List<InstalacionEntity>> =
        db.instalacionDao().getInstalacionesByTecnico(idTecnico)

    suspend fun existeSerieEnEmpresa(idCliente: Int, serie: String): Boolean =
        db.equipoDao().existeSerieEnEmpresa(idCliente, serie.trim())

    suspend fun iniciar(idTecnico: Int, empresa: EmpresaAsignadaEntity): Int =
        dao.insertar(
            InspeccionEntity(
                id_tecnico = idTecnico,
                id_cliente = empresa.id_cliente,
                nombre_cliente = empresa.nombre,
                estado = EstadoInspeccion.BORRADOR,
                paso_actual = 1
            )
        ).toInt()

    suspend fun guardar(i: InspeccionEntity) {
        dao.actualizar(i)
    }

    suspend fun agregarEquipo(e: InspeccionEquipoEntity): Int =
        dao.insertarEquipo(e).toInt()

    suspend fun guardarEquipo(e: InspeccionEquipoEntity) {
        dao.actualizarEquipo(e)
    }

    suspend fun quitarEquipo(equipo: InspeccionEquipoEntity) {
        dao.borrarEquipo(equipo.id)
        borrarFoto(equipo.foto_path)
    }

    suspend fun descartar(id: Int) {
        val rutas = db.withTransaction {
            val fotos = dao.listaEquipos(id).mapNotNull { it.foto_path }
            dao.borrar(id)
            fotos
        }
        rutas.forEach { borrarFoto(it) }
    }

    suspend fun finalizar(id: Int) {
        db.withTransaction {
            val actual = dao.obtener(id) ?: return@withTransaction
            dao.actualizar(
                actual.copy(
                    estado = EstadoInspeccion.POR_ENVIAR,
                    paso_actual = 7,
                    fecha_finalizada = LocalDateTime.now().format(formatoFecha),
                    error = null,
                    paso_error = null
                )
            )
        }
    }

    suspend fun reintentar(id: Int) {
        db.withTransaction {
            val actual = dao.obtener(id) ?: return@withTransaction
            dao.listaEquipos(id).forEach { equipo ->
                if (equipo.error != null) dao.actualizarEquipo(equipo.copy(error = null))
            }
            dao.actualizar(
                actual.copy(estado = EstadoInspeccion.POR_ENVIAR, error = null, paso_error = null)
            )
        }
    }

    internal suspend fun guardarCambioSubestacion(
        inspeccion: InspeccionEntity,
        equiposAExcluir: List<InspeccionEquipoEntity>
    ) {
        db.withTransaction {
            dao.actualizar(inspeccion)
            equiposAExcluir.forEach { dao.borrarEquipo(it.id) }
        }
        equiposAExcluir.forEach { borrarFoto(it.foto_path) }
    }

    internal suspend fun borrarFoto(ruta: String?) {
        if (ruta.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching { File(ruta).delete() }
        }
    }

    internal fun observarEnvios(idTecnico: Int): Flow<Pair<Int, List<InspeccionEntity>>> =
        combine(contarPorEnviar(idTecnico), conError(idTecnico)) { _, _ ->
            db.withTransaction {
                contarPorEnviar(idTecnico).first() to conError(idTecnico).first()
            }
        }.distinctUntilChanged()
}
