package com.example.app_induztek.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app_induztek.data.local.entities.EmpresaAsignadaEntity
import com.example.app_induztek.data.local.entities.EquipoEntity
import com.example.app_induztek.data.local.entities.EstadoInspeccion
import com.example.app_induztek.data.local.entities.InspeccionEntity
import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import com.example.app_induztek.data.local.entities.InstalacionEntity
import com.example.app_induztek.data.local.entities.TipoEquipoEntity
import com.example.app_induztek.data.repository.InspeccionRepository
import com.example.app_induztek.di.SessionManager
import com.example.app_induztek.di.UserMessages
import com.example.app_induztek.ui.util.CampoMedicion
import com.example.app_induztek.ui.util.ReglasMedicion
import com.example.app_induztek.ui.util.ValidacionInstalaciones
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class InspeccionUiState(
    val inspeccion: InspeccionEntity? = null,
    val equipos: List<InspeccionEquipoEntity> = emptyList(),
    val subestaciones: List<InstalacionEntity> = emptyList(),
    val equiposExistentes: List<EquipoEntity> = emptyList(),
    val tipos: List<TipoEquipoEntity> = emptyList(),
    val paso: Int = 1,
    val equipoActual: Int = 0,
    val formEquipo: EquipoFormState = EquipoFormState(),
    val editandoEquipoId: Int? = null,
    val erroresSubestacion: Map<CampoInstalacion, String> = emptyMap(),
    val mostrarErroresMedicion: Boolean = false,
    val errorPaso: String? = null,
    val modoCorreccion: Boolean = false,
    val volverAResumen: Boolean = false
) {
    val subestacionSoloLectura: Boolean
        get() = modoCorreccion && inspeccion?.id_instalacion_servidor != null && inspeccion.subestacion_nueva

    fun equipoSoloLectura(e: InspeccionEquipoEntity): Boolean =
        modoCorreccion && (e.id_equipo_servidor != null && e.es_nuevo || e.id_protocolo_local != null)
}

