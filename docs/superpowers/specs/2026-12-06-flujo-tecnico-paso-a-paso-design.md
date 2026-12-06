# Diseño: flujo del técnico paso a paso (con y sin señal)

Fecha: 2026-12-06 · App: `C:\Users\Admin\Desktop\induztek mejorado` · Backend: `D:\microservicios_induztek_mejorado`

Las decisiones que tomé yo (Claude) están marcadas con **[decisión mía]**. Lo demás lo pidió o lo confirmó el usuario.

---

## 1. Qué se quiere y por qué

1. **El supervisor asigna empresas al técnico y le programa el día de visita.** Al entrar, el técnico ve **qué empresas le tocan esta semana**.
2. Al tocar una empresa, parte un recorrido **pantalla por pantalla**, en el mismo orden en que se trabaja en terreno:
   1. la **subestación**, con sus datos;
   2. los **equipos** que hay (de 1 a 20), registrados a mano con sus datos;
   3. las **mediciones** (parámetros) de cada equipo;
   4. un **comentario por equipo**: la anomalía o "sin comentarios";
   5. la **ubicación GPS**, marcada una vez como validación de que está en terreno;
   6. una **foto de evidencia por equipo**.
3. **Funciona con y sin señal.** Cuando vuelve la conexión, los datos se envían **solos** a la base de datos.
4. **Cada empresa es independiente.** Dos empresas pueden tener una subestación "SE-01", o un equipo con el mismo número de serie, sin chocar, porque no comparten equipos.
5. **Se borran los datos de prueba**, para que un técnico nuevo parta sin nada.

**Por qué** (lo deduje, no lo dijo con estas palabras): hoy la subestación y los equipos se crean en ventanas sueltas, y *Nueva medición* es un formulario largo que guarda un equipo a la vez. El técnico tiene que saber adónde ir y qué hacer, y en qué orden. Con el recorrido guiado, la app lo lleva paso a paso y no lo deja saltarse nada (GPS, foto).

## 2. Metas, no-metas y anti-metas

**Metas**
- El técnico ve sus empresas de la semana, ordenadas por día.
- Hay un solo recorrido guiado, desde la empresa hasta las fotos.
- Todo el recorrido funciona en modo avión.
- El envío es automático al volver la señal, aunque la app esté cerrada.
- Los códigos de subestación y los números de serie son únicos **solo dentro de cada empresa**.
- El técnico parte con la base vacía: solo sus empresas asignadas y los tipos de equipo.

**No-metas** (no se hacen ahora)
- Una vista de calendario completa, visitas que se repiten solas o varias fechas por técnico y empresa.
- Bloquear al técnico por la fecha: la fecha solo ordena y agrupa.
- Cambiar las pantallas del cliente. El supervisor y el cliente siguen recibiendo **un protocolo por equipo**, igual que hoy.
- Mediciones distintas según el tipo de equipo.
- Comparar el GPS con una ubicación guardada de la subestación, porque las subestaciones no tienen coordenadas.

**Anti-metas** (si pasa esto, falló aunque "funcione")
- **Se pierden datos ingresados sin señal** por cierre de la app, batería o un error de envío.
- **Hay duplicados en el servidor** por reintentos de envío.
- **El técnico queda trabado** en un paso por no tener señal.
- **Las mediciones quedan guardadas en el equipo equivocado.**

## 3. Restricciones encontradas

- **Hoy, crear la subestación y los equipos necesita internet**, porque se envían directo al servidor (`crearInstalacion` y `crearEquipo`). Las mediciones, en cambio, se guardan en el teléfono (Room) y se envían después (`sincronizarProtocolos`).
- **En el teléfono, las tablas `instalaciones`, `equipos` y `visitas` usan los mismos ids que el servidor.** Al actualizar, se borra lo que el servidor ya no tiene. Por eso, lo que se crea sin señal **no puede vivir en esas tablas** hasta que el servidor lo confirme.
- **Reglas de duplicados en el servidor hoy:**
  - El código de la subestación es único en **todo el sistema**: lo exige la base de datos con `uk_instalacion_codigo UNIQUE (codigo)`.
  - El número de serie es único en **todo el sistema**: lo exige solo el servicio, con `existsByNumeroSerieNormalizado`.
  - El TAG es único dentro de cada subestación.
  - Las dos primeras reglas **cambian** (ver la sección 9).
