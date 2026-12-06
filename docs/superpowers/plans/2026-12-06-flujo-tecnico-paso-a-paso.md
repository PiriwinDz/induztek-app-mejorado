# Flujo del técnico paso a paso: plan de implementación

> **Para quien lo ejecute:** se implementa en esta sesión, tarea por tarea (modo *Native*). Las tareas marcadas **[ChatGPT]** se encargan a `openai/gpt-6.2-sol` con razonamiento *high* mediante `delegar.py` (Tarea 0); Claude revisa, corrige, compila y prueba lo que vuelve antes de dejarlo en el proyecto. Los pasos usan casillas (`- [ ]`).

**Meta:** El técnico ve sus empresas de la semana y registra una inspección completa en 7 pasos, con y sin señal, que se envía sola al servidor. Los códigos y números de serie pasan a ser únicos por empresa.

**Arquitectura:**
- La inspección vive en tablas propias de Room hasta que el servidor confirma cada parte.
- Un trabajo de WorkManager envía, en orden, la subestación, los equipos, la conversión a `ProtocoloEntity` y el `sincronizarProtocolos` de hoy.
- El backend solo cambia en el servicio `instalaciones`: la migración V5, la regla por empresa y la fecha de visita.

**Tecnologías:**
- App: Kotlin, Compose, Material 3, Room 2.8.4, Retrofit y WorkManager (`androidx.work:work-runtime-ktx` 2.10.x).
- Backend: Spring Boot 4.1.2, Java 21, Flyway, JUnit 5, Mockito y JaCoCo.

**Diseño:** `docs/superpowers/specs/2026-12-06-flujo-tecnico-paso-a-paso-design.md`. Quien ejecute debe leer el diseño y este plan.

**Rutas:**
- App: `C:\Users\Admin\Desktop\induztek mejorado`. En este plan, `app/…` significa `app/src/main/java/com/example/app_induztek/…`.
- Backend: `D:\microservicios_induztek_mejorado\instalaciones`. En este plan, `inst/…` significa `src/main/java/cl/induztek/instalaciones/…`.

## Restricciones globales

- **Nada de commits ni push.** El usuario los pide de forma explícita cuando quiere.
- Sin comentarios en el código, sin atribución a Claude y con textos de la app en español chileno simple. No se usan términos técnicos como "SQLite" o "sincronizar base".
- **Las pruebas unitarias de la app siguen siendo 20.** Solo se adaptan las 3 de mediciones; no se agrega ninguna.
- Los microservicios deben mantener **80 % o más de cobertura de líneas** (JaCoCo) con `mvn -B -q verify`.
- **Maven local:** `export JAVA_HOME="C:/Program Files/Java/jdk-21.0.10"`, luego `/c/Users/Admin/.m2/wrapper/dists/apache-maven-3.9.15/0226a00282e400185496f3b60ec5a3f029cbdc6893912937d4876d57695224e1/bin/mvn.cmd`.
- **Gradle:** `cd "/c/Users/Admin/Desktop/induztek mejorado" && export JAVA_HOME="C:/Program Files/Java/jdk-21.0.10" && ./gradlew.bat testDebugUnitTest installDebug -q`.
- **La clave de OpenRouter va solo como variable de entorno en el comando**, nunca en archivos. La clave tiene un límite de USD 3: antes de cada encargo se revisa `GET /api/v1/key`. Si `limit_remaining` baja de 0,5, la tarea la programa Claude.
- **Reglas de medición:** umbral de temperatura `45.0` (alerta si es `>`); humedad entre `0.0` y `100.0`; resistencia `> 0` con prefijo `>` o `<` opcional. Las 6 mediciones son obligatorias.
- **Límites:**
  - de 1 a 20 equipos por inspección;
  - comentario de hasta 200 caracteres;
  - precisión del GPS de 100 m o menos;
  - una foto por equipo;
  - una sola inspección en `BORRADOR` por técnico.
- **Estados de la inspección:** `BORRADOR`, `POR_ENVIAR` y `CON_ERROR`.
- **Fecha de visita:** se envía como `yyyy-MM-dd` o `null`. "Esta semana" va de lunes a domingo, según la fecha del teléfono.

- **Sin informe**, por decisión del usuario. **Sí hay QA completa**, con Claude como tester: API contra Docker y emulador. Todo lo que falle se arregla y se vuelve a probar.

## Focos de revisión

Estos casos se revisan en el código y se prueban en la QA (Tarea 12):

1. **Dos equipos nuevos con el mismo TAG o la misma serie dentro de la misma inspección.** El paso 2 debe bloquearlo antes de enviar (Tarea 7).
2. **Se corta la señal justo después de que el servidor crea la subestación o un equipo, pero antes de que la app guarde el id.** El reintento debe adoptar lo ya creado, sin duplicar (Tarea 10).
3. **Hay una sesión de otro usuario abierta en el teléfono mientras quedan inspecciones del técnico por enviar.** No se envía nada con el token equivocado (Tarea 10).
4. **El token venció** (más de 8 h). La inspección queda `POR_ENVIAR` y no pasa a `CON_ERROR` (Tarea 10).
5. **Se instala la versión nueva sobre la base v8 con datos.** El SQL de `MIGRATION_8_9` debe calzar columna por columna con las entidades (Tarea 5).

---

### Tarea 0: Borrado de datos de prueba y herramienta de encargo

**Archivos:**
- Crear: `<scratchpad>/delegar.py`, en el scratchpad de la sesión, fuera del proyecto.

