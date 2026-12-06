package com.example.app_induztek.ui.viewmodel

import java.time.LocalDate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app_induztek.data.remote.dto.AsignacionDto
import com.example.app_induztek.data.remote.dto.EquipoDto
import com.example.app_induztek.data.remote.dto.InstalacionDto
import com.example.app_induztek.data.remote.dto.SolicitudCuentaDto
import com.example.app_induztek.data.remote.dto.TipoEquipoDto
import com.example.app_induztek.data.remote.dto.UsuarioDto
import com.example.app_induztek.data.repository.InduztekRepository
import com.example.app_induztek.data.repository.ResultadoRemoto
import com.example.app_induztek.di.UserMessages
import com.example.app_induztek.ui.util.FiltrosEntrada
import com.example.app_induztek.ui.util.ValidacionEmpresa
import com.example.app_induztek.ui.util.ValidacionInstalaciones
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class CampoEmpresa { RUT, RAZON_SOCIAL, GIRO, CONTACTO_NOMBRE, CONTACTO_CARGO, TELEFONO, CORREO }

data class NuevaEmpresaFormState(
    val visible: Boolean = false,
    val valores: Map<CampoEmpresa, String> = emptyMap(),
    val errores: Map<CampoEmpresa, String> = emptyMap(),
    val idTecnico: Int? = null,
    val errorTecnico: String? = null,
    val intentoEnviar: Boolean = false,
    val guardando: Boolean = false,
    val error: String? = null,
    val idSolicitud: Int? = null,
    val motivoSolicitud: String? = null
)

data class RechazoSolicitudUiState(
    val idSolicitud: Int,
    val razonSocial: String,
    val motivo: String = "",
    val enviando: Boolean = false,
    val error: String? = null
)

data class ResultadoEmpresaUiState(
    val nombre: String,
    val tecnicoAsignado: String?,
    val correoDestino: String,
    val errorAsignacion: String?
)

data class SubestacionUiState(
    val instalacion: InstalacionDto,
    val equipos: List<EquipoDto> = emptyList(),
    val errorEquipos: String? = null
)

data class EmpresaDetalleUiState(
    val empresa: UsuarioDto,
    val subestaciones: List<SubestacionUiState> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null,
    val guardandoAsignacion: Boolean = false,
    val errorAsignacion: String? = null
)

data class EmpresasUiState(
    val empresas: List<UsuarioDto> = emptyList(),
    val tecnicos: List<UsuarioDto> = emptyList(),
    val asignaciones: List<AsignacionDto> = emptyList(),
    val tipos: List<TipoEquipoDto> = emptyList(),
    val solicitudes: List<SolicitudCuentaDto> = emptyList(),
    val rechazo: RechazoSolicitudUiState? = null,
    val cargando: Boolean = false,
    val error: String? = null,
    val nuevaEmpresa: NuevaEmpresaFormState = NuevaEmpresaFormState(),
    val resultadoEmpresa: ResultadoEmpresaUiState? = null,
    val detalle: EmpresaDetalleUiState? = null,
    val instalacionForm: InstalacionFormState = InstalacionFormState(),
    val equipoForm: EquipoFormState = EquipoFormState()
)