- **El técnico no puede pedir la lista de subestaciones de una empresa.** `/clientes/{id}/instalaciones` es solo para el supervisor o para el mismo cliente. El técnico usa `/tecnicos/{id}/instalaciones`, que trae las subestaciones donde tiene una orden de trabajo (visita).
- **El servidor crea la orden de trabajo sola** cuando el supervisor registra una subestación, cuando asigna al técnico (para las subestaciones que ya existían) y cuando el mismo técnico registra la subestación. Cada protocolo necesita esa orden de trabajo.
- **La asignación técnico–empresa hoy no tiene fecha.** Solo tiene `fecha_asignacion`, que guarda cuándo se asignó, y es única por par (`uk_asignacion_cliente_tecnico`).
- **La sesión dura 8 horas.** El token queda guardado en el teléfono (`TokenStore`), pero `AuthInterceptor` usa el token **en memoria**: con la app cerrada, hay que restaurarlo.
- **Los 3 tipos de equipo** (Transformador, Interruptor y Celda MT) ya vienen cargados en el teléfono, así que sirven sin señal.
- **El usuario pidió no agregar más pruebas unitarias a la app.** Hoy son 20 y deben seguir siendo 20. Los microservicios deben mantener **80 % de cobertura** con JaCoCo.
- **La app hoy no tiene ninguna librería para trabajo en segundo plano.**

## 4. Enfoques

| | Enfoque | A favor | En contra |
|---|---|---|---|
| **A (elegido por el usuario)** | **Guardar todo en el teléfono y enviarlo por partes, en orden**: subestación → equipos → fotos → protocolos, usando los endpoints de hoy. Cada parte que el servidor confirma queda anotada; si se corta la señal, el envío sigue donde quedó | El backend casi no cambia y se reutiliza el envío de protocolos con foto, que ya está probado | La app tiene que llevar la cuenta de qué partes ya se enviaron. Los choques (un TAG o un número de serie repetido) aparecen recién al enviar, y el técnico los corrige |
| B | **Enviar la inspección completa en un solo paquete** a un endpoint nuevo que guarda todo o nada | Nunca queda nada a medio enviar | Se coordinan dos servicios (instalaciones y protocolos) y las fotos van aparte igual. Es mucho más backend, con más pruebas para mantener el 80 % |

**Programación de visitas** (el usuario eligió la **B simple**):

| | Opción | Resultado |
|---|---|---|
| A | Asignación fija, sin fecha | Descartada |
| **B simple (elegida)** | Una **fecha de visita** por técnico y empresa, que el supervisor pone o cambia. El técnico ve "Esta semana" ordenada por día | Elegida: es lo que pidió el usuario y suma más o menos un 15 % de trabajo |

## 5. Pantallas

**Evaluación antes de crear o quitar pantallas:**

| Cambio | ¿Se hace? | Ventaja | Desventaja |
|---|---|---|---|
| Pantalla nueva **"Inspección"**: el recorrido de 7 pasos, a pantalla completa | ✅ | Es lo pedido: un orden claro que no deja saltarse nada | Es una pantalla nueva con 7 pasos |
| **Inicio del técnico** con "Esta semana", "Otras empresas" y las inspecciones pendientes | ✅ Se rediseña la que existe | El técnico ve de inmediato adónde tiene que ir | — |
| **Fecha de visita** en el detalle de la empresa (supervisor) | ✅ Se agrega a una pantalla que existe | El supervisor programa sin pantallas nuevas | Hay que cambiar la fecha cada semana |
| Quitar las pestañas **Mediciones** y **Equipos** del técnico | ✅ | Todo lo que hacían queda dentro de la inspección, sin dos caminos para lo mismo | El técnico ya no crea un equipo suelto fuera de una inspección. El supervisor sí puede |
| Pestañas **Protocolos** y **Perfil** | Se mantienen | Ya funcionan: el historial tiene filtros y muestra el motivo de rechazo | — |
| Separar cada paso en un archivo propio | ✅ **[decisión mía]** | Archivos chicos y fáciles de revisar | Más archivos |

Las pestañas del técnico quedan así: **Inicio · Protocolos · Perfil**.

### 5.1 Inicio del técnico