- [ ] **Paso 1: Contar las filas antes de borrar.** En `instalaciones`:
  ```sql
  SELECT (SELECT COUNT(*) FROM instalacion), (SELECT COUNT(*) FROM equipo), (SELECT COUNT(*) FROM visita);
  ```
  En `protocolos`:
  ```sql
  SELECT (SELECT COUNT(*) FROM protocolo), (SELECT COUNT(*) FROM medicion);
  ```
  - Esperado: `2 2 3` y `2 12`.
  - Si no coincide, **detenerse y avisar al usuario**.
- [ ] **Paso 2: Borrar en `instalaciones`.**
  ```sql
  DELETE FROM equipo; DELETE FROM visita; DELETE FROM instalacion;
  ```
- [ ] **Paso 3: Borrar en `protocolos`.**
  ```sql
  DELETE FROM medicion; DELETE FROM protocolo;
  ```
  Después, borrar los archivos de la carpeta de fotos del servicio `protocolos`. La ruta sale de la propiedad de fotos del servicio y del volumen en `docker-compose.yml`.
- [ ] **Paso 4: Verificar.** Los mismos conteos dan `0 0 0` y `0 0`, y `SELECT COUNT(*) FROM asignacion` da `7`.
- [ ] **Paso 5: Escribir `delegar.py`.**
  - Recibe `--encargo encargo.md`, `--contexto archivo...` y `--salida carpeta`.
  - Arma el prompt así: el encargo, luego cada archivo de contexto entre `=== ARCHIVO: ruta ===` y `=== FIN ===`, y al final la instrucción de responder **solo** con bloques `=== ARCHIVO: ruta ===` … `=== FIN ===`.
  - Llama a `https://openrouter.ai/api/v1/chat/completions` con:
    - `model: "openai/gpt-6.2-sol"`;
    - `reasoning: {"effort": "high"}`;
    - `usage: {"include": true}`;
    - timeout de 600 s.
  - Toma la clave de `OPENROUTER_API_KEY`.
  - Escribe cada bloque en `--salida/<ruta>` e imprime el costo.
  - **Nunca escribe en el proyecto.**
- [ ] **Paso 6: Probar.** Hacer un encargo mínimo ("devuelve `a.txt` con OK").
  Esperado: se crea `salida/a.txt` con `OK` y se imprime el costo.

### Tarea 1 [ChatGPT]: Códigos y números de serie únicos por empresa (backend)

**Archivos:**
- Crear: `src/main/resources/db/migration/V5__codigo_por_empresa_y_fecha_visita.sql`
- Modificar:
  - `inst/model/Instalacion.java`: quitar `unique = true` de `codigo`.
  - `inst/repository/InstalacionRepository.java`
  - `inst/repository/EquipoRepository.java`
  - `inst/service/InstalacionService.java`: dentro de `crearInstalacion` y `crearEquipo`.
- Pruebas: `src/test/java/cl/induztek/instalaciones/service/InstalacionServiceTest.java`

**Interfaces:**
- Produce `boolean existsByIdClienteAndCodigo(Long idCliente, String codigo)` en `InstalacionRepository`.
- Produce en `EquipoRepository`, con `@Query` que une `Equipo e, Instalacion i` por `e.idInstalacion = i.id`, filtra `i.idCliente = :idCliente` y compara `LOWER(TRIM(e.numeroSerie)) = LOWER(:serie)`:
  ```java
  boolean existsByClienteAndNumeroSerieNormalizado(@Param("idCliente") Long idCliente, @Param("serie") String serie)
  ```
- Se eliminan `existsByCodigo` y `existsByNumeroSerieNormalizado`.

- [ ] **Paso 1: Escribir la migración V5:**
  ```sql
  ALTER TABLE instalacion DROP INDEX uk_instalacion_codigo;
  ALTER TABLE instalacion ADD CONSTRAINT uk_instalacion_cliente_codigo UNIQUE (id_cliente, codigo);
  ALTER TABLE asignacion ADD COLUMN fecha_visita DATE NULL;
  ```
- [ ] **Paso 2: Ajustar las pruebas existentes y agregar las nuevas** en `InstalacionServiceTest`. Todas con `@DisplayName` en español.
  - Las 3 pruebas que hoy simulan `existsByCodigo` pasan a simular `existsByIdClienteAndCodigo(idCliente, "COD-x")`.
  - La que simula `existsByNumeroSerieNormalizado("sN123")` pasa a simular `existsByClienteAndNumeroSerieNormalizado(idClienteDeLaInstalacion, "sN123")`.
  - Nueva `crearInstalacionMismoCodigoOtraEmpresaSePermite`: `existsByIdClienteAndCodigo(20L, "SE-01")` devuelve `false`. Se espera que el DTO devuelto tenga el código `SE-01` y que se haya llamado a `save`.
  - Nueva `crearEquipoMismaSerieOtraEmpresaSePermite`: `existsByClienteAndNumeroSerieNormalizado(clienteDeLaInstalacion, serie)` devuelve `false`. Se espera que se llame a `save`.
  - En la prueba de conflicto de código, el mensaje esperado contiene `"en esta empresa"`. Lo mismo en la de serie.
- [ ] **Paso 3: Correr y ver que fallen.**
  `mvn -B -q -Dtest=InstalacionServiceTest test` → FALLA, porque no existen los métodos nuevos.
- [ ] **Paso 4: Implementar.**
  - `crearInstalacion` usa `existsByIdClienteAndCodigo(dto.getIdCliente(), codigo)`. El mensaje es `"Ya existe una instalación con el código " + codigo + " en esta empresa"`.
  - `crearEquipo` guarda el resultado de `instalacionVisible(...)` en `Instalacion instalacion` y usa `existsByClienteAndNumeroSerieNormalizado(instalacion.getIdCliente(), serie)`. El mensaje es `"Ya existe un equipo con el número de serie " + serie + " en esta empresa"`.
