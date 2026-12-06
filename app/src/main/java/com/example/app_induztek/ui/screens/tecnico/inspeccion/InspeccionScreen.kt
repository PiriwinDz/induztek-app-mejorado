package com.example.app_induztek.ui.screens.tecnico.inspeccion

import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import com.example.app_induztek.ui.viewmodel.TIPO_EQUIPO_NUEVO
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app_induztek.ui.components.MensajeError
import com.example.app_induztek.ui.theme.Blanco
import com.example.app_induztek.ui.theme.VerdeTecnico
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel

private val nombresPasos = listOf(
    "Subestación", "Equipos", "Mediciones", "Comentarios", "Ubicación", "Fotos", "Resumen"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspeccionScreen(viewModel: InspeccionViewModel) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val inspeccion = estado.inspeccion

    BackHandler { viewModel.atras() }

    if (inspeccion == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = VerdeTecnico)
        }
        return
    }

    val paso = estado.paso
    val textoPrincipal = when {
        paso == 7 && estado.modoCorreccion -> "Reintentar envío"
        paso == 7 -> "Finalizar inspección"
        paso == 3 && estado.volverAResumen -> "Volver al resumen"
        paso == 3 && estado.equipoActual < estado.equipos.lastIndex -> "Siguiente equipo"
        else -> "Siguiente"
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = inspeccion.nombre_cliente,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Paso $paso de 7 · ${nombresPasos[paso - 1]}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = viewModel::atras) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                        }
                    }
                )
                LinearProgressIndicator(
                    progress = { paso / 7f },
                    modifier = Modifier.fillMaxWidth(),
                    color = VerdeTecnico
                )
            }
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    estado.errorPaso?.let { MensajeError(it) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = viewModel::atras) {
                            Text("Atrás")
                        }
                        Button(
                            onClick = {
                                if (paso == 7) viewModel.finalizar() else viewModel.siguiente()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VerdeTecnico,
                                contentColor = Blanco
                            )
                        ) {
                            Text(textoPrincipal, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (estado.modoCorreccion) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Text(
                        text = inspeccion.error.orEmpty()
                            .ifBlank { "Corrige lo marcado y vuelve a enviar" },
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                key(inspeccion.id_inspeccion, paso) {
                    when (paso) {
                        1 -> PasoSubestacion(estado, viewModel)
                        2 -> PasoEquipos(estado, viewModel)
                        3 -> PasoMediciones(estado, viewModel)
                        4 -> PasoComentarios(estado, viewModel)
                        5 -> PasoUbicacion(estado, viewModel)
                        6 -> PasoFotos(estado, viewModel)
                        7 -> PasoResumen(estado, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ContenidoPaso(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

internal fun InspeccionUiState.nombreTipo(idTipo: Int): String =
    tipos.firstOrNull { it.id_tipo_equipo == idTipo }?.nombre ?: "Tipo no disponible"

internal fun InspeccionUiState.nombreTipo(equipo: InspeccionEquipoEntity): String =
    equipo.tipo_nuevo?.takeIf { equipo.id_tipo_equipo == TIPO_EQUIPO_NUEVO } ?: nombreTipo(equipo.id_tipo_equipo)