```
Hola, Juan Pérez
Sábado, 6 de diciembre

┌──────────────────────────────────────────────┐
│ ⟳ 2 inspecciones por enviar   [Enviar ahora] │   (solo si hay)
│   Se envían solas cuando haya señal           │
└──────────────────────────────────────────────┘
┌──────────────────────────────────────────────┐
│ ⚠ 1 inspección no se pudo enviar   [Revisar] │   (solo si hay)
└──────────────────────────────────────────────┘
┌──────────────────────────────────────────────┐
│ ▶ Continuar inspección en curso               │   (solo si hay borrador)
│   Minera Norte · SE-05 · Paso 3 de 7          │
└──────────────────────────────────────────────┘

Esta semana
┌──────────────────────────────────────────────┐
│ LUN 8   Minera Norte S.A.                  >  │
│         2 subestaciones                       │
├──────────────────────────────────────────────┤
│ MIÉ 10  Eléctrica Sur & Cía. Ltda.         >  │
│         Sin subestaciones                     │
└──────────────────────────────────────────────┘

Otras empresas
┌──────────────────────────────────────────────┐
│ Agrícola Los Andes        Visita: 15 dic   >  │
│ Constructora Pacífico     Sin fecha        >  │
└──────────────────────────────────────────────┘
```

- **"Esta semana"** va de lunes a domingo, según la fecha del teléfono, ordenada por día. Incluye los días que ya pasaron de esta semana, porque esa visita podría seguir pendiente.
- **"Otras empresas"** agrupa las que no tienen fecha o tienen fecha en otra semana. Primero las próximas y al final las sin fecha. **El técnico igual puede trabajar en ellas [decisión mía]**: la fecha no bloquea nada.
- **Tocar una empresa** inicia una inspección nueva en esa empresa.
- **Hay una sola inspección en curso a la vez [decisión mía].** Si hay un borrador y el técnico toca otra empresa, la app pregunta: *Continuar la que tienes* o *Descartarla* (con confirmación).
- **Sin empresas asignadas**, la pantalla dice: *"El supervisor aún no te asigna ninguna empresa."*
- **Las empresas y sus fechas se guardan en el teléfono al iniciar sesión y al actualizar**, para verlas sin señal.

### 5.2 Supervisor: fecha de visita

En el detalle de cada empresa, en la lista de técnicos asignados:

```
Técnicos asignados
┌──────────────────────────────────────────────┐
│ Juan Pérez                                    │
│ Visita: lunes 8 dic        [Cambiar] [Quitar] │
├──────────────────────────────────────────────┤
│ Tomas Prueba                                  │
│ Sin fecha de visita        [Poner fecha] [Quitar]
└──────────────────────────────────────────────┘
```

- **Cambiar** y **Poner fecha** abren el selector de fecha de Material 3 (`DatePickerDialog`). También se puede **quitar la fecha**.
- **No se aceptan fechas pasadas [decisión mía].**
- **Al crear una empresa con técnico, o al asignar un técnico, la fecha queda vacía [decisión mía].** Se pone después en el detalle. Así el formulario de crear empresa no cambia.
- Si no hay señal, se muestra el error de siempre (el supervisor trabaja en línea).

### 5.3 Inspección: estructura común

```
┌──────────────────────────────────────────────┐
│ ←  Minera Norte                               │
│    Paso 2 de 7 · Equipos                      │
│ ████████░░░░░░░░░░░░░░░░░░                     │
├──────────────────────────────────────────────┤
│               (contenido del paso)             │
├──────────────────────────────────────────────┤
│   [ Atrás ]                  [ Siguiente ]    │
└──────────────────────────────────────────────┘
```

- **Siguiente** revisa el paso. Si falta algo, marca los errores en ese mismo paso y no avanza.
- **Atrás**, o el botón atrás del teléfono, vuelve al paso anterior. En el paso 1 vuelve a Inicio, y **el borrador se conserva**.
- **El borrador se guarda en el teléfono mientras el técnico escribe [decisión mía].** Si la app se cierra o se acaba la batería, sigue desde Inicio → *Continuar*.

### 5.4 Los 7 pasos

**Paso 1 · Subestación**
- Muestra las subestaciones de **esa empresa** guardadas en el teléfono y el botón **Nueva subestación**.
- **Elegir una existente sirve para la siguiente visita:** el técnico no vuelve a registrar la subestación ni sus equipos.
- **Nueva subestación** pide código, nombre, ubicación y observaciones de acceso, con las mismas reglas de hoy (`ValidacionInstalaciones`). El código se compara **solo con las subestaciones de la misma empresa** guardadas en el teléfono.
- **"Especificaciones" son esos 4 datos que ya existen [decisión mía, a confirmar].** Agregar datos técnicos, como tensión o potencia de la subestación, obliga a cambiar más el backend.