@OptIn(ExperimentalCoroutinesApi::class)
class InspeccionViewModel(
    private val inspecciones: InspeccionRepository,
    private val session: SessionManager,
    private val messages: UserMessages,
    private val programarEnvio: () -> Unit
) : ViewModel() {

    private val _abierta = MutableStateFlow<Int?>(null)
    val abierta: StateFlow<Int?> = _abierta.asStateFlow()

    private val _estado = MutableStateFlow(InspeccionUiState())
    val estado: StateFlow<InspeccionUiState> = _estado.asStateFlow()

    private val acciones = Mutex()

    private data class Datos(
        val inspeccion: InspeccionEntity?,
        val equipos: List<InspeccionEquipoEntity>,
        val subestaciones: List<InstalacionEntity>,
        val existentes: List<EquipoEntity>,
        val tipos: List<TipoEquipoEntity>
    )

    private data class Falla(val mensaje: String, val indiceEquipo: Int? = null)

    init {
        viewModelScope.launch {
            _abierta.flatMapLatest { id ->
                if (id == null) emptyFlow()
                else observarDatos(id).map { id to it }
            }.collect { (id, datos) ->
                if (_abierta.value != id) return@collect
                val i = datos.inspeccion
                if (i == null || i.id_tecnico != session.user.value?.id_usuario || !i.editable()) {
                    cerrarInterno()
                    return@collect
                }
                _estado.update { ui ->
                    ui.copy(
                        inspeccion = i,
                        equipos = datos.equipos,
                        subestaciones = datos.subestaciones,
                        equiposExistentes = datos.existentes,
                        tipos = datos.tipos,
                        equipoActual = ui.equipoActual.coerceIn(0, datos.equipos.lastIndex.coerceAtLeast(0)),
                        modoCorreccion = i.enCorreccion()
                    )
                }
            }
        }

        viewModelScope.launch {
            session.user.map { it?.id_usuario }.distinctUntilChanged().collect { id ->
                val propietario = _estado.value.inspeccion?.id_tecnico
                if (id == null || propietario != null && propietario != id) cerrarInterno()
            }
        }
    }

    fun iniciar(empresa: EmpresaAsignadaEntity) = ejecutar { idTecnico ->
        val borrador = inspecciones.borrador(idTecnico).first()
        if (borrador != null) abrir(borrador)
        else crearYAbir(idTecnico, empresa)
    }

    fun descartarEIniciar(empresa: EmpresaAsignadaEntity) = ejecutar { idTecnico ->
        val borrador = inspecciones.borrador(idTecnico).first()
        if (session.user.value?.id_usuario != idTecnico) return@ejecutar
        if (borrador != null) {
            inspecciones.descartar(borrador.id_inspeccion)
            if (_abierta.value == borrador.id_inspeccion) cerrarInterno()
        }
        crearYAbir(idTecnico, empresa)
    }

    fun continuar() = ejecutar { idTecnico ->
        inspecciones.borrador(idTecnico).first()?.let(::abrir)
    }

    fun revisar(idInspeccion: Int) = ejecutar { idTecnico ->
        val i = inspecciones.obtener(idInspeccion) ?: return@ejecutar
        if (i.id_tecnico == idTecnico && i.enCorreccion()) abrir(i)
    }

    fun cerrar() {
        viewModelScope.launch {
            acciones.withLock { cerrarInterno() }
        }
    }

    fun atras() = conInspeccion { i ->
        val ui = _estado.value
        when {
            ui.volverAResumen -> mover(i, 7)
            ui.paso == 3 && ui.equipoActual > 0 -> mover(i, 3, ui.equipoActual - 1)
            ui.paso > 1 -> mover(i, ui.paso - 1)
            else -> cerrarInterno()
        }
    }

    fun siguiente() = conInspeccion { i ->
        val ui = _estado.value
        if (ui.paso == 7) return@conInspeccion

        val equipos = inspecciones.listaEquipos(i.id_inspeccion)
        if (ui.paso == 3 && ui.volverAResumen) {
            val actual = equipos.getOrNull(ui.equipoActual)
            if (actual == null || ReglasMedicion.completo(actual)) mover(i, 7)
            else mover(i, 3, ui.equipoActual, Falla(ERROR_MEDICIONES))
            return@conInspeccion
        }
        if (ui.paso == 3) {
            val indice = ui.equipoActual.coerceAtMost(equipos.lastIndex.coerceAtLeast(0))
            val actual = equipos.getOrNull(indice)
            when {
                actual == null || !ReglasMedicion.completo(actual) ->
                    mover(i, 3, indice, Falla(ERROR_MEDICIONES))
                indice < equipos.lastIndex -> mover(i, 3, indice + 1)
                else -> {
                    val falla = validarPaso(i, 3, equipos)
                    if (falla != null) mover(i, 3, falla.indiceEquipo, falla)
                    else mover(i, 4)
                }
            }
            return@conInspeccion
        }

        val falla = validarPaso(i, ui.paso, equipos)
        if (falla != null) mover(i, ui.paso, falla = falla)
        else mover(i, ui.paso + 1, if (ui.paso == 2) 0 else null)
    }

    fun elegirSubestacion(idInstalacion: Int) = conInspeccion { i ->
        if (i.subestacionBloqueada()) return@conInspeccion
        if (inspecciones.subestacionesDeEmpresa(i.id_cliente, i.id_tecnico).first().none {
                it.id_instalacion == idInstalacion
            }
        ) return@conInspeccion

        val cambio = i.subestacion_nueva || i.id_instalacion_servidor != idInstalacion
        cambiarSubestacion(
            i,
            i.copy(
                subestacion_nueva = false,
                id_instalacion_servidor = idInstalacion,
                sub_codigo = "",
                sub_nombre = "",
                sub_ubicacion = "",
                sub_observaciones = ""
            ),
            quitarExistentes = cambio
        )
    }

    fun usarNuevaSubestacion() = conInspeccion { i ->
        if (i.subestacionBloqueada()) return@conInspeccion
        cambiarSubestacion(
            i,
            i.copy(subestacion_nueva = true, id_instalacion_servidor = null),
            quitarExistentes = true
        )
    }

    fun onSubestacionChange(campo: CampoInstalacion, valor: String) = conInspeccion { i ->
        if (i.subestacionBloqueada()) return@conInspeccion
        val actualizada = when (campo) {
            CampoInstalacion.CODIGO -> i.copy(sub_codigo = valor.uppercase())
            CampoInstalacion.NOMBRE -> i.copy(sub_nombre = valor)
            CampoInstalacion.UBICACION -> i.copy(sub_ubicacion = valor)
            CampoInstalacion.OBSERVACIONES -> i.copy(sub_observaciones = valor)
        }
        inspecciones.guardar(actualizada)
        actualizarUi(i) { it.copy(erroresSubestacion = it.erroresSubestacion - campo) }
    }

    fun marcarEquipoExistente(equipo: EquipoEntity, marcado: Boolean) = conInspeccion { i ->
        val equipos = inspecciones.listaEquipos(i.id_inspeccion)
        val seleccionado = equipos.firstOrNull { !it.es_nuevo && it.id_equipo_servidor == equipo.id_equipo }
        if (!marcado) {
            if (seleccionado != null && !i.equipoBloqueado(seleccionado)) {
                inspecciones.quitarEquipo(seleccionado)
                actualizarUi(i) { it.copy(errorPaso = null) }
            }
            return@conInspeccion
        }

        if (seleccionado != null || i.instalacionExistente() != equipo.id_instalacion) return@conInspeccion
        if (equipos.size >= MAX_EQUIPOS) {
            actualizarUi(i) { it.copy(errorPaso = ERROR_MAX_EQUIPOS) }
            return@conInspeccion
        }
        inspecciones.agregarEquipo(
            InspeccionEquipoEntity(
                id_inspeccion = i.id_inspeccion,
                orden = siguienteOrden(equipos),
                es_nuevo = false,
                id_equipo_servidor = equipo.id_equipo,
                id_tipo_equipo = equipo.id_tipo_equipo,
                tag = equipo.tag,
                marca = equipo.marca,
                modelo = equipo.modelo,
                numero_serie = equipo.numero_serie,
                anio_fabricacion = equipo.anio_fabricacion,
                potencia_kva = equipo.potencia_kva,
                tension_primaria_kv = equipo.tension_primaria_kv,
                tension_secundaria_kv = equipo.tension_secundaria_kv,
                corriente_nominal_a = equipo.corriente_nominal_a,
                observaciones_equipo = equipo.observaciones
            )
        )
        actualizarUi(i) { it.copy(errorPaso = null) }
    }

    fun abrirNuevoEquipo() = conInspeccion { i ->
        if (inspecciones.listaEquipos(i.id_inspeccion).size >= MAX_EQUIPOS) {
            actualizarUi(i) { it.copy(errorPaso = ERROR_MAX_EQUIPOS) }
            return@conInspeccion
        }
        actualizarUi(i) {
            it.copy(
                formEquipo = EquipoFormState(visible = true, idInstalacion = i.instalacionExistente()),
                editandoEquipoId = null,
                errorPaso = null
            )
        }
    }

    fun editarEquipo(id: Int) = conEquipo(id) { i, equipo ->
        if (!equipo.es_nuevo) return@conEquipo
        actualizarUi(i) {
            it.copy(
                formEquipo = EquipoFormState(
                    visible = true,
                    idInstalacion = i.instalacionExistente(),
                    idTipoEquipo = equipo.id_tipo_equipo,
                    valores = mapOf(
                        CampoEquipo.TIPO_NUEVO to equipo.tipo_nuevo.orEmpty(),
                        CampoEquipo.TAG to equipo.tag,
                        CampoEquipo.MARCA to equipo.marca,
                        CampoEquipo.MODELO to equipo.modelo,
                        CampoEquipo.SERIE to equipo.numero_serie,
                        CampoEquipo.ANIO to equipo.anio_fabricacion?.toString().orEmpty(),
                        CampoEquipo.POTENCIA to equipo.potencia_kva?.toString().orEmpty(),
                        CampoEquipo.TENSION_PRIMARIA to equipo.tension_primaria_kv?.toString().orEmpty(),
                        CampoEquipo.TENSION_SECUNDARIA to equipo.tension_secundaria_kv?.toString().orEmpty(),
                        CampoEquipo.CORRIENTE to equipo.corriente_nominal_a?.toString().orEmpty(),
                        CampoEquipo.OBSERVACIONES to equipo.observaciones_equipo
                    )
                ),
                editandoEquipoId = equipo.id
            )
        }
    }

    fun quitarEquipo(id: Int) = conEquipo(id) { i, equipo ->
        inspecciones.quitarEquipo(equipo)
        actualizarUi(i) { ui ->
            if (ui.editandoEquipoId == id) ui.sinFormulario().copy(errorPaso = null)
            else ui.copy(errorPaso = null)
        }
    }

    fun elegirTipoEquipo(id: Int) {
        _estado.update {
            if (!it.formEquipo.visible) it
            else it.copy(formEquipo = it.formEquipo.copy(idTipoEquipo = id, errorGeneral = null))
        }
    }

    fun onEquipoChange(campo: CampoEquipo, valor: String) {
        _estado.update {
            if (!it.formEquipo.visible) it
            else it.copy(
                formEquipo = it.formEquipo.copy(
                    valores = it.formEquipo.valores + (campo to ValidacionInstalaciones.filtrarEquipo(campo, valor)),
                    errores = it.formEquipo.errores - campo
                )
            )
        }
    }

    fun cerrarFormEquipo() = conInspeccion { i ->
        actualizarUi(i) { it.sinFormulario() }
    }

    fun guardarEquipo() = conInspeccion { i ->
        val ui = _estado.value
        val form = ui.formEquipo
        if (!form.visible) return@conInspeccion

        val equipos = inspecciones.listaEquipos(i.id_inspeccion)
        val anterior = equipos.firstOrNull { it.id == ui.editandoEquipoId }
        if (ui.editandoEquipoId != null &&
            (anterior == null || !anterior.es_nuevo || i.equipoBloqueado(anterior))
        ) return@conInspeccion

        val valores = form.valores
        val errores = ValidacionInstalaciones.erroresEquipo(valores).toMutableMap()
        val idTipo = form.idTipoEquipo
        val errorGeneral = when {
            idTipo == null -> "Elige el tipo de equipo"
            anterior == null && equipos.size >= MAX_EQUIPOS -> ERROR_MAX_EQUIPOS
            else -> null
        }
        val otros = equipos.filterNot { it.id == anterior?.id }
        val tag = valores[CampoEquipo.TAG].orEmpty().trim()
        val serie = valores[CampoEquipo.SERIE].orEmpty().trim()
        val existentes = i.instalacionExistente()?.let { inspecciones.equiposDeSubestacion(it).first() }.orEmpty()

        if (tag.isNotEmpty() && (existentes.any { coincide(tag, it.tag) } || otros.any { coincide(tag, it.tag) })) {
            errores[CampoEquipo.TAG] = "Ese TAG ya está en esta subestación"
        }
        if (serie.isNotEmpty() &&
            (otros.any { coincide(serie, it.numero_serie) } ||
                ((anterior == null || !coincide(serie, anterior.numero_serie)) &&
                    inspecciones.existeSerieEnEmpresa(i.id_cliente, serie)))
        ) {
            errores[CampoEquipo.SERIE] = "Esa serie ya está registrada en esta empresa"
        }

        var idTipoFinal = idTipo
        var tipoNuevo: String? = null
        if (idTipo == TIPO_EQUIPO_NUEVO) {
            val nombre = valores[CampoEquipo.TIPO_NUEVO].orEmpty().trim().replace(Regex("\\s+"), " ")
            val existente = ui.tipos.firstOrNull { it.nombre.equals(nombre, ignoreCase = true) }
            when {
                nombre.length < 2 -> errores[CampoEquipo.TIPO_NUEVO] = "Escribe el tipo de equipo"
                existente != null -> idTipoFinal = existente.id_tipo_equipo
                else -> tipoNuevo = nombre
            }
        }

        if (errores.isNotEmpty() || errorGeneral != null || idTipoFinal == null) {
            actualizarUi(i) { it.copy(formEquipo = form.copy(errores = errores, errorGeneral = errorGeneral)) }
            return@conInspeccion
        }

        if (!sigueAbierta(i)) return@conInspeccion
        val dto = ValidacionInstalaciones.solicitudEquipo(idTipoFinal, valores)
        val base = anterior ?: InspeccionEquipoEntity(
            id_inspeccion = i.id_inspeccion,
            orden = siguienteOrden(equipos),
            es_nuevo = true,
            id_tipo_equipo = idTipoFinal,
            tag = dto.tag,
            marca = dto.marca,
            modelo = dto.modelo,
            numero_serie = dto.numeroSerie
        )
        val actualizado = base.copy(
            id_tipo_equipo = dto.idTipoEquipo,
            tag = dto.tag,
            marca = dto.marca,
            modelo = dto.modelo,
            numero_serie = dto.numeroSerie,
            anio_fabricacion = dto.anioFabricacion,
            potencia_kva = dto.potenciaKva,
            tension_primaria_kv = dto.tensionPrimariaKv,
            tension_secundaria_kv = dto.tensionSecundariaKv,
            corriente_nominal_a = dto.corrienteNominalA,
            observaciones_equipo = dto.observaciones.orEmpty(),
            error = null,
            tipo_nuevo = tipoNuevo
        )
        if (anterior == null) inspecciones.agregarEquipo(actualizado)
        else inspecciones.guardarEquipo(actualizado)
        actualizarUi(i) { it.sinFormulario().copy(errorPaso = null) }
    }

    fun editarMedicionesDesdeResumen(indice: Int) = conInspeccion { i ->
        if (indice !in inspecciones.listaEquipos(i.id_inspeccion).indices) return@conInspeccion
        actualizarUi(i) {
            it.copy(paso = 3, equipoActual = indice, volverAResumen = true, mostrarErroresMedicion = false, errorPaso = null)
        }
    }

    fun irAEquipo(indice: Int) = conInspeccion { i ->
        if (indice !in inspecciones.listaEquipos(i.id_inspeccion).indices) return@conInspeccion
        actualizarUi(i) {
            it.copy(equipoActual = indice, mostrarErroresMedicion = false, errorPaso = null)
        }
    }

    fun onMedicionChange(id: Int, campo: CampoMedicion, valor: String) = conEquipo(id) { _, equipo ->
        val filtrado = ReglasMedicion.filtrar(campo, valor)
        inspecciones.guardarEquipo(ReglasMedicion.conValor(equipo, campo, filtrado))
    }

    fun onComentarioChange(id: Int, valor: String) = conEquipo(id) { _, equipo ->
        inspecciones.guardarEquipo(equipo.copy(comentario = valor.take(200)))
    }

    fun onUbicacion(lat: Double, lon: Double, precision: Float) = conInspeccion { i ->
        inspecciones.guardar(i.copy(latitud = lat, longitud = lon, precision_m = precision))
    }

    fun onFoto(id: Int, ruta: String) = conEquipo(id) { _, equipo ->
        if (ruta.isBlank() || ruta == equipo.foto_path) return@conEquipo
        inspecciones.guardarEquipo(equipo.copy(foto_path = ruta))
        inspecciones.borrarFoto(equipo.foto_path)
    }

    fun quitarFoto(id: Int) = conEquipo(id) { _, equipo ->
        if (equipo.foto_path == null) return@conEquipo
        inspecciones.guardarEquipo(equipo.copy(foto_path = null))
        inspecciones.borrarFoto(equipo.foto_path)
    }

    fun finalizar() = conInspeccion { i ->
        val equipos = inspecciones.listaEquipos(i.id_inspeccion)
        for (paso in 1..6) {
            val falla = validarPaso(i, paso, equipos)
            if (falla != null) {
                mover(i, paso, falla.indiceEquipo, falla)
                return@conInspeccion
            }
        }
        if (!sigueAbierta(i)) return@conInspeccion

        val mensaje = if (i.enCorreccion()) {
            inspecciones.reintentar(i.id_inspeccion)
            "Inspección corregida\nSe enviará sola cuando haya señal"
        } else {
            inspecciones.finalizar(i.id_inspeccion)
            "Inspección guardada\nSe enviará sola cuando haya señal"
        }
        if (session.user.value?.id_usuario == i.id_tecnico) messages.confirmar(mensaje)
        if (_abierta.value == i.id_inspeccion) cerrarInterno()
        programarEnvio()
    }

    private fun observarDatos(id: Int): Flow<Datos> {
        val inspeccion = inspecciones.observar(id)
        val subestaciones = inspeccion.map { it?.let { i -> i.id_cliente to i.id_tecnico } }.distinctUntilChanged().flatMapLatest { par ->
            if (par == null) flowOf(emptyList()) else inspecciones.subestacionesDeEmpresa(par.first, par.second)
        }
        val existentes = inspeccion.map { it?.instalacionExistente() }.distinctUntilChanged().flatMapLatest { instalacion ->
            if (instalacion == null) flowOf(null to emptyList<EquipoEntity>())
            else inspecciones.equiposDeSubestacion(instalacion).map { instalacion to it }
        }
        return combine(inspeccion, inspecciones.equipos(id), subestaciones, existentes, inspecciones.tiposEquipo()) {
                i, equipos, subs, (instalacion, lista), tipos ->
            Datos(i, equipos, subs, if (i?.instalacionExistente() == instalacion) lista else emptyList(), tipos)
        }
    }

    private suspend fun validarPaso(
        i: InspeccionEntity,
        paso: Int,
        equipos: List<InspeccionEquipoEntity>
    ): Falla? = when (paso) {
        1 -> validarSubestacion(i)
        2 -> when {
            equipos.isEmpty() -> Falla("Agrega al menos un equipo")
            equipos.size > MAX_EQUIPOS -> Falla(ERROR_MAX_EQUIPOS)
            else -> null
        }
        3 -> {
            val incompleto = equipos.indexOfFirst { !ReglasMedicion.completo(it) }
            if (incompleto >= 0) Falla(ERROR_MEDICIONES, incompleto) else null
        }
        5 -> if (i.latitud != null && i.longitud != null && i.precision_m?.let { it <= 100f } == true) {
            null
        } else {
            Falla("Marca tu ubicación con una precisión de 100 m o menos")
        }
        6 -> {
            val sinFoto = equipos.filter { it.foto_path.isNullOrBlank() }
            if (sinFoto.isEmpty()) null else Falla("Falta la foto de: ${sinFoto.joinToString(", ") { it.tag }}")
        }
        else -> null
    }

    private suspend fun validarSubestacion(i: InspeccionEntity): Falla? {
        if (!i.subestacion_nueva || i.subestacionBloqueada()) {
            actualizarUi(i) { it.copy(erroresSubestacion = emptyMap()) }
            return if (i.id_instalacion_servidor != null) null
            else Falla("Elige una subestación o ingresa una nueva")
        }

        val valores = mapOf(
            CampoInstalacion.CODIGO to i.sub_codigo,
            CampoInstalacion.NOMBRE to i.sub_nombre,
            CampoInstalacion.UBICACION to i.sub_ubicacion,
            CampoInstalacion.OBSERVACIONES to i.sub_observaciones
        )
        val errores = ValidacionInstalaciones.erroresInstalacion(valores).toMutableMap()
        if (i.sub_codigo.isNotBlank() && inspecciones.subestacionesDeEmpresa(i.id_cliente, i.id_tecnico).first().any {
                coincide(i.sub_codigo, it.codigo)
            }
        ) {
            errores[CampoInstalacion.CODIGO] = "Ese código ya existe en esta empresa; elígela de la lista"
        }
        actualizarUi(i) { it.copy(erroresSubestacion = errores) }
        return if (errores.isEmpty()) null else Falla("Revisa los datos de la subestación")
    }

    private suspend fun cambiarSubestacion(
        actual: InspeccionEntity,
        nueva: InspeccionEntity,
        quitarExistentes: Boolean
    ) {
        val quitar = if (quitarExistentes) {
            inspecciones.listaEquipos(actual.id_inspeccion).filterNot { it.es_nuevo }
        } else {
            emptyList()
        }
        if (quitar.any { actual.equipoBloqueado(it) } || !sigueAbierta(actual)) return

        inspecciones.guardarCambioSubestacion(nueva, quitar)
        actualizarUi(actual) {
            it.sinFormulario().copy(erroresSubestacion = emptyMap(), errorPaso = null)
        }
    }

    private suspend fun mover(i: InspeccionEntity, paso: Int, indice: Int? = null, falla: Falla? = null) {
        if (!sigueAbierta(i)) return
        if (!i.enCorreccion() && i.paso_actual != paso) {
            inspecciones.guardar(i.copy(paso_actual = paso))
        }
        actualizarUi(i) {
            it.copy(
                paso = paso,
                equipoActual = indice ?: it.equipoActual,
                mostrarErroresMedicion = paso == 3 && falla != null,
                errorPaso = falla?.mensaje,
                volverAResumen = it.volverAResumen && paso == 3
            )
        }
    }

    private suspend fun crearYAbir(idTecnico: Int, empresa: EmpresaAsignadaEntity) {
        if (session.user.value?.id_usuario != idTecnico) return
        val id = inspecciones.iniciar(idTecnico, empresa)
        inspecciones.obtener(id)?.let(::abrir)
    }

    private fun abrir(i: InspeccionEntity) {
        if (session.user.value?.id_usuario != i.id_tecnico || !i.editable()) return
        val inicio = if (i.enCorreccion()) i.paso_error ?: 1 else i.paso_actual
        _estado.value = InspeccionUiState(
            inspeccion = i,
            paso = inicio.coerceIn(1, 7),
            modoCorreccion = i.enCorreccion()
        )
        _abierta.value = i.id_inspeccion
    }

    private fun cerrarInterno() {
        _abierta.value = null
        _estado.value = InspeccionUiState()
    }

    private fun ejecutar(accion: suspend (Int) -> Unit) {
        val idTecnico = session.user.value?.id_usuario ?: return
        viewModelScope.launch {
            acciones.withLock {
                if (session.user.value?.id_usuario != idTecnico) return@withLock
                try {
                    accion(idTecnico)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (session.user.value?.id_usuario == idTecnico) {
                        messages.show("No se pudo completar la acción. Inténtalo de nuevo.")
                    }
                }
            }
        }
    }

    private fun conInspeccion(accion: suspend (InspeccionEntity) -> Unit) {
        val id = _abierta.value ?: return
        ejecutar { idTecnico ->
            if (_abierta.value != id) return@ejecutar
            val i = inspecciones.obtener(id) ?: return@ejecutar
            if (i.id_tecnico == idTecnico && i.editable() && sigueAbierta(i)) accion(i)
        }
    }

    private fun conEquipo(id: Int, accion: suspend (InspeccionEntity, InspeccionEquipoEntity) -> Unit) =
        conInspeccion { i ->
            val e = inspecciones.listaEquipos(i.id_inspeccion).firstOrNull { it.id == id } ?: return@conInspeccion
            if (!i.equipoBloqueado(e) && sigueAbierta(i)) accion(i, e)
        }

    private fun actualizarUi(i: InspeccionEntity, cambio: (InspeccionUiState) -> InspeccionUiState) {
        if (sigueAbierta(i)) _estado.update(cambio)
    }

    private fun sigueAbierta(i: InspeccionEntity): Boolean =
        _abierta.value == i.id_inspeccion && session.user.value?.id_usuario == i.id_tecnico

    private fun InspeccionEntity.enCorreccion(): Boolean = estado == EstadoInspeccion.CON_ERROR

    private fun InspeccionEntity.editable(): Boolean = estado == EstadoInspeccion.BORRADOR || enCorreccion()

    private fun InspeccionEntity.instalacionExistente(): Int? =
        id_instalacion_servidor.takeUnless { subestacion_nueva }

    private fun InspeccionEntity.subestacionBloqueada(): Boolean =
        enCorreccion() && subestacion_nueva && id_instalacion_servidor != null

    private fun InspeccionEntity.equipoBloqueado(e: InspeccionEquipoEntity): Boolean =
        enCorreccion() && (e.id_equipo_servidor != null && e.es_nuevo || e.id_protocolo_local != null)

    private fun InspeccionUiState.sinFormulario(): InspeccionUiState =
        copy(formEquipo = EquipoFormState(), editandoEquipoId = null)

    private fun siguienteOrden(equipos: List<InspeccionEquipoEntity>): Int =
        (equipos.maxOfOrNull { it.orden } ?: 0) + 1

    private fun coincide(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

    private companion object {
        const val MAX_EQUIPOS = 20
        const val ERROR_MAX_EQUIPOS = "Puedes agregar hasta 20 equipos"
        const val ERROR_MEDICIONES = "Completa las 6 mediciones con valores válidos"
    }
}