class EmpresasViewModel(
    private val repository: InduztekRepository,
    private val messages: UserMessages
) : ViewModel() {

    private val _uiState = MutableStateFlow(EmpresasUiState())
    val uiState: StateFlow<EmpresasUiState> = _uiState.asStateFlow()

    private var cargaDetalle: Job? = null

    companion object {
        const val MOTIVO_RECHAZO_MINIMO = 5
        const val MOTIVO_RECHAZO_MAXIMO = 255
    }

    fun cargar() {
        val estado = _uiState.value
        if (estado.cargando || estado.nuevaEmpresa.guardando || estado.detalle?.guardandoAsignacion == true ||
            estado.rechazo?.enviando == true
        ) return
        _uiState.value = estado.copy(cargando = true, error = null)

        viewModelScope.launch {
            val empresas = repository.usuariosPorRol(InduztekRepository.ROL_CLIENTE)
            val tecnicos = repository.usuariosPorRol(InduztekRepository.ROL_TECNICO)
            val asignaciones = repository.asignaciones()
            val tipos = repository.tiposEquipoRemotos()
            val solicitudes = repository.solicitudesPendientes()
            val error = listOf(empresas, tecnicos, asignaciones, tipos, solicitudes)
                .filterIsInstance<ResultadoRemoto.Error>()
                .firstOrNull()
            val actual = _uiState.value
            val listaEmpresas = (empresas as? ResultadoRemoto.Exito)?.datos
                ?.sortedBy { it.nombre.lowercase() } ?: actual.empresas

            _uiState.value = actual.copy(
                empresas = listaEmpresas,
                tecnicos = (tecnicos as? ResultadoRemoto.Exito)?.datos
                    ?.sortedBy { it.nombre.lowercase() } ?: actual.tecnicos,
                asignaciones = (asignaciones as? ResultadoRemoto.Exito)?.datos ?: actual.asignaciones,
                tipos = (tipos as? ResultadoRemoto.Exito)?.datos
                    ?.sortedBy { it.nombre.lowercase() } ?: actual.tipos,
                solicitudes = (solicitudes as? ResultadoRemoto.Exito)?.datos ?: actual.solicitudes,
                cargando = false,
                error = error?.mensaje,
                detalle = actual.detalle?.let { detalle ->
                    val empresa = listaEmpresas.firstOrNull { it.idUsuario == detalle.empresa.idUsuario }
                    detalle.copy(empresa = empresa ?: detalle.empresa)
                }
            )
        }
    }

    fun abrirNuevaEmpresa() {
        val estado = _uiState.value
        if (!puedeAbrirFormulario(estado)) return
        _uiState.value = estado.copy(nuevaEmpresa = NuevaEmpresaFormState(visible = true))
    }

    fun revisarSolicitud(idSolicitud: Int) {
        val estado = _uiState.value
        if (!puedeAbrirFormulario(estado)) return
        val solicitud = estado.solicitudes.firstOrNull { it.idSolicitud == idSolicitud } ?: return
        _uiState.value = estado.copy(
            nuevaEmpresa = NuevaEmpresaFormState(
                visible = true,
                valores = ValidacionEmpresa.valoresDesde(solicitud).mapValues { (campo, valor) ->
                    ValidacionEmpresa.filtrar(campo, valor)
                },
                idSolicitud = solicitud.idSolicitud,
                motivoSolicitud = solicitud.motivo
            )
        )
    }

    fun abrirRechazo(idSolicitud: Int) {
        val estado = _uiState.value
        if (!puedeAbrirFormulario(estado)) return
        val solicitud = estado.solicitudes.firstOrNull { it.idSolicitud == idSolicitud } ?: return
        _uiState.value = estado.copy(
            rechazo = RechazoSolicitudUiState(idSolicitud = solicitud.idSolicitud, razonSocial = solicitud.razonSocial)
        )
    }

    fun onMotivoRechazoChange(valor: String) {
        val estado = _uiState.value
        val rechazo = estado.rechazo ?: return
        if (rechazo.enviando) return
        _uiState.value = estado.copy(
            rechazo = rechazo.copy(motivo = FiltrosEntrada.textoLibre(valor, MOTIVO_RECHAZO_MAXIMO), error = null)
        )
    }

    fun cerrarRechazo() {
        val estado = _uiState.value
        if (estado.rechazo?.enviando == true) return
        _uiState.value = estado.copy(rechazo = null)
    }

    fun confirmarRechazo() {
        val estado = _uiState.value
        val rechazo = estado.rechazo ?: return
        val motivo = rechazo.motivo.trim()
        if (rechazo.enviando) return
        if (motivo.length < MOTIVO_RECHAZO_MINIMO) {
            _uiState.value = estado.copy(
                rechazo = rechazo.copy(error = "Escribe al menos $MOTIVO_RECHAZO_MINIMO caracteres")
            )
            return
        }

        _uiState.value = estado.copy(rechazo = rechazo.copy(enviando = true, error = null))
        viewModelScope.launch {
            when (val resultado = repository.rechazarSolicitud(rechazo.idSolicitud, motivo)) {
                is ResultadoRemoto.Exito -> {
                    val actual = _uiState.value
                    _uiState.value = actual.copy(
                        solicitudes = actual.solicitudes.filterNot { it.idSolicitud == rechazo.idSolicitud },
                        rechazo = null
                    )
                    messages.confirmar("Solicitud rechazada\n${rechazo.razonSocial}")
                }
                is ResultadoRemoto.Error -> {
                    val actual = _uiState.value
                    _uiState.value = actual.copy(
                        rechazo = actual.rechazo?.copy(enviando = false, error = resultado.mensaje)
                    )
                }
            }
        }
    }

    private fun puedeAbrirFormulario(estado: EmpresasUiState): Boolean =
        !estado.nuevaEmpresa.visible && estado.detalle == null && estado.resultadoEmpresa == null &&
            estado.rechazo == null

    fun cerrarNuevaEmpresa() {
        val estado = _uiState.value
        if (estado.nuevaEmpresa.guardando) return
        _uiState.value = estado.copy(nuevaEmpresa = NuevaEmpresaFormState())
    }

    fun onCampoEmpresaChange(campo: CampoEmpresa, valor: String) {
        val estado = _uiState.value
        val form = estado.nuevaEmpresa
        if (!form.visible || form.guardando) return

        val valores = form.valores + (campo to ValidacionEmpresa.filtrar(campo, valor))
        _uiState.value = estado.copy(
            nuevaEmpresa = form.copy(
                valores = valores,
                errores = if (form.intentoEnviar) validarEmpresa(valores) else emptyMap(),
                error = null
            )
        )
    }

    fun elegirTecnicoNuevaEmpresa(id: Int) {
        val estado = _uiState.value
        val form = estado.nuevaEmpresa
        if (!form.visible || form.guardando || estado.tecnicos.none { it.idUsuario == id }) return
        _uiState.value = estado.copy(
            nuevaEmpresa = form.copy(idTecnico = id, errorTecnico = null, error = null)
        )
    }

    fun crearEmpresa() {
        val estado = _uiState.value
        val form = estado.nuevaEmpresa
        if (!form.visible || form.guardando) return

        val tecnico = estado.tecnicos.firstOrNull { it.idUsuario == form.idTecnico }
        val validado = form.copy(
            errores = validarEmpresa(form.valores),
            errorTecnico = if (tecnico == null) "Elige el técnico que atenderá a la empresa" else null,
            intentoEnviar = true,
            error = null
        )
        if (validado.errores.isNotEmpty() || tecnico == null || estado.cargando) {
            _uiState.value = estado.copy(nuevaEmpresa = validado)
            return
        }

        val solicitud = ValidacionEmpresa.clienteDesde(validado.valores, validado.idSolicitud)
        val correo = solicitud.correo

        _uiState.value = estado.copy(nuevaEmpresa = validado.copy(guardando = true))
        viewModelScope.launch {
            when (val resultado = repository.crearCliente(solicitud)) {
                is ResultadoRemoto.Exito -> {
                    val empresa = resultado.datos.usuario
                    val asignacion = repository.crearAsignacion(empresa, tecnico)
                    val actual = _uiState.value
                    _uiState.value = actual.copy(
                        empresas = (actual.empresas.filterNot { it.idUsuario == empresa.idUsuario } + empresa)
                            .sortedBy { it.nombre.lowercase() },
                        solicitudes = actual.solicitudes.filterNot { it.idSolicitud == validado.idSolicitud },
                        asignaciones = when (asignacion) {
                            is ResultadoRemoto.Exito -> agregarAsignacion(actual.asignaciones, asignacion.datos)
                            is ResultadoRemoto.Error -> actual.asignaciones
                        },
                        nuevaEmpresa = NuevaEmpresaFormState(),
                        resultadoEmpresa = ResultadoEmpresaUiState(
                            nombre = empresa.nombre,
                            tecnicoAsignado = tecnico.nombre.takeIf { asignacion is ResultadoRemoto.Exito },
                            correoDestino = correo,
                            errorAsignacion = (asignacion as? ResultadoRemoto.Error)?.mensaje
                        )
                    )
                    messages.confirmar(
                        if (validado.idSolicitud != null) "Solicitud aprobada\n${empresa.nombre}"
                        else "Empresa creada\n${empresa.nombre}"
                    )
                }
                is ResultadoRemoto.Error -> _uiState.value = _uiState.value.copy(
                    nuevaEmpresa = validado.copy(error = resultado.mensaje)
                )
            }
        }
    }

    fun cerrarResultadoEmpresa() {
        _uiState.value = _uiState.value.copy(resultadoEmpresa = null)
    }

    private fun validarEmpresa(valores: Map<CampoEmpresa, String>): Map<CampoEmpresa, String> =
        ValidacionEmpresa.errores(valores)

    fun abrirEmpresa(idCliente: Int) {
        val estado = _uiState.value
        if (!puedeAbrirFormulario(estado)) return
        val empresa = estado.empresas.firstOrNull { it.idUsuario == idCliente } ?: return
        _uiState.value = estado.copy(detalle = EmpresaDetalleUiState(empresa))
        cargarDetalle()
    }

    fun cerrarEmpresa() {
        val estado = _uiState.value
        if (estado.instalacionForm.guardando || estado.equipoForm.guardando || estado.detalle?.guardandoAsignacion == true) return
        cargaDetalle?.cancel()
        cargaDetalle = null
        _uiState.value = estado.copy(
            detalle = null,
            instalacionForm = InstalacionFormState(),
            equipoForm = EquipoFormState()
        )
    }

    fun recargarDetalle() {
        val estado = _uiState.value
        val detalle = estado.detalle ?: return
        if (detalle.cargando || estado.instalacionForm.visible || estado.equipoForm.visible) return
        cargarDetalle()
    }

    private fun cargarDetalle() {
        val estado = _uiState.value
        val detalle = estado.detalle ?: return
        val idCliente = detalle.empresa.idUsuario
        cargaDetalle?.cancel()
        _uiState.value = estado.copy(detalle = detalle.copy(cargando = true, error = null))

        cargaDetalle = viewModelScope.launch {
            val resultado = repository.instalacionesDeEmpresa(idCliente)
            ensureActive()
            when (resultado) {
                is ResultadoRemoto.Exito -> {
                    val subestaciones = resultado.datos.sortedBy { it.codigo }.map { instalacion ->
                        val equipos = repository.equiposDeInstalacion(instalacion.idInstalacion)
                        ensureActive()
                        when (equipos) {
                            is ResultadoRemoto.Exito -> SubestacionUiState(
                                instalacion = instalacion,
                                equipos = equipos.datos.sortedBy { it.tag }
                            )
                            is ResultadoRemoto.Error -> SubestacionUiState(
                                instalacion = instalacion,
                                errorEquipos = equipos.mensaje
                            )
                        }
                    }
                    actualizarDetalle(idCliente) { it.copy(subestaciones = subestaciones, cargando = false) }
                }
                is ResultadoRemoto.Error -> actualizarDetalle(idCliente) {
                    it.copy(cargando = false, error = resultado.mensaje)
                }
            }
        }
    }

    private fun actualizarDetalle(idCliente: Int, transformar: (EmpresaDetalleUiState) -> EmpresaDetalleUiState) {
        val estado = _uiState.value
        val detalle = estado.detalle?.takeIf { it.empresa.idUsuario == idCliente } ?: return
        _uiState.value = estado.copy(detalle = transformar(detalle))
    }

    fun asignarTecnico(idTecnico: Int) {
        val estado = _uiState.value
        val detalle = estado.detalle ?: return
        val empresa = detalle.empresa
        if (estado.cargando || detalle.guardandoAsignacion ||
            estado.asignaciones.any { it.idCliente == empresa.idUsuario && it.idTecnico == idTecnico }
        ) return
        val tecnico = estado.tecnicos.firstOrNull { it.idUsuario == idTecnico } ?: return
        _uiState.value = estado.copy(detalle = detalle.copy(guardandoAsignacion = true, errorAsignacion = null))

        viewModelScope.launch {
            when (val resultado = repository.crearAsignacion(empresa, tecnico)) {
                is ResultadoRemoto.Exito -> {
                    terminarAsignacion { agregarAsignacion(it, resultado.datos) }
                    messages.confirmar("Técnico asignado\n${tecnico.nombre} → ${empresa.nombre}")
                }
                is ResultadoRemoto.Error -> terminarAsignacion(resultado.mensaje)
            }
        }
    }

    fun quitarAsignacion(idAsignacion: Int) {
        val estado = _uiState.value
        val detalle = estado.detalle ?: return
        if (estado.cargando || detalle.guardandoAsignacion || estado.asignaciones.none {
                it.idAsignacion == idAsignacion && it.idCliente == detalle.empresa.idUsuario
            }
        ) return
        _uiState.value = estado.copy(detalle = detalle.copy(guardandoAsignacion = true, errorAsignacion = null))

        viewModelScope.launch {
            when (val resultado = repository.eliminarAsignacion(idAsignacion)) {
                is ResultadoRemoto.Exito -> {
                    terminarAsignacion { lista -> lista.filterNot { it.idAsignacion == idAsignacion } }
                    messages.confirmar("Asignación eliminada")
                }
                is ResultadoRemoto.Error -> terminarAsignacion(resultado.mensaje)
            }
        }
    }

    fun cambiarFechaVisita(idAsignacion: Int, fecha: LocalDate?) {
        val estado = _uiState.value
        val detalle = estado.detalle ?: return
        if (estado.cargando || detalle.guardandoAsignacion || estado.asignaciones.none {
                it.idAsignacion == idAsignacion && it.idCliente == detalle.empresa.idUsuario
            }
        ) return
        _uiState.value = estado.copy(detalle = detalle.copy(guardandoAsignacion = true, errorAsignacion = null))

        viewModelScope.launch {
            when (val resultado = repository.cambiarFechaVisita(idAsignacion, fecha)) {
                is ResultadoRemoto.Exito -> {
                    terminarAsignacion { agregarAsignacion(it, resultado.datos) }
                    messages.confirmar(if (fecha == null) "Fecha de visita quitada" else "Fecha de visita guardada")
                }
                is ResultadoRemoto.Error -> terminarAsignacion(resultado.mensaje)
            }
        }
    }

    private fun terminarAsignacion(
        error: String? = null,
        transformar: (List<AsignacionDto>) -> List<AsignacionDto> = { it }
    ) {
        val estado = _uiState.value
        _uiState.value = estado.copy(
            asignaciones = transformar(estado.asignaciones),
            detalle = estado.detalle?.copy(guardandoAsignacion = false, errorAsignacion = error)
        )
    }

    private fun agregarAsignacion(lista: List<AsignacionDto>, asignacion: AsignacionDto): List<AsignacionDto> =
        lista.filterNot { it.idAsignacion == asignacion.idAsignacion } + asignacion

    fun abrirNuevaSubestacion() {
        val estado = _uiState.value
        val detalle = estado.detalle ?: return
        if (detalle.cargando || estado.instalacionForm.visible || estado.equipoForm.visible) return
        _uiState.value = estado.copy(
            instalacionForm = InstalacionFormState(visible = true, idCliente = detalle.empresa.idUsuario)
        )
    }

    fun cerrarNuevaSubestacion() {
        val estado = _uiState.value
        if (estado.instalacionForm.guardando) return
        _uiState.value = estado.copy(instalacionForm = InstalacionFormState())
    }

    fun onSubestacionChange(campo: CampoInstalacion, valor: String) {
        val estado = _uiState.value
        val form = estado.instalacionForm
        if (!form.visible || form.guardando) return

        val filtrado = ValidacionInstalaciones.filtrarInstalacion(campo, if (campo == CampoInstalacion.CODIGO) valor.uppercase() else valor)
        _uiState.value = estado.copy(
            instalacionForm = form.copy(
                valores = form.valores + (campo to filtrado),
                errores = form.errores - campo,
                errorGeneral = null
            )
        )
    }

    fun guardarSubestacion() {
        val estado = _uiState.value
        val form = estado.instalacionForm
        val idEmpresa = form.idCliente ?: return
        if (!form.visible || form.guardando || estado.detalle?.empresa?.idUsuario != idEmpresa) return

        val errores = ValidacionInstalaciones.erroresInstalacion(form.valores)
        if (errores.isNotEmpty()) {
            _uiState.value = estado.copy(instalacionForm = form.copy(errores = errores, errorGeneral = null))
            return
        }

        val solicitud = ValidacionInstalaciones.solicitudInstalacion(idEmpresa, form.valores)
        _uiState.value = estado.copy(
            instalacionForm = form.copy(errores = emptyMap(), errorGeneral = null, guardando = true)
        )
        viewModelScope.launch {
            when (val resultado = repository.crearInstalacion(solicitud)) {
                is ResultadoRemoto.Exito -> {
                    _uiState.value = _uiState.value.copy(instalacionForm = InstalacionFormState())
                    cargarDetalle()
                    messages.confirmar("Subestación registrada\n${resultado.datos.codigo}")
                }
                is ResultadoRemoto.Error -> {
                    val actual = _uiState.value
                    _uiState.value = actual.copy(
                        instalacionForm = actual.instalacionForm.copy(guardando = false, errorGeneral = resultado.mensaje)
                    )
                }
            }
        }
    }

    fun abrirNuevoEquipo(idInstalacion: Int) {
        val estado = _uiState.value
        val detalle = estado.detalle ?: return
        if (detalle.cargando || estado.instalacionForm.visible || estado.equipoForm.visible ||
            detalle.subestaciones.none { it.instalacion.idInstalacion == idInstalacion }
        ) return
        _uiState.value = estado.copy(
            equipoForm = EquipoFormState(
                visible = true,
                idInstalacion = idInstalacion,
                errorGeneral = if (estado.tipos.isEmpty()) "No hay tipos de equipo disponibles. Recarga la pestaña Empresas." else null
            )
        )
    }

    fun cerrarNuevoEquipo() {
        val estado = _uiState.value
        if (estado.equipoForm.guardando) return
        _uiState.value = estado.copy(equipoForm = EquipoFormState())
    }

    fun elegirTipoEquipo(id: Int) {
        val estado = _uiState.value
        val form = estado.equipoForm
        if (!form.visible || form.guardando || estado.tipos.none { it.id == id }) return
        _uiState.value = estado.copy(equipoForm = form.copy(idTipoEquipo = id, errorGeneral = null))
    }

    fun onEquipoChange(campo: CampoEquipo, valor: String) {
        val estado = _uiState.value
        val form = estado.equipoForm
        if (!form.visible || form.guardando) return

        val filtrado = ValidacionInstalaciones.filtrarEquipo(campo, valor)
        _uiState.value = estado.copy(
            equipoForm = form.copy(
                valores = form.valores + (campo to filtrado),
                errores = form.errores - campo,
                errorGeneral = null
            )
        )
    }

    fun guardarEquipo() {
        val estado = _uiState.value
        val form = estado.equipoForm
        val idInstalacion = form.idInstalacion ?: return
        if (!form.visible || form.guardando || estado.detalle == null) return

        val errores = ValidacionInstalaciones.erroresEquipo(form.valores)
        val idTipo = form.idTipoEquipo?.takeIf { id -> estado.tipos.any { it.id == id } }
        if (errores.isNotEmpty() || idTipo == null) {
            _uiState.value = estado.copy(
                equipoForm = form.copy(
                    errores = errores,
                    errorGeneral = when {
                        estado.tipos.isEmpty() -> "No hay tipos de equipo disponibles. Recarga la pestaña Empresas."
                        idTipo == null -> "Elige el tipo de equipo"
                        else -> null
                    }
                )
            )
            return
        }

        val solicitud = ValidacionInstalaciones.solicitudEquipo(idTipo, form.valores)
        _uiState.value = estado.copy(
            equipoForm = form.copy(errores = emptyMap(), errorGeneral = null, guardando = true)
        )
        viewModelScope.launch {
            when (val resultado = repository.crearEquipo(idInstalacion, solicitud)) {
                is ResultadoRemoto.Exito -> {
                    _uiState.value = _uiState.value.copy(equipoForm = EquipoFormState())
                    cargarDetalle()
                    messages.confirmar("Equipo registrado\n${resultado.datos.tag}")
                }
                is ResultadoRemoto.Error -> {
                    val actual = _uiState.value
                    _uiState.value = actual.copy(
                        equipoForm = actual.equipoForm.copy(guardando = false, errorGeneral = resultado.mensaje)
                    )
                }
            }
        }
    }
}
