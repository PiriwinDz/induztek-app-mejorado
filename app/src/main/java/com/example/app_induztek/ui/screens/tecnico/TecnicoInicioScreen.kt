package com.example.app_induztek.ui.screens.tecnico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app_induztek.data.local.entities.EmpresaAsignadaEntity
import com.example.app_induztek.ui.theme.Blanco
import com.example.app_induztek.ui.theme.FondoGris
import com.example.app_induztek.ui.theme.Sincronizacion
import com.example.app_induztek.ui.theme.TextoOscuro
import com.example.app_induztek.ui.theme.TextoSecundario
import com.example.app_induztek.ui.theme.VerdeFondo
import com.example.app_induztek.ui.theme.VerdeTecnico
import com.example.app_induztek.ui.theme.VerdeTecnicoOscuro
import com.example.app_induztek.ui.viewmodel.TecnicoViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

private val localeChile = Locale.forLanguageTag("es-CL")
private val formatoHoy = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", localeChile)
private val formatoDiaSemana = DateTimeFormatter.ofPattern("EEE", localeChile)
private val formatoVisita = DateTimeFormatter.ofPattern("d MMM", localeChile)

@Composable
fun TecnicoInicioScreen(
    viewModel: TecnicoViewModel,
    onAbrirEmpresa: (EmpresaAsignadaEntity) -> Unit,
    onDescartarEIniciar: (EmpresaAsignadaEntity) -> Unit,
    onContinuar: () -> Unit,
    onRevisar: (Int) -> Unit
) {
    val usuario by viewModel.currentUser.collectAsStateWithLifecycle()
    val porEnviar by viewModel.porEnviar.collectAsStateWithLifecycle()
    val conError by viewModel.conError.collectAsStateWithLifecycle()
    val borrador by viewModel.borrador.collectAsStateWithLifecycle()
    val empresas by viewModel.empresasSemana.collectAsStateWithLifecycle()
    val subestaciones by viewModel.subestacionesPorEmpresa.collectAsStateWithLifecycle()

    var idParaDescartar by remember(usuario?.id_usuario) { mutableStateOf<Int?>(null) }
    var empresaPendiente by remember(usuario?.id_usuario) {
        mutableStateOf<EmpresaAsignadaEntity?>(null)
    }
    val borradorActual = borrador
    val fechaHoy = LocalDate.now().format(formatoHoy).replaceFirstChar { it.titlecase(localeChile) }

    val elegirEmpresa: (EmpresaAsignadaEntity) -> Unit = { empresa ->
        val enCurso = borrador
        when {
            enCurso == null -> onAbrirEmpresa(empresa)
            enCurso.id_cliente == empresa.id_cliente -> onContinuar()
            else -> empresaPendiente = empresa
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "saludo") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Hola, ${usuario?.nombre ?: "Técnico"}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = VerdeTecnico
                )
                Text(
                    text = fechaHoy,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextoSecundario
                )
                Text(
                    text = "Toca una de tus empresas para registrar su inspección: subestación, equipos, mediciones, comentarios, ubicación y fotos. Funciona aunque no tengas señal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextoSecundario,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        if (porEnviar > 0) {
            item(key = "porEnviar") {
                val cantidad = porEnviar
                val etiqueta = if (cantidad == 1) "inspección" else "inspecciones"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = lerp(Blanco, Sincronizacion, 0.18f),
                        contentColor = TextoOscuro
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "⟳ $cantidad $etiqueta por enviar",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("Se envían solas cuando haya señal")
                        TextButton(onClick = viewModel::enviarAhora) {
                            Text("Enviar ahora", color = VerdeTecnicoOscuro)
                        }
                    }
                }
            }
        }

        items(conError, key = { "error-${it.id_inspeccion}" }) { inspeccion ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "No se pudo enviar · ${inspeccion.nombre_cliente}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(inspeccion.error.orEmpty().ifBlank { "Revisa los datos y vuelve a intentar" })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onRevisar(inspeccion.id_inspeccion) }) {
                            Text("Revisar", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        TextButton(onClick = { idParaDescartar = inspeccion.id_inspeccion }) {
                            Text("Descartar", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        }

        if (borradorActual != null) {
            item(key = "borrador") {
                Card(
                    onClick = onContinuar,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = VerdeFondo,
                        contentColor = VerdeTecnicoOscuro
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "▶ Continuar inspección en curso",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text("${borradorActual.nombre_cliente} · Paso ${borradorActual.paso_actual} de 7")
                    }
                }
            }
        }

        item(key = "tituloSemana") {
            TituloSeccion("Esta semana")
        }
        if (empresas.estaSemana.isEmpty()) {
            item(key = "sinVisitas") {
                Text(
                    "No tienes visitas programadas esta semana",
                    color = TextoSecundario,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        items(empresas.estaSemana, key = { "semana-${it.id_asignacion}" }) { empresa ->
            EmpresaSemanaCard(
                empresa = empresa,
                cantidadSubestaciones = subestaciones[empresa.id_cliente] ?: 0,
                onClick = { elegirEmpresa(empresa) }
            )
        }

        if (empresas.otras.isNotEmpty()) {
            item(key = "tituloOtras") {
                TituloSeccion("Otras empresas")
            }
            items(empresas.otras, key = { "otra-${it.id_asignacion}" }) { empresa ->
                OtraEmpresaCard(empresa = empresa, onClick = { elegirEmpresa(empresa) })
            }
        }

        if (empresas.estaSemana.isEmpty() && empresas.otras.isEmpty()) {
            item(key = "sinEmpresas") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = FondoGris,
                        contentColor = TextoOscuro
                    )
                ) {
                    Text(
                        "El supervisor aún no te asigna ninguna empresa",
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    val inspeccionParaDescartar = conError.firstOrNull { it.id_inspeccion == idParaDescartar }
    if (inspeccionParaDescartar != null) {
        AlertDialog(
            onDismissRequest = { idParaDescartar = null },
            title = { Text("¿Descartar esta inspección?") },
            text = { Text("Se perderán sus datos y fotos.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        idParaDescartar = null
                        viewModel.descartar(inspeccionParaDescartar.id_inspeccion)
                    }
                ) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { idParaDescartar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val empresaNueva = empresaPendiente
    if (empresaNueva != null && borradorActual != null) {
        AlertDialog(
            onDismissRequest = { empresaPendiente = null },
            title = { Text("Tienes una inspección en curso en ${borradorActual.nombre_cliente}") },
            text = { Text("Si la descartas, se perderán sus datos y fotos.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        empresaPendiente = null
                        onContinuar()
                    }
                ) {
                    Text("Continuar esa")
                }
            },
            dismissButton = {
                TextButton(onClick = { empresaPendiente = null }) {
                    Text("Cancelar")
                }
                TextButton(
                    onClick = {
                        empresaPendiente = null
                        onDescartarEIniciar(empresaNueva)
                    }
                ) {
                    Text("Descartar y empezar nueva", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@Composable
private fun TituloSeccion(titulo: String) {
    Text(
        text = titulo,
        modifier = Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = TextoOscuro
    )
}

@Composable
private fun EmpresaSemanaCard(
    empresa: EmpresaAsignadaEntity,
    cantidadSubestaciones: Int,
    onClick: () -> Unit
) {
    val fecha = fechaVisita(empresa.fecha_visita)
    val detalle = when (cantidadSubestaciones) {
        0 -> "Sin subestaciones"
        1 -> "1 subestación"
        else -> "$cantidadSubestaciones subestaciones"
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = FondoGris, contentColor = TextoOscuro)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.width(56.dp),
                shape = RoundedCornerShape(8.dp),
                color = VerdeFondo,
                contentColor = VerdeTecnicoOscuro
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        fecha?.format(formatoDiaSemana)?.trimEnd('.')?.uppercase(localeChile) ?: "—",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    fecha?.let {
                        Text(it.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(empresa.nombre, style = MaterialTheme.typography.titleMedium)
                Text(
                    detalle,
                    color = TextoSecundario,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = VerdeTecnico)
        }
    }
}

@Composable
private fun OtraEmpresaCard(empresa: EmpresaAsignadaEntity, onClick: () -> Unit) {
    val fecha = fechaVisita(empresa.fecha_visita)
    val detalle = fecha?.let { "Visita: ${it.format(formatoVisita)}" } ?: "Sin fecha"

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = FondoGris, contentColor = TextoOscuro)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                empresa.nombre,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium
            )
            Text(detalle, color = TextoSecundario, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun fechaVisita(valor: String?): LocalDate? =
    valor?.let {
        try {
            LocalDate.parse(it)
        } catch (_: DateTimeParseException) {
            null
        }
    }
