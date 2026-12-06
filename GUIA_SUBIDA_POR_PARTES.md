# Guía para subir las mejoras de Induztek por partes

> **Para Claude Code (o quien aplique esta guía):** este documento explica cómo pasar las mejoras de Induztek desde los repos "mejorado" a los repos originales, **en 9 partes (commits)**. Cada parte debe compilar y pasar sus pruebas antes de subirla. Lee la sección "Método" antes de empezar. Responde en español.

## 1. Repos

| Rol | App Android | Microservicios |
|---|---|---|
| **Destino: el ORIGINAL** (aquí se suben las partes) | https://github.com/josecontrerasss/APP_Induztek (rama `main`, hoy en `541c0d6`) | https://github.com/josecontrerasss/microservicios_induztek (rama `main`, hoy en `34c3934`) |
| **Fuente: el MEJORADO** (de aquí se saca el código; no se sube nada aquí) | https://github.com/PiriwinDz/induztek-app-mejorado (`main`) | https://github.com/PiriwinDz/induztek-microservicios-mejorado (`main`) |

Lo que hay que hacer es llevar el **destino** al mismo estado que la **fuente**, pero en partes. Al terminar la última parte, `git diff mejorado/main` debe quedar vacío, salvo lo que no se sube: `docs/superpowers/`, este archivo de guía y `.idea/misc.xml`.

## 2. Reglas

1. **Respeta el orden:** M1 → A1 → M2 → A2 → M3 → A3 → M4 → A4 → A5. Cada parte de la app (A) necesita el backend (M) de su mismo número.
2. **Una parte = un commit**, con el mensaje indicado. Sube solo cuando compile y pasen las pruebas.
3. **Todo se sube directo a `main`.** No crees ramas ni pull requests: cada commit se hace sobre `main` y se sube con `git push origin main`. Antes de empezar cada parte, actualiza con `git pull origin main`.
4. **No subas nunca** `.env`, `local.properties`, `*.jks` ni `.idea/misc.xml`. Ya están en `.gitignore`.
5. **No inventes código.** El código correcto ya está en la fuente: se copia o se toman sus cambios. No reformatees archivos ni agregues comentarios al código.
6. **Si una parte no compila** porque necesita algo de una parte posterior, trae solo **lo mínimo** que falte (un campo, una función) y anótalo en el cuerpo del commit. No adelantes funcionalidades completas.
7. **Las pruebas no bajan:**
   - La app termina con **20** pruebas unitarias.
   - Cada microservicio debe pasar `mvn verify` con JaCoCo ≥ 80 %.

## 2b. Orden exacto y cómo no romper nada

**Orden:** M1 → A1 → M2 → A2 → M3 → A3 → M4 → A4 → A5.

**Por qué ese orden:**
1. **Cada parte del backend (M) va antes de la parte de la app (A) que la usa.** Si se sube la app primero, compila, pero falla al llamar endpoints que todavía no existen.
2. **Las migraciones del servidor (Flyway) deben llegar en orden de versión.** Cada servicio trae las suyas en una sola parte: autenticación V4 y V5 en M1, protocolos V3 y V4 en M3, instalaciones V4 y V5 en M4. **No muevas una migración a otra parte ni le cambies el número:** Flyway no arranca si encuentra una versión menor sin aplicar.
3. **La base del teléfono (Room) sube de versión en orden:** v8 en A3; v9 y v10 en A4. Nunca subas A4 antes que A3.

**Después de cada parte:**
- **M (microservicios):** `mvn -B verify` en el servicio → `git push origin main` → `docker compose up --build -d <servicio>`. Revisa que el log diga `Successfully applied … migration` y que el servicio aparezca en Eureka.
- **A (app):** `./gradlew testDebugUnitTest installDebug` (20 pruebas) → instalar **sobre la versión anterior, sin borrar datos**, para probar la migración → `git push origin main`.
- Si algo falla, **no sigas con la parte siguiente**: arréglalo dentro de la misma parte, con un commit nuevo encima. No uses `git push --force` ni reescribas commits que ya están en `main`.

