package com.example.app_induztek.ui.screens.tecnico.inspeccion

import androidx.compose.foundation.layout.padding
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.app_induztek.ui.components.MensajeError
import com.example.app_induztek.ui.theme.Blanco
import com.example.app_induztek.ui.theme.VerdeTecnico
import com.example.app_induztek.ui.viewmodel.InspeccionUiState
import com.example.app_induztek.ui.viewmodel.InspeccionViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import java.util.Locale
import kotlin.math.ceil

private const val UBICACION_APAGADA = "Activa la ubicación del teléfono e inténtalo de nuevo"
private const val SIN_PERMISO = "Sin permiso de ubicación no se puede validar la inspección. Actívalo en Ajustes"
private const val UBICACION_NO_DISPONIBLE = "No se pudo obtener la ubicación. Intenta al aire libre"

@Composable
fun PasoUbicacion(estado: InspeccionUiState, viewModel: InspeccionViewModel) {
    val inspeccion = estado.inspeccion ?: return
    val latitud = inspeccion.latitud
    val longitud = inspeccion.longitud
    val precision = inspeccion.precision_m

    ContenidoPaso {
        Text(
            "Marca tu ubicación para validar que estás en terreno. Se usa una sola vez para toda la inspección."
        )
        BotonUbicacionPrecisa(
            ubicacionMarcada = latitud != null && longitud != null,
            onUbicacion = viewModel::onUbicacion
        )
        if (latitud != null && longitud != null) {
            Text(textoCoordenadas(latitud, longitud), style = MaterialTheme.typography.bodyLarge)
            if (precision != null) {
                Text(textoPrecision(precision))
                if (precision > 100f) {
                    MensajeError("La precisión es baja. Vuelve a marcar")
                }
            }
            MapaUbicacion(latitud, longitud)
            Text(
                "Si no hay señal, el mapa puede verse vacío; las coordenadas igual quedan guardadas",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun BotonUbicacionPrecisa(onUbicacion: (Double, Double, Float) -> Unit) {
    var ubicacionMarcada by remember { mutableStateOf(false) }
    BotonUbicacionPrecisa(ubicacionMarcada = ubicacionMarcada) { latitud, longitud, precision ->
        ubicacionMarcada = true
        onUbicacion(latitud, longitud, precision)
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun BotonUbicacionPrecisa(
    ubicacionMarcada: Boolean,
    onUbicacion: (Double, Double, Float) -> Unit
) {
    val contexto = LocalContext.current
    val onUbicacionActual by rememberUpdatedState(onUbicacion)
    val cliente = remember(contexto) {
        LocationServices.getFusedLocationProviderClient(contexto)
    }
    val gestor = remember(contexto) {
        contexto.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }
    var solicitud by remember { mutableStateOf<CancellationTokenSource?>(null) }
    var pidiendoPermiso by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }

    fun tienePermiso(): Boolean =
        ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun buscarUbicacion() {
        if (solicitud != null) return
        if (!tienePermiso()) {
            mensaje = SIN_PERMISO
            return
        }
        if (!LocationManagerCompat.isLocationEnabled(gestor)) {
            mensaje = UBICACION_APAGADA
            return
        }

        mensaje = null
        val token = CancellationTokenSource()
        solicitud = token
        try {
            cliente.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.token)
                .addOnCompleteListener { resultado ->
                    if (solicitud === token) {
                        solicitud = null
                        val ubicacion = if (resultado.isSuccessful) resultado.result else null
                        if (ubicacion == null) {
                            mensaje = UBICACION_NO_DISPONIBLE
                        } else {
                            onUbicacionActual(ubicacion.latitude, ubicacion.longitude, ubicacion.accuracy)
                        }
                    }
                }
        } catch (_: SecurityException) {
            solicitud = null
            mensaje = SIN_PERMISO
        } catch (_: Exception) {
            solicitud = null
            mensaje = UBICACION_NO_DISPONIBLE
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val pendiente = solicitud
            solicitud = null
            pendiente?.cancel()
        }
    }

    val permisosLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        pidiendoPermiso = false
        buscarUbicacion()
    }

    val buscando = solicitud != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
                mensaje = null
                when {
                    !LocationManagerCompat.isLocationEnabled(gestor) -> {
                        mensaje = UBICACION_APAGADA
                    }
                    tienePermiso() -> buscarUbicacion()
                    else -> {
                        pidiendoPermiso = true
                        permisosLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !buscando && !pidiendoPermiso,
            colors = ButtonDefaults.buttonColors(
                containerColor = VerdeTecnico,
                contentColor = Blanco
            )
        ) {
            if (buscando) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = VerdeTecnico,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Default.LocationOn, contentDescription = null)
            }
            Text(
                text = when {
                    buscando -> "Buscando tu ubicación…"
                    ubicacionMarcada -> "Volver a marcar"
                    else -> "Validar ubicación en terreno"
                },
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        mensaje?.let { MensajeError(it) }
    }
}

@Composable
private fun MapaUbicacion(latitud: Double, longitud: Double) {
    val punto = remember(latitud, longitud) { LatLng(latitud, longitud) }
    val camara = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(punto, 15f)
    }
    val marcador = remember { MarkerState(position = punto) }
    val ajustes = remember { MapUiSettings(scrollGesturesEnabled = false) }

    LaunchedEffect(punto) {
        marcador.position = punto
        camara.position = CameraPosition.fromLatLngZoom(punto, 15f)
    }

    GoogleMap(
        modifier = Modifier.fillMaxWidth().height(200.dp),
        cameraPositionState = camara,
        uiSettings = ajustes
    ) {
        Marker(state = marcador, title = "Tu ubicación en terreno")
    }
}

internal fun textoCoordenadas(latitud: Double, longitud: Double): String =
    String.format(Locale.US, "📍 %.6f, %.6f", latitud, longitud)

internal fun textoPrecision(precision: Float): String =
    "Precisión: ± ${ceil(precision.toDouble()).toInt()} m"
