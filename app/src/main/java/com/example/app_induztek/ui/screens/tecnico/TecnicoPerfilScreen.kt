package com.example.app_induztek.ui.screens.tecnico

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.app_induztek.ui.screens.CambiarClaveDialog
import com.example.app_induztek.ui.viewmodel.AppViewModelProvider
import com.example.app_induztek.ui.viewmodel.PerfilViewModel

@Composable
fun TecnicoPerfilScreen(
    perfilViewModel: PerfilViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    var mostrarCambioClave by remember { mutableStateOf(false) }

    if (mostrarCambioClave) {
        CambiarClaveDialog(onDismiss = { mostrarCambioClave = false })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        PerfilTecnicoCard(
            viewModel = perfilViewModel,
            onCambiarClave = { mostrarCambioClave = true }
        )
    }
}
