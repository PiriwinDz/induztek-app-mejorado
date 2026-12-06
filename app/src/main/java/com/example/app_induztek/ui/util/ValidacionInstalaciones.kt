package com.example.app_induztek.ui.util

import com.example.app_induztek.data.remote.dto.EquipoCrearDto
import com.example.app_induztek.data.remote.dto.InstalacionCrearDto
import com.example.app_induztek.ui.viewmodel.CampoEquipo
import com.example.app_induztek.ui.viewmodel.CampoInstalacion

object ValidacionInstalaciones {

    private val patronCodigo = Regex("^[A-Z0-9][A-Z0-9-]{1,29}$")
    private val patronTag = Regex("^[A-Za-z0-9][A-Za-z0-9 -]{1,99}$")

    fun erroresInstalacion(valores: Map<CampoInstalacion, String>): Map<CampoInstalacion, String> = buildMap {
        val codigo = valores.texto(CampoInstalacion.CODIGO).uppercase()
        when {
            codigo.isEmpty() -> put(CampoInstalacion.CODIGO, "Campo obligatorio")
            !patronCodigo.matches(codigo) -> put(CampoInstalacion.CODIGO, "Solo letras, números y guiones (2 a 30)")
        }
        for (campo in listOf(CampoInstalacion.NOMBRE, CampoInstalacion.UBICACION)) {
            if (valores.texto(campo).isEmpty()) put(campo, "Campo obligatorio")
        }
        if (valores.texto(CampoInstalacion.OBSERVACIONES).length > 255) {
            put(CampoInstalacion.OBSERVACIONES, "Máximo 255 caracteres")
        }
    }

    fun erroresEquipo(
        valores: Map<CampoEquipo, String>,
        anioActual: Int = java.time.LocalDate.now().year
    ): Map<CampoEquipo, String> = buildMap {
        val tag = valores.texto(CampoEquipo.TAG)
        when {
            tag.isEmpty() -> put(CampoEquipo.TAG, "Campo obligatorio")
            !patronTag.matches(tag) -> put(CampoEquipo.TAG, "Solo letras, números, espacios y guiones")
        }
        for (campo in listOf(CampoEquipo.MARCA, CampoEquipo.MODELO, CampoEquipo.SERIE)) {
            if (valores.texto(campo).isEmpty()) put(campo, "Campo obligatorio")
        }

        val textoAnio = valores.texto(CampoEquipo.ANIO)
        val anio = textoAnio.toIntOrNull()
        if (textoAnio.isNotEmpty() && (anio == null || anio !in 1950..anioActual)) {
            put(CampoEquipo.ANIO, "Año entre 1950 y $anioActual")
        }

        val potencia = valores.decimal(CampoEquipo.POTENCIA)
        if (valores.texto(CampoEquipo.POTENCIA).isNotEmpty() && (potencia == null || potencia <= 0)) {
            put(CampoEquipo.POTENCIA, "Debe ser mayor que 0")
        }

        val primaria = valores.decimal(CampoEquipo.TENSION_PRIMARIA)
        val secundaria = valores.decimal(CampoEquipo.TENSION_SECUNDARIA)
        val corriente = valores.decimal(CampoEquipo.CORRIENTE)
        for ((campo, numero) in listOf(
            CampoEquipo.TENSION_PRIMARIA to primaria,
            CampoEquipo.TENSION_SECUNDARIA to secundaria,
            CampoEquipo.CORRIENTE to corriente
        )) {
            if (valores.texto(campo).isNotEmpty() && (numero == null || numero < 0)) {
                put(campo, "Debe ser mayor o igual a 0")
            }
        }
        if (primaria != null && primaria >= 0 && secundaria != null && secundaria > primaria) {
            put(CampoEquipo.TENSION_SECUNDARIA, "No puede ser mayor que la tensión primaria")
        }
    }

    fun solicitudInstalacion(idCliente: Int, valores: Map<CampoInstalacion, String>): InstalacionCrearDto =
        InstalacionCrearDto(
            idCliente = idCliente,
            codigo = valores.texto(CampoInstalacion.CODIGO).uppercase(),
            nombre = valores.texto(CampoInstalacion.NOMBRE),
            ubicacion = valores.texto(CampoInstalacion.UBICACION),
            observacionesAcceso = valores.texto(CampoInstalacion.OBSERVACIONES).ifEmpty { null }
        )

    fun solicitudEquipo(idTipoEquipo: Int, valores: Map<CampoEquipo, String>): EquipoCrearDto =
        EquipoCrearDto(
            tag = valores.texto(CampoEquipo.TAG),
            idTipoEquipo = idTipoEquipo,
            marca = valores.texto(CampoEquipo.MARCA),
            modelo = valores.texto(CampoEquipo.MODELO),
            numeroSerie = valores.texto(CampoEquipo.SERIE),
            anioFabricacion = valores.texto(CampoEquipo.ANIO).toIntOrNull(),
            potenciaKva = valores.decimal(CampoEquipo.POTENCIA),
            tensionPrimariaKv = valores.decimal(CampoEquipo.TENSION_PRIMARIA),
            tensionSecundariaKv = valores.decimal(CampoEquipo.TENSION_SECUNDARIA),
            corrienteNominalA = valores.decimal(CampoEquipo.CORRIENTE),
            observaciones = valores.texto(CampoEquipo.OBSERVACIONES).ifEmpty { null }
        )

    fun filtrarInstalacion(campo: CampoInstalacion, valor: String): String = when (campo) {
        CampoInstalacion.CODIGO -> FiltrosEntrada.codigo(valor)
        CampoInstalacion.NOMBRE -> FiltrosEntrada.razonSocial(valor)
        CampoInstalacion.UBICACION -> FiltrosEntrada.textoLibre(valor, 120)
        CampoInstalacion.OBSERVACIONES -> FiltrosEntrada.textoLibre(valor, 200)
    }

    fun filtrarEquipo(campo: CampoEquipo, valor: String): String = when (campo) {
        CampoEquipo.TIPO_NUEVO -> valor.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(30)
        CampoEquipo.TAG -> FiltrosEntrada.codigo(valor, 20)
        CampoEquipo.MARCA -> FiltrosEntrada.razonSocial(valor).take(25)
        CampoEquipo.MODELO, CampoEquipo.SERIE -> FiltrosEntrada.codigo(valor, 25)
        CampoEquipo.ANIO -> FiltrosEntrada.soloDigitos(valor, 4)
        CampoEquipo.POTENCIA -> FiltrosEntrada.decimal(valor, 5)
        CampoEquipo.TENSION_PRIMARIA, CampoEquipo.TENSION_SECUNDARIA -> FiltrosEntrada.decimal(valor, 3)
        CampoEquipo.CORRIENTE -> FiltrosEntrada.decimal(valor, 4)
        CampoEquipo.OBSERVACIONES -> FiltrosEntrada.textoLibre(valor, 200)
    }

    private fun <T> Map<T, String>.texto(campo: T): String = this[campo].orEmpty().trim()

    private fun Map<CampoEquipo, String>.decimal(campo: CampoEquipo): Double? =
        texto(campo).replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
}
