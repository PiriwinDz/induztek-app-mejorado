package com.example.app_induztek.ui.screens.tecnico

import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import com.example.app_induztek.ui.components.BotonPrincipalInduztek
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app_induztek.ui.components.FotoProtocolo
import com.example.app_induztek.ui.viewmodel.TecnicoViewModel
import com.example.app_induztek.ui.viewmodel.FiltroHistorial

@Composable
fun TecnicoProtocolosScreen(viewModel: TecnicoViewModel) {
    val protocolos by viewModel.historialFiltrado.collectAsStateWithLifecycle()
    val todasLasMediciones by viewModel.medicionesDelTecnico.collectAsStateWithLifecycle()
    val busqueda by viewModel.busquedaHistorial.collectAsStateWithLifecycle()
    val filtro by viewModel.filtroHistorial.collectAsStateWithLifecycle()
    val pendientes by viewModel.pendientesSyncCount.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refrescarEstados()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            ResumenSincronizacion(pendientes = pendientes, onSincronizar = { viewModel.sincronizarProtocolos() })
        }

        item {
            Text(
                text = "Historial de protocolos",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            BarraFiltroHistorial(
                busqueda = busqueda,
                onBusquedaChange = { viewModel.onBusquedaHistorialChange(it) },
                filtro = filtro,
                onFiltroChange = { viewModel.onFiltroHistorialChange(it) }
            )
        }

        if (protocolos.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (busqueda.isBlank() && filtro == FiltroHistorial.TODOS) {
                            "Aún no registras protocolos."
                        } else {
                            "Sin resultados para esta búsqueda o filtro."
                        },
                        color = Color.Gray,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            itemsIndexed(protocolos, key = { _, protocolo -> protocolo.id_protocolo }) { _, protocolo ->
                val medicionesDelProtocolo = todasLasMediciones.filter { it.id_protocolo == protocolo.id_protocolo }
                val rechazado = protocolo.sincronizado && protocolo.estado == "ANULADO"
                val (etiquetaEstado, colorEstado) = when {
                    !protocolo.sincronizado -> "Sin enviar" to Color(0xFFB45309)
                    rechazado -> "Rechazado" to MaterialTheme.colorScheme.error
                    protocolo.estado == "FORMALIZADO" -> "Aprobado" to Color(0xFF2E7D32)
                    else -> "En revisión" to Color(0xFF1565C0)
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (protocolo.sincronizado)
                            MaterialTheme.colorScheme.surface
                        else
                            MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Protocolo: ${protocolo.numero}",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = etiquetaEstado,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorEstado
                            )
                        }

                        if (rechazado) {
                            protocolo.motivo_rechazo?.takeIf { it.isNotBlank() }?.let { motivo ->
                                Text(
                                    text = "Motivo del rechazo: $motivo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Text(text = "Fecha: ${protocolo.fecha_hora_prueba}", fontSize = 11.sp, color = Color.Gray)

                        Spacer(modifier = Modifier.height(2.dp))
                        medicionesDelProtocolo.forEach { med ->
                            Text(
                                text = "• ${med.parametro_nombre}: ${med.valor} ${med.unidad}",
                                fontSize = 11.sp,
                                color = Color.DarkGray
                            )
                        }

                        if (protocolo.observaciones.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "Obs: ${protocolo.observaciones}", fontSize = 11.sp, color = Color.Gray)
                        }

                        FotoProtocolo(
                            fotoLocal = protocolo.fotoPath,
                            fotoUrl = protocolo.foto_url,
                            descargar = viewModel::descargarFoto,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumenSincronizacion(pendientes: Int, onSincronizar: () -> Unit) {
    val hayPendientes = pendientes > 0
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (hayPendientes) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (hayPendientes) Icons.Default.CloudUpload else Icons.Default.CloudDone,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = if (hayPendientes) Color(0xFFFB8C00) else Color(0xFF2E7D32)
            )
            Text(
                text = if (hayPendientes) "Tienes $pendientes protocolo(s) sin enviar" else "Todo al día",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hayPendientes) {
                    "Al sincronizar, los protocolos y sus fotos se envían al servidor. Sin conexión quedan guardados para después."
                } else {
                    "Todos tus protocolos ya fueron enviados. Abajo ves en qué quedó cada uno."
                },
                fontSize = 12.sp,
                color = Color.DarkGray,
                textAlign = TextAlign.Center
            )
            if (hayPendientes) {
                BotonPrincipalInduztek(texto = "SINCRONIZAR CON EL SERVIDOR", onClick = onSincronizar)
            }
        }
    }
}
