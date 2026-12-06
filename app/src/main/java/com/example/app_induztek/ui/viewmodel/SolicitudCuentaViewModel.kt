package com.example.app_induztek.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app_induztek.data.repository.InduztekRepository
import com.example.app_induztek.data.repository.ResultadoRemoto
import com.example.app_induztek.ui.util.FiltrosEntrada
import com.example.app_induztek.ui.util.ValidacionEmpresa
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SolicitudEnviadaUiState(
    val razonSocial: String,
    val correo: String
)

data class SolicitudCuentaUiState(
    val valores: Map<CampoEmpresa, String> = emptyMap(),
    val errores: Map<CampoEmpresa, String> = emptyMap(),
    val motivo: String = "",
    val errorMotivo: String? = null,
    val intentoEnviar: Boolean = false,
    val enviando: Boolean = false,
    val error: String? = null,
    val enviada: SolicitudEnviadaUiState? = null
)

class SolicitudCuentaViewModel(
    private val repository: InduztekRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SolicitudCuentaUiState())
    val uiState: StateFlow<SolicitudCuentaUiState> = _uiState.asStateFlow()

    fun onCampoChange(campo: CampoEmpresa, valor: String) {
        val estado = _uiState.value
        if (estado.enviando || estado.enviada != null) return
        val valores = estado.valores + (campo to ValidacionEmpresa.filtrar(campo, valor))
        _uiState.value = estado.copy(
            valores = valores,
            errores = if (estado.intentoEnviar) ValidacionEmpresa.errores(valores, contactoObligatorio = true) else emptyMap(),
            error = null
        )
    }

    fun onMotivoChange(valor: String) {
        val estado = _uiState.value
        if (estado.enviando || estado.enviada != null) return
        val motivo = FiltrosEntrada.textoLibre(valor, ValidacionEmpresa.MOTIVO_MAXIMO)
        _uiState.value = estado.copy(
            motivo = motivo,
            errorMotivo = if (estado.intentoEnviar) ValidacionEmpresa.errorMotivo(motivo) else null,
            error = null
        )
    }

    fun enviar() {
        val estado = _uiState.value
        if (estado.enviando || estado.enviada != null) return

        val validado = estado.copy(
            errores = ValidacionEmpresa.errores(estado.valores, contactoObligatorio = true),
            errorMotivo = ValidacionEmpresa.errorMotivo(estado.motivo),
            intentoEnviar = true,
            error = null
        )
        if (validado.errores.isNotEmpty() || validado.errorMotivo != null) {
            _uiState.value = validado
            return
        }

        val solicitud = ValidacionEmpresa.solicitudDesde(validado.valores, validado.motivo)
        _uiState.value = validado.copy(enviando = true)
        viewModelScope.launch {
            _uiState.value = when (val resultado = repository.enviarSolicitudCuenta(solicitud)) {
                is ResultadoRemoto.Exito -> _uiState.value.copy(
                    enviando = false,
                    enviada = SolicitudEnviadaUiState(
                        razonSocial = resultado.datos.razonSocial,
                        correo = resultado.datos.correo
                    )
                )
                is ResultadoRemoto.Error -> _uiState.value.copy(enviando = false, error = resultado.mensaje)
            }
        }
    }

    fun reiniciar() {
        if (_uiState.value.enviando) return
        _uiState.value = SolicitudCuentaUiState()
    }
}
