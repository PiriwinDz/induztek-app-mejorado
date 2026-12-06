package com.example.app_induztek.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app_induztek.data.local.entities.EquipoEntity
import com.example.app_induztek.data.local.entities.InspeccionEntity
import com.example.app_induztek.data.local.entities.InstalacionEntity
import com.example.app_induztek.data.local.entities.MedicionEntity
import com.example.app_induztek.data.local.entities.ProtocoloEntity
import com.example.app_induztek.data.local.entities.UsuarioEntity
import com.example.app_induztek.data.repository.InduztekRepository
import com.example.app_induztek.data.repository.InspeccionRepository
import com.example.app_induztek.di.SessionManager
import com.example.app_induztek.di.UserMessages
import com.example.app_induztek.ui.util.EmpresasSemana
import com.example.app_induztek.ui.util.agruparPorSemana
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TecnicoViewModel(
    private val repository: InduztekRepository,
    private val session: SessionManager,
    private val messages: UserMessages,
    private val inspecciones: InspeccionRepository,
    private val programarEnvio: () -> Unit
) : ViewModel() {

    val instalacionesAsignadas: StateFlow<List<InstalacionEntity>> = session
        .delUsuarioActual(emptyList()) { repository.getInstalacionesByTecnico(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val equiposAsignados: StateFlow<List<EquipoEntity>> = session
        .delUsuarioActual(emptyList()) { repository.getEquiposByTecnico(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val protocolosDelTecnico: StateFlow<List<ProtocoloEntity>> = session
        .delUsuarioActual(emptyList()) { repository.getProtocolosByTecnico(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val medicionesDelTecnico: StateFlow<List<MedicionEntity>> = session
        .delUsuarioActual(emptyList()) { repository.getMedicionesByTecnico(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendientesSyncCount: StateFlow<Int> = session
        .delUsuarioActual(0) { repository.countPendientesByTecnico(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val currentUser: StateFlow<UsuarioEntity?> = session.user

    val empresasSemana: StateFlow<EmpresasSemana> = session
        .delUsuarioActual(emptyList(), inspecciones::empresas)
        .map { agruparPorSemana(it, LocalDate.now()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EmpresasSemana(emptyList(), emptyList()))

    val subestacionesPorEmpresa: StateFlow<Map<Int, Int>> = session
        .delUsuarioActual(emptyList(), inspecciones::subestacionesDelTecnico)
        .map { subestaciones -> subestaciones.groupingBy { it.id_usuario_cliente }.eachCount() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val borrador: StateFlow<InspeccionEntity?> = session
        .delUsuarioActual(null, inspecciones::borrador)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private data class ResumenEnvios(
        val idTecnico: Int,
        val porEnviar: Int,
        val conError: List<InspeccionEntity>
    )

    private val idTecnicoActual = session.user.map { it?.id_usuario }.distinctUntilChanged()

    private val resumenEnvios: StateFlow<ResumenEnvios?> = idTecnicoActual
        .flatMapLatest { id ->
            if (id == null) flowOf(null)
            else inspecciones.observarEnvios(id).map { (cantidad, errores) -> ResumenEnvios(id, cantidad, errores) }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val porEnviar: StateFlow<Int> = resumenEnvios
        .map { it?.porEnviar ?: 0 }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val conError: StateFlow<List<InspeccionEntity>> = resumenEnvios
        .map { it?.conError.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _busquedaHistorial = MutableStateFlow("")
    val busquedaHistorial: StateFlow<String> = _busquedaHistorial.asStateFlow()

    private val _filtroHistorial = MutableStateFlow(FiltroHistorial.TODOS)
    val filtroHistorial: StateFlow<FiltroHistorial> = _filtroHistorial.asStateFlow()

    val historialFiltrado: StateFlow<List<ProtocoloEntity>> = combine(
        protocolosDelTecnico,
        _busquedaHistorial,
        _filtroHistorial
    ) { protocolos, busqueda, filtro ->
        val texto = busqueda.trim()
        protocolos.filter { protocolo ->
            val cumpleFiltro = when (filtro) {
                FiltroHistorial.TODOS -> true
                FiltroHistorial.SIN_ENVIAR -> !protocolo.sincronizado
                FiltroHistorial.EN_REVISION ->
                    protocolo.sincronizado && protocolo.estado != "FORMALIZADO" && protocolo.estado != "ANULADO"
                FiltroHistorial.APROBADOS -> protocolo.sincronizado && protocolo.estado == "FORMALIZADO"
                FiltroHistorial.RECHAZADOS -> protocolo.sincronizado && protocolo.estado == "ANULADO"
            }
            val cumpleBusqueda = texto.isEmpty() ||
                protocolo.numero.contains(texto, ignoreCase = true) ||
                protocolo.observaciones.contains(texto, ignoreCase = true) ||
                protocolo.motivo_rechazo.orEmpty().contains(texto, ignoreCase = true)
            cumpleFiltro && cumpleBusqueda
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            idTecnicoActual.collect { id ->
                if (id == null) {
                    _busquedaHistorial.value = ""
                    _filtroHistorial.value = FiltroHistorial.TODOS
                } else {
                    programarEnvio()
                }
            }
        }

        viewModelScope.launch {
            var anterior: ResumenEnvios? = null
            resumenEnvios.collect { actual ->
                val previo = anterior
                if (actual != null && previo != null &&
                    actual.idTecnico == session.user.value?.id_usuario &&
                    actual.idTecnico == previo.idTecnico &&
                    actual.porEnviar < previo.porEnviar &&
                    actual.conError.size <= previo.conError.size
                ) {
                    messages.confirmar("Inspección enviada")
                }
                anterior = actual
            }
        }
    }

    fun onBusquedaHistorialChange(valor: String) {
        _busquedaHistorial.value = valor
    }

    fun onFiltroHistorialChange(filtro: FiltroHistorial) {
        _filtroHistorial.value = filtro
    }

    fun refrescarEstados() {
        val usuario = session.user.value ?: return
        viewModelScope.launch {
            repository.actualizarDatosTecnico(usuario.id_usuario)
        }
    }

    suspend fun descargarFoto(url: String): ByteArray? = repository.descargarFoto(url)

    fun enviarAhora() {
        val usuario = session.user.value ?: return
        viewModelScope.launch {
            programarEnvio()
            if (porEnviar.value == 0 && pendientesSyncCount.value == 0) {
                messages.show("No hay inspecciones por enviar")
                repository.actualizarDatosTecnico(usuario.id_usuario)
            } else {
                messages.show("Enviando… se completará cuando haya señal")
            }
        }
    }

    fun descartar(idInspeccion: Int) {
        val idTecnico = session.user.value?.id_usuario ?: return
        viewModelScope.launch {
            val i = inspecciones.obtener(idInspeccion) ?: return@launch
            if (i.id_tecnico != idTecnico || session.user.value?.id_usuario != idTecnico) return@launch
            inspecciones.descartar(idInspeccion)
            if (session.user.value?.id_usuario == idTecnico) messages.confirmar("Inspección descartada")
        }
    }
}
