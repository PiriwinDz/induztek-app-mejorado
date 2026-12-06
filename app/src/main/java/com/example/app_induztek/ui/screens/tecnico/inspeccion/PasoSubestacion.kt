package com.example.app_induztek.ui.screens.tecnico.inspeccion

import com.example.app_induztek.ui.util.ValidacionInstalaciones
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.app_induztek.ui.components.CampoTextoInduztek
import com.example.app_induztek.ui.viewmodel.CampoInstalacion
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel

@Composable
fun PasoSubestacion(estado: InspeccionUiState, viewModel: InspeccionViewModel) {
    val inspeccion = estado.inspeccion ?: return

    ContenidoPaso {
        if (estado.subestacionSoloLectura) {
            Text(
                "Esta subestación ya quedó registrada",
                style = MaterialTheme.typography.titleLarge
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(inspeccion.sub_codigo, style = MaterialTheme.typography.titleMedium)
                    Text(inspeccion.sub_nombre)
                    Text(inspeccion.sub_ubicacion)
                }
            }
        } else {
            Text("¿En qué subestación estás?", style = MaterialTheme.typography.titleLarge)
            if (estado.subestaciones.isEmpty()) {
                Text("Esta empresa aún no tiene subestaciones registradas")
            }
            Column(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                estado.subestaciones.forEach { subestacion ->
                    key(subestacion.id_instalacion) {
                        OpcionSubestacion(
                            titulo = "${subestacion.codigo} · ${subestacion.nombre}",
                            detalle = subestacion.ubicacion,
                            seleccionada = !inspeccion.subestacion_nueva &&
                                inspeccion.id_instalacion_servidor == subestacion.id_instalacion,
                            onSeleccionar = {
                                viewModel.elegirSubestacion(subestacion.id_instalacion)
                            }
                        )
                    }
                }
                OpcionSubestacion(
                    titulo = "Nueva subestación",
                    seleccionada = inspeccion.subestacion_nueva,
                    onSeleccionar = viewModel::usarNuevaSubestacion
                )
            }
            if (inspeccion.subestacion_nueva) {
                CampoSubestacion(
                    idInspeccion = inspeccion.id_inspeccion,
                    campo = CampoInstalacion.CODIGO,
                    valorInicial = inspeccion.sub_codigo,
                    etiqueta = "Código",
                    icono = Icons.Default.Tag,
                    error = estado.erroresSubestacion[CampoInstalacion.CODIGO],
                    onCambio = viewModel::onSubestacionChange
                )
                CampoSubestacion(
                    idInspeccion = inspeccion.id_inspeccion,
                    campo = CampoInstalacion.NOMBRE,
                    valorInicial = inspeccion.sub_nombre,
                    etiqueta = "Nombre",
                    icono = Icons.Default.Business,
                    error = estado.erroresSubestacion[CampoInstalacion.NOMBRE],
                    onCambio = viewModel::onSubestacionChange
                )
                CampoSubestacion(
                    idInspeccion = inspeccion.id_inspeccion,
                    campo = CampoInstalacion.UBICACION,
                    valorInicial = inspeccion.sub_ubicacion,
                    etiqueta = "Ubicación",
                    icono = Icons.Default.LocationOn,
                    error = estado.erroresSubestacion[CampoInstalacion.UBICACION],
                    onCambio = viewModel::onSubestacionChange
                )
                CampoSubestacion(
                    idInspeccion = inspeccion.id_inspeccion,
                    campo = CampoInstalacion.OBSERVACIONES,
                    valorInicial = inspeccion.sub_observaciones,
                    etiqueta = "Observaciones de acceso (opcional)",
                    icono = Icons.Default.Info,
                    error = estado.erroresSubestacion[CampoInstalacion.OBSERVACIONES],
                    onCambio = viewModel::onSubestacionChange
                )
            }
        }
    }
}

@Composable
private fun OpcionSubestacion(
    titulo: String,
    seleccionada: Boolean,
    onSeleccionar: () -> Unit,
    detalle: String? = null
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(
                    selected = seleccionada,
                    role = Role.RadioButton,
                    onClick = onSeleccionar
                )
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = seleccionada, onClick = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                if (!detalle.isNullOrBlank()) {
                    Text(detalle, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun CampoSubestacion(
    idInspeccion: Int,
    campo: CampoInstalacion,
    valorInicial: String,
    etiqueta: String,
    icono: ImageVector,
    error: String?,
    onCambio: (CampoInstalacion, String) -> Unit
) {
    var texto by remember(idInspeccion, campo) { mutableStateOf(valorInicial) }

    CampoTextoInduztek(
        valor = texto,
        onValorCambia = {
            texto = ValidacionInstalaciones.filtrarInstalacion(campo, it)
            onCambio(campo, texto)
        },
        etiqueta = etiqueta,
        icono = icono,
        error = error?.takeIf { texto.equals(valorInicial, ignoreCase = true) },
        mayusculas = campo == CampoInstalacion.CODIGO
    )
}
