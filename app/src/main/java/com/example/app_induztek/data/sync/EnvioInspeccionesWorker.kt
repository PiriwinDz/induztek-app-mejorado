package com.example.app_induztek.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.app_induztek.InduztekApplication
import kotlinx.coroutines.CancellationException

class EnvioInspeccionesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val contenedor = (applicationContext as InduztekApplication).container
        return try {
            when (contenedor.enviador.enviarPendientes()) {
                ResultadoEnvio.Listo -> Result.success()
                ResultadoEnvio.Reintentar -> Result.retry()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