**Paso 2 · Equipos**
```
Equipos de esta inspección (3 de 20)
☑ TR-01 · Transformador · ABB          (ya registrado)
☐ INT-01 · Interruptor · Siemens       (ya registrado)
● TR-02 · Transformador · WEG     [Editar] [Quitar]   (nuevo)
[ + Agregar equipo ]
```
- Si la subestación ya existía, muestra sus equipos para marcar cuáles se revisan hoy. **Ninguno viene marcado [decisión mía].**
- **Agregar equipo** abre el formulario de hoy, con las mismas reglas: tipo, TAG, marca, modelo, número de serie, año, potencia, tensión primaria y secundaria, corriente y observaciones.
- Sin señal, la app revisa dos cosas:
  - que el TAG no se repita en la subestación;
  - que el número de serie no se repita entre los equipos de **la misma empresa** guardados en el teléfono, incluidos los de esta inspección.
- La inspección lleva **mínimo 1 y máximo 20 equipos**.

**Paso 3 · Mediciones** (una página por equipo)
```
Equipo 2 de 3 · TR-02 Transformador
[TR-01 ✓] [TR-02 •] [INT-01]
Tensión primario (V)   Tensión secundario (V)
Corriente (A)          Resistencia de aislamiento (MΩ)
Temperatura del aceite (°C)   Humedad relativa (%)
```
- **Son las mismas 6 mediciones de hoy, para todos los tipos de equipo [decisión mía]**, con las mismas reglas:
  - todas son obligatorias;
  - la resistencia debe ser mayor que 0, y acepta los prefijos `>` o `<`;
  - la humedad va de 0 a 100;
  - **una temperatura sobre 45 °C da alerta**.
- **Siguiente** pasa al equipo que sigue. Después del último, pasa al paso 4.
- Los chips de arriba permiten saltar entre equipos y muestran ✓ en los que están completos.

**Paso 4 · Comentarios** (uno por equipo)
- Un campo de texto por equipo, de hasta 200 caracteres. **Si queda vacío, se guarda "Sin comentarios".**
- Si el equipo tiene una alerta, aparece un aviso que sugiere describir la anomalía. **No es obligatorio [decisión mía].**

**Paso 5 · Ubicación**
- El botón **Validar ubicación en terreno** toma la posición GPS y muestra las coordenadas, la precisión y el mapa. Reutiliza `BotonUbicacionMedicion`.
- **Se marca una sola ubicación para toda la inspección**, y se guarda en cada protocolo.
- **Es obligatoria.** Se acepta con una **precisión de 100 m o menos [decisión mía]**; si es peor, ofrece *Reintentar*.
- **Sin señal, el GPS igual funciona**, pero el mapa puede verse vacío: por eso las coordenadas también se muestran en texto.
- Si el permiso de ubicación o el GPS están apagados, la app explica cómo activarlos.

**Paso 6 · Fotos** (una por equipo)
```
TR-01 · Transformador     [miniatura]  Volver a tomar · Quitar
TR-02 · Transformador     [ Tomar foto ]
```
- **La foto es obligatoria para cada equipo.** Siguiente no avanza si falta alguna.
- **Se usa la misma cámara de hoy [decisión mía]:** `TakePicturePreview`, que da una foto de baja resolución. La alta resolución, con `TakePicture` y `FileProvider`, queda como mejora futura.

**Paso 7 · Resumen**
- Muestra la subestación, los equipos (con ⚠ si tienen alerta), el comentario de cada uno, la ubicación y las fotos ✓.
- **Finalizar inspección** la deja *por enviar* y vuelve a Inicio con el mensaje *"Inspección guardada. Se enviará sola cuando haya señal."* Si hay señal, el envío parte de inmediato.
- **La fecha de la prueba es la del momento en que se finaliza**, no la del envío.

## 6. Datos en el teléfono (Room v8 → v9)

Se agregan tablas nuevas **[decisión mía]**. Las tablas que ya existen no cambian.