- [ ] **Paso 5: Verificar.** `mvn -B -q verify` en `instalaciones` → BUILD SUCCESS, con JaCoCo en 80 % o más.

### Tarea 2 [ChatGPT]: Fecha de visita en la asignación (backend)

**Archivos:**
- Crear: `inst/model/AsignacionFechaVisitaDTO.java`, con Lombok `@Data` y el campo `private LocalDate fechaVisita;`.
- Modificar:
  - `inst/model/Asignacion.java`: agregar `@Column(name = "fecha_visita") private LocalDate fechaVisita;`.
  - `inst/model/AsignacionDTO.java`: agregar `private String fechaVisita;`.
  - `inst/service/AsignacionService.java`
  - `inst/controller/AsignacionController.java`
- Pruebas: `AsignacionServiceTest.java` y `AsignacionControllerTest.java`.

**Interfaces:**
- Produce en `AsignacionService`:
  ```java
  public AsignacionDTO cambiarFechaVisita(Long id, LocalDate fecha, UsuarioToken usuario)
  ```
- Produce `PUT /asignaciones/{id}/fecha-visita`, con cuerpo `{"fechaVisita":"2026-12-08"}` o `{"fechaVisita":null}`, que responde `200` con un `AsignacionDTO`.
- `convertir` llena `fechaVisita` con `a.getFechaVisita() == null ? null : a.getFechaVisita().toString()`.

- [ ] **Paso 1: Escribir las pruebas** en `AsignacionServiceTest`:
  - `cambiarFechaVisitaOk`: el supervisor pone `LocalDate.now(ZoneId.of("America/Santiago")).plusDays(2)`. Se espera que `fechaVisita` sea igual a esa fecha `.toString()` y que se llame a `save`.
  - `cambiarFechaVisitaNullLaQuita`: se espera `fechaVisita` nulo.
  - `cambiarFechaVisitaPasadaEs400`: con `now().minusDays(1)` se lanza `SolicitudInvalidaException` con el mensaje `"La fecha de visita no puede ser anterior a hoy"`.
  - `cambiarFechaVisitaSoloSupervisor`: con el técnico se lanza `AccesoDenegadoException`.
  - `cambiarFechaVisitaNoExiste`: se lanza `RecursoNoEncontradoException` con `"Asignación no encontrada"`.
- [ ] **Paso 2: Escribir la prueba del controlador** en `AsignacionControllerTest`: `PUT /asignaciones/10/fecha-visita` responde `200` y el JSON trae `fechaVisita`.
- [ ] **Paso 3: Correr y ver que fallen.** `mvn -B -q -Dtest='Asignacion*Test' test` → FALLA.
- [ ] **Paso 4: Implementar.**
  - "Hoy" se calcula con `LocalDate.now(ZoneId.of("America/Santiago"))`.
  - El controlador sigue el patrón de `eliminar`: `@RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO)` y `@Operation`/`@ApiResponses` con 200, 400, 401, 403 y 404.
- [ ] **Paso 5: Verificar.** `mvn -B -q verify` → BUILD SUCCESS con 80 % o más.

### Tarea 3: Backend en Docker y pruebas de API

**Archivos:**
- Crear: `<scratchpad>/api_flujo_tecnico.py`, que usa los helpers de `api_base.py`.

- [ ] **Paso 1: Reconstruir.** `docker compose up --build -d instalaciones` en `D:\microservicios_induztek_mejorado`. Esperado: el log muestra `Successfully applied 1 migration … v5`.
- [ ] **Paso 2: Escribir y correr el script** con estos casos y su resultado esperado:

  | Caso | Esperado |
  |---|---|
  | "SE-01" en dos empresas | `201` y `201` |
  | Segunda "SE-01" en la misma empresa | `409` con "en esta empresa" |
  | Misma serie en subestaciones de dos empresas | `201` y `201` |
  | Misma serie dos veces en la misma empresa | `409` |
  | Supervisor pone una fecha | `200`, y la fecha aparece en `GET /tecnicos/{id}/empresas` |
  | Supervisor la cambia | `200` |
  | Supervisor la quita | `200` y `fechaVisita` nulo |
  | Fecha de ayer | `400` |
  | El técnico intenta poner una fecha | `403` |
  | Asignación `999999` | `404` |

  - Esperado: todos los casos OK.
  - Al terminar, el script borra lo que creó, con SQL por id.
- [ ] **Paso 3: Correr de nuevo los scripts anteriores** `api_solicitudes.py` (23) y `api_clave_temporal.py` (16). Esperado: todo OK.

### Tarea 4 [ChatGPT]: Fecha de visita en la app del supervisor

**Archivos:**
- Modificar:
  - `app/data/remote/dto/Dtos.kt`: `AsignacionDto` agrega `val fechaVisita: String? = null`. Crear `data class FechaVisitaDto(val fechaVisita: String?)`.
  - `app/data/remote/ApiService.kt`: agregar `@PUT("asignaciones/{id}/fecha-visita") suspend fun cambiarFechaVisita(@Path("id") id: Int, @Body cuerpo: FechaVisitaDto): Response<AsignacionDto>`.
  - `app/data/remote/RemoteDataSource.kt`: agregar `suspend fun cambiarFechaVisita(id: Int, fecha: String?): ApiResult<AsignacionDto>`.
  - `app/data/repository/InduztekRepository.kt`: agregar `suspend fun cambiarFechaVisita(idAsignacion: Int, fecha: LocalDate?): ResultadoRemoto<AsignacionDto>`.
  - `app/ui/viewmodel/EmpresasViewModel.kt`: agregar `fun cambiarFechaVisita(idAsignacion: Int, fecha: LocalDate?)`, que reemplaza la asignación en `detalle.asignaciones` con la respuesta del servidor.
  - `app/ui/screens/supervisor/EmpresaDetalle.kt`
