package com.example.app_induztek.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app_induztek.ui.components.BotonPrincipalInduztek
import com.example.app_induztek.ui.components.CampoEmpresaTexto
import com.example.app_induztek.ui.components.MensajeError
import com.example.app_induztek.ui.util.ValidacionEmpresa
import com.example.app_induztek.ui.viewmodel.CampoEmpresa
import com.example.app_induztek.ui.viewmodel.SolicitudCuentaUiState
import com.example.app_induztek.ui.viewmodel.SolicitudCuentaViewModel
import com.example.app_induztek.ui.viewmodel.SolicitudEnviadaUiState

private val ColorExito = Color(0xFF2E7D32)

@Composable
fun SolicitudCuentaScreen(
    viewModel: SolicitudCuentaViewModel,
    onVolver: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val volver = {
        viewModel.reiniciar()
        onVolver()
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center
            ) {
                Text("IN", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(20.dp))

            val enviada = uiState.enviada
            if (enviada != null) {
                SolicitudEnviada(enviada)
            } else {
                FormularioSolicitud(
                    uiState = uiState,
                    onCampoChange = viewModel::onCampoChange,
                    onMotivoChange = viewModel::onMotivoChange,
                    onEnviar = viewModel::enviar
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = volver, enabled = !uiState.enviando) {
                Text(
                    text = "Volver al inicio de sesión",
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FormularioSolicitud(
    uiState: SolicitudCuentaUiState,
    onCampoChange: (CampoEmpresa, String) -> Unit,
    onMotivoChange: (String) -> Unit,
    onEnviar: () -> Unit
) {
    Text(
        text = "Solicitar cuenta para tu empresa",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Completa los datos de tu empresa y cuéntanos para qué necesitas la cuenta. Un supervisor de Induztek revisará la solicitud y te responderá por correo.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(24.dp))

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CampoEmpresa.entries.forEach { campo ->
            CampoEmpresaTexto(
                campo = campo,
                valor = uiState.valores[campo].orEmpty(),
                error = uiState.errores[campo],
                habilitado = !uiState.enviando,
                onCambio = onCampoChange,
                contactoObligatorio = true,
                ultimo = false
            )
        }

        OutlinedTextField(
            value = uiState.motivo,
            onValueChange = onMotivoChange,
            label = { Text("Motivo de la solicitud") },
            placeholder = { Text("Ejemplo: necesitamos registrar las mantenciones de nuestras subestaciones") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !uiState.enviando,
            isError = uiState.errorMotivo != null,
            minLines = 4,
            maxLines = 8,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            supportingText = {
                Text(
                    text = uiState.errorMotivo
                        ?: "Mínimo ${ValidacionEmpresa.MOTIVO_MINIMO} caracteres · ${uiState.motivo.length}/${ValidacionEmpresa.MOTIVO_MAXIMO}"
                )
            }
        )

        uiState.error?.let { MensajeError(texto = it, modifier = Modifier.padding(top = 4.dp)) }
    }

    Spacer(modifier = Modifier.height(20.dp))

    BotonPrincipalInduztek(
        texto = "Enviar solicitud",
        cargando = uiState.enviando,
        onClick = onEnviar
    )
}

@Composable
private fun SolicitudEnviada(enviada: SolicitudEnviadaUiState) {
    Icon(
        imageVector = Icons.Default.CheckCircle,
        contentDescription = null,
        tint = ColorExito,
        modifier = Modifier.size(56.dp)
    )

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "Solicitud enviada",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "Recibimos la solicitud de ${enviada.razonSocial}. Un supervisor de Induztek la revisará. " +
            "Si la aprueba, te llegará un correo a ${enviada.correo} con tu contraseña temporal; " +
            "si no, te escribiremos a ese mismo correo explicando el motivo.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}
