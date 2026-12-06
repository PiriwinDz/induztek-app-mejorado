package com.example.app_induztek.ui.viewmodel

import com.example.app_induztek.security.PasswordPolicy

data class CambiarClaveUiState(
    val claveActual: String = "",
    val claveNueva: String = "",
    val confirmarClave: String = "",
    val requisitos: PasswordPolicy.Resultado = PasswordPolicy.evaluar(""),
    val claveActualError: String? = null,
    val claveNuevaError: String? = null,
    val confirmarError: String? = null,
    val guardando: Boolean = false,
    val exito: Boolean = false
)

data class CambioClaveObligatorioUiState(
    val claveTemporal: String,
    val claveNueva: String = "",
    val confirmarClave: String = "",
    val requisitos: PasswordPolicy.Resultado = PasswordPolicy.evaluar(""),
    val claveNuevaError: String? = null,
    val confirmarError: String? = null,
    val guardando: Boolean = false,
    val error: String? = null
)

data class RecuperarClaveUiState(
    val correo: String = "",
    val correoError: String? = null,
    val enviando: Boolean = false,
    val mensaje: String? = null,
    val exito: Boolean = false,
    val codigo: String = "",
    val claveNueva: String = "",
    val confirmarClave: String = "",
    val requisitos: PasswordPolicy.Resultado = PasswordPolicy.evaluar(""),
    val codigoError: String? = null,
    val claveNuevaError: String? = null,
    val confirmarError: String? = null,
    val restablecido: Boolean = false
)
