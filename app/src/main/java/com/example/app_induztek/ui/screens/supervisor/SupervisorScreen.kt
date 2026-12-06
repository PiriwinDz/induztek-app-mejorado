package com.example.app_induztek.ui.screens.supervisor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.app_induztek.ui.components.MensajeError
import com.example.app_induztek.ui.viewmodel.SupervisorUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupervisorScreen(
    nombre: String,
    estado: SupervisorUiState,
    onRecargar: () -> Unit,
    onCerrarSesion: () -> Unit,
    onAprobarProtocolo: (Int) -> Unit,
    onRechazarProtocolo: (Int, String) -> Unit,
    nombreEmpresa: (Int?) -> String,
    nombreTecnico: (Int) -> String,
    descargarFoto: suspend (String) -> ByteArray?,
    pestanaEmpresas: @Composable () -> Unit,
    pestanaTecnicos: @Composable () -> Unit
) {
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    val titulos = listOf("Empresas", "Protocolos (${estado.pendientes.size})", "Técnicos")

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                title = {
                    Column {
                        Text("Supervisor", fontWeight = FontWeight.Bold)
                        Text(
                            nombre,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRecargar) {
                        Icon(Icons.Default.Refresh, contentDescription = "Recargar")
                    }
                    IconButton(onClick = onCerrarSesion) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PrimaryScrollableTabRow(selectedTabIndex = pestana, edgePadding = 0.dp) {
                titulos.forEachIndexed { indice, titulo ->
                    Tab(
                        selected = pestana == indice,
                        onClick = { pestana = indice },
                        text = { Text(titulo, maxLines = 1) }
                    )
                }
            }

            if (pestana != 0) {
                if (estado.cargando) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                estado.error?.let { MensajeError(it, modifier = Modifier.padding(16.dp)) }
            }

            when (pestana) {
                0 -> pestanaEmpresas()
                1 -> if (!estado.cargando || estado.pendientes.isNotEmpty()) {
                    ProtocolosPendientesLista(
                        pendientes = estado.pendientes,
                        nombreEmpresa = nombreEmpresa,
                        nombreTecnico = nombreTecnico,
                        onAprobar = onAprobarProtocolo,
                        onRechazar = onRechazarProtocolo,
                        descargarFoto = descargarFoto
                    )
                }
                2 -> pestanaTecnicos()
            }
        }
    }
}