**Nunca:**
- `docker compose down -v`: borra la base de datos completa.
- Editar una migración que ya se aplicó: Flyway detecta el cambio (checksum) y no arranca.

## 3. Preparación (una vez por repo)

```bash
# en el clon del repo destino de la app
git remote add mejorado https://github.com/PiriwinDz/induztek-app-mejorado.git
git fetch mejorado
git diff --stat main mejorado/main

# en el clon del repo destino de los microservicios
git remote add mejorado https://github.com/PiriwinDz/induztek-microservicios-mejorado.git
git fetch mejorado
git diff --stat main mejorado/main
```

## 4. Método para cada parte

1. **Archivos propios** de la parte (nuevos o que solo cambian por esa parte): copiarlos tal cual.
   ```bash
   git checkout mejorado/main -- <archivo1> <archivo2> ...
   ```
2. **Archivos borrados** de la parte: `git rm <archivo>`.
3. **Archivos compartidos:** mira `git diff HEAD mejorado/main -- <archivo>` y aplica **solo** los cambios que la tabla de esa parte asigna. El resto se aplica en su parte.
4. **Compila y prueba** con los comandos de la parte, y corrige hasta que pase.
5. **Haz el commit** con el mensaje indicado y súbelo con `git push origin main`.

Rutas abreviadas:
- **App:** `K/` = `app/src/main/java/com/example/app_induztek/` y `T/` = `app/src/test/java/com/example/app_induztek/iu/`.
- **Microservicios:** `AU/`, `IN/` y `PR/` = `autenticacion|instalaciones|protocolos/src/main/java/cl/induztek/<servicio>/`. Las pruebas van en `src/test/...` con la misma estructura.

## 5. Resumen de las partes

Las líneas se cuentan contra el destino actual. "Pruebas" indica cuántas de esas líneas son de pruebas. **Responsable** queda para que lo definan ustedes.

| Orden | Parte | Líneas (+/−) | Pruebas | Responsable |
|---|---|---|---|---|
| 1 | **M1** Autenticación: el supervisor crea técnicos y empresas, clave temporal por correo y cambio obligatorio | +1.487 / −256 | +981 | |
| 2 | **A1** App: supervisor (empresas, técnicos, subestaciones, equipos), validaciones y cambio obligatorio de clave | ≈ +2.400 / −950 | +42 | |
| 3 | **M2** Autenticación: solicitudes de cuenta con antispam | +547 / 0 | +234 | |
| 4 | **A2** App: "Solicitar cuenta para mi empresa" y revisión de solicitudes por el supervisor | ≈ +600 / 0 | 0 | |
| 5 | **M3** Protocolos: fotos en el servidor y motivo de rechazo | +601 / −29 | +384 | |
| 6 | **A3** App: fotos, rechazo con motivo, detalle del protocolo, historial del técnico, perfil del cliente y base local v8 | ≈ +455 / −255 (+764 del esquema JSON v8) | 0 | |
| 7 | **M4** Instalaciones: fecha de visita, códigos y serie únicos por empresa, y limpieza de datos de ejemplo | +527 / −82 | +391 | |
| 8 | **A4** App: base del modo sin señal (Room v9, reglas de medición, lógica de la inspección y envío automático) | ≈ +1.530 / −3 (+1.123 del esquema JSON v9) | +24 | |
| 9 | **A5** App: pantallas del técnico paso a paso, Inicio por semana y fecha de visita del supervisor | ≈ +1.780 / −1.600 | 0 | |

---

## 6. Microservicios

Comandos comunes:
- **Probar un servicio:** `cd <servicio> && mvn -B verify`. Debe dar BUILD SUCCESS con JaCoCo ≥ 80 %. Con JDK 21.
- **Levantar el servicio:** `docker compose up --build -d <servicio>`.

### M1 — Autenticación: crear usuarios y clave temporal por correo
**Commit:** `Supervisor crea técnicos y empresas; clave temporal por correo y cambio obligatorio`

