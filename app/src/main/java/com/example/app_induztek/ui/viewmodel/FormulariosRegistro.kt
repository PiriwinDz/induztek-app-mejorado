package com.example.app_induztek.ui.viewmodel

import com.example.app_induztek.data.remote.dto.AsignacionDto

enum class CampoInstalacion { CODIGO, NOMBRE, UBICACION, OBSERVACIONES }

enum class CampoEquipo { TAG, MARCA, MODELO, SERIE, ANIO, POTENCIA, TENSION_PRIMARIA, TENSION_SECUNDARIA, CORRIENTE, OBSERVACIONES }

data class InstalacionFormState(
    val visible: Boolean = false,
    val empresas: List<AsignacionDto> = emptyList(),
    val cargandoEmpresas: Boolean = false,
    val idCliente: Int? = null,
    val valores: Map<CampoInstalacion, String> = emptyMap(),
    val errores: Map<CampoInstalacion, String> = emptyMap(),
    val errorGeneral: String? = null,
    val guardando: Boolean = false
)

data class EquipoFormState(
    val visible: Boolean = false,
    val idInstalacion: Int? = null,
    val idTipoEquipo: Int? = null,
    val valores: Map<CampoEquipo, String> = emptyMap(),
    val errores: Map<CampoEquipo, String> = emptyMap(),
    val errorGeneral: String? = null,
    val guardando: Boolean = false
)