- [ ] **Paso 1: Cambiar la tarjeta `TecnicosAsignados`.** Cada asignación pasa a ser una fila con:
  - el nombre;
  - `Visita: lunes 8 dic`, con formato `EEEE d MMM` en `es-CL`, o `Sin fecha de visita`;
  - los botones `Cambiar` (o `Poner fecha` si no hay fecha) y `Quitar fecha` si hay fecha, más el `Quitar` de hoy.

  `Cambiar` abre un `DatePickerDialog` de Material 3 con `selectableDates`, que no deja elegir días anteriores a hoy.
- [ ] **Paso 2: Compilar.** `./gradlew.bat compileDebugKotlin -q` → sin errores.

### Tarea 5 [ChatGPT]: Tablas de Room v9 y empresas sin señal

**Archivos:**
- Crear:
  - `app/data/local/entities/EntitiesInspeccion.kt`
  - `app/data/local/dao/EmpresaAsignadaDao.kt`
  - `app/data/local/dao/InspeccionDao.kt`
- Modificar:
  - `app/data/local/AppDatabase.kt`: `version = 9`, las 3 entidades nuevas, los 2 DAOs y `MIGRATION_8_9` en `addMigrations`.
  - `app/data/local/dao/EquipoDao.kt`
  - `app/data/repository/InduztekRepository.kt`

**Interfaces que produce** (nombres exactos):

```kotlin
object EstadoInspeccion { const val BORRADOR = "BORRADOR"; const val POR_ENVIAR = "POR_ENVIAR"; const val CON_ERROR = "CON_ERROR" }

@Entity(tableName = "empresa_asignada", indices = [Index("id_tecnico")])
data class EmpresaAsignadaEntity(@PrimaryKey val id_asignacion: Int, val id_cliente: Int, val id_tecnico: Int, val nombre: String, val fecha_visita: String?)

@Entity(tableName = "inspeccion", indices = [Index("id_tecnico")])
data class InspeccionEntity(
    @PrimaryKey(autoGenerate = true) val id_inspeccion: Int = 0,
    val id_tecnico: Int, val id_cliente: Int, val nombre_cliente: String,
    val estado: String = EstadoInspeccion.BORRADOR, val paso_actual: Int = 1,
    val subestacion_nueva: Boolean = false, val id_instalacion_servidor: Int? = null,
    val sub_codigo: String = "", val sub_nombre: String = "", val sub_ubicacion: String = "", val sub_observaciones: String = "",
    val latitud: Double? = null, val longitud: Double? = null, val precision_m: Float? = null,
    val fecha_finalizada: String? = null, val error: String? = null, val paso_error: Int? = null
)

@Entity(tableName = "inspeccion_equipo",
    foreignKeys = [ForeignKey(entity = InspeccionEntity::class, parentColumns = ["id_inspeccion"], childColumns = ["id_inspeccion"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("id_inspeccion")])
data class InspeccionEquipoEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0, val id_inspeccion: Int, val orden: Int,
    val es_nuevo: Boolean, val id_equipo_servidor: Int? = null,
    val id_tipo_equipo: Int, val tag: String, val marca: String, val modelo: String, val numero_serie: String,
    val anio_fabricacion: Int? = null, val potencia_kva: Double? = null, val tension_primaria_kv: Double? = null,
    val tension_secundaria_kv: Double? = null, val corriente_nominal_a: Double? = null, val observaciones_equipo: String = "",
    val v_prim: String = "", val v_sec: String = "", val i_nom: String = "", val r_aisl: String = "", val t_aceite: String = "", val h_rel: String = "",
    val comentario: String = "", val foto_path: String? = null, val id_protocolo_local: Int? = null, val error: String? = null
)
```

- `EmpresaAsignadaDao`:
  - `fun deTecnico(idTecnico: Int): Flow<List<EmpresaAsignadaEntity>>`
  - `@Transaction suspend fun reemplazarDeTecnico(idTecnico: Int, empresas: List<EmpresaAsignadaEntity>)`: borra las del técnico e inserta las nuevas.
- `InspeccionDao`:
  - `fun borradorDe(idTecnico: Int): Flow<InspeccionEntity?>`
  - `suspend fun obtener(id: Int): InspeccionEntity?`
  - `fun equiposDe(idInspeccion: Int): Flow<List<InspeccionEquipoEntity>>`
  - `suspend fun listaEquipos(idInspeccion: Int): List<InspeccionEquipoEntity>`
  - `fun contar(idTecnico: Int, estado: String): Flow<Int>`
  - `fun conError(idTecnico: Int): Flow<List<InspeccionEntity>>`
  - `suspend fun porEnviar(): List<InspeccionEntity>`: estado `POR_ENVIAR`, `ORDER BY id_inspeccion`.
  - `@Insert suspend fun insertar(i: InspeccionEntity): Long`
  - `@Update suspend fun actualizar(i: InspeccionEntity)`
  - `@Insert suspend fun insertarEquipo(e: InspeccionEquipoEntity): Long`
  - `@Update suspend fun actualizarEquipo(e: InspeccionEquipoEntity)`
  - `@Query("DELETE FROM inspeccion_equipo WHERE id = :id") suspend fun borrarEquipo(id: Int)`
  - `@Query("DELETE FROM inspeccion WHERE id_inspeccion = :id") suspend fun borrar(id: Int)`