**Qué queda funcionando:**
- Ya no existe el autorregistro (`/auth/registro`). El supervisor crea técnicos (`POST /usuarios/tecnicos`) y empresas (`POST /usuarios/clientes`).
- La clave temporal se envía **solo por correo**. Si el correo falla, la cuenta **no se crea**: responde 503 y se hace rollback.
- El login devuelve `debeCambiarClave`.

**Archivos propios (copiar):**
- Modelos: `AU/model/ClienteCrearDTO.java` (reemplaza a `UsuarioRegistroDTO.java`, que se borra con `git rm`), `TecnicoCrearDTO.java`, `UsuarioCreadoDTO.java`, `ContactoTecnicoDTO.java` y `AuthRespuestaDTO.java`.
- Servicios y excepción: `AU/service/ContactoValidador.java`, `CorreoService.java`, `RecuperacionClaveService.java`, `RutValidador.java` y `AU/exception/CorreoNoEnviadoException.java`.
- `AU/model/Usuario.java` (campo `debeCambiarClave`).
- Migraciones: `autenticacion/src/main/resources/db/migration/V4__crear_solicitudes_de_cuenta.sql` y `V5__agregar_cambio_de_clave_obligatorio.sql`. **Las dos van en M1:** si la V4 se sube después que la V5, Flyway no deja arrancar el servicio. Con la V4 se crea la tabla `solicitud_cuenta`, aunque se use recién en M2.
- Modelo `AU/model/SolicitudCuenta.java`, que la V4 necesita para que `ddl-auto=validate` no falle (puede venir sin el resto de las solicitudes).
- Pruebas: `ContactoValidadorTest`, `CorreoServiceTest`, `RecuperacionClaveServiceTest` y `RutValidadorTest`.

**Archivos compartidos (aplicar solo esto):**

| Archivo | Cambios de M1 |
|---|---|
| `AU/controller/UsuarioController.java` | Endpoints de técnicos, clientes y contacto del técnico. **No** los de `/usuarios/solicitudes` (esos son de M2). |
| `AU/service/UsuarioService.java` | Crear técnico y cliente con clave temporal por correo, rollback si falla el correo, y cambio de clave que deja `debeCambiarClave = false`. **No** la aprobación desde una solicitud (`idSolicitud`). |
| `AU/controller/AuthController.java` | Quitar el registro y devolver `debeCambiarClave` en el login. **No** `POST /auth/solicitudes`. |
| `AU/config/ManejadorExcepciones.java` | Manejo de `CorreoNoEnviadoException` (503). **No** el 429 de solicitudes. |
| Pruebas `AuthControllerTest`, `UsuarioControllerTest`, `UsuarioServiceTest`, `ManejadorExcepcionesTest` | Solo las pruebas de lo anterior. |

`ClienteCrearDTO` trae el campo `idSolicitud`. Se puede dejar desde M1, porque es opcional.

**Probar:**
- `mvn -B verify` en `autenticacion`.
- Con Docker y un `.env` válido:
  - `POST /api/usuarios/tecnicos` como supervisor → 201, y el correo llega.
  - Sin `.env` → 503, y el usuario no queda creado.

### M2 — Autenticación: solicitudes de cuenta
**Commit:** `Solicitudes de cuenta con antispam y aprobación por el supervisor`

**Qué queda funcionando:**
- Una empresa pide cuenta con `POST /auth/solicitudes`. Límites: 3 por hora por IP y 1 pendiente por RUT o correo; si se pasa, responde 429.
- El supervisor lista las solicitudes (`GET /usuarios/solicitudes`), las aprueba creando el cliente con `idSolicitud` o las rechaza con motivo (`POST /usuarios/solicitudes/{id}/rechazar`). El rechazo envía un correo.

**Archivos propios** (`SolicitudCuenta.java` y la V4 ya vienen de M1):
- Modelos: `SolicitudCuentaCrearDTO.java`, `SolicitudCuentaDTO.java` y `RechazoSolicitudDTO.java`.
- `AU/repository/SolicitudCuentaRepository.java`, `AU/service/SolicitudCuentaService.java` y `AU/exception/DemasiadasSolicitudesException.java`.
- Pruebas: `SolicitudCuentaServiceTest`.

