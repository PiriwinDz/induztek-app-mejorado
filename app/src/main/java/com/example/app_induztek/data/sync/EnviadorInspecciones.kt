package com.example.app_induztek.data.sync

import com.example.app_induztek.ui.viewmodel.TIPO_EQUIPO_NUEVO
import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.example.app_induztek.data.local.AppDatabase
import com.example.app_induztek.data.local.entities.EstadoInspeccion
import com.example.app_induztek.data.local.entities.InspeccionEntity
import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import com.example.app_induztek.data.local.entities.ProtocoloEntity
import com.example.app_induztek.data.remote.ApiResult
import com.example.app_induztek.data.remote.RemoteDataSource
import com.example.app_induztek.data.remote.TokenStore
import com.example.app_induztek.data.remote.dto.EquipoCrearDto
import com.example.app_induztek.data.remote.dto.InstalacionCrearDto
import com.example.app_induztek.data.remote.toEntity
import com.example.app_induztek.data.repository.InduztekRepository
import com.example.app_induztek.data.repository.ResultadoSync
import com.example.app_induztek.di.SessionManager
import com.example.app_induztek.ui.util.ReglasMedicion
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface ResultadoEnvio {
    data object Listo : ResultadoEnvio
    data object Reintentar : ResultadoEnvio
}