- `EquipoDao`: agregar `suspend fun existeSerieEnEmpresa(idCliente: Int, serie: String): Boolean`. Une `equipos` con `instalaciones` por `id_usuario_cliente` y compara `LOWER(TRIM(numero_serie)) = LOWER(TRIM(:serie))`.
- `InduztekRepository`:
  - `actualizarDatosTecnico(idTecnico: Int): Boolean`: devuelve `true` si se pudo descargar la lista de subestaciones.
  - `descargarDatosTecnico` además llama a `remote.empresasTecnico(idTecnico)` y, si hay datos, a `empresaAsignadaDao.reemplazarDeTecnico`.
  - Las Tareas 7 y 10 acceden a los DAOs nuevos con `AppContainer.database`, no a través de `InduztekRepository`.

- [ ] **Paso 1: Encargar las entidades, los DAOs y `MIGRATION_8_9`.** El SQL debe calzar exactamente con el esquema que genera Room: tipos, `NOT NULL`, claves foráneas e índices `index_<tabla>_<columna>`.
- [ ] **Paso 2: Revisar el SQL de la migración** contra las entidades, columna por columna.
- [ ] **Paso 3: Compilar.** `./gradlew.bat compileDebugKotlin -q` → sin errores.

### Tarea 6: Reglas de medición y sus 3 pruebas

**Archivos:**
- Crear: `app/ui/util/ReglasMedicion.kt`
- Renombrar la prueba: `app/src/test/java/com/example/app_induztek/iu/MedicionViewModelTest.kt` → `ReglasMedicionTest.kt`.

**Interfaces que produce:**

```kotlin
enum class CampoMedicion { V_PRIM, V_SEC, I_NOM, R_AISL, T_ACEITE, H_REL }
object ReglasMedicion {
    const val UMBRAL_TEMPERATURA = 45.0
    fun numero(valor: String): Double?
    fun valido(campo: CampoMedicion, valor: String): Boolean
    fun temperaturaEnAlerta(valor: String): Boolean
    fun filtrar(campo: CampoMedicion, valor: String): String
    fun mediciones(equipo: InspeccionEquipoEntity): List<MedicionEntity>
}
```

- `valido` exige el valor: si está vacío, devuelve `false`.
  - `R_AISL` acepta un prefijo `>` o `<` y debe ser mayor que 0.
  - `H_REL` debe estar entre 0 y 100.
  - El resto debe ser un número.
- `filtrar` usa `FiltrosEntrada.decimal` con estos largos: V_PRIM 6, V_SEC 4, I_NOM 4, R_AISL 5, T_ACEITE 3 y H_REL 3.
- `mediciones` devuelve las 6 `MedicionEntity` con `id_protocolo = 0` y los mismos códigos, nombres y unidades de hoy:
  - V_PRIM "Tensión Primario" V;
  - V_SEC "Tensión Secundario" V;
  - I_NOM "Corriente" A;
  - R_AISL "Resistencia Aislamiento" MΩ;
  - T_ACEITE "Temperatura Aceite" °C;
  - H_REL "Humedad Relativa" %.
  - `estado_alerta` es `ALERTA` en la temperatura si `temperaturaEnAlerta`; en las demás mediciones es `OK`.

- [ ] **Paso 1: Adaptar las pruebas.** Clase `ReglasMedicionTest` con 3 pruebas:
  - `temperaturaSobre45GradosActivaLaAlerta` → `ReglasMedicion.temperaturaEnAlerta("46") shouldBe true`
  - `temperaturaBajoElUmbralNoActivaLaAlerta` → `temperaturaEnAlerta("40") shouldBe false`
  - `humedadMayorA100EsInvalida` → `valido(CampoMedicion.H_REL, "150") shouldBe false`
- [ ] **Paso 2: Correr y ver que fallen.** `./gradlew.bat testDebugUnitTest -q` → FALLA de compilación, porque no existe `ReglasMedicion`.
- [ ] **Paso 3: Implementar `ReglasMedicion.kt`.**
- [ ] **Paso 4: Correr.** `./gradlew.bat testDebugUnitTest -q`, y contar los XML. Esperado: **20 pruebas**, 0 fallas.

### Tarea 7 [ChatGPT: borrador, revisión de Claude]: Repositorio y ViewModel de la inspección

**Archivos:**
- Crear:
  - `app/data/repository/InspeccionRepository.kt`
  - `app/ui/viewmodel/InspeccionViewModel.kt`
  - `app/ui/viewmodel/FormulariosRegistro.kt`: se mueven aquí `CampoInstalacion`, `CampoEquipo`, `InstalacionFormState` y `EquipoFormState` desde `RegistroTerrenoViewModel.kt`, sin cambios, en el mismo paquete.
- Modificar:
  - `app/di/AppContainer.kt`: agregar `val inspecciones = InspeccionRepository(database)` y `val programarEnvio: () -> Unit` (se completa en la Tarea 10; por ahora `{}`).
  - `app/ui/viewmodel/AppViewModelProvider.kt`

**Interfaces:**
- Consume: las entidades y DAOs de la Tarea 5; `ReglasMedicion` y `CampoMedicion` de la Tarea 6; `ValidacionInstalaciones.erroresInstalacion` y `erroresEquipo`.
- `InspeccionRepository` produce:
  - `fun empresas(idTecnico: Int): Flow<List<EmpresaAsignadaEntity>>`
  - `fun borrador(idTecnico: Int): Flow<InspeccionEntity?>`
  - `fun contarPorEnviar(idTecnico: Int): Flow<Int>`
  - `fun conError(idTecnico: Int): Flow<List<InspeccionEntity>>`
  - `suspend fun iniciar(idTecnico: Int, empresa: EmpresaAsignadaEntity): Int`
  - `suspend fun descartar(idInspeccion: Int)`: también borra los archivos de `foto_path`.
  - `suspend fun finalizar(idInspeccion: Int)`: deja `POR_ENVIAR`, con `fecha_finalizada` en formato `dd MMM. yyyy, HH:mm` (`es-CL`), igual que hoy.
  - `suspend fun reintentar(idInspeccion: Int)`: deja `POR_ENVIAR` y limpia `error`, `paso_error` y `error` de los equipos.
  - Más los accesos que use el ViewModel.