**Archivos compartidos:** el resto de `UsuarioController`, `UsuarioService`, `AuthController`, `ManejadorExcepciones` (429) y sus pruebas. Además, en `api-gateway/src/main/resources/application.yml` va `trusted-proxies: ".*"`, para que llegue la IP real (`X-Forwarded-For`).

**Probar:**
- `mvn -B verify` en `autenticacion` y `docker compose up --build -d autenticacion api-gateway`.
- Enviar 4 solicitudes desde la misma IP → la cuarta responde 429.
- Rechazar una solicitud → llega el correo con el motivo.

### M3 — Protocolos: fotos y motivo de rechazo
**Commit:** `Protocolos: fotos en el servidor y motivo de rechazo`

**Qué queda funcionando:**
- `POST /protocolos/fotos` guarda la foto en el volumen y devuelve su URL.
- El protocolo guarda `fotoUrl` y `motivoRechazo`.
- Para rechazar ahora se exige un motivo.

**Cómo aplicar:** todo lo que cambia en `protocolos/` es de esta parte; se puede copiar la carpeta completa desde la fuente. Incluye `V3__motivo_rechazo_y_foto_url.sql` y `V4__eliminar_datos_de_ejemplo.sql`. En `docker-compose.yml` van `FOTOS_DIR` y el volumen `fotos-protocolos`.

**Probar:**
- `mvn -B verify` en `protocolos`.
- Subir una foto con multipart y luego abrir la URL que devuelve → 200.

### M4 — Instalaciones: fecha de visita y códigos por empresa
**Commit:** `Instalaciones: fecha de visita y códigos únicos por empresa`

**Qué queda funcionando:**
- El código de subestación y el número de serie de equipo son únicos **solo dentro de cada empresa**: dos empresas pueden tener "SE-01". Si se repite en la misma empresa, responde 409 con "en esta empresa".
- `POST /tipos-equipo` con `{"nombre":"Reconectador"}`: el técnico o el supervisor crean un tipo de equipo nuevo. Si ya existe uno con ese nombre (sin importar mayúsculas), devuelve el existente. El cliente recibe 403 y un nombre inválido, 400.
- La asignación técnico–empresa tiene `fechaVisita`, que el supervisor cambia con `PUT /asignaciones/{id}/fecha-visita` (body `{"fechaVisita":"2026-12-08"}` o `null`). No se aceptan fechas pasadas (400); solo puede hacerlo el supervisor (403); si la asignación no existe, 404.

**Cómo aplicar:** todo lo que cambia en `instalaciones/` es de esta parte; se puede copiar la carpeta completa. Incluye `V4__eliminar_datos_de_ejemplo.sql` y `V5__codigo_por_empresa_y_fecha_visita.sql`.

**Probar:**
- `mvn -B verify` en `instalaciones` (123 pruebas).
- Al hacer `docker compose up --build -d instalaciones`, el log debe decir `now at version v5`.

---

## 7. App Android

Comandos comunes:
- **Compilar, probar e instalar:** `./gradlew testDebugUnitTest installDebug` con JDK 21.
- **Contar pruebas:** suma `tests` en `app/build/test-results/testDebugUnitTest/*.xml`.

`local.properties` necesita:
- `API_BASE_URL=http://<IP-del-PC>:8080/api/`;
- `MAPS_API_KEY=<clave>`.

### A1 — Supervisor, validaciones y cambio obligatorio de clave
**Commit:** `Supervisor crea empresas y técnicos; validaciones y cambio obligatorio de clave`

**Qué queda funcionando:**
- El supervisor tiene las pestañas **Empresas** y **Técnicos**:
  - crea empresas con un técnico asignado y crea técnicos;
  - en el detalle de cada empresa asigna y quita técnicos, y registra subestaciones y equipos.
- Validaciones de RUT, correo y teléfono, con límite de caracteres en cada campo.
- Ya no existe el registro de clientes desde el login.
- Si el login trae `debeCambiarClave`, la app obliga a crear una contraseña antes de seguir.

