package com.example.app_induztek.ui.viewmodel

enum class UserRole {
    TECNICO,
    CLIENTE,
    SUPERVISOR
}

enum class TecnicoTab {
    INICIO,
    MEDICIONES,
    EQUIPOS,
    PROTOCOLOS,
    PERFIL
}

enum class FiltroHistorial {
    TODOS,
    SIN_ENVIAR,
    EN_REVISION,
    APROBADOS,
    RECHAZADOS
}

enum class ClienteTab {
    INICIO,
    PROTOCOLOS,
    DESCARGAS,
    PERFIL
}

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val error: String? = null,
    val isLoggingIn: Boolean = false
)

data class TecnicoFormState(
    val tensionPrimario: String = "",
    val tensionSecundario: String = "",
    val corriente: String = "",
    val resistenciaAislamiento: String = ">",
    val temperaturaAceite: String = "",
    val humedad: String = "",
    val observaciones: String = "Equipo operando en condiciones normales.",
    val isTensionPrimarioOk: Boolean = true,
    val isTensionSecundarioOk: Boolean = true,
    val isCorrienteOk: Boolean = true,
    val isResistenciaOk: Boolean = true,
    val isTemperaturaOk: Boolean = true,
    val isHumedadOk: Boolean = true,
    val isTemperaturaAlerta: Boolean = false,
    val latitud: String = "",
    val longitud: String = "",
    val fotoPath: String? = null,
    val intentoGuardar: Boolean = false,
    val guardando: Boolean = false
)
