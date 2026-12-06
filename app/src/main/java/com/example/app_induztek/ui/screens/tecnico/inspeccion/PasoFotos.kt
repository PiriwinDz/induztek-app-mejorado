package com.example.app_induztek.ui.screens.tecnico.inspeccion

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.app_induztek.R
import com.example.app_induztek.ui.components.FotoProtocolo
import com.example.app_induztek.ui.util.FotoStorage
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel

@Composable
fun PasoFotos(estado: InspeccionUiState, viewModel: InspeccionViewModel) {
    val contexto = LocalContext.current
    val mensajePermisoDenegado = stringResource(R.string.permiso_camara_denegado)
    var idObjetivo by remember { mutableStateOf<Int?>(null) }

    fun avisar(mensaje: String) {
        Toast.makeText(contexto, mensaje, Toast.LENGTH_SHORT).show()
    }

    val camaraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        val id = idObjetivo
        idObjetivo = null
        if (id != null && bitmap != null &&
            estado.equipos.any { it.id == id && !estado.equipoSoloLectura(it) }
        ) {
            val ruta = FotoStorage.guardarJpeg(contexto, bitmap)
            if (ruta.isNullOrBlank()) {
                avisar("No se pudo guardar la foto")
            } else {
                viewModel.onFoto(id, ruta)
            }
        }
    }

    fun abrirCamara() {
        if (idObjetivo == null) return
        try {
            camaraLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            idObjetivo = null
            avisar("No se pudo abrir la cámara")
        } catch (_: SecurityException) {
            idObjetivo = null
            avisar(mensajePermisoDenegado)
        }
    }

    val permisoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            abrirCamara()
        } else {
            idObjetivo = null
            avisar(mensajePermisoDenegado)
        }
    }

    fun tomarFoto(id: Int) {
        if (idObjetivo != null) return
        idObjetivo = id
        if (ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            abrirCamara()
        } else {
            permisoLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    ContenidoPaso {
        estado.equipos.forEach { equipo ->
            key(equipo.id) {
                val foto = equipo.foto_path
                val editable = !estado.equipoSoloLectura(equipo)

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${equipo.tag} · ${estado.nombreTipo(equipo.id_tipo_equipo)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (foto.isNullOrBlank()) {
                            Text(
                                "Obligatoria",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (editable) {
                                OutlinedButton(
                                    onClick = { tomarFoto(equipo.id) },
                                    enabled = idObjetivo == null
                                ) {
                                    Text("Tomar foto")
                                }
                            }
                        } else {
                            FotoProtocolo(
                                fotoLocal = foto,
                                fotoUrl = null,
                                descargar = { null },
                                modifier = Modifier.size(96.dp)
                            )
                            if (editable) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { tomarFoto(equipo.id) },
                                        enabled = idObjetivo == null
                                    ) {
                                        Text("Volver a tomar")
                                    }
                                    TextButton(
                                        onClick = { viewModel.quitarFoto(equipo.id) },
                                        enabled = idObjetivo == null
                                    ) {
                                        Text("Quitar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