**Archivos propios:**
- Utilidades y validaciones: `K/security/ContactoValidator.kt`, `K/ui/util/FiltrosEntrada.kt`, `K/ui/util/ValidacionEmpresa.kt` (las funciones de solicitud pueden esperar a A2), `K/ui/util/ValidacionInstalaciones.kt` y `K/ui/components/CamposEmpresa.kt`.
- Pantallas del supervisor: `K/ui/screens/supervisor/EmpresasTab.kt`, `EmpresaDetalle.kt` (sin la fila de fecha de visita, que es de A5) y `CrearTecnicoFormulario.kt`.
- `K/ui/viewmodel/EmpresasViewModel.kt`, sin `cambiarFechaVisita` (A5) ni las solicitudes (A2).
- Formularios: `K/ui/screens/tecnico/RegistrarInstalacionDialog.kt` y `RegistrarEquipoDialog.kt`.
- Clave obligatoria: `K/ui/screens/CambiarClaveObligatoriaScreen.kt`, `K/ui/viewmodel/LoginViewModel.kt` y `AuthUiModels.kt`.
- Prueba: `T/SupervisorViewModelTest.kt`.
- Borrar: `K/ui/screens/RegistroClienteScreen.kt` y `K/ui/viewmodel/RegistroViewModel.kt`.

**Archivos compartidos (solo esto):**

| Archivo | Cambios de A1 |
|---|---|
| `K/data/remote/dto/Dtos.kt` | `AuthResponseDto.debeCambiarClave`, `TecnicoCrearDto`, `ClienteCrearDto` y `UsuarioCreadoDto`. Quitar `RegistroRequestDto` y `TecnicoCreadoDto`. |
| `K/data/remote/ApiService.kt` y `RemoteDataSource.kt` | `crearTecnico` → `UsuarioCreadoDto`, `crearCliente`, quitar `registro`. En `safeCall`: `mensajeDelCuerpo`/`mensajeGenerico` y `HttpError.mensajeDelServidor`. |
| `K/data/remote/ApiResult.kt` | Campo `mensajeDelServidor`. |
| `K/data/repository/InduztekRepository.kt` | `crearTecnico`, `crearCliente`, `instalacionesDeEmpresa`, `equiposDeInstalacion`, `tiposEquipoRemotos`, `crearInstalacion` y `crearEquipo`. En `autenticar`: `debeCambiarClave`. En `comoResultado`: 5xx con mensaje del servidor. Quitar `registrarCliente` y `getRolId`. |
| `K/data/repository/Resultados.kt` | `ResultadoLogin.Exito.debeCambiarClave` y quitar `ResultadoRegistro`. |
| `K/ui/screens/supervisor/SupervisorScreen.kt` y `K/ui/viewmodel/SupervisorViewModel.kt` | Pestañas Empresas, Protocolos y Técnicos, y crear técnico. **No** `descargarFoto` (A3). |
| `K/ui/components/Componentes.kt` | Campos del supervisor. El parámetro `mayusculas` es de A5. |
| `K/ui/screens/LoginScreen.kt` y `K/MainActivity.kt` | Sin registro; pantalla de cambio obligatorio antes de entrar; shell del supervisor. |
| `K/ui/viewmodel/AppViewModelProvider.kt` | `EmpresasViewModel`; quitar `RegistroViewModel`. |

**Probar:**
- 20 pruebas OK.
- En el emulador: el supervisor crea una empresa y un técnico (llega el correo). Ese técnico entra con la clave temporal y la app le pide crear una propia.

### A2 — Solicitud de cuenta
**Commit:** `Solicitud de cuenta desde el login y revisión por el supervisor`

**Qué queda funcionando:**
- En el login aparece "Solicitar cuenta para mi empresa".
- En Empresas, el supervisor ve "Solicitudes pendientes" con los botones **Revisar y crear** (abre el formulario lleno y lo aprueba) y **Rechazar** (pide el motivo).

