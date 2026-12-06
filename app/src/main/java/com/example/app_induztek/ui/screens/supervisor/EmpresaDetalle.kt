package com.example.app_induztek.ui.screens.supervisor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.app_induztek.data.remote.dto.AsignacionDto
import com.example.app_induztek.data.remote.dto.UsuarioDto
import com.example.app_induztek.data.remote.toEntity
import com.example.app_induztek.ui.components.MensajeError
import com.example.app_induztek.ui.screens.tecnico.RegistrarEquipoDialog
import com.example.app_induztek.ui.screens.tecnico.RegistrarInstalacionDialog
import com.example.app_induztek.ui.viewmodel.EmpresasUiState
import com.example.app_induztek.ui.viewmodel.EmpresasViewModel
import com.example.app_induztek.ui.viewmodel.SubestacionUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmpresaDetalle(estado: EmpresasUiState, viewModel: EmpresasViewModel) {
    val detalle = estado.detalle ?: return
    val empresa = detalle.empresa
    val asignaciones = remember(estado.asignaciones, empresa.idUsuario) {
        estado.asignaciones.filter { it.idCliente == empresa.idUsuario }.sortedBy { it.nombreTecnico.lowercase() }
    }
    val disponibles = remember(estado.tecnicos, asignaciones) {
        val idsAsignados = asignaciones.map { it.idTecnico }.toSet()
        estado.tecnicos.filterNot { it.idUsuario in idsAsignados }
    }
    val nombresTipos = remember(estado.tipos) { estado.tipos.associate { it.id to it.nombre } }
    var idPorQuitar by rememberSaveable(empresa.idUsuario) { mutableStateOf<Int?>(null) }
    val puedeEditarAsignaciones = !estado.cargando && !detalle.guardandoAsignacion

    Dialog(
        onDismissRequest = viewModel::cerrarEmpresa,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(empresa.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = viewModel::cerrarEmpresa, enabled = !detalle.guardandoAsignacion) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver a empresas")
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { DatosEmpresa(empresa) }
                item {
                    TecnicosAsignados(
                        asignaciones = asignaciones,
                        disponibles = disponibles,
                        habilitado = puedeEditarAsignaciones,
                        cargando = detalle.guardandoAsignacion || estado.cargando,
                        error = detalle.errorAsignacion,
                        onPedirQuitar = { idPorQuitar = it },
                        onAsignar = viewModel::asignarTecnico,
                        onCambiarFecha = viewModel::cambiarFechaVisita
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Subestaciones (${detalle.subestaciones.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Button(onClick = viewModel::abrirNuevaSubestacion, enabled = !detalle.cargando) {
                            Text("Nueva subestación")
                        }
                    }
                }
                if (detalle.cargando) {
                    item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                }
                detalle.error?.let { error ->
                    item {
                        Column {
                            MensajeError("No se pudieron cargar las subestaciones: $error")
                            TextButton(onClick = viewModel::recargarDetalle, enabled = !detalle.cargando) {
                                Text("Reintentar carga")
                            }
                        }
                    }
                }
                if (detalle.subestaciones.isEmpty() && !detalle.cargando && detalle.error == null) {
                    item { Text("Esta empresa aún no tiene subestaciones. Crea la primera.") }
                }
                items(detalle.subestaciones, key = { it.instalacion.idInstalacion }) { subestacion ->
                    TarjetaSubestacion(
                        subestacion = subestacion,
                        nombresTipos = nombresTipos,
                        cargando = detalle.cargando,
                        onAgregarEquipo = { viewModel.abrirNuevoEquipo(subestacion.instalacion.idInstalacion) },
                        onReintentar = viewModel::recargarDetalle
                    )
                }
            }
        }
    }

    asignaciones.firstOrNull { it.idAsignacion == idPorQuitar }?.let { asignacion ->
        AlertDialog(
            onDismissRequest = { idPorQuitar = null },
            title = { Text("¿Quitar a ${asignacion.nombreTecnico} de ${empresa.nombre}?") },
            confirmButton = {
                TextButton(
                    enabled = puedeEditarAsignaciones,
                    onClick = {
                        idPorQuitar = null
                        viewModel.quitarAsignacion(asignacion.idAsignacion)
                    }
                ) {
                    Text("Quitar", color = if (puedeEditarAsignaciones) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            dismissButton = { TextButton(onClick = { idPorQuitar = null }) { Text("Cancelar") } }
        )
    }

    if (estado.instalacionForm.visible) {
        RegistrarInstalacionDialog(
            estado = estado.instalacionForm,
            onSeleccionarEmpresa = {},
            onCambio = viewModel::onSubestacionChange,
            onGuardar = viewModel::guardarSubestacion,
            onCerrar = viewModel::cerrarNuevaSubestacion,
            mostrarSelectorEmpresa = false,
            contexto = "Empresa: ${empresa.nombre}"
        )
    }

    if (estado.equipoForm.visible) {
        val instalacion = detalle.subestaciones
            .firstOrNull { it.instalacion.idInstalacion == estado.equipoForm.idInstalacion }
            ?.instalacion
        val tipos = remember(estado.tipos) { estado.tipos.map { it.toEntity() } }
        RegistrarEquipoDialog(
            estado = estado.equipoForm,
            instalaciones = emptyList(),
            tipos = tipos,
            onSeleccionarInstalacion = {},
            onSeleccionarTipo = viewModel::elegirTipoEquipo,
            onCambio = viewModel::onEquipoChange,
            onGuardar = viewModel::guardarEquipo,
            onCerrar = viewModel::cerrarNuevoEquipo,
            mostrarSelectorInstalacion = false,
            contexto = instalacion?.let { "Subestación: ${it.codigo} · ${it.nombre}" }
        )
    }
}

@Composable
private fun DatosEmpresa(empresa: UsuarioDto) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Datos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            DatoEmpresa("RUT", empresa.rut)
            DatoEmpresa("Giro", empresa.giro)
            DatoEmpresa("Contacto", empresa.contactoNombre)
            DatoEmpresa("Cargo de contacto", empresa.contactoCargo)
            DatoEmpresa("Teléfono", empresa.telefono)
            DatoEmpresa("Correo electrónico", empresa.correo)
        }
    }
}

