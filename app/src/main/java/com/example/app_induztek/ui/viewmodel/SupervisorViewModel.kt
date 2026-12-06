package com.example.app_induztek.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app_induztek.data.remote.dto.ProtocoloSyncDto
import com.example.app_induztek.data.remote.dto.TecnicoCrearDto
import com.example.app_induztek.data.remote.dto.UsuarioDto
import com.example.app_induztek.data.repository.InduztekRepository
import com.example.app_induztek.data.repository.ResultadoRemoto
import com.example.app_induztek.di.SessionManager
import com.example.app_induztek.di.UserMessages
import com.example.app_induztek.security.ContactoValidator
import com.example.app_induztek.security.RutValidator
import com.example.app_induztek.ui.util.FiltrosEntrada
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SupervisorUiState(
    val clientes: List<UsuarioDto> = emptyList(),
    val tecnicos: List<UsuarioDto> = emptyList(),
    val pendientes: List<ProtocoloSyncDto> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null
)

enum class CampoTecnico { RUT, NOMBRE, APELLIDO, TELEFONO, CORREO }

data class CrearTecnicoUiState(
    val rut: String = "",
    val nombre: String = "",
    val apellido: String = "",
    val telefono: String = "",
    val correo: String = "",
    val errores: Map<CampoTecnico, String> = emptyMap(),
    val intentoEnviar: Boolean = false,
    val guardando: Boolean = false,
    val error: String? = null,
    val creadoNombre: String? = null,
    val correoEnviado: Boolean = false,
    val claveTemporal: String? = null,
    val correoDestino: String? = null
)