**Archivos propios:** `K/ui/screens/SolicitudCuentaScreen.kt` y `K/ui/viewmodel/SolicitudCuentaViewModel.kt`.

**Archivos compartidos:**
- DTOs `SolicitudCuentaCrearDto`, `SolicitudCuentaDto` y `RechazoSolicitudDto`.
- En `ApiService`, `RemoteDataSource` e `InduztekRepository`: `enviarSolicitudCuenta`, `solicitudesPendientes` y `rechazarSolicitud`.
- `ValidacionEmpresa` (`valoresDesde`, `solicitudDesde`, `errorMotivo`).
- La parte de solicitudes de `EmpresasViewModel` y `EmpresasTab`.
- El botón y el destino en `LoginScreen` y `MainActivity`.
- El `initializer` en `AppViewModelProvider`.

**Probar:**
- 20 pruebas OK.
- Enviar una solicitud desde el login. Luego el supervisor la ve, la aprueba (llega el correo con la clave) o la rechaza (llega el correo con el motivo).

### A3 — Protocolos, fotos y base local v8
**Commit:** `Protocolos con foto en el servidor, rechazo con motivo y detalle`

**Qué queda funcionando:**
- El técnico sube la foto al servidor al sincronizar.
- El supervisor rechaza con motivo y, al tocar un protocolo, ve el detalle con condiciones y foto.
- El técnico tiene la pestaña **Protocolos**, con historial, filtros y el motivo de rechazo, y la pestaña **Perfil**.
- El cliente ve la foto y su técnico asignado.
- La base local sube a la versión 8 (`MIGRATION_7_8`: `foto_url`, `motivo_rechazo`), y la actualización de datos ya no deja datos viejos en el teléfono.

**Archivos propios:**
- Componentes y pantallas: `K/ui/components/FotoProtocolo.kt`, `K/ui/screens/cliente/ProtocoloDetalleDialog.kt` y `ClienteSubScreens.kt`, `K/ui/viewmodel/ClienteViewModel.kt` y `K/ui/screens/supervisor/ProtocolosPendientesLista.kt`.
- Pantallas del técnico: `K/ui/screens/tecnico/TecnicoProtocolosScreen.kt` (reemplaza a `TecnicoMasScreen.kt`), `BarraFiltroHistorial.kt` y `TecnicoPerfilScreen.kt`.
- Base local: `K/data/local/dao/ProtocoloDao.kt` (sin `contarSinSincronizar`, que es de A4), `VisitaDao.kt`, `K/data/local/entities/Entities.kt`, `K/data/remote/Mappers.kt` y `app/schemas/.../8.json`.
- Borrar: `TecnicoSincronizacionScreen.kt` y `TecnicoMasScreen.kt`.

**Archivos compartidos:**
- DTOs: `ProtocoloDto.fotoUrl` y `motivoRechazo`, `RechazoDto`, `FotoRespuestaDto` y `ContactoTecnicoDto`.
- `ApiService`/`RemoteDataSource`: `subirFoto`, `descargarFoto`, `rechazarProtocolo` con motivo y `contactoTecnico`.
- `InduztekRepository`: `sincronizarProtocolos` con subida de fotos, `revisarProtocolo` con motivo, `tecnicosAsignados`, `descargarFoto` y la conciliación (`conciliarEquipos`, `conciliarVisitas`, `borrarSincronizadosAusentes`).
- Las consultas de conciliación de `InstalacionDao` y `EquipoDao` (no `getInstalacionesDeEmpresaParaTecnico` ni `existeSerieEnEmpresa`, que son de A4).
- `AppDatabase` versión 8.
- `SupervisorViewModel.descargarFoto`.
- En `TecnicoViewModel`: historial y filtros.
- En `BottomNavBar`: Protocolos y Perfil.
- En `MainActivity`: las pestañas nuevas.

**Probar:**
- 20 pruebas OK.
- Actualizar la app sobre una versión anterior → no se cae (prueba la migración 7→8).
- El técnico sincroniza un protocolo con foto; el supervisor lo abre, ve la foto y lo rechaza con motivo; el técnico ve el motivo.

