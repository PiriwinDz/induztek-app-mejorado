package com.example.app_induztek.ui.screens.tecnico.inspeccion

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import com.example.app_induztek.ui.theme.AlertaNaranja
import com.example.app_induztek.ui.util.CampoMedicion
import com.example.app_induztek.ui.util.ReglasMedicion
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel

@Composable
fun PasoMediciones(estado: InspeccionUiState, viewModel: InspeccionViewModel) {
    ContenidoPaso {
        val equipo = estado.equipos.getOrNull(estado.equipoActual)
        if (equipo == null) {
            Text("No hay equipos en esta inspección")
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                estado.equipos.forEachIndexed { indice, item ->
                    key(item.id) {
                        FilterChip(
                            selected = indice == estado.equipoActual,
                            onClick = { viewModel.irAEquipo(indice) },
                            label = { Text(item.tag) },
                            leadingIcon = if (ReglasMedicion.completo(item)) {
                                {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Mediciones completas",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
            val tipo = estado.nombreTipo(equipo.id_tipo_equipo)
            Text(
                "Equipo ${estado.equipoActual + 1} de ${estado.equipos.size} · ${equipo.tag} · $tipo",
                style = MaterialTheme.typography.titleLarge
            )

            val editable = !estado.equipoSoloLectura(equipo)
            CampoMedicion.entries.chunked(2).forEach { fila ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    fila.forEach { campo ->
                        EntradaMedicion(
                            equipo = equipo,
                            campo = campo,
                            editable = editable,
                            mostrarErrores = estado.mostrarErroresMedicion,
                            onCambio = { viewModel.onMedicionChange(equipo.id, campo, it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntradaMedicion(
    equipo: InspeccionEquipoEntity,
    campo: CampoMedicion,
    editable: Boolean,
    mostrarErrores: Boolean,
    onCambio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var texto by remember(equipo.id, campo) {
        mutableStateOf(ReglasMedicion.valor(equipo, campo))
    }
    val error = mostrarErrores && !ReglasMedicion.valido(campo, texto)
    val teclado = if (campo == CampoMedicion.R_AISL) KeyboardType.Text else KeyboardType.Decimal

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = texto,
            onValueChange = {
                texto = ReglasMedicion.filtrar(campo, it)
                onCambio(texto)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = editable,
            label = { Text("${campo.nombre} (${campo.unidad})") },
            isError = error,
            supportingText = if (error) {
                { Text("Valor no válido") }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = teclado)
        )
        if (campo == CampoMedicion.T_ACEITE && ReglasMedicion.temperaturaEnAlerta(texto)) {
            Text(
                "Temperatura sobre 45 °C: el equipo quedará con observación",
                color = AlertaNaranja,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
