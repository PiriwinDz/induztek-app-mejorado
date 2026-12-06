package com.example.app_induztek.data.repository

import com.example.app_induztek.data.local.entities.EmpresaAsignadaEntity
import java.time.LocalDate
import com.example.app_induztek.data.remote.dto.ContactoTecnicoDto
import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.example.app_induztek.data.local.AppDatabase
import com.example.app_induztek.data.local.entities.EquipoEntity
import com.example.app_induztek.data.local.entities.InstalacionEntity
import com.example.app_induztek.data.local.entities.MedicionEntity
import com.example.app_induztek.data.local.entities.ProtocoloEntity
import com.example.app_induztek.data.local.entities.TipoEquipoEntity
import com.example.app_induztek.data.local.entities.UsuarioEntity
import com.example.app_induztek.data.local.entities.VisitaEntity
import com.example.app_induztek.data.remote.ApiResult
import com.example.app_induztek.data.remote.RemoteDataSource
import com.example.app_induztek.data.remote.TokenStore
import com.example.app_induztek.data.remote.dto.AsignacionCrearDto
import com.example.app_induztek.data.remote.dto.AsignacionDto
import com.example.app_induztek.data.remote.dto.ClienteCrearDto
import com.example.app_induztek.data.remote.dto.SolicitudCuentaCrearDto
import com.example.app_induztek.data.remote.dto.SolicitudCuentaDto
import com.example.app_induztek.data.remote.dto.EquipoCrearDto
import com.example.app_induztek.data.remote.dto.EquipoDto
import com.example.app_induztek.data.remote.dto.InstalacionCrearDto
import com.example.app_induztek.data.remote.dto.InstalacionDto
import com.example.app_induztek.data.remote.dto.PerfilUpdateDto
import com.example.app_induztek.data.remote.dto.ProtocoloDto
import com.example.app_induztek.data.remote.dto.ProtocoloSyncDto
import com.example.app_induztek.data.remote.dto.TecnicoCrearDto
import com.example.app_induztek.data.remote.dto.TipoEquipoDto
import com.example.app_induztek.data.remote.dto.UsuarioCreadoDto
import com.example.app_induztek.data.remote.dto.UsuarioDto
import com.example.app_induztek.data.remote.toDto
import com.example.app_induztek.data.remote.toEntity
import com.example.app_induztek.security.PasswordHasher
import com.example.app_induztek.security.PasswordPolicy
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class InduztekRepository(
    private val database: AppDatabase,
    private val remote: RemoteDataSource,
    private val tokenStore: TokenStore
) {

    private val rolDao = database.rolDao()
    private val usuarioDao = database.usuarioDao()
    private val tipoEquipoDao = database.tipoEquipoDao()
    private val instalacionDao = database.instalacionDao()
    private val equipoDao = database.equipoDao()
    private val visitaDao = database.visitaDao()
    private val protocoloDao = database.protocoloDao()
    private val medicionDao = database.medicionDao()
    private val empresaAsignadaDao = database.empresaAsignadaDao()

    suspend fun autenticar(correo: String, password: String): ResultadoLogin {
        val correoNormalizado = correo.trim().lowercase()
        return when (val resultado = remote.login(correoNormalizado, password)) {
            is ApiResult.Success -> {
                val usuario = guardarUsuarioRemoto(resultado.data.usuario, password)
                tokenStore.guardar(usuario.id_usuario, resultado.data.token)
                descargarDatos(usuario.id_usuario, resultado.data.rol)
                ResultadoLogin.Exito(
                    usuario,
                    resultado.data.rol,
                    sinConexion = false,
                    debeCambiarClave = resultado.data.debeCambiarClave
                )
            }
            is ApiResult.HttpError -> when {
                resultado.code == 401 -> ResultadoLogin.CredencialesInvalidas
                resultado.code >= 500 -> autenticarSinConexion(correoNormalizado, password)
                else -> ResultadoLogin.Error(resultado.mensaje)
            }
            is ApiResult.NetworkError -> autenticarSinConexion(correoNormalizado, password)
        }
    }

    private suspend fun autenticarSinConexion(correo: String, password: String): ResultadoLogin {
        val usuario = usuarioDao.getUsuarioPorCorreo(correo)
        if (usuario == null || !usuario.activo) return ResultadoLogin.SinConexion
        val rol = usuarioDao.getRolCodigoByUsuario(usuario.id_usuario) ?: ROL_TECNICO
        if (rol == ROL_SUPERVISOR) return ResultadoLogin.SinConexion
        if (!PasswordHasher.verify(password, usuario.password_salt, usuario.password_hash)) {
            return ResultadoLogin.CredencialesInvalidas
        }
        tokenStore.restaurar(usuario.id_usuario)
        return ResultadoLogin.Exito(usuario, rol, sinConexion = true)
    }

    suspend fun solicitarRecuperacionClave(correo: String): ResultadoRecuperacion {
        return when (val resultado = remote.recuperarClave(correo.trim().lowercase())) {
            is ApiResult.Success<*> -> ResultadoRecuperacion.Enviado
            is ApiResult.HttpError -> when {
                resultado.code >= 500 -> ResultadoRecuperacion.ServicioNoDisponible
                else -> ResultadoRecuperacion.Error(resultado.mensaje)
            }
            is ApiResult.NetworkError -> ResultadoRecuperacion.ServicioNoDisponible
        }
    }

    suspend fun restablecerClave(correo: String, codigo: String, claveNueva: String): ResultadoRestablecer {
        val correoNormalizado = correo.trim().lowercase()
        return when (val resultado = remote.restablecerClave(correoNormalizado, codigo.trim(), claveNueva)) {
            is ApiResult.Success -> {
                usuarioDao.getUsuarioPorCorreo(correoNormalizado)?.let { actualizarClaveLocal(it, claveNueva) }
                ResultadoRestablecer.Exito
            }
            is ApiResult.HttpError ->
                if (resultado.code >= 500) ResultadoRestablecer.ServicioNoDisponible
                else ResultadoRestablecer.CodigoInvalido(resultado.mensaje)
            is ApiResult.NetworkError -> ResultadoRestablecer.ServicioNoDisponible
        }
    }

    suspend fun getUsuario(id: Int): UsuarioEntity? = usuarioDao.getUsuarioPorId(id)

    suspend fun actualizarPerfil(usuario: UsuarioEntity): ResultadoPerfil {
        val actual = usuarioDao.getUsuarioPorId(usuario.id_usuario)
            ?: return ResultadoPerfil.Error("Usuario no encontrado.")
        val solicitud = PerfilUpdateDto(
            nombre = usuario.nombre,
            correo = usuario.correo.trim().lowercase(),
            telefono = usuario.telefono.ifBlank { null },
            giro = usuario.giro,
            contactoNombre = usuario.contacto_nombre,
            contactoCargo = usuario.contacto_cargo
        )
        return when (val resultado = remote.actualizarPerfil(actual.id_usuario, solicitud)) {
            is ApiResult.Success -> ResultadoPerfil.Exito(guardarUsuarioRemoto(resultado.data, null, actual))
            is ApiResult.HttpError -> when {
                resultado.code == 409 -> ResultadoPerfil.CorreoDuplicado
                resultado.code == 401 -> ResultadoPerfil.Error(MENSAJE_SESION_EXPIRADA)
                resultado.code >= 500 -> ResultadoPerfil.Error(MENSAJE_SIN_CONEXION)
                else -> ResultadoPerfil.Error(resultado.mensaje)
            }
            is ApiResult.NetworkError -> ResultadoPerfil.Error(MENSAJE_SIN_CONEXION)
        }
    }

    suspend fun cambiarClave(idUsuario: Int, claveActual: String, claveNueva: String): ResultadoCambioClave {
        val usuario = usuarioDao.getUsuarioPorId(idUsuario)
            ?: return ResultadoCambioClave.Error("Usuario no encontrado.")
        if (claveActual == claveNueva) {
            return ResultadoCambioClave.MismaClave
        }
        if (!PasswordPolicy.evaluar(claveNueva).valida) {
            return ResultadoCambioClave.Error("La nueva contraseña no cumple los requisitos.")
        }
        return when (val resultado = remote.cambiarClave(idUsuario, claveActual, claveNueva)) {
            is ApiResult.Success -> {
                actualizarClaveLocal(usuario, claveNueva)
                ResultadoCambioClave.Exito
            }
            is ApiResult.HttpError -> when {
                resultado.code == 400 && resultado.mensaje.contains("actual") -> ResultadoCambioClave.ClaveActualIncorrecta
                resultado.code == 401 -> ResultadoCambioClave.Error(MENSAJE_SESION_EXPIRADA)
                resultado.code >= 500 -> ResultadoCambioClave.Error(MENSAJE_SIN_CONEXION)
                else -> ResultadoCambioClave.Error(resultado.mensaje)
            }
            is ApiResult.NetworkError -> ResultadoCambioClave.Error(MENSAJE_SIN_CONEXION)
        }
    }

    fun getInstalacionById(id: Int): Flow<InstalacionEntity?> = instalacionDao.getInstalacionById(id)

    fun getInstalacionesByTecnico(tecnicoId: Int): Flow<List<InstalacionEntity>> =
        instalacionDao.getInstalacionesByTecnico(tecnicoId)

    fun getEquiposByTecnico(tecnicoId: Int): Flow<List<EquipoEntity>> =
        equipoDao.getEquiposByTecnico(tecnicoId)

    fun getProtocolosByTecnico(tecnicoId: Int): Flow<List<ProtocoloEntity>> =
        protocoloDao.getProtocolosByTecnico(tecnicoId)

    fun getMedicionesByTecnico(tecnicoId: Int): Flow<List<MedicionEntity>> =
        medicionDao.getMedicionesByTecnico(tecnicoId)

    fun countPendientesByTecnico(tecnicoId: Int): Flow<Int> =
        protocoloDao.countPendientesByTecnico(tecnicoId)

    fun getInstalacionesByCliente(clienteId: Int): Flow<List<InstalacionEntity>> {
        return instalacionDao.getInstalacionesByCliente(clienteId)
    }

    fun getEquipoById(id: Int): Flow<EquipoEntity?> = equipoDao.getEquipoById(id)

    fun getEquiposByInstalacion(instalacionId: Int): Flow<List<EquipoEntity>> {
        return equipoDao.getEquiposByInstalacion(instalacionId)
    }

    fun getProtocolosCliente(clienteId: Int): Flow<List<ProtocoloEntity>> {
        return protocoloDao.getProtocolosByCliente(clienteId)
    }

    fun getMedicionesByProtocolo(protocoloId: Int): Flow<List<MedicionEntity>> {
        return medicionDao.getMedicionesByProtocolo(protocoloId)
    }

    suspend fun guardarMedicionEnTerreno(
        protocolo: ProtocoloEntity,
        mediciones: List<MedicionEntity>
    ): Long = protocoloDao.guardarProtocoloConMediciones(protocolo, mediciones)

    suspend fun sincronizarProtocolos(tecnicoId: Int): ResultadoSync {
        val pendientes = protocoloDao.getPendientesByTecnico(tecnicoId)
        if (pendientes.isEmpty()) return ResultadoSync.NadaPendiente
        if (tokenStore.token == null) return ResultadoSync.SesionExpirada
        val rechazados = mutableListOf<String>()
        val enviables = mutableListOf<ProtocoloEntity>()
        for (protocolo in pendientes) {
            val ruta = protocolo.fotoPath
            if (protocolo.foto_url != null || ruta.isNullOrBlank()) {
                enviables.add(protocolo)
                continue
            }
            val archivo = File(ruta)
            if (!withContext(Dispatchers.IO) { archivo.isFile }) {
                enviables.add(protocolo)
                continue
            }
            when (val resultado = remote.subirFoto(archivo)) {
                is ApiResult.Success -> {
                    val url = resultado.data.url
                    protocoloDao.actualizarFotoUrl(protocolo.id_protocolo, url)
                    enviables.add(protocolo.copy(foto_url = url))
                }
                is ApiResult.HttpError -> when {
                    resultado.code == 401 -> return ResultadoSync.SesionExpirada
                    resultado.code >= 500 -> return ResultadoSync.SinConexion
                    else -> rechazados.add("${protocolo.numero}: no se pudo subir la foto (${resultado.mensaje})")
                }
                is ApiResult.NetworkError -> return ResultadoSync.SinConexion
            }
        }
        if (enviables.isEmpty()) return ResultadoSync.Exito(0, rechazados)
        val lote = enviables.map { protocolo ->
            ProtocoloSyncDto(
                protocolo = protocolo.toDto(),
                mediciones = medicionDao.getMedicionesDeProtocolo(protocolo.id_protocolo).map { it.toDto() }
            )
        }
        return when (val resultado = remote.sincronizarProtocolos(lote)) {
            is ApiResult.Success -> {
                val aceptados = resultado.data.aceptados.orEmpty()
                if (aceptados.isNotEmpty()) protocoloDao.marcarSincronizados(aceptados)
                ResultadoSync.Exito(aceptados.size, rechazados + resultado.data.rechazados.orEmpty())
            }
            is ApiResult.HttpError -> when {
                resultado.code == 401 -> ResultadoSync.SesionExpirada
                resultado.code >= 500 -> ResultadoSync.SinConexion
                else -> ResultadoSync.Error(resultado.mensaje)
            }
            is ApiResult.NetworkError -> ResultadoSync.SinConexion
        }
    }

    suspend fun getUltimaVisitaIdDeTecnico(instalacionId: Int, tecnicoId: Int): Int? =
        visitaDao.getUltimaVisitaIdDeTecnico(instalacionId, tecnicoId)

    fun getTiposEquipo(): Flow<List<TipoEquipoEntity>> = tipoEquipoDao.getTiposEquipo()

    suspend fun usuariosPorRol(rol: String): ResultadoRemoto<List<UsuarioDto>> = remote.usuariosPorRol(rol).comoResultado()

    suspend fun crearTecnico(datos: TecnicoCrearDto): ResultadoRemoto<UsuarioCreadoDto> =
        remote.crearTecnico(datos).comoResultado()

    suspend fun crearCliente(datos: ClienteCrearDto): ResultadoRemoto<UsuarioCreadoDto> =
        remote.crearCliente(datos).comoResultado()

    suspend fun enviarSolicitudCuenta(datos: SolicitudCuentaCrearDto): ResultadoRemoto<SolicitudCuentaDto> =
        remote.enviarSolicitudCuenta(datos).comoResultado()

    suspend fun solicitudesPendientes(): ResultadoRemoto<List<SolicitudCuentaDto>> =
        remote.solicitudesPendientes().comoResultado()

    suspend fun rechazarSolicitud(id: Int, motivo: String): ResultadoRemoto<SolicitudCuentaDto> =
        remote.rechazarSolicitud(id, motivo).comoResultado()

    suspend fun asignaciones(): ResultadoRemoto<List<AsignacionDto>> = remote.asignaciones().comoResultado()

    suspend fun crearAsignacion(cliente: UsuarioDto, tecnico: UsuarioDto): ResultadoRemoto<AsignacionDto> =
        remote.crearAsignacion(
            AsignacionCrearDto(cliente.idUsuario, cliente.nombre, tecnico.idUsuario, tecnico.nombre)
        ).comoResultado()

    suspend fun eliminarAsignacion(id: Int): ResultadoRemoto<Unit> = remote.eliminarAsignacion(id).comoResultado()

    suspend fun cambiarFechaVisita(idAsignacion: Int, fecha: LocalDate?): ResultadoRemoto<AsignacionDto> =
        remote.cambiarFechaVisita(idAsignacion, fecha?.toString()).comoResultado()

    suspend fun empresasAsignadas(idTecnico: Int): ResultadoRemoto<List<AsignacionDto>> =
        remote.empresasTecnico(idTecnico).comoResultado()

    suspend fun instalacionesDeEmpresa(idCliente: Int): ResultadoRemoto<List<InstalacionDto>> =
        remote.instalacionesCliente(idCliente).comoResultado()

    suspend fun equiposDeInstalacion(idInstalacion: Int): ResultadoRemoto<List<EquipoDto>> =
        remote.equiposInstalacion(idInstalacion).comoResultado()

    suspend fun tiposEquipoRemotos(): ResultadoRemoto<List<TipoEquipoDto>> =
        remote.tiposEquipo().comoResultado()

    suspend fun crearInstalacion(solicitud: InstalacionCrearDto): ResultadoRemoto<InstalacionDto> =
        remote.crearInstalacion(solicitud).comoResultado()

    suspend fun crearEquipo(idInstalacion: Int, solicitud: EquipoCrearDto): ResultadoRemoto<EquipoDto> =
        remote.crearEquipo(idInstalacion, solicitud).comoResultado()

    suspend fun registrarInstalacion(idTecnico: Int, solicitud: InstalacionCrearDto): ResultadoRemoto<InstalacionDto> {
        val resultado = crearInstalacion(solicitud)
        if (resultado is ResultadoRemoto.Exito) actualizarDatosTecnico(idTecnico)
        return resultado
    }

    suspend fun registrarEquipo(idInstalacion: Int, solicitud: EquipoCrearDto): ResultadoRemoto<EquipoDto> {
        val resultado = crearEquipo(idInstalacion, solicitud)
        if (resultado is ResultadoRemoto.Exito) equipoDao.upsertEquipos(listOf(resultado.datos.toEntity()))
        return resultado
    }

    suspend fun tecnicosAsignados(idCliente: Int): ResultadoRemoto<List<ContactoTecnicoDto>> =
        when (val asignaciones = remote.tecnicosCliente(idCliente).comoResultado()) {
            is ResultadoRemoto.Exito -> ResultadoRemoto.Exito(
                asignaciones.datos.map { asignacion ->
                    remote.contactoTecnico(asignacion.idTecnico).datos()
                        ?: ContactoTecnicoDto(asignacion.idTecnico, asignacion.nombreTecnico, "", null)
                }
            )
            is ResultadoRemoto.Error -> asignaciones
        }

    suspend fun protocolosPendientes(): ResultadoRemoto<List<ProtocoloSyncDto>> =
        remote.protocolosPendientes().comoResultado()

    suspend fun revisarProtocolo(id: Int, aprobar: Boolean, motivo: String?): ResultadoRemoto<ProtocoloDto> =
        remote.revisarProtocolo(id, aprobar, motivo).comoResultado()

    suspend fun descargarFoto(url: String): ByteArray? = remote.descargarFoto(url)

    suspend fun actualizarDatosTecnico(idTecnico: Int): Boolean {
        if (tokenStore.token == null) return false
        return try {
            remote.tiposEquipo().datos()?.let { tipos -> tipoEquipoDao.upsertTiposEquipo(tipos.map { it.toEntity() }) }
            descargarDatosTecnico(idTecnico)
        } catch (e: SQLiteConstraintException) {
            false
        }
    }

    private fun <T> ApiResult<T>.comoResultado(): ResultadoRemoto<T> = when (this) {
        is ApiResult.Success -> ResultadoRemoto.Exito(data)
        is ApiResult.HttpError -> ResultadoRemoto.Error(
            when {
                code == 401 -> MENSAJE_SESION_EXPIRADA
                code >= 500 && !mensajeDelServidor -> MENSAJE_SIN_CONEXION
                else -> mensaje
            }
        )
        is ApiResult.NetworkError -> ResultadoRemoto.Error(MENSAJE_SIN_CONEXION)
    }

    private suspend fun descargarDatos(idUsuario: Int, rol: String) {
        try {
            remote.tiposEquipo().datos()?.let { tipos -> tipoEquipoDao.upsertTiposEquipo(tipos.map { it.toEntity() }) }
            when (rol) {
                ROL_CLIENTE -> descargarDatosCliente(idUsuario)
                ROL_TECNICO -> descargarDatosTecnico(idUsuario)
            }
        } catch (e: SQLiteConstraintException) {
            return
        }
    }

    private suspend fun descargarDatosCliente(idCliente: Int) {
        val instalaciones = remote.instalacionesCliente(idCliente).datos() ?: return
        val equiposPorInstalacion = instalaciones.mapNotNull { instalacion ->
            val id = instalacion.idInstalacion
            remote.equiposInstalacion(id).datos()?.let { id to it }
        }.toMap()
        val visitas = remote.visitasCliente(idCliente).datos()
        val equipos = equiposPorInstalacion.values.flatten()
        val idsVigentes = instalaciones.mapTo(mutableSetOf()) { it.idInstalacion }
        equipos.mapTo(idsVigentes) { it.idInstalacion }
        visitas?.mapTo(idsVigentes) { it.idInstalacion }

        database.withTransaction {
            val obsoletas = instalacionDao.getIdsInstalacionesByCliente(idCliente).filterNot { it in idsVigentes }
            instalacionDao.upsertInstalaciones(instalaciones.map { it.toEntity() })
            conciliarEquipos(equiposPorInstalacion.keys + obsoletas, equipos)
            if (visitas != null) {
                val visitasLocales = visitas.map { visita ->
                    val tecnicoLocal = visita.idTecnico?.takeIf { usuarioDao.getUsuarioPorId(it) != null }
                    visita.toEntity().copy(id_tecnico = tecnicoLocal)
                }
                conciliarVisitas(visitaDao.getIdsVisitasByCliente(idCliente), visitasLocales)
            }
            obsoletas.chunked(MAX_IDS_SQL).forEach { instalacionDao.borrarInstalacionesSinPendientes(it) }
        }
        remote.protocolosCliente(idCliente).datos()?.let { guardarProtocolosRemotos(it) }
    }

    private suspend fun descargarDatosTecnico(idTecnico: Int): Boolean {
        val instalaciones = remote.instalacionesTecnico(idTecnico).datos() ?: return false
        val equipos = remote.equiposTecnico(idTecnico).datos()
        val visitas = remote.visitasTecnico(idTecnico).datos()
        val idsInstalaciones = instalaciones.mapTo(mutableSetOf()) { it.idInstalacion }
        val idsVigentes = idsInstalaciones.toMutableSet()
        equipos?.mapTo(idsVigentes) { it.idInstalacion }
        visitas?.mapTo(idsVigentes) { it.idInstalacion }

        database.withTransaction {
            val obsoletas = instalacionDao.getIdsInstalacionesExclusivasDeTecnico(idTecnico)
                .filterNot { it in idsVigentes }
            asegurarClientesLocales(instalaciones.map { it.idUsuarioCliente }.distinct())
            instalacionDao.upsertInstalaciones(instalaciones.map { it.toEntity() })
            if (equipos != null) {
                conciliarEquipos(idsInstalaciones + obsoletas, equipos)
            }
            if (visitas != null) {
                conciliarVisitas(visitaDao.getIdsVisitasByTecnico(idTecnico), visitas.map { it.toEntity() })
            }
            obsoletas.chunked(MAX_IDS_SQL).forEach { instalacionDao.borrarInstalacionesSinPendientes(it) }
        }
        remote.empresasTecnico(idTecnico).datos()?.let { empresas ->
            empresaAsignadaDao.reemplazarDeTecnico(idTecnico, empresas.map {
                EmpresaAsignadaEntity(it.idAsignacion, it.idCliente, it.idTecnico, it.nombreCliente, it.fechaVisita)
            })
        }
        remote.protocolosTecnico(idTecnico).datos()?.let { protocolos ->
            guardarProtocolosRemotos(protocolos)
            protocoloDao.borrarSincronizadosAusentes(idTecnico, protocolos.map { it.numero })
        }
        return true
    }

    private suspend fun conciliarEquipos(idsInstalacion: Collection<Int>, equipos: List<EquipoDto>) {
        val idsVigentes = equipos.mapTo(mutableSetOf()) { it.idEquipo }
        idsInstalacion.chunked(MAX_IDS_SQL).forEach { lote ->
            equipoDao.getIdsEquiposByInstalaciones(lote)
                .filterNot { it in idsVigentes }
                .chunked(MAX_IDS_SQL)
                .forEach { equipoDao.borrarEquiposSinPendientes(it) }
        }
        equipoDao.upsertEquipos(equipos.map { it.toEntity() })
    }

    private suspend fun conciliarVisitas(idsLocales: List<Int>, visitas: List<VisitaEntity>) {
        val idsVigentes = visitas.mapTo(mutableSetOf()) { it.id_visita }
        idsLocales.filterNot { it in idsVigentes }
            .chunked(MAX_IDS_SQL)
            .forEach { visitaDao.borrarVisitasSinPendientes(it) }
        visitaDao.upsertVisitas(visitas)
    }

    private suspend fun guardarProtocolosRemotos(protocolos: List<ProtocoloDto>) {
        protocolos.forEach { protocolo ->
            val local = protocoloDao.getPorNumero(protocolo.numero)
            if (local != null) {
                val actualizado = local.copy(
                    sincronizado = true,
                    estado = protocolo.estado ?: local.estado,
                    foto_url = protocolo.fotoUrl,
                    motivo_rechazo = protocolo.motivoRechazo
                )
                if (actualizado != local) protocoloDao.updateProtocolo(actualizado)
                return@forEach
            }
            val detalle = remote.detalleProtocolo(protocolo.idProtocolo).datos() ?: return@forEach
            try {
                protocoloDao.guardarProtocoloConMediciones(
                    protocolo.toEntity(idLocal = 0),
                    detalle.mediciones.orEmpty().map { it.toEntity(idProtocoloLocal = 0) }
                )
            } catch (e: SQLiteConstraintException) {
                return@forEach
            }
        }
    }

    private suspend fun asegurarClientesLocales(idsCliente: List<Int>) {
        val rolCliente = rolDao.getRolIdPorCodigo(ROL_CLIENTE) ?: return
        idsCliente.filter { usuarioDao.getUsuarioPorId(it) == null }.forEach { id ->
            usuarioDao.upsertUsuario(
                UsuarioEntity(
                    id_usuario = id,
                    id_rol = rolCliente,
                    rut = "SIN-RUT-$id",
                    nombre = "Cliente $id",
                    correo = "cliente$id@sin-datos.local",
                    activo = false
                )
            )
        }
    }

    private suspend fun guardarUsuarioRemoto(
        dto: UsuarioDto,
        password: String?,
        anterior: UsuarioEntity? = null
    ): UsuarioEntity {
        val salt = if (password != null) PasswordHasher.newSalt() else anterior?.password_salt.orEmpty()
        val hash = if (password != null) PasswordHasher.hash(password, salt) else anterior?.password_hash.orEmpty()
        val usuario = dto.toEntity(hash, salt)
        try {
            usuarioDao.borrarOtrosConCorreo(usuario.correo, usuario.id_usuario)
        } catch (e: SQLiteConstraintException) {
            return usuario
        }
        usuarioDao.upsertUsuario(usuario)
        return usuario
    }

    private suspend fun actualizarClaveLocal(usuario: UsuarioEntity, claveNueva: String) {
        val salt = PasswordHasher.newSalt()
        usuarioDao.updateUsuario(usuario.copy(password_hash = PasswordHasher.hash(claveNueva, salt), password_salt = salt))
    }

    private fun <T> ApiResult<T>.datos(): T? = (this as? ApiResult.Success)?.data

    companion object {
        private const val MAX_IDS_SQL = 900
        const val ROL_CLIENTE = "CLIENTE"
        const val ROL_TECNICO = "TECNICO"
        const val ROL_SUPERVISOR = "SUPERVISOR"
        const val MENSAJE_SIN_CONEXION = "No hay conexión con el servidor. Revisa tu internet e inténtalo de nuevo."
        const val MENSAJE_SESION_EXPIRADA = "Tu sesión expiró. Cierra sesión y vuelve a entrar con internet."
    }
}
