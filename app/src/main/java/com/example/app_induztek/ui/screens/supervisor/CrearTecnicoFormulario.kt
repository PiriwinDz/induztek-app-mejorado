package com.example.app_induztek.ui.screens.supervisor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.app_induztek.data.remote.dto.UsuarioDto
import com.example.app_induztek.ui.components.BotonPrincipalInduztek
import com.example.app_induztek.ui.components.CampoTextoInduztek
import com.example.app_induztek.ui.components.MensajeError
import com.example.app_induztek.ui.viewmodel.CampoTecnico
import com.example.app_induztek.ui.viewmodel.CrearTecnicoUiState

@Composable
fun CrearTecnicoFormulario(
    estado: CrearTecnicoUiState,
    tecnicos: List<UsuarioDto>,
    onCampoChange: (CampoTecnico, String) -> Unit,
    onCrear: () -> Unit,
    onCerrarResultado: () -> Unit
) {
    val habilitado = !estado.guardando && estado.creadoNombre == null

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Crear técnico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "La contraseña temporal se envía al correo indicado.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    CampoTextoInduztek(
                        valor = estado.rut,
                        onValorCambia = { onCampoChange(CampoTecnico.RUT, it) },
                        etiqueta = "RUT",
                        icono = Icons.Default.Badge,
                        error = estado.errores[CampoTecnico.RUT],
                        ayuda = "Ejemplo: 15.234.567-4",
                        habilitado = habilitado,
                        imeAction = ImeAction.Next
                    )
                    CampoTextoInduztek(
                        valor = estado.nombre,
                        onValorCambia = { onCampoChange(CampoTecnico.NOMBRE, it) },
                        etiqueta = "Primer nombre",
                        icono = Icons.Default.Person,
                        error = estado.errores[CampoTecnico.NOMBRE],
                        habilitado = habilitado,
                        imeAction = ImeAction.Next
                    )
                    CampoTextoInduztek(
                        valor = estado.apellido,
                        onValorCambia = { onCampoChange(CampoTecnico.APELLIDO, it) },
                        etiqueta = "Primer apellido",
                        icono = Icons.Default.Person,
                        error = estado.errores[CampoTecnico.APELLIDO],
                        habilitado = habilitado,
                        imeAction = ImeAction.Next
                    )
                    CampoTextoInduztek(
                        valor = estado.telefono,
                        onValorCambia = { onCampoChange(CampoTecnico.TELEFONO, it) },
                        etiqueta = "Teléfono",
                        icono = Icons.Default.Phone,
                        tipoTeclado = KeyboardType.Phone,
                        error = estado.errores[CampoTecnico.TELEFONO],
                        ayuda = "Ejemplo: +56 9 1234 5678",
                        habilitado = habilitado,
                        imeAction = ImeAction.Next
                    )
                    CampoTextoInduztek(
                        valor = estado.correo,
                        onValorCambia = { onCampoChange(CampoTecnico.CORREO, it) },
                        etiqueta = "Correo electrónico",
                        icono = Icons.Default.Email,
                        tipoTeclado = KeyboardType.Email,
                        error = estado.errores[CampoTecnico.CORREO],
                        habilitado = habilitado,
                        imeAction = ImeAction.Done
                    )
                    estado.error?.let { MensajeError(it) }
                    BotonPrincipalInduztek(
                        texto = "Crear técnico",
                        onClick = onCrear,
                        cargando = estado.guardando
                    )
                }
            }
        }

        item {
            Text(
                "Técnicos registrados (${tecnicos.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        items(tecnicos, key = { it.idUsuario }) { tecnico ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(tecnico.nombre, fontWeight = FontWeight.SemiBold)
                    Text("${tecnico.rut} · ${tecnico.correo}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    val creadoNombre = estado.creadoNombre
    if (creadoNombre != null) {
        AlertDialog(
            onDismissRequest = onCerrarResultado,
            confirmButton = { TextButton(onClick = onCerrarResultado) { Text("Entendido") } },
            title = { Text("Cuenta creada") },
            text = {
                if (estado.correoEnviado) {
                    Text("Se envió la contraseña temporal a ${estado.correoDestino.orEmpty()}.")
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No se pudo enviar el correo. Entrega esta contraseña temporal a $creadoNombre:")
                        estado.claveTemporal?.let {
                            Text(it, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Text("No se vuelve a mostrar. Podrá cambiarla en su perfil.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        )
    }
}
