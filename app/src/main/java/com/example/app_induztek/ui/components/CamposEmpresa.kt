package com.example.app_induztek.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Work
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.app_induztek.ui.viewmodel.CampoEmpresa

@Composable
fun CampoEmpresaTexto(
    campo: CampoEmpresa,
    valor: String,
    error: String?,
    habilitado: Boolean,
    onCambio: (CampoEmpresa, String) -> Unit,
    contactoObligatorio: Boolean = false,
    ultimo: Boolean = campo == CampoEmpresa.CORREO
) {
    val (etiqueta, icono) = when (campo) {
        CampoEmpresa.RUT -> "RUT empresa" to Icons.Default.Badge
        CampoEmpresa.RAZON_SOCIAL -> "Razón social" to Icons.Default.Business
        CampoEmpresa.GIRO -> "Giro (opcional)" to Icons.Default.Business
        CampoEmpresa.CONTACTO_NOMBRE ->
            (if (contactoObligatorio) "Nombre de contacto" else "Nombre de contacto (opcional)") to Icons.Default.Person
        CampoEmpresa.CONTACTO_CARGO -> "Cargo de contacto (opcional)" to Icons.Default.Work
        CampoEmpresa.TELEFONO -> "Teléfono" to Icons.Default.Phone
        CampoEmpresa.CORREO -> "Correo electrónico" to Icons.Default.Email
    }
    CampoTextoInduztek(
        valor = valor,
        onValorCambia = { onCambio(campo, it) },
        etiqueta = etiqueta,
        icono = icono,
        error = error,
        ayuda = when (campo) {
            CampoEmpresa.RUT -> "Ejemplo: 15.234.567-4"
            CampoEmpresa.TELEFONO -> "Ejemplo: +56 9 1234 5678"
            else -> null
        },
        tipoTeclado = when (campo) {
            CampoEmpresa.TELEFONO -> KeyboardType.Phone
            CampoEmpresa.CORREO -> KeyboardType.Email
            else -> KeyboardType.Text
        },
        habilitado = habilitado,
        imeAction = if (ultimo) ImeAction.Done else ImeAction.Next
    )
}