| Tabla | Para qué | Campos principales |
|---|---|---|
| `empresa_asignada` | Ver las empresas y su fecha sin señal | id_asignacion, id_cliente, id_tecnico, nombre, fecha_visita (puede ir vacía) |
| `inspeccion` | Guardar el borrador y la cola de envío | id local, id_tecnico, id_cliente, nombre_cliente, **estado** (`BORRADOR`, `POR_ENVIAR`, `CON_ERROR`), paso_actual, id_instalacion_servidor (vacío si la subestación es nueva y no se ha enviado), datos de la subestación nueva (código, nombre, ubicación, observaciones), latitud, longitud, precisión, fecha_finalizada, error |
| `inspeccion_equipo` | Guardar cada equipo de la inspección | id local, id_inspeccion (con borrado en cascada), orden, id_equipo_servidor (vacío si es nuevo y no se ha enviado), es_nuevo, datos del equipo, las 6 mediciones, comentario, ruta de la foto, **id_protocolo_local** (se llena al convertirlo en protocolo), error |

La migración `MIGRATION_8_9` solo crea estas tablas.

## 7. Envío automático

**Cuándo se dispara.** Se agrega WorkManager (`androidx.work:work-runtime-ktx`) con un trabajo único, `envio_inspecciones`, que exige conexión y reintenta con espera exponencial **[decisión mía]**. Se programa en estos momentos:
- al finalizar una inspección;
- al iniciar sesión;
- al corregir una inspección con error;
- con el botón **Enviar ahora** de Inicio, que reemplaza la tarjeta de sincronizar que hoy está en Mediciones.

WorkManager lo ejecuta apenas hay conexión, aunque la app esté cerrada.

**Qué hace el trabajo con cada inspección `POR_ENVIAR`**, de la más antigua a la más nueva:

1. **Sesión.** Restaura el token del técnico dueño de la inspección (`TokenStore.restaurar(idTecnico)`).
   - Si no hay token o el servidor responde 401, se detiene sin error. La inspección queda *por enviar* y se reintenta al próximo inicio de sesión.
   - **[decisión mía]** Si en la app hay una sesión abierta de **otro** usuario, por ejemplo el supervisor en el mismo teléfono, esas inspecciones no se envían en ese momento. Así nunca se mezclan sesiones.
2. **Subestación**, solo si es nueva y todavía no tiene id del servidor: llama a `crearInstalacion`.
   - Si responde **409**, el código ya existe **en esa misma empresa**, porque con el cambio de la sección 9 no puede chocar con otra. Llama a `actualizarDatosTecnico` y adopta la subestación con ese código en esa empresa: es la misma, ya sea porque se perdió la respuesta anterior o porque el supervisor la creó mientras tanto. Si no la encuentra, pasa a `CON_ERROR` con el mensaje del servidor.
   - Si responde **403**, pasa a `CON_ERROR`: *"Ya no tienes asignada esta empresa."*
   - Guarda el id del servidor **apenas lo recibe**.
3. **Orden de trabajo.** Llama a `actualizarDatosTecnico` y luego a `getUltimaVisitaIdDeTecnico(instalación, técnico)`. Si no hay orden de trabajo, pasa a `CON_ERROR`.
4. **Equipos nuevos** que todavía no tienen id del servidor: llama a `crearEquipo` por cada uno.
   - Si responde **409**, busca el TAG en `equiposDeInstalacion`:
     - si hay un equipo con ese TAG **y el mismo número de serie**, lo adopta, porque es el mismo equipo;
     - en cualquier otro caso, ese equipo pasa a `CON_ERROR` con el mensaje del servidor (TAG o número de serie repetido en la empresa).
   - **[decisión mía]** No se adopta un equipo solo porque coincide el TAG: podría ser otro equipo y las mediciones quedarían en el equipo equivocado.
   - Guarda cada id apenas lo recibe.
5. **Convertir en protocolos.** Por cada equipo que ya tiene id del servidor y todavía no tiene protocolo, en una sola transacción, crea `ProtocoloEntity` y sus 6 `MedicionEntity` con el **mismo formato de hoy**:
   - número `PT-año-milisegundos`;
   - `observaciones` = el comentario (o "Sin comentarios") + ` [GPS: lat, lon]`;
   - `fotoPath`;
   - resultado `OBSERVADO` si hay alerta, o `APROBADO` si no.

   Luego guarda `id_protocolo_local`.
6. **Enviar.** Llama a `sincronizarProtocolos(idTecnico)`, que ya existe: sube las fotos y después los protocolos. También envía los protocolos antiguos que hayan quedado pendientes.
7. **Cerrar.** Cuando todos los protocolos de la inspección quedan sincronizados, se borran sus filas. Desde ese momento se ven en *Protocolos* como *En revisión*.

