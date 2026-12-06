package com.example.app_induztek.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface EstadoFoto {
    data object Cargando : EstadoFoto
    data object NoDisponible : EstadoFoto
    data class Disponible(val imagen: ImageBitmap) : EstadoFoto
}

@Composable
fun FotoProtocolo(
    fotoLocal: String?,
    fotoUrl: String?,
    descargar: suspend (String) -> ByteArray?,
    modifier: Modifier = Modifier
) {
    if (fotoLocal.isNullOrBlank() && fotoUrl.isNullOrBlank()) return
    val descargarActual by rememberUpdatedState(descargar)
    val estado by key(fotoLocal, fotoUrl) {
        produceState<EstadoFoto>(initialValue = EstadoFoto.Cargando) {
            val imagen = try {
                withContext(Dispatchers.IO) {
                    val archivo = fotoLocal?.takeIf { it.isNotBlank() }?.let { File(it) }
                    val bitmap = if (archivo?.isFile == true) {
                        BitmapFactory.decodeFile(archivo.path)
                    } else {
                        fotoUrl?.takeIf { it.isNotBlank() }?.let { descargarActual(it) }?.let {
                            BitmapFactory.decodeByteArray(it, 0, it.size)
                        }
                    }
                    bitmap?.asImageBitmap()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            value = if (imagen == null) EstadoFoto.NoDisponible else EstadoFoto.Disponible(imagen)
        }
    }

    when (val foto = estado) {
        EstadoFoto.Cargando -> {
            Box(
                modifier = modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
        EstadoFoto.NoDisponible -> Unit
        is EstadoFoto.Disponible -> Image(
            bitmap = foto.imagen,
            contentDescription = "Evidencia fotográfica",
            modifier = modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )
    }
}