### A4 — Base del modo sin señal
**Commit:** `Base local v9, reglas de medición, inspección y envío automático`

**Qué queda funcionando:** todavía nada visible para el técnico. Queda lista la base: las tablas `empresa_asignada`, `inspeccion` e `inspeccion_equipo` (con `tipo_nuevo`), la lógica de los 7 pasos y el envío automático con WorkManager. Si un equipo tiene un tipo escrito a mano, el envío primero crea el tipo con `POST /tipos-equipo` y después el equipo. Las migraciones son `MIGRATION_8_9` y `MIGRATION_9_10`, y la base queda en la **versión 10**.

**Archivos propios:**
- Base local: `K/data/local/MigracionInspeccion.kt`, `dao/EmpresaAsignadaDao.kt`, `dao/InspeccionDao.kt` y `entities/EntitiesInspeccion.kt`.
- Repositorio y envío: `K/data/repository/InspeccionRepository.kt` y `K/data/sync/EnviadorInspecciones.kt`, `EnvioInspeccionesWorker.kt` y `ProgramadorEnvio.kt`.
- Lógica: `K/ui/util/ReglasMedicion.kt`, `SemanaVisitas.kt`, `K/ui/viewmodel/FormulariosRegistro.kt` e `InspeccionViewModel.kt`.
- Prueba: `T/ReglasMedicionTest.kt`. Borrar `T/MedicionViewModelTest.kt`; sus 3 pruebas pasan a `ReglasMedicionTest` y el total sigue en 20.
- Esquemas: `app/schemas/.../9.json` y `10.json`.

**Archivos compartidos:**
- `AppDatabase`: versión 10, las 3 entidades, los 2 DAOs, `MIGRATION_8_9` y `MIGRATION_9_10`.
- DTO `TipoEquipoCrearDto` y `crearTipoEquipo` en `ApiService` y `RemoteDataSource`.
- `FormulariosRegistro`: `TIPO_EQUIPO_NUEVO = 0` y `CampoEquipo.TIPO_NUEVO`. En `ValidacionInstalaciones.filtrarEquipo`: `TIPO_NUEVO` (30) y largos de TAG (20), marca, modelo y serie (25).
- DAOs: `ProtocoloDao.contarSinSincronizar`, `EquipoDao.existeSerieEnEmpresa` e `InstalacionDao.getInstalacionesDeEmpresaParaTecnico`.
- `TokenStore.olvidarEnMemoria`.
- `InduztekRepository`: `actualizarDatosTecnico(): Boolean` y el guardado de `empresa_asignada` en `descargarDatosTecnico`.
- `AppContainer`: `inspecciones`, `enviador` y `programarEnvio`.
- `AppViewModelProvider`: `InspeccionViewModel`.
- `gradle/libs.versions.toml` y `app/build.gradle.kts`: `androidx.work:work-runtime-ktx:2.11.2`.

Las clases de formulario (`CampoInstalacion`, `CampoEquipo`, `InstalacionFormState`, `EquipoFormState`) **se mueven** de `RegistroTerrenoViewModel.kt` a `FormulariosRegistro.kt`. Hasta A5, quítalas de `RegistroTerrenoViewModel.kt` para que no estén duplicadas.

**Probar:**
- 20 pruebas OK.
- La migración 8→9 debe calzar con `9.json`. Para comprobarlo, instalar sobre la versión de A3 y abrir: no debe caerse.

### A5 — Pantallas del técnico paso a paso
**Commit:** `Técnico: inspección paso a paso, Inicio por semana y fecha de visita`

**Qué queda funcionando:**
- El técnico tiene las pestañas **Inicio · Protocolos · Perfil**.
- Inicio muestra "Esta semana" y "Otras empresas"; al tocar una empresa parte la inspección en 7 pasos: subestación → equipos (solo identificación) → mediciones → comentarios → GPS → fotos → resumen.
- Funciona sin señal y se envía sola al volver la conexión.
- El supervisor pone, cambia y quita la fecha de visita en el detalle de la empresa.

