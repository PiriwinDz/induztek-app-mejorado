package com.example.app_induztek.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.app_induztek.ui.components.BotonPrincipalInduztek
import com.example.app_induztek.ui.components.CampoContrasenaInduztek
import com.example.app_induztek.ui.components.MensajeError
import com.example.app_induztek.ui.components.RequisitoContrasena
import com.example.app_induztek.ui.viewmodel.CambioClaveObligatorioUiState

@Composable
fun CambiarClaveObligatoriaScreen(
    nombre: String,
    estado: CambioClaveObligatorioUiState,
    onClaveNuevaChange: (String) -> Unit,
    onConfirmarChange: (String) -> Unit,
    onGuardar: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LockReset,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Crea tu contraseña",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (nombre.isBlank()) {
                    "Entraste con una contraseña temporal. Antes de continuar, elige una contraseña propia."
                } else {
                    "Hola $nombre, entraste con una contraseña temporal. Antes de continuar, elige una contraseña propia."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampoContrasenaInduztek(
                    valor = estado.claveNueva,
                    onValorCambia = onClaveNuevaChange,
                    etiqueta = "Nueva contraseña",
                    error = estado.claveNuevaError,
                    habilitado = !estado.guardando,
                    imeAction = ImeAction.Next
                )
                RequisitoContrasena(cumple = estado.requisitos.longitudOk, texto = "Mínimo 8 caracteres")
                RequisitoContrasena(cumple = estado.requisitos.tieneMayuscula, texto = "Al menos 1 mayúscula")
                RequisitoContrasena(cumple = estado.requisitos.tieneNumero, texto = "Al menos 1 número")
                RequisitoContrasena(cumple = estado.requisitos.tieneEspecial, texto = "Al menos 1 carácter especial")
                CampoContrasenaInduztek(
                    valor = estado.confirmarClave,
                    onValorCambia = onConfirmarChange,
                    etiqueta = "Repetir nueva contraseña",
                    error = estado.confirmarError,
                    habilitado = !estado.guardando,
                    imeAction = ImeAction.Done
                )
                estado.error?.let { MensajeError(it, modifier = Modifier.padding(top = 4.dp)) }
            }

            Spacer(modifier = Modifier.height(24.dp))

            BotonPrincipalInduztek(
                texto = "Guardar y continuar",
                cargando = estado.guardando,
                onClick = onGuardar
            )

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(onClick = onCerrarSesion, enabled = !estado.guardando) {
                Text(
                    text = "Cerrar sesión",
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