- `InspeccionViewModel(inspecciones: InspeccionRepository, repository: InduztekRepository, session: SessionManager, messages: UserMessages, programarEnvio: () -> Unit)` produce:
  - `val abierta: StateFlow<Int?>`
  - `val estado: StateFlow<InspeccionUiState>`
  - Funciones:
    - `iniciar(empresa: EmpresaAsignadaEntity)`, `continuar()`, `revisar(idInspeccion: Int)`, `cerrar()`
    - `siguiente()`, `atras()`
    - `elegirSubestacion(idInstalacion: Int)`, `usarNuevaSubestacion()`, `onSubestacionChange(campo: CampoInstalacion, valor: String)`
    - `marcarEquipoExistente(equipo: EquipoEntity, marcado: Boolean)`
    - `abrirNuevoEquipo()`, `editarEquipo(id: Int)`, `quitarEquipo(id: Int)`
    - `elegirTipoEquipo(id: Int)`, `onEquipoChange(campo: CampoEquipo, valor: String)`, `guardarEquipo()`, `cerrarFormEquipo()`
    - `irAEquipo(indice: Int)`, `onMedicionChange(id: Int, campo: CampoMedicion, valor: String)`
    - `onComentarioChange(id: Int, valor: String)`
    - `onUbicacion(lat: Double, lon: Double, precision: Float)`
    - `onFoto(id: Int, ruta: String)`, `quitarFoto(id: Int)`
    - `finalizar()`
  - `InspeccionUiState` lo define quien implementa. Debe incluir: el paso (1 a 7), la empresa, las subestaciones de la empresa (Room), los equipos existentes de la subestación elegida, los equipos de la inspección, el índice del equipo actual (paso 3), el formulario de equipo (`EquipoFormState`), los errores por campo y un `errorPaso: String?`.

**Reglas que debe cumplir `siguiente()`** (las del diseño, §5.3 y §5.4):
1. **Paso 1:** hay una subestación elegida, o una nueva sin errores, con un código que no se repite entre las subestaciones de la empresa en Room.
2. **Paso 2:** hay de 1 a 20 equipos. `guardarEquipo` rechaza:
   - un TAG que se repite en la subestación (Room más la inspección);
   - una serie que se repite en la empresa (`existeSerieEnEmpresa` más la inspección).
3. **Paso 3:** las 6 mediciones de cada equipo son válidas. Si no, salta al primer equipo incompleto.
4. **Paso 4:** siempre avanza.
5. **Paso 5:** hay latitud y longitud, con una precisión de 100 m o menos.
6. **Paso 6:** cada equipo tiene `foto_path`.
7. **Paso 7:** `finalizar()` llama a `finalizar`, luego a `programarEnvio()` y a `messages.confirmar("Inspección guardada\nSe enviará sola cuando haya señal")`, y cierra.

Cada cambio se guarda en Room al momento, y `paso_actual` se actualiza al avanzar o retroceder.

**Inspección con error** (abierta con `revisar`):
- Se abre en `paso_error` y muestra el `error` de la inspección y el de cada equipo.
- Lo que ya tiene id del servidor queda **solo lectura**: la subestación si tiene `id_instalacion_servidor`, y cada equipo con `id_equipo_servidor`.
- En el paso 7, el botón dice **Reintentar envío** y llama a `inspecciones.reintentar(id)` + `programarEnvio()`, en vez de `finalizar`.

- [ ] **Paso 1: Encargar el borrador** con el diseño, este bloque y los archivos `MedicionViewModel.kt`, `RegistroTerrenoViewModel.kt`, `ValidacionInstalaciones.kt`, `EmpresasViewModel.kt` (como patrón) y `UserMessages.kt` como contexto.
- [ ] **Paso 2: Revisar regla por regla** contra la lista de arriba, y corregir.
- [ ] **Paso 3: Compilar.** `./gradlew.bat compileDebugKotlin -q` → sin errores.

### Tarea 8 [ChatGPT]: Pantallas de los 7 pasos

**Archivos** (crear en `app/ui/screens/tecnico/inspeccion/`):
- `InspeccionScreen.kt`: `@Composable fun InspeccionScreen(viewModel: InspeccionViewModel)`, con cabecera, barra de avance, `BackHandler` que llama a `atras()` y botones Atrás y Siguiente (en el paso 7, `Finalizar inspección`).
- Un archivo por paso: `PasoSubestacion.kt`, `PasoEquipos.kt`, `PasoMediciones.kt`, `PasoComentarios.kt`, `PasoUbicacion.kt`, `PasoFotos.kt` y `PasoResumen.kt`.
  - `PasoUbicacion.kt` define `@Composable fun BotonUbicacionPrecisa(onUbicacion: (Double, Double, Float) -> Unit, onError: (String) -> Unit)`. Usa `getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)`; muestra las coordenadas en texto, la precisión `± N m` y el mapa; tiene "Reintentar"; y explica qué hacer si falta el permiso o el GPS está apagado.

**Interfaces:**
- Consume `InspeccionViewModel` y `InspeccionUiState` (Tarea 7).
- Reutiliza:
  - `CampoTextoInduztek` y `MensajeError` (`ui/components/Componentes.kt`);
  - la cámara de `TecnicoMedicionesScreen.kt` (`TakePicturePreview` + `FotoStorage.guardarJpeg`);
  - `FotoProtocolo` para las miniaturas;
  - los campos de `RegistrarInstalacionDialog` y `RegistrarEquipoDialog`, como patrón.