**Si se corta la señal a la mitad:** como cada id se guarda apenas llega, el siguiente intento sigue desde ese punto sin duplicar nada.

**Si una inspección queda con error:**
- En Inicio aparece *"No se pudo enviar"*, con el motivo.
- **Revisar** abre la inspección en el paso del problema: el paso 1 si es el código, o el paso 2 si es el TAG o el número de serie. El técnico corrige y toca **Reintentar envío**.
- También puede **descartarla**, con confirmación.

**Mensajes:** si la app está abierta cuando termina un envío, muestra *"Inspección enviada"*.

## 8. Borrado de los datos de prueba (necesita confirmación)

Se hace **solo en la base del clon**, con SQL de una sola vez. **No es una migración de Flyway**, para que nunca corra en otra base. **No se puede deshacer.**

| Base | Qué se borra | Qué se mantiene |
|---|---|---|
| `instalaciones` | 2 subestaciones ("SE-01 Planta Norte" y "LUL pepito"), 2 equipos ("Transformador T-01" y "lolaso") y 3 órdenes de trabajo | Las 7 asignaciones técnico–empresa y los 3 tipos de equipo |
| `protocolos` | 2 protocolos, sus 12 mediciones y sus fotos guardadas en el volumen | — |
| `autenticacion` | Nada | Usuarios, empresas y solicitudes |

En el emulador se borran los datos de la app, para que el técnico parta en blanco.

## 9. Backend: solo el servicio `instalaciones`

**Migración `V5`:**
- Quita `uk_instalacion_codigo` y crea `uk_instalacion_cliente_codigo UNIQUE (id_cliente, codigo)`.
- Agrega a `asignacion` la columna `fecha_visita DATE NULL`.

**Códigos y números de serie por empresa:**
- `crearInstalacion` usa `existsByIdClienteAndCodigo` en vez de `existsByCodigo`.
- `crearEquipo` revisa el número de serie normalizado **solo entre los equipos de las subestaciones de la misma empresa**, con una consulta nueva en `EquipoRepository` que une equipo con instalación por `id_cliente`.
- Los mensajes de 409 dicen *"...en esta empresa"*.
- **La regla queda igual para el supervisor y para el técnico.**

**Fecha de visita:**
- `AsignacionDTO` agrega `fechaVisita` (`yyyy-MM-dd`, puede ir vacía). Esto también cambia lo que devuelven `GET /asignaciones` y `GET /tecnicos/{id}/empresas`.
- Se agrega `PUT /asignaciones/{id}/fecha-visita` con `{ "fechaVisita": "2026-12-08" }` o `null` para quitarla.
  - Solo puede usarlo el supervisor.
  - Rechaza fechas pasadas con un 400.
  - Si la asignación no existe, responde 404.
- `POST /asignaciones` no cambia: la fecha parte vacía.

**Pruebas:** se ajustan las pruebas de los servicios y controladores de instalaciones y asignaciones (códigos por empresa y fecha de visita), y se agregan las necesarias para mantener el **80 %** con `mvn verify`.

**Sin cambios:** `autenticacion`, `protocolos`, el gateway y Eureka.

**Cambios en la app que vienen del backend:**
- `AsignacionDto` agrega `fechaVisita`.
- `ApiService` y `RemoteDataSource` agregan la llamada nueva.
- `EmpresasViewModel` agrega poner, cambiar y quitar la fecha.

## 10. Pruebas y QA

**Pruebas unitarias de la app:** siguen siendo **20**. Las 3 de `MedicionViewModelTest` (alerta sobre 45 °C, temperatura normal y humedad sobre 100) **se adaptan** al lugar donde queden las reglas de medición. No se agregan pruebas nuevas.

**Microservicios:** `mvn verify` en verde, con 80 % o más en instalaciones.

**API contra Docker:** casos nuevos en el script del scratchpad:
- dos empresas con "SE-01": las dos se crean;
- la misma empresa con "SE-01" dos veces: 409;
- el mismo número de serie en dos empresas: OK;
- el mismo número de serie en la misma empresa: 409;
- poner, cambiar y quitar la fecha de visita;
- intentar poner una fecha pasada: 400;
- el técnico intenta poner una fecha: 403.

