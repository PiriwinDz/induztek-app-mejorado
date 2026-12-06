package com.example.app_induztek.ui.util

import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import com.example.app_induztek.data.local.entities.MedicionEntity

enum class CampoMedicion(val codigo: String, val nombre: String, val unidad: String, val largo: Int) {
    V_PRIM("V_PRIM", "Tensión Primario", "V", 6),
    V_SEC("V_SEC", "Tensión Secundario", "V", 4),
    I_NOM("I_NOM", "Corriente", "A", 4),
    R_AISL("R_AISL", "Resistencia Aislamiento", "MΩ", 5),
    T_ACEITE("T_ACEITE", "Temperatura Aceite", "°C", 3),
    H_REL("H_REL", "Humedad Relativa", "%", 3)
}

object ReglasMedicion {

    const val UMBRAL_TEMPERATURA = 45.0

    fun numero(valor: String): Double? =
        valor.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    fun valido(campo: CampoMedicion, valor: String): Boolean {
        val texto = valor.trim()
        if (texto.isEmpty()) return false
        return when (campo) {
            CampoMedicion.R_AISL -> {
                val sinPrefijo = texto.removePrefix(">").removePrefix("<").trim()
                val n = numero(sinPrefijo) ?: return false
                n > 0.0
            }
            CampoMedicion.H_REL -> {
                val n = numero(texto) ?: return false
                n in 0.0..100.0
            }
            else -> numero(texto) != null
        }
    }

    fun temperaturaEnAlerta(valor: String): Boolean {
        val n = numero(valor) ?: return false
        return n > UMBRAL_TEMPERATURA
    }

    fun filtrar(campo: CampoMedicion, valor: String): String {
        val texto = valor.trim()
        val prefijo = if (campo == CampoMedicion.R_AISL) texto.firstOrNull()?.takeIf { it == '>' || it == '<' } else null
        val numero = FiltrosEntrada.decimal(if (prefijo != null) texto.drop(1) else texto, campo.largo)
        return if (prefijo != null) "$prefijo$numero" else numero
    }

    fun valor(equipo: InspeccionEquipoEntity, campo: CampoMedicion): String = when (campo) {
        CampoMedicion.V_PRIM -> equipo.v_prim
        CampoMedicion.V_SEC -> equipo.v_sec
        CampoMedicion.I_NOM -> equipo.i_nom
        CampoMedicion.R_AISL -> equipo.r_aisl
        CampoMedicion.T_ACEITE -> equipo.t_aceite
        CampoMedicion.H_REL -> equipo.h_rel
    }

    fun conValor(equipo: InspeccionEquipoEntity, campo: CampoMedicion, valor: String): InspeccionEquipoEntity = when (campo) {
        CampoMedicion.V_PRIM -> equipo.copy(v_prim = valor)
        CampoMedicion.V_SEC -> equipo.copy(v_sec = valor)
        CampoMedicion.I_NOM -> equipo.copy(i_nom = valor)
        CampoMedicion.R_AISL -> equipo.copy(r_aisl = valor)
        CampoMedicion.T_ACEITE -> equipo.copy(t_aceite = valor)
        CampoMedicion.H_REL -> equipo.copy(h_rel = valor)
    }

    fun completo(equipo: InspeccionEquipoEntity): Boolean =
        CampoMedicion.entries.all { valido(it, valor(equipo, it)) }

    fun enAlerta(equipo: InspeccionEquipoEntity): Boolean = temperaturaEnAlerta(equipo.t_aceite)

    fun mediciones(equipo: InspeccionEquipoEntity): List<MedicionEntity> =
        CampoMedicion.entries.map { campo ->
            val alerta = campo == CampoMedicion.T_ACEITE && enAlerta(equipo)
            MedicionEntity(0, 0, campo.codigo, campo.nombre, valor(equipo, campo).trim(), campo.unidad, if (alerta) "ALERTA" else "OK")
        }
}