- [ ] **Paso 1: Encargar** con los bocetos del diseño (§5.3 y §5.4) y los archivos de interfaz que se reutilizan como contexto.
- [ ] **Paso 2: Revisar.**
  - Ningún texto técnico.
  - Los chips del paso 3 marcan ✓.
  - El aviso de alerta aparece en el paso 4.
  - No queda código muerto.
- [ ] **Paso 3: Compilar.** `./gradlew.bat compileDebugKotlin -q` → sin errores.

### Tarea 9 [ChatGPT: pantalla; Claude: conexión]: Inicio del técnico y pestañas

**Archivos:**
- Crear: `app/ui/util/SemanaVisitas.kt`, con:
  ```kotlin
  data class EmpresasSemana(val estaSemana: List<EmpresaAsignadaEntity>, val otras: List<EmpresaAsignadaEntity>)
  fun agruparPorSemana(empresas: List<EmpresaAsignadaEntity>, hoy: LocalDate): EmpresasSemana
  ```
  - "Esta semana" va del lunes al domingo de `hoy`, ordenada por fecha.
  - "Otras" lleva primero las fechas futuras en orden ascendente, luego las pasadas y al final las sin fecha, ordenadas por nombre.
- Reescribir: `app/ui/screens/tecnico/TecnicoInicioScreen.kt`, según el boceto del diseño (§5.1).
- Modificar:
  - `app/ui/viewmodel/TecnicoViewModel.kt`: el constructor agrega `inspecciones: InspeccionRepository` y `programarEnvio: () -> Unit`.
    - Produce `val empresasSemana: StateFlow<EmpresasSemana>`, `val borrador: StateFlow<InspeccionEntity?>`, `val porEnviar: StateFlow<Int>`, `val conError: StateFlow<List<InspeccionEntity>>`, `fun enviarAhora()` y `fun descartar(idInspeccion: Int)`.
    - En `init`, cuando llega un usuario técnico, llama a `programarEnvio()`.
    - Si `porEnviar` baja sin que suba `conError`, llama a `messages.confirmar("Inspección enviada")`.
    - `sincronizarProtocolos()` pasa a ser `enviarAhora()`.
  - `app/ui/viewmodel/UiModels.kt`: `TecnicoTab` queda en `INICIO, PROTOCOLOS, PERFIL`.
  - `app/ui/viewmodel/ShellViewModel.kt`: la pestaña inicial es `INICIO`.
  - `app/ui/components/BottomNavBar.kt`: se quitan Mediciones y Equipos.
  - `MainActivity.kt`:
    - si `inspeccionViewModel.abierta != null`, se muestra `InspeccionScreen` a pantalla completa, sin la barra inferior;
    - el `BackHandler` vuelve a `INICIO`;
    - `onSyncClick` llama a `tecnicoViewModel.enviarAhora()`;
    - el contador de la barra superior usa `porEnviar`;
    - se quitan las ramas `MEDICIONES` y `EQUIPOS`.
  - `TecnicoInicioScreen` recibe `onAbrirEmpresa: (EmpresaAsignadaEntity) -> Unit`, `onContinuar`, `onRevisar: (Int) -> Unit`, `onDescartar` y `onEnviarAhora`. Si hay un borrador y se toca otra empresa, muestra el diálogo Continuar / Descartar.

- [ ] **Paso 1: Encargar la pantalla** `TecnicoInicioScreen.kt` y `SemanaVisitas.kt`.
- [ ] **Paso 2: Conectar** `TecnicoViewModel`, `MainActivity`, las pestañas y `AppViewModelProvider` (Claude).
- [ ] **Paso 3: Compilar.** `./gradlew.bat compileDebugKotlin -q` → sin errores.

### Tarea 10 (Claude): Envío automático

**Archivos:**
- Crear:
  - `app/data/sync/EnviadorInspecciones.kt`
  - `app/data/sync/EnvioInspeccionesWorker.kt`
  - `app/data/sync/ProgramadorEnvio.kt`
- Modificar:
  - `gradle/libs.versions.toml` y `app/build.gradle.kts`: agregar `androidx.work:work-runtime-ktx`.
  - `app/di/AppContainer.kt`: `val enviador = EnviadorInspecciones(...)` y `programarEnvio = { ProgramadorEnvio.programar(context.applicationContext) }`.

**Interfaces:**
- `class EnviadorInspecciones(db: AppDatabase, remote: RemoteDataSource, repository: InduztekRepository, tokenStore: TokenStore, session: SessionManager)` produce `suspend fun enviarPendientes(): ResultadoEnvio`.
- `sealed interface ResultadoEnvio { data object Listo; data object Reintentar }`.
- `EnvioInspeccionesWorker : CoroutineWorker`:
  - toma el enviador de `(applicationContext as InduztekApplication).container`;
  - `Listo` → `Result.success()` y `Reintentar` → `Result.retry()`.
- `ProgramadorEnvio.programar(context: Context)`:
  - `enqueueUniqueWork("envio_inspecciones", ExistingWorkPolicy.APPEND_OR_REPLACE, …)`;
  - con `NetworkType.CONNECTED` y `BackoffPolicy.EXPONENTIAL` de 30 s.

**Algoritmo** (una inspección `POR_ENVIAR` a la vez, por `id_inspeccion`; guardar en Room cada id **apenas llega**):

