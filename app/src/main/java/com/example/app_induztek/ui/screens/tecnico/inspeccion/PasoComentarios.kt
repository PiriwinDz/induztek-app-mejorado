package com.example.app_induztek.ui.screens.tecnico.inspeccion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.app_induztek.ui.theme.AlertaNaranja
import com.example.app_induztek.ui.util.ReglasMedicion
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel

@Composable
fun PasoComentarios(estado: InspeccionUiState, viewModel: InspeccionViewModel) {
    ContenidoPaso {
        estado.equipos.forEach { equipo ->
            key(equipo.id) {
                var texto by remember(equipo.id, "comentario") {
                    mutableStateOf(equipo.comentario)
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${equipo.tag} · ${estado.nombreTipo(equipo.id_tipo_equipo)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (ReglasMedicion.enAlerta(equipo)) {
                            Text(
                                "Tiene temperatura alta: describe la anomalía si corresponde",
                                color = AlertaNaranja,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        OutlinedTextField(
                            value = texto,
                            onValueChange = {
                                texto = it.take(200)
                                viewModel.onComentarioChange(equipo.id, texto)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !estado.equipoSoloLectura(equipo),
                            placeholder = { Text("Sin comentarios") },
                            supportingText = {
                                Text(
                                    text = "${texto.length}/200",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End
                                )
                            },
                            singleLine = false,
                            minLines = 3,
                            maxLines = 5
                        )
                    }
                }
            }
        }
    }
}
