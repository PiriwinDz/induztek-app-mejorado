package com.example.app_induztek.ui.screens.tecnico.inspeccion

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

        if (!inspeccion.subestacion_nueva &&
            inspeccion.id_instalacion_servidor != null &&
            estado.equiposExistentes.isNotEmpty()
        ) {
            Text(
                "Equipos registrados en esta subestación",
                style = MaterialTheme.typography.titleMedium
            )
            Column {
                estado.equiposExistentes.forEach { equipo ->
                    key(equipo.id_equipo) {
                        val seleccionado = estado.equipos.firstOrNull {
                            !it.es_nuevo && it.id_equipo_servidor == equipo.id_equipo
                        }
                        val marcado = seleccionado != null
                        val habilitado = seleccionado == null ||
                            !estado.equipoSoloLectura(seleccionado)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(
                                    value = marcado,
                                    enabled = habilitado,
                                    role = Role.Checkbox,
                                    onValueChange = {
                                        viewModel.marcarEquipoExistente(equipo, it)
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Checkbox(
                                checked = marcado,
                                onCheckedChange = null,
                                enabled = habilitado
                            )
                            Text(
                                "${equipo.tag} · ${estado.nombreTipo(equipo.id_tipo_equipo)} · ${equipo.marca}"
                            )
                        }
                    }
                }
            }
        }

        estado.equipos.forEach { equipo ->
            key(equipo.id) {
                val editable = !estado.equipoSoloLectura(equipo)
                val tipo = estado.nombreTipo(equipo.id_tipo_equipo)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "${equipo.tag} · $tipo · ${equipo.marca} ${equipo.modelo}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("Serie: ${equipo.numero_serie}")
                        Text(
                            if (equipo.es_nuevo) "Nuevo" else "Ya registrado",
                            style = MaterialTheme.typography.labelLarge
                        )
                        equipo.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (equipo.es_nuevo) {
                                TextButton(
                                    onClick = { viewModel.editarEquipo(equipo.id) },
                                    enabled = editable
                                ) {
                                    Text("Editar")
                                }
                            }
                            TextButton(
                                onClick = {
                                    val existente = estado.equiposExistentes.firstOrNull {
                                        !equipo.es_nuevo && it.id_equipo == equipo.id_equipo_servidor
                                    }
                                    if (existente != null) {
                                        viewModel.marcarEquipoExistente(existente, false)
                                    } else {
                                        viewModel.quitarEquipo(equipo.id)
                                    }
                                },
                                enabled = editable
                            ) {
                                Text("Quitar")
                            }
                        }
                    }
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
            contexto = "Empresa: ${inspeccion.nombre_cliente}"
        )
    }
}