```
dueño = inspeccion.id_tecnico
si session.user != null y session.user.id != dueño → saltar inspección
si session.user == null → tokenStore.restaurar(dueño); si token == null → saltar
si subestacion_nueva y id_instalacion_servidor == null:
    remote.crearInstalacion(dto)
      Success → guardar id
      409 → repository.actualizarDatosTecnico(dueño) (si false → Reintentar)
            buscar en Room instalación con id_usuario_cliente = id_cliente y codigo = sub_codigo
            encontrada → guardar id ; si no → CON_ERROR(paso 1, mensaje del servidor)
      403 → CON_ERROR(paso 1, "Ya no tienes asignada esta empresa.")
      401 → saltar (queda POR_ENVIAR) ; 5xx/red → Reintentar ; otro 4xx → CON_ERROR(paso 1, mensaje)
si !repository.actualizarDatosTecnico(dueño) → Reintentar
para cada equipo es_nuevo sin id_equipo_servidor:
    remote.crearEquipo(idInstalacion, dto)
      Success → guardar id y equipoDao.upsertEquipos
      409 → remote.equiposInstalacion(idInstalacion): mismo TAG y misma serie normalizada → adoptar
            si no → error del equipo = mensaje del servidor; la inspección pasa a CON_ERROR(paso 2) al final del bucle
      401 → saltar ; 5xx/red → Reintentar ; otro 4xx → error del equipo
si algún equipo con error → CON_ERROR(paso 2, "Revisa los equipos marcados") y seguir con la siguiente
visita = repository.getUltimaVisitaIdDeTecnico(idInstalacion, dueño); null → CON_ERROR(paso 1, "No hay orden de trabajo para esta subestación")
en una transacción, por cada equipo sin id_protocolo_local:
    protocolo = ProtocoloEntity(numero "PT-año-millis", id_visita, id_equipo_servidor, dueño, fecha_finalizada,
        temperatura_c y humedad_pct desde las mediciones, descripcion "Mediciones eléctricas de control en terreno.",
        observaciones = (comentario o "Sin comentarios") + " [GPS: lat, lon]", resultado OBSERVADO/APROBADO, fotoPath)
    protocoloDao.guardarProtocoloConMediciones(protocolo, ReglasMedicion.mediciones(equipo)) → guardar id_protocolo_local
repository.sincronizarProtocolos(dueño): SinConexion → Reintentar ; SesionExpirada → saltar
si todos sus protocolos están sincronizados → inspeccionDao.borrar(id)
al final: si session.user == null → tokenStore.token = null
```

- [ ] **Paso 1: Agregar la dependencia y crear los 3 archivos.**
- [ ] **Paso 2: Llamar a `programarEnvio`** al finalizar, en `reintentar` y en `enviarAhora` (Tareas 7 y 9), y al iniciar sesión el técnico.
- [ ] **Paso 3: Compilar y correr las pruebas.** Esperado: 20 pruebas OK.

### Tarea 11 (Claude): Limpieza

- [ ] **Paso 1: Borrar** `TecnicoMedicionesScreen.kt`, `TecnicoEquiposScreen.kt`, `MedicionViewModel.kt` y `RegistroTerrenoViewModel.kt`. Las clases de formulario ya se movieron en la Tarea 7. También se borran sus `initializer` en `AppViewModelProvider` y sus usos en `MainActivity`.
- [ ] **Paso 2: Mantener** `RegistrarInstalacionDialog.kt` y `RegistrarEquipoDialog.kt`, porque los usa `EmpresaDetalle`.
- [ ] **Paso 3: Revisar referencias.** `grep -rn "MedicionViewModel\|RegistroTerrenoViewModel\|TecnicoMedicionScreen\|TecnicoEquiposScreen" app/src` → sin resultados.
- [ ] **Paso 4: Compilar y correr las pruebas.** Esperado: 20 OK.

### Tarea 12 (Claude): QA en el emulador con Docker

Se reinicia el emulador `Medium_Phone_API_37.0` y se usa el helper `ui.py`. **Si algo falla, se busca la causa, se arregla y se repite el caso.**

- [ ] **QA-0:** `./gradlew.bat testDebugUnitTest installDebug -q` → 20 pruebas OK, y `mvn -B -q verify` en `instalaciones` → BUILD SUCCESS.
- [ ] **QA-1:** instalar sobre la app actual, sin borrar sus datos, y abrir con el técnico. Esperado: no se cae y `logcat` no muestra errores de migración. Después, `adb shell pm clear com.example.app_induztek`.
- [ ] **QA-2:** el supervisor pone, cambia y quita fechas. El técnico ve dos empresas en "Esta semana", ordenadas por día, y una tercera en "Otras empresas".
- [ ] **QA-3:** recorrido completo con señal (subestación nueva y 2 equipos). En la base hay 1 instalación, 2 equipos, 2 protocolos y 12 mediciones, y el supervisor ve las 2 fotos, los comentarios y `[GPS: …]`.
- [ ] **QA-4:** recorrido en modo avión (`adb shell cmd connectivity airplane-mode enable`). Queda "1 inspección por enviar"; al quitar el modo avión se envía solo con la app abierta. Repetir con la app cerrada (`am force-stop`). Al final, no hay duplicados.
- [ ] **QA-5:** número de serie repetido en la misma empresa. Aparece "No se pudo enviar"; Revisar → paso 2; se corrige, se reintenta y se envía.
- [ ] **QA-6:** cerrar la app en el paso 3. Inicio → Continuar recupera los datos.
- [ ] **QA-7:** validaciones de cada paso: el límite de 20 equipos, un TAG repetido dentro de la inspección, el GPS sin permiso y la falta de una foto.
- [ ] **QA-8:** segunda visita a la misma subestación, eligiendo equipos que ya existen sin volver a registrarlos.
- [ ] **QA-9:** con una inspección por enviar, cerrar sesión y entrar como supervisor con señal. No se envía nada. Volver a entrar como técnico: se envía.
- [ ] **QA-10:** recorrido rápido de las demás pantallas (supervisor: Empresas, Protocolos y Técnicos; cliente: sus 4 pestañas) para confirmar que nada se rompió.
