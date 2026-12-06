package com.example.app_induztek.data.remote

import com.example.app_induztek.data.remote.dto.TipoEquipoCrearDto
import com.example.app_induztek.data.remote.dto.FechaVisitaDto
import com.example.app_induztek.data.remote.dto.TecnicoCrearDto
import com.example.app_induztek.data.remote.dto.UsuarioCreadoDto
import com.example.app_induztek.data.remote.dto.AsignacionCrearDto
import com.example.app_induztek.data.remote.dto.AsignacionDto
import com.example.app_induztek.data.remote.dto.ContactoTecnicoDto
import com.example.app_induztek.data.remote.dto.AuthResponseDto
import com.example.app_induztek.data.remote.dto.ClienteCrearDto
import com.example.app_induztek.data.remote.dto.EquipoCrearDto
import com.example.app_induztek.data.remote.dto.InstalacionCrearDto
import com.example.app_induztek.data.remote.dto.CambiarClaveRequestDto
import com.example.app_induztek.data.remote.dto.EquipoDto
import com.example.app_induztek.data.remote.dto.FotoRespuestaDto
import com.example.app_induztek.data.remote.dto.InstalacionDto
import com.example.app_induztek.data.remote.dto.LoginRequestDto
import com.example.app_induztek.data.remote.dto.PerfilUpdateDto
import com.example.app_induztek.data.remote.dto.ProtocoloDto
import com.example.app_induztek.data.remote.dto.ProtocoloSyncDto
import com.example.app_induztek.data.remote.dto.RechazoDto
import com.example.app_induztek.data.remote.dto.RechazoSolicitudDto
import com.example.app_induztek.data.remote.dto.RecuperarClaveRequestDto
import com.example.app_induztek.data.remote.dto.RestablecerClaveRequestDto
import com.example.app_induztek.data.remote.dto.SolicitudCuentaCrearDto
import com.example.app_induztek.data.remote.dto.SolicitudCuentaDto
import com.example.app_induztek.data.remote.dto.SyncResponseDto
import com.example.app_induztek.data.remote.dto.TipoEquipoDto
import com.example.app_induztek.data.remote.dto.UsuarioDto
import com.example.app_induztek.data.remote.dto.VisitaDto
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Response

class RemoteDataSource(private val api: ApiService) {

    suspend fun login(correo: String, password: String): ApiResult<AuthResponseDto> =
        safeCall { api.login(LoginRequestDto(correo, password)) }

    suspend fun recuperarClave(correo: String): ApiResult<Unit> =
        safeCall(respaldo = Unit) { api.recuperarClave(RecuperarClaveRequestDto(correo)) }

    suspend fun restablecerClave(correo: String, codigo: String, claveNueva: String): ApiResult<Unit> =
        safeCall(respaldo = Unit) { api.restablecerClave(RestablecerClaveRequestDto(correo, codigo, claveNueva)) }

    suspend fun actualizarPerfil(id: Int, dto: PerfilUpdateDto): ApiResult<UsuarioDto> =
        safeCall { api.actualizarPerfil(id, dto) }

    suspend fun cambiarClave(id: Int, claveActual: String, claveNueva: String): ApiResult<Unit> =
        safeCall(respaldo = Unit) { api.cambiarClave(id, CambiarClaveRequestDto(claveActual, claveNueva)) }

    suspend fun tiposEquipo(): ApiResult<List<TipoEquipoDto>> = safeCall { api.tiposEquipo() }

    suspend fun crearTipoEquipo(nombre: String): ApiResult<TipoEquipoDto> =
        safeCall { api.crearTipoEquipo(TipoEquipoCrearDto(nombre)) }

    suspend fun instalacionesCliente(id: Int): ApiResult<List<InstalacionDto>> =
        safeCall { api.instalacionesCliente(id) }

    suspend fun visitasCliente(id: Int): ApiResult<List<VisitaDto>> =
        safeCall { api.visitasCliente(id) }

    suspend fun protocolosCliente(id: Int): ApiResult<List<ProtocoloDto>> =
        safeCall { api.protocolosCliente(id) }

    suspend fun equiposInstalacion(id: Int): ApiResult<List<EquipoDto>> =
        safeCall { api.equiposInstalacion(id) }

    suspend fun instalacionesTecnico(id: Int): ApiResult<List<InstalacionDto>> =
        safeCall { api.instalacionesTecnico(id) }

    suspend fun equiposTecnico(id: Int): ApiResult<List<EquipoDto>> = safeCall { api.equiposTecnico(id) }

    suspend fun visitasTecnico(id: Int): ApiResult<List<VisitaDto>> = safeCall { api.visitasTecnico(id) }

    suspend fun protocolosTecnico(id: Int): ApiResult<List<ProtocoloDto>> =
        safeCall { api.protocolosTecnico(id) }

    suspend fun detalleProtocolo(id: Int): ApiResult<ProtocoloSyncDto> = safeCall { api.detalleProtocolo(id) }

    suspend fun sincronizarProtocolos(lista: List<ProtocoloSyncDto>): ApiResult<SyncResponseDto> =
        safeCall { api.sincronizarProtocolos(lista) }

    suspend fun usuariosPorRol(rol: String): ApiResult<List<UsuarioDto>> = safeCall { api.usuariosPorRol(rol) }

    suspend fun crearTecnico(request: TecnicoCrearDto): ApiResult<UsuarioCreadoDto> =
        safeCall { api.crearTecnico(request) }