@Composable
private fun DatoEmpresa(etiqueta: String, valor: String?) {
    if (!valor.isNullOrBlank()) {
        Text("$etiqueta: $valor", style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TecnicosAsignados(
    asignaciones: List<AsignacionDto>,
    disponibles: List<UsuarioDto>,
    habilitado: Boolean,
    cargando: Boolean,
    error: String?,
    onPedirQuitar: (Int) -> Unit,
    onAsignar: (Int) -> Unit,
    onCambiarFecha: (Int, LocalDate?) -> Unit
) {
    var idParaFecha by rememberSaveable { mutableStateOf<Int?>(null) }
    val formatoFecha = remember { DateTimeFormatter.ofPattern("EEEE d MMM", Locale.forLanguageTag("es-CL")) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Técnicos asignados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (asignaciones.isEmpty()) {
                Text("Sin técnico asignado", color = MaterialTheme.colorScheme.error)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    asignaciones.forEachIndexed { indice, asignacion ->
                        if (indice > 0) HorizontalDivider()
                        val fecha = asignacion.fechaVisita?.let { LocalDate.parse(it) }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                asignacion.nombreTecnico,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                fecha?.let { "Visita: ${it.format(formatoFecha)}" } ?: "Sin fecha de visita",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow {
                                TextButton(
                                    onClick = { idParaFecha = asignacion.idAsignacion },
                                    enabled = habilitado
                                ) {
                                    Text(if (fecha == null) "Poner fecha" else "Cambiar")
                                }
                                if (fecha != null) {
                                    TextButton(
                                        onClick = { onCambiarFecha(asignacion.idAsignacion, null) },
                                        enabled = habilitado
                                    ) {
                                        Text("Quitar fecha")
                                    }
                                }
                                TextButton(
                                    onClick = { onPedirQuitar(asignacion.idAsignacion) },
                                    enabled = habilitado,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Quitar")
                                }
                            }
                        }
                    }
                }
            }

            Text("Asignar otro técnico", style = MaterialTheme.typography.labelLarge)
            if (disponibles.isEmpty() && !cargando) {
                Text("No hay técnicos disponibles para asignar.", style = MaterialTheme.typography.bodyMedium)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    disponibles.forEach { tecnico ->
                        FilterChip(
                            selected = false,
                            enabled = habilitado,
                            onClick = { onAsignar(tecnico.idUsuario) },
                            label = { Text(tecnico.nombre) }
                        )
                    }
                }
            }
            if (cargando) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            error?.let { MensajeError(it) }
        }
    }

    asignaciones.firstOrNull { it.idAsignacion == idParaFecha }?.let { asignacion ->
        val hoyMillis = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val fechasSeleccionables = remember(hoyMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= hoyMillis
            }
        }
        val fechaInicialMillis = asignacion.fechaVisita?.let {
            LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val selectorFecha = rememberDatePickerState(
            initialSelectedDateMillis = fechaInicialMillis,
            selectableDates = fechasSeleccionables
        )
        val seleccionMillis = selectorFecha.selectedDateMillis

        DatePickerDialog(
            onDismissRequest = { idParaFecha = null },
            confirmButton = {
                TextButton(
                    enabled = habilitado && seleccionMillis != null && seleccionMillis >= hoyMillis,
                    onClick = {
                        seleccionMillis?.let {
                            val fecha = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            idParaFecha = null
                            onCambiarFecha(asignacion.idAsignacion, fecha)
                        }
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { idParaFecha = null }, enabled = habilitado) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = selectorFecha)
        }
    }
}

@Composable
private fun TarjetaSubestacion(
    subestacion: SubestacionUiState,
    nombresTipos: Map<Int, String>,
    cargando: Boolean,
    onAgregarEquipo: () -> Unit,
    onReintentar: () -> Unit
) {
    val instalacion = subestacion.instalacion
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(instalacion.codigo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(instalacion.nombre, style = MaterialTheme.typography.bodyLarge)
            Text(instalacion.ubicacion, style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            if (subestacion.errorEquipos != null) {
                MensajeError("No se pudieron cargar los equipos: ${subestacion.errorEquipos}")
                TextButton(onClick = onReintentar, enabled = !cargando) { Text("Reintentar carga") }
            } else if (subestacion.equipos.isEmpty()) {
                Text("Sin equipos registrados", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Equipos (${subestacion.equipos.size})", style = MaterialTheme.typography.titleSmall)
                subestacion.equipos.forEach { equipo ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(equipo.tag, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            nombresTipos[equipo.idTipoEquipo] ?: "Tipo #${equipo.idTipoEquipo}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text("${equipo.marca} · ${equipo.modelo}", style = MaterialTheme.typography.bodySmall)
                        Text("Serie: ${equipo.numeroSerie}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedButton(onClick = onAgregarEquipo, enabled = !cargando) { Text("Agregar equipo") }
        }
    }
}