**QA en el emulador con Docker:**
1. El supervisor pone fechas en dos empresas: el técnico las ve en "Esta semana" ordenadas por día, y la otra aparece en "Otras empresas".
2. Recorrido completo con señal (subestación nueva y 2 equipos): llega al servidor y el supervisor ve 2 protocolos con foto, comentario y GPS.
3. Recorrido completo **en modo avión**: queda *por enviar*. Al quitar el modo avión se envía solo, con la app abierta y también con la app cerrada.
4. Se corta la señal a mitad del envío: al volver, no hay duplicados en la base.
5. Número de serie repetido en la misma empresa: aparece *No se pudo enviar*, el técnico lo corrige y se envía.
6. Se cierra la app en el paso 3: *Continuar* recupera todo.
7. Segunda visita a una subestación existente, sin registrar los equipos de nuevo.
8. Validaciones de cada paso, el límite de 20 equipos y el GPS sin permiso.

**Al terminar, informe detallado** con la QA y lo que no se pudo probar.

## 11. Reparto del trabajo: qué va a ChatGPT 6.2

Esto sigue la regla del usuario: lo repetitivo va a ChatGPT 6.2 con razonamiento *high*, y yo diseño el encargo, reviso, compilo y pruebo antes de dejarlo.

| Parte | Quién | Por qué |
|---|---|---|
| Backend: migración `V5`, consultas nuevas, `PUT` de la fecha de visita, DTO y **sus pruebas** | **ChatGPT 6.2** | Sigue patrones que ya están en el proyecto |
| App: entidades y DAO de Room, `MIGRATION_8_9` | **ChatGPT 6.2** | Es código repetitivo con un patrón claro |
| App: pantallas de los 7 pasos, Inicio nuevo y fecha en el detalle de la empresa (composables) | **ChatGPT 6.2** | Es la mayor parte del código, con estilo y componentes que ya existen (`CampoTextoInduztek`, etc.) |
| App: `InspeccionViewModel` (estado y validación de los pasos) | ChatGPT 6.2 hace el borrador y yo lo reviso a fondo | Tiene reglas que no pueden fallar |
| App: el trabajo de envío (WorkManager, 409, adopción, conversión a protocolos) | **Yo** | Es delicado: ahí se juegan las anti-metas (pérdida de datos, duplicados) |
| Unir todo, compilar, pruebas, Docker, emulador, QA e informe | **Yo** | Necesita herramientas |

**Para poder delegar hace falta lo siguiente:**
- **La clave de OpenRouter.** Hoy no hay ninguna guardada en el PC. Se usa solo como variable de entorno al ejecutar, nunca en archivos.
- **El tope mensual del espacio de trabajo de OpenRouter**, que es de USD 2 y estaba superado. Si no se sube, las llamadas van a fallar.
- **Verificar en OpenRouter el nombre exacto del modelo** antes de usarlo.

Si no hay clave o saldo, lo hago yo, y queda anotado en el informe.

## 12. Lo que queda a criterio de quien programe

- Cómo se reparten los composables y los ViewModels, siguiendo el patrón de hoy: `AppViewModelProvider` y StateFlow.
- Cada cuánto se guarda el borrador: al escribir con un pequeño retardo, o al cambiar de paso.
- Las consultas DAO y los valores de reintento de WorkManager.
- Los textos exactos, en español chileno simple y sin términos técnicos (nada de "SQLite" ni "sincronizar base").
- Borrar los archivos que dejan de usarse (`TecnicoMedicionesScreen`, `TecnicoEquiposScreen`, `RegistrarInstalacionDialog`, `RegistrarEquipoDialog`, `MedicionViewModel` y `RegistroTerrenoViewModel`), **reutilizando antes sus campos, validaciones, GPS y cámara** en los pasos nuevos. Si el supervisor usa alguno de esos diálogos, se mantiene.

## 13. Riesgos

- **Si el técnico pasa más de 8 horas sin señal**, el token vence y el envío espera a que vuelva a iniciar sesión. No se pierde nada.
- **Probar WorkManager en el emulador** requiere alternar el modo avión. Se prueba igual.
- **El cambio de la regla del código de subestación toca una restricción de la base.** La migración `V5` corre sobre la base del clon. En la base original solo correría si alguien levanta esa versión del código.
- **El cambio obligatorio de contraseña sigue dependiendo de la app.** Ya está anotado como pendiente en el informe.