class SupervisorViewModel(
    private val repository: InduztekRepository,
    private val session: SessionManager,
    private val messages: UserMessages
) : ViewModel() {

    private val _uiState = MutableStateFlow(SupervisorUiState())
    val uiState: StateFlow<SupervisorUiState> = _uiState.asStateFlow()

    private val _crearTecnico = MutableStateFlow(CrearTecnicoUiState())
    val crearTecnicoState: StateFlow<CrearTecnicoUiState> = _crearTecnico.asStateFlow()

    private val operaciones = Mutex()
    private val revisionesEnCurso = mutableSetOf<Int>()

    val nombreSupervisor: String get() = session.user.value?.nombre.orEmpty()

    fun onCampoTecnicoChange(campo: CampoTecnico, valor: String) {
        val estado = _crearTecnico.value
        if (estado.guardando || estado.creadoNombre != null) return

        val nuevo = when (campo) {
            CampoTecnico.RUT -> estado.copy(rut = FiltrosEntrada.rut(valor))
            CampoTecnico.NOMBRE -> estado.copy(nombre = FiltrosEntrada.palabra(valor, 30))
            CampoTecnico.APELLIDO -> estado.copy(apellido = FiltrosEntrada.palabra(valor, 30))
            CampoTecnico.TELEFONO -> estado.copy(telefono = FiltrosEntrada.telefono(valor))
            CampoTecnico.CORREO -> estado.copy(correo = FiltrosEntrada.correo(valor))
        }.copy(error = null)
        _crearTecnico.value = if (nuevo.intentoEnviar) nuevo.copy(errores = validarTecnico(nuevo)) else nuevo
    }

    fun crearTecnico() {
        val actual = _crearTecnico.value
        if (actual.guardando || actual.creadoNombre != null) return
        val errores = validarTecnico(actual)
        val estado = actual.copy(errores = errores, intentoEnviar = true, error = null)
        if (errores.isNotEmpty()) {
            _crearTecnico.value = estado
            return
        }

        val correo = estado.correo.trim().lowercase()
        val solicitud = TecnicoCrearDto(
            rut = RutValidator.formatear(estado.rut),
            nombre = estado.nombre.trim(),
            apellido = estado.apellido.trim(),
            telefono = estado.telefono.trim(),
            correo = correo
        )
        _crearTecnico.value = estado.copy(guardando = true)
        viewModelScope.launch {
            operaciones.withLock {
                when (val resultado = repository.crearTecnico(solicitud)) {
                    is ResultadoRemoto.Exito -> {
                        val datos = resultado.datos
                        val lista = _uiState.value
                        _uiState.value = lista.copy(
                            tecnicos = (lista.tecnicos.filterNot { it.idUsuario == datos.usuario.idUsuario } + datos.usuario)
                                .sortedBy { it.nombre.lowercase() }
                        )
                        _crearTecnico.value = CrearTecnicoUiState(
                            creadoNombre = datos.usuario.nombre,
                            correoEnviado = datos.correoEnviado,
                            claveTemporal = datos.claveTemporal.takeUnless { datos.correoEnviado },
                            correoDestino = correo
                        )
                    }
                    is ResultadoRemoto.Error -> _crearTecnico.value = estado.copy(error = resultado.mensaje)
                }
            }
        }
    }

    fun cerrarResultadoTecnico() {
        if (_crearTecnico.value.creadoNombre != null) {
            _crearTecnico.value = CrearTecnicoUiState()
        }
    }

    private fun validarTecnico(estado: CrearTecnicoUiState): Map<CampoTecnico, String> = buildMap {
        if (!RutValidator.esValido(estado.rut)) {
            put(CampoTecnico.RUT, "RUT inválido")
        }
        if (!ContactoValidator.nombreValido(estado.nombre)) {
            put(CampoTecnico.NOMBRE, "Solo letras, entre 2 y 30")
        }
        if (!ContactoValidator.nombreValido(estado.apellido)) {
            put(CampoTecnico.APELLIDO, "Solo letras, entre 2 y 30")
        }
        if (!ContactoValidator.telefonoValido(estado.telefono)) {
            put(CampoTecnico.TELEFONO, "Teléfono inválido. Ejemplo: +56 9 1234 5678")
        }
        if (!ContactoValidator.correoValido(estado.correo)) {
            put(CampoTecnico.CORREO, "Correo electrónico inválido")
        }
    }

    fun cargar() {
        val estado = _uiState.value
        if (estado.cargando) return
        _uiState.value = estado.copy(cargando = true, error = null)
        viewModelScope.launch {
            operaciones.withLock {
                val tecnicos = repository.usuariosPorRol(InduztekRepository.ROL_TECNICO)
                val clientes = repository.usuariosPorRol(InduztekRepository.ROL_CLIENTE)
                val pendientes = repository.protocolosPendientes()
                val error = listOf(tecnicos, clientes, pendientes).filterIsInstance<ResultadoRemoto.Error>().firstOrNull()
                val actual = _uiState.value
                _uiState.value = actual.copy(
                    tecnicos = (tecnicos as? ResultadoRemoto.Exito)?.datos
                        ?.sortedBy { it.nombre.lowercase() } ?: actual.tecnicos,
                    clientes = (clientes as? ResultadoRemoto.Exito)?.datos ?: actual.clientes,
                    pendientes = (pendientes as? ResultadoRemoto.Exito)?.datos ?: actual.pendientes,
                    cargando = false,
                    error = error?.mensaje
                )
            }
        }
    }

    fun revisarProtocolo(idProtocolo: Int, aprobar: Boolean, motivo: String? = null) {
        if (!revisionesEnCurso.add(idProtocolo)) return
        viewModelScope.launch {
            try {
                operaciones.withLock {
                    _uiState.value = _uiState.value.copy(error = null)
                    when (val resultado = repository.revisarProtocolo(idProtocolo, aprobar, motivo)) {
                        is ResultadoRemoto.Exito -> {
                            val estado = _uiState.value
                            _uiState.value = estado.copy(
                                pendientes = estado.pendientes.filterNot { it.protocolo.idProtocolo == idProtocolo }
                            )
                            val accion = if (aprobar) "Protocolo aprobado" else "Protocolo rechazado"
                            messages.confirmar("$accion\n${resultado.datos.numero}")
                        }
                        is ResultadoRemoto.Error -> _uiState.value = _uiState.value.copy(error = resultado.mensaje)
                    }
                }
            } finally {
                revisionesEnCurso.remove(idProtocolo)
            }
        }
    }

    fun nombreEmpresa(idCliente: Int?): String =
        _uiState.value.clientes.firstOrNull { it.idUsuario == idCliente }?.nombre ?: "Empresa #${idCliente ?: "-"}"

    fun nombreTecnico(idTecnico: Int): String =
        _uiState.value.tecnicos.firstOrNull { it.idUsuario == idTecnico }?.nombre ?: "Técnico #$idTecnico"

    fun cerrarSesion() {
        session.logout()
    }
}
