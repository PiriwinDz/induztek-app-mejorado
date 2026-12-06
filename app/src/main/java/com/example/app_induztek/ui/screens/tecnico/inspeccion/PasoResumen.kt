package com.example.app_induztek.ui.screens.tecnico.inspeccion

import com.example.app_induztek.ui.screens.tecnico.RegistrarEquipoDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.app_induztek.ui.theme.AlertaNaranja
import com.example.app_induztek.ui.theme.VerdeTecnico
import com.example.app_induztek.ui.util.ReglasMedicion
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel

@Composable
fun PasoResumen(estado: InspeccionUiState, viewModel: InspeccionViewModel) {
    val inspeccion = estado.inspeccion ?: return
    val subestacionExistente = if (inspeccion.subestacion_nueva) {
        null
    } else {
        estado.subestaciones.firstOrNull {
            it.id_instalacion == inspeccion.id_instalacion_servidor
        }
    }
    val codigo = subestacionExistente?.codigo ?: inspeccion.sub_codigo
    val nombre = subestacionExistente?.nombre ?: inspeccion.sub_nombre
    val subestacion = listOf(codigo, nombre).filter { it.isNotBlank() }.joinToString(" · ")

    ContenidoPaso {
        TarjetaResumen("Subestación") {
            Text(subestacion.ifBlank { "Datos de la subestación no disponibles" })
            Text(
                if (inspeccion.subestacion_nueva) "nueva" else "existente",
                style = MaterialTheme.typography.labelLarge
            )
        }
        TarjetaResumen("Ubicación") {
            val latitud = inspeccion.latitud
            val longitud = inspeccion.longitud
            if (latitud != null && longitud != null) {
                Text(textoCoordenadas(latitud, longitud))
                inspeccion.precision_m?.let { Text(textoPrecision(it)) }
            } else {
                Text("Falta marcar la ubicación", color = MaterialTheme.colorScheme.error)
            }
        }
        estado.equipos.forEachIndexed { indice, equipo ->
            key(equipo.id) {
                val editable = !estado.equipoSoloLectura(equipo)
                TarjetaResumen("${equipo.tag} · ${estado.nombreTipo(equipo)}") {
                    if (ReglasMedicion.enAlerta(equipo)) {
                        Text("⚠ Con observación", color = AlertaNaranja)
                    }
                    Text(equipo.comentario.ifBlank { "Sin comentarios" })
                    if (equipo.foto_path.isNullOrBlank()) {
                        Text("Falta foto", color = MaterialTheme.colorScheme.error)
                    } else {
                        Text("Foto ✓", color = VerdeTecnico)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (equipo.es_nuevo) {
                            TextButton(onClick = { viewModel.editarEquipo(equipo.id) }, enabled = editable) {
                                Text("Editar equipo")
                            }
                        }
                        TextButton(onClick = { viewModel.editarMedicionesDesdeResumen(indice) }, enabled = editable) {
                            Text("Editar mediciones")
                        }
                    }
                }
            }
        }
        Text(
            "Al finalizar, la inspección queda guardada en el teléfono y se envía sola cuando haya señal.",
            style = MaterialTheme.typography.bodyMedium
        )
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
private fun TarjetaResumen(
    titulo: String,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            contenido()
        }
    }
}
