package com.example.app_induztek.ui.screens.tecnico.inspeccion

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.app_induztek.ui.screens.tecnico.RegistrarEquipoDialog
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel

@Composable
fun PasoEquipos(estado: InspeccionUiState, viewModel: InspeccionViewModel) {
    val inspeccion = estado.inspeccion ?: return

    ContenidoPaso {
        Text(
            text = "Equipos de esta inspección (${estado.equipos.size} de 20)",
            style = MaterialTheme.typography.titleLarge
        )

        Text(
            "Marca los equipos que revisarás hoy o agrega uno nuevo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Column {
            if (!inspeccion.subestacion_nueva && inspeccion.id_instalacion_servidor != null) {
                estado.equiposExistentes.forEach { equipo ->
                    key("existente", equipo.id_equipo) {
                        val seleccionado = estado.equipos.firstOrNull {
                            !it.es_nuevo && it.id_equipo_servidor == equipo.id_equipo
                        }
                        FilaEquipo(
                            titulo = "${equipo.tag} · ${estado.nombreTipo(equipo.id_tipo_equipo)} · ${equipo.marca}",
                            detalle = "Serie: ${equipo.numero_serie} · Ya registrado",
                            marcado = seleccionado != null,
                            habilitado = seleccionado == null || !estado.equipoSoloLectura(seleccionado),
                            error = seleccionado?.error,
                            onCambio = { viewModel.marcarEquipoExistente(equipo, it) }
                        )
                    }
                }
            }
            estado.equipos.filter { it.es_nuevo }.forEach { equipo ->
                key("nuevo", equipo.id) {
                    val editable = !estado.equipoSoloLectura(equipo)
                    FilaEquipo(
                        titulo = "${equipo.tag} · ${estado.nombreTipo(equipo)} · ${equipo.marca}",
                        detalle = "Serie: ${equipo.numero_serie} · Nuevo",
                        marcado = true,
                        habilitado = editable,
                        error = equipo.error,
                        onCambio = { if (!it) viewModel.quitarEquipo(equipo.id) },
                        onEditar = { viewModel.editarEquipo(equipo.id) }
                    )
                }
            }
        }

        OutlinedButton(
            onClick = viewModel::abrirNuevoEquipo,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ Agregar equipo")
        }
    }

    if (estado.formEquipo.visible) {
        RegistrarEquipoDialog(
            estado = estado.formEquipo,
            instalaciones = emptyList(),
            tipos = estado.tipos,
            onSeleccionarInstalacion = {},
            onSeleccionarTipo = viewModel::elegirTipoEquipo,
            onCambio = viewModel::onEquipoChange,
            onGuardar = viewModel::guardarEquipo,
            onCerrar = viewModel::cerrarFormEquipo,
            mostrarSelectorInstalacion = false,
            soloIdentificacion = true,
            permitirTipoNuevo = true,
            contexto = "Empresa: ${inspeccion.nombre_cliente}"
        )
    }
}

@Composable
private fun FilaEquipo(
    titulo: String,
    detalle: String,
    marcado: Boolean,
    habilitado: Boolean,
    error: String?,
    onCambio: (Boolean) -> Unit,
    onEditar: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = marcado, enabled = habilitado, role = Role.Checkbox, onValueChange = onCambio)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Checkbox(checked = marcado, onCheckedChange = null, enabled = habilitado)
        Column(modifier = Modifier.weight(1f)) {
            Text(titulo, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
        if (onEditar != null) {
            IconButton(onClick = onEditar, enabled = habilitado) {
                Icon(Icons.Default.Edit, contentDescription = "Editar equipo")
            }
        }
    }
}