    suspend fun crearCliente(request: ClienteCrearDto): ApiResult<UsuarioCreadoDto> =
        safeCall(mensajeConflicto = "El RUT o el correo ya existen.") { api.crearCliente(request) }

    suspend fun enviarSolicitudCuenta(request: SolicitudCuentaCrearDto): ApiResult<SolicitudCuentaDto> =
        safeCall(mensajeConflicto = "Ya existe una cuenta o una solicitud pendiente con ese RUT o correo.") {
            api.enviarSolicitudCuenta(request)
        }

    suspend fun solicitudesPendientes(): ApiResult<List<SolicitudCuentaDto>> =
        safeCall { api.solicitudesPendientes() }

    suspend fun rechazarSolicitud(id: Int, motivo: String): ApiResult<SolicitudCuentaDto> =
        safeCall { api.rechazarSolicitud(id, RechazoSolicitudDto(motivo)) }

    suspend fun asignaciones(): ApiResult<List<AsignacionDto>> = safeCall { api.asignaciones() }

    suspend fun crearAsignacion(request: AsignacionCrearDto): ApiResult<AsignacionDto> =
        safeCall { api.crearAsignacion(request) }

    suspend fun eliminarAsignacion(id: Int): ApiResult<Unit> = safeCall(respaldo = Unit) { api.eliminarAsignacion(id) }

    suspend fun empresasTecnico(id: Int): ApiResult<List<AsignacionDto>> = safeCall { api.empresasTecnico(id) }

    suspend fun cambiarFechaVisita(id: Int, fecha: String?): ApiResult<AsignacionDto> =
        safeCall { api.cambiarFechaVisita(id, FechaVisitaDto(fecha)) }

    suspend fun crearInstalacion(request: InstalacionCrearDto): ApiResult<InstalacionDto> =
        safeCall { api.crearInstalacion(request) }

    suspend fun crearEquipo(idInstalacion: Int, request: EquipoCrearDto): ApiResult<EquipoDto> =
        safeCall { api.crearEquipo(idInstalacion, request) }

    suspend fun tecnicosCliente(id: Int): ApiResult<List<AsignacionDto>> = safeCall { api.tecnicosCliente(id) }

    suspend fun contactoTecnico(id: Int): ApiResult<ContactoTecnicoDto> = safeCall { api.contactoTecnico(id) }

    suspend fun protocolosPendientes(): ApiResult<List<ProtocoloSyncDto>> = safeCall { api.protocolosPendientes() }

    suspend fun revisarProtocolo(id: Int, aprobar: Boolean, motivo: String?): ApiResult<ProtocoloDto> =
        safeCall {
            if (aprobar) api.aprobarProtocolo(id) else api.rechazarProtocolo(id, RechazoDto(motivo.orEmpty()))
        }

    suspend fun subirFoto(archivo: File): ApiResult<FotoRespuestaDto> = safeCall {
        val mediaType = when (archivo.extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            else -> "image/png"
        }
        val parte = MultipartBody.Part.createFormData(
            "archivo",
            archivo.name,
            archivo.asRequestBody(mediaType.toMediaType())
        )
        api.subirFoto(parte)
    }

    suspend fun descargarFoto(url: String): ByteArray? {
        val ruta = url.removePrefix("/api/")
        if (!ruta.startsWith("protocolos/fotos/")) return null
        return withContext(Dispatchers.IO) {
            try {
                when (val resultado = safeCall { api.descargarFoto(ruta) }) {
                    is ApiResult.Success -> resultado.data.use { it.bytes() }
                    else -> null
                }
            } catch (e: IOException) {
                null
            }
        }
    }

    private suspend fun <T : Any> safeCall(
        respaldo: T? = null,
        mensajeConflicto: String? = null,
        call: suspend () -> Response<T>
    ): ApiResult<T> {
        return try {
            val respuesta = call()
            if (respuesta.isSuccessful) {
                val cuerpo = respuesta.body()
                when {
                    cuerpo != null -> ApiResult.Success(cuerpo)
                    respaldo != null -> ApiResult.Success(respaldo)
                    else -> ApiResult.HttpError(respuesta.code(), "Respuesta vacía del servidor.")
                }
            } else {
                val delServidor = mensajeDelCuerpo(respuesta)
                ApiResult.HttpError(
                    respuesta.code(),
                    delServidor ?: mensajeGenerico(respuesta, mensajeConflicto),
                    mensajeDelServidor = delServidor != null
                )
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: HttpException) {
            ApiResult.HttpError(e.code(), e.message() ?: "Error HTTP ${e.code()}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    private fun mensajeDelCuerpo(respuesta: Response<*>): String? {
        val cuerpo = try {
            respuesta.errorBody()?.string()
        } catch (e: Exception) {
            null
        }
        if (cuerpo.isNullOrBlank()) return null
        val json = try {
            JSONObject(cuerpo)
        } catch (e: Exception) {
            null
        } ?: return null
        val errores = json.optJSONObject("errores")
        if (errores != null && errores.length() > 0) {
            return errores.keys().asSequence().map { errores.optString(it) }.joinToString("\n")
        }
        return json.optString("mensaje").takeIf { it.isNotBlank() }
    }

    private fun mensajeGenerico(respuesta: Response<*>, mensajeConflicto: String?): String {
        if (respuesta.code() == 409 && mensajeConflicto != null) return mensajeConflicto
        val mensaje = respuesta.message()
        return if (mensaje.isBlank()) "Error HTTP ${respuesta.code()}" else mensaje
    }
}
