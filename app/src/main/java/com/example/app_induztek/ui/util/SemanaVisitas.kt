package com.example.app_induztek.ui.util

import com.example.app_induztek.data.local.entities.EmpresaAsignadaEntity
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class EmpresasSemana(
    val estaSemana: List<EmpresaAsignadaEntity>,
    val otras: List<EmpresaAsignadaEntity>
)

fun agruparPorSemana(empresas: List<EmpresaAsignadaEntity>, hoy: LocalDate): EmpresasSemana {
    val lunes = hoy.minusDays((hoy.dayOfWeek.value - 1).toLong())
    val domingo = lunes.plusDays(6)
    val conFecha = mutableListOf<Pair<EmpresaAsignadaEntity, LocalDate>>()
    val sinFecha = mutableListOf<EmpresaAsignadaEntity>()

    empresas.forEach { empresa ->
        val fecha = empresa.fecha_visita?.let { texto ->
            try {
                LocalDate.parse(texto)
            } catch (e: DateTimeParseException) {
                null
            }
        }
        if (fecha == null) sinFecha += empresa
        else conFecha += empresa to fecha
    }

    val porFecha = compareBy<Pair<EmpresaAsignadaEntity, LocalDate>> { it.second }
        .thenBy { it.first.nombre }
    val pasadasPorFecha = compareByDescending<Pair<EmpresaAsignadaEntity, LocalDate>> { it.second }
        .thenBy { it.first.nombre }

    return EmpresasSemana(
        estaSemana = conFecha.filter { it.second in lunes..domingo }.sortedWith(porFecha).map { it.first },
        otras = conFecha.filter { it.second > domingo }.sortedWith(porFecha).map { it.first } +
            conFecha.filter { it.second < lunes }.sortedWith(pasadasPorFecha).map { it.first } +
            sinFecha.sortedBy { it.nombre }
    )
}