**Archivos propios:**
- Pantallas: `K/ui/screens/tecnico/inspeccion/*.kt` (8 archivos) y `K/ui/screens/tecnico/TecnicoInicioScreen.kt`.
- Borrar: `TecnicoMedicionesScreen.kt`, `TecnicoEquiposScreen.kt`, `K/ui/viewmodel/MedicionViewModel.kt` y `RegistroTerrenoViewModel.kt`.

**Archivos compartidos:**
- `TecnicoViewModel` (empresas de la semana, borrador, por enviar, con error y `enviarAhora`).
- `UiModels` (`TecnicoTab` = INICIO, PROTOCOLOS, PERFIL), `ShellViewModel` (pestaña inicial INICIO) y `BottomNavBar` (sin Mediciones ni Equipos).
- `MainActivity`: la inspección a pantalla completa y las pestañas nuevas.
- `RegistrarEquipoDialog`: parámetros `soloIdentificacion` y `permitirTipoNuevo` (chip "Otro" con campo para escribir el tipo).
- `Componentes.kt`: parámetro `mayusculas`.
- El paso 2 usa una sola lista con casillas para equipos registrados y nuevos.
- El resumen tiene **Editar equipo** y **Editar mediciones** para corregir uno solo y volver al resumen.
- Fecha de visita: DTO `AsignacionDto.fechaVisita` y `FechaVisitaDto`; `cambiarFechaVisita` en `ApiService`, `RemoteDataSource`, `InduztekRepository` y `EmpresasViewModel`; la fila de fecha en `EmpresaDetalle`.
- `AppViewModelProvider`: quitar `MedicionViewModel` y `RegistroTerrenoViewModel`, y pasar `inspecciones` y `programarEnvio` a `TecnicoViewModel`.

**Probar:** 20 pruebas OK, y luego la QA de la sección 9.

## 8. Para probar todo junto

- **Backend:**
  - `docker compose up --build -d` en microservicios.
  - Para crear cuentas hace falta un `.env` (no se sube) con `MAIL_USUARIO` y `MAIL_CLAVE`: correo de Gmail y contraseña de aplicación de 16 letras.
  - Sin `.env`, crear cuentas responde 503 a propósito.
- **Cuentas semilla:** `supervisor@induztek.cl` / `Supervisor123!` y `tecnico@induztek.cl` / `Tecnico123!`.
- **Primer ingreso:** el técnico debe entrar **una vez con señal** para guardar sus empresas en el teléfono. Desde ahí puede trabajar sin señal.

## 9. Estado y lo que falta probar

**Ya probado** (con Docker y emulador):
- Recorrido completo con señal: 2 equipos con foto, comentarios y GPS llegan al servidor y el supervisor los aprueba.
- Segunda visita reutilizando un equipo registrado.
- Fechas de visita: no deja elegir días pasados.
- Validaciones de cada paso, TAG y serie repetidos, alerta sobre 45 °C y humedad mayor que 100.
- Cerrar la app a mitad y continuar; entrar sin señal; GPS sin permiso.
- 15 casos de API del backend nuevo.

**Falta probar:**
1. Inspección en modo avión → al quitarlo se envía sola, con la app abierta y con la app cerrada.
2. Choque en el servidor (misma subestación o serie repetida en la empresa) → aparece "No se pudo enviar" → **Revisar**, corregir y **Reintentar envío**.
3. Con una inspección por enviar, entrar como supervisor → no se envía nada hasta que vuelva el técnico.
4. Supervisor → Protocolos → tocar un protocolo → se ve la foto.

**Conocido:**
- En el emulador, el mapa del paso 5 a veces cierra el emulador (problema de GPU). En un teléfono real no pasa.
- El historial de la app trae una clave de Google Maps antigua: conviene restringirla en Google Cloud.

**Mejora opcional para después:** se pueden recortar unas 400–500 líneas sin cambiar el comportamiento, principalmente en `InspeccionViewModel.kt` y `PasoUbicacion.kt`.