class EnviadorInspecciones(
    private val db: AppDatabase,
    private val remote: RemoteDataSource,
    private val repository: InduztekRepository,
    private val tokenStore: TokenStore,
    private val session: SessionManager
) {

    private enum class Paso { SEGUIR, SALTAR, REINTENTAR }

    private val dao = db.inspeccionDao()
    private val mutex = Mutex()
    private val formatoFecha = DateTimeFormatter.ofPattern("dd MMM. yyyy, HH:mm", Locale.forLanguageTag("es-CL"))

    suspend fun enviarPendientes(): ResultadoEnvio = mutex.withLock {
        try {
            for (inspeccion in dao.porEnviar()) {
                if (enviar(inspeccion) == Paso.REINTENTAR) return@withLock ResultadoEnvio.Reintentar
            }
            ResultadoEnvio.Listo
        } finally {
            if (session.user.value == null) tokenStore.olvidarEnMemoria()
        }
    }

    private fun prepararSesion(idTecnico: Int): Boolean {
        val actual = session.user.value
        if (actual != null) return actual.id_usuario == idTecnico && tokenStore.token != null
        tokenStore.restaurar(idTecnico)
        return tokenStore.token != null
    }

    private suspend fun enviar(original: InspeccionEntity): Paso {
        if (!prepararSesion(original.id_tecnico)) return Paso.SALTAR
        var i = original

        if (i.subestacion_nueva && i.id_instalacion_servidor == null) {
            val dto = InstalacionCrearDto(
                idCliente = i.id_cliente,
                codigo = i.sub_codigo.trim().uppercase(),
                nombre = i.sub_nombre.trim(),
                ubicacion = i.sub_ubicacion.trim(),
                observacionesAcceso = i.sub_observaciones.trim().ifEmpty { null }
            )
            when (val r = remote.crearInstalacion(dto)) {
                is ApiResult.Success -> {
                    i = i.copy(id_instalacion_servidor = r.data.idInstalacion)
                    dao.actualizar(i)
                }
                is ApiResult.HttpError -> when {
                    r.code == 409 -> {
                        if (!repository.actualizarDatosTecnico(i.id_tecnico)) return Paso.REINTENTAR
                        val existente = db.instalacionDao().getInstalacionesByCliente(i.id_cliente).first()
                            .firstOrNull { it.codigo.equals(dto.codigo, ignoreCase = true) }
                            ?: return marcarError(i, 1, r.mensaje)
                        i = i.copy(id_instalacion_servidor = existente.id_instalacion)
                        dao.actualizar(i)
                    }
                    r.code == 401 -> return Paso.SALTAR
                    r.code == 403 -> return marcarError(i, 1, "Ya no tienes asignada esta empresa.")
                    r.code >= 500 -> return Paso.REINTENTAR
                    else -> return marcarError(i, 1, r.mensaje)
                }
                is ApiResult.NetworkError -> return Paso.REINTENTAR
            }
        }

        val idInstalacion = i.id_instalacion_servidor ?: return marcarError(i, 1, "Elige una subestación")
        if (!repository.actualizarDatosTecnico(i.id_tecnico)) return Paso.REINTENTAR

        var conErrores = false
        for (original in dao.listaEquipos(i.id_inspeccion)) {
            if (!original.es_nuevo || original.id_equipo_servidor != null) continue
            var equipo = original
            if (equipo.id_tipo_equipo == TIPO_EQUIPO_NUEVO) {
                when (val t = remote.crearTipoEquipo(equipo.tipo_nuevo.orEmpty())) {
                    is ApiResult.Success -> {
                        db.tipoEquipoDao().upsertTiposEquipo(listOf(t.data.toEntity()))
                        equipo = equipo.copy(id_tipo_equipo = t.data.id, tipo_nuevo = null)
                        dao.actualizarEquipo(equipo)
                    }
                    is ApiResult.HttpError -> when {
                        t.code == 401 -> return Paso.SALTAR
                        t.code >= 500 -> return Paso.REINTENTAR
                        else -> {
                            dao.actualizarEquipo(equipo.copy(error = t.mensaje))
                            conErrores = true
                            continue
                        }
                    }
                    is ApiResult.NetworkError -> return Paso.REINTENTAR
                }
            }
            when (val r = remote.crearEquipo(idInstalacion, solicitud(equipo))) {
                is ApiResult.Success -> {
                    dao.actualizarEquipo(equipo.copy(id_equipo_servidor = r.data.idEquipo, error = null))
                    db.equipoDao().upsertEquipos(listOf(r.data.toEntity()))
                }
                is ApiResult.HttpError -> when {
                    r.code == 409 -> {
                        val lista = remote.equiposInstalacion(idInstalacion)
                        if (lista !is ApiResult.Success) {
                            return if (lista is ApiResult.HttpError && lista.code == 401) Paso.SALTAR else Paso.REINTENTAR
                        }
                        val mismo = lista.data.firstOrNull {
                            it.tag.trim().equals(equipo.tag.trim(), ignoreCase = true) &&
                                it.numeroSerie.trim().equals(equipo.numero_serie.trim(), ignoreCase = true)
                        }
                        if (mismo != null) {
                            dao.actualizarEquipo(equipo.copy(id_equipo_servidor = mismo.idEquipo, error = null))
                            db.equipoDao().upsertEquipos(listOf(mismo.toEntity()))
                        } else {
                            dao.actualizarEquipo(equipo.copy(error = r.mensaje))
                            conErrores = true
                        }
                    }
                    r.code == 401 -> return Paso.SALTAR
                    r.code >= 500 -> return Paso.REINTENTAR
                    else -> {
                        dao.actualizarEquipo(equipo.copy(error = r.mensaje))
                        conErrores = true
                    }
                }
                is ApiResult.NetworkError -> return Paso.REINTENTAR
            }
        }
        if (conErrores) return marcarError(i, 2, "Revisa los equipos marcados")

        val idVisita = repository.getUltimaVisitaIdDeTecnico(idInstalacion, i.id_tecnico)
            ?: return marcarError(i, 1, "No hay orden de trabajo para esta subestación")

        try {
            crearProtocolos(i, idVisita)
        } catch (e: SQLiteConstraintException) {
            return marcarError(i, 2, "Uno de los equipos ya no está registrado. Revisa los equipos")
        }

        when (repository.sincronizarProtocolos(i.id_tecnico)) {
            ResultadoSync.SinConexion -> return Paso.REINTENTAR
            ResultadoSync.SesionExpirada -> return Paso.SALTAR
            is ResultadoSync.Error -> return Paso.REINTENTAR
            else -> Unit
        }

        val ids = dao.listaEquipos(i.id_inspeccion).mapNotNull { it.id_protocolo_local }
        if (ids.isNotEmpty() && db.protocoloDao().contarSinSincronizar(ids) == 0) {
            dao.borrar(i.id_inspeccion)
        }
        return Paso.SEGUIR
    }

    private suspend fun crearProtocolos(i: InspeccionEntity, idVisita: Int) {
        val base = System.currentTimeMillis()
        val fecha = i.fecha_finalizada ?: LocalDateTime.now().format(formatoFecha)
        val gps = if (i.latitud != null && i.longitud != null) " [GPS: ${i.latitud}, ${i.longitud}]" else ""
        db.withTransaction {
            dao.listaEquipos(i.id_inspeccion).forEachIndexed { indice, equipo ->
                if (equipo.id_protocolo_local != null) return@forEachIndexed
                val idEquipo = equipo.id_equipo_servidor ?: return@forEachIndexed
                val alerta = ReglasMedicion.enAlerta(equipo)
                val protocolo = ProtocoloEntity(
                    numero = "PT-${LocalDate.now().year}-${base + indice}",
                    id_visita = idVisita,
                    id_equipo = idEquipo,
                    id_usuario_registra = i.id_tecnico,
                    fecha_hora_prueba = fecha,
                    temperatura_c = ReglasMedicion.numero(equipo.t_aceite) ?: 25.0,
                    humedad_pct = ReglasMedicion.numero(equipo.h_rel) ?: 0.0,
                    descripcion_mantenimiento = "Mediciones eléctricas de control en terreno.",
                    observaciones = equipo.comentario.trim().ifEmpty { "Sin comentarios" } + gps,
                    estado = "REGISTRADO_TERRENO",
                    resultado = if (alerta) "OBSERVADO" else "APROBADO",
                    sincronizado = false,
                    fotoPath = equipo.foto_path ?: ""
                )
                val id = db.protocoloDao().guardarProtocoloConMediciones(protocolo, ReglasMedicion.mediciones(equipo))
                dao.actualizarEquipo(equipo.copy(id_protocolo_local = id.toInt()))
            }
        }
    }

    private fun solicitud(e: InspeccionEquipoEntity) = EquipoCrearDto(
        tag = e.tag.trim(),
        idTipoEquipo = e.id_tipo_equipo,
        marca = e.marca.trim(),
        modelo = e.modelo.trim(),
        numeroSerie = e.numero_serie.trim(),
        anioFabricacion = e.anio_fabricacion,
        potenciaKva = e.potencia_kva,
        tensionPrimariaKv = e.tension_primaria_kv,
        tensionSecundariaKv = e.tension_secundaria_kv,
        corrienteNominalA = e.corriente_nominal_a,
        observaciones = e.observaciones_equipo.trim().ifEmpty { null }
    )

    private suspend fun marcarError(i: InspeccionEntity, paso: Int, mensaje: String): Paso {
        dao.actualizar(i.copy(estado = EstadoInspeccion.CON_ERROR, error = mensaje, paso_error = paso))
        return Paso.SEGUIR
    }
}
