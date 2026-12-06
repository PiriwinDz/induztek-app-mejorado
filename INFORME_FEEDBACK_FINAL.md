# Informe: feedback final del profe (versión mejorada)

Carpetas de trabajo, **solo locales y sin GitHub**:
- App: `C:\Users\Admin\Desktop\induztek mejorado`
- Microservicios: `D:\microservicios_induztek_mejorado`

Las carpetas originales **no se tocaron**.

---

## 1. Resumen en una tabla

| # | Feedback del profe | Estado | Dónde se nota en la app |
|---|---|---|---|
| 1 | Enviar la clave temporal al correo | ✅ Hecho y probado con Gmail real: la clave **solo** llega por correo y en el primer ingreso se obliga a crear una propia | Al crear un técnico o una empresa, y al entrar por primera vez |
| 2 | Mejorar la creación de clientes | ✅ Hecho | Supervisor → *Empresas* → *Nueva empresa* (con técnico asignado de inmediato). Se eliminó el autoregistro público: ahora el cliente envía una **solicitud** desde el login y el supervisor la aprueba o la rechaza |
| 3 | Mejorar la creación y asignación de equipos | ✅ Hecho | Supervisor → *Empresas* → empresa → subestaciones → equipos. El técnico también puede crear en terreno |
| 4 | Mejor orden y separación de pantallas | ✅ Hecho (solo lo necesario) | Supervisor: *Empresas · Protocolos · Técnicos*. Técnico: *Protocolos* y *Perfil* separados |
| 5 | Fotos en el servidor y en la BD solo la URL | ✅ Hecho y probado de punta a punta | La foto se sube al sincronizar; el cliente la ve en el detalle del protocolo |
| 6 | Protocolos pendientes visibles para el técnico | ✅ Hecho | Técnico → *Protocolos*: filtros Sin enviar / En revisión / Aprobados / Rechazados, con el motivo del rechazo |
| + | Pedidos tuyos durante el trabajo | ✅ Hecho | Sin autoregistro; el supervisor asigna el técnico al crear la empresa; el cliente ve el correo y el teléfono de su técnico; se borraron los datos de ejemplo |

---

## 2. Qué se hizo, punto por punto, y por qué

### Punto 1: clave temporal por correo
- **Backend (autenticación):** nuevo `CorreoService`, que envía un correo con el tipo de cuenta, el correo de acceso y la contraseña temporal (formato `Tec123456!` para técnicos y `Cli123456!` para empresas, que siempre cumple la política de claves).
- **El supervisor nunca ve la clave** (pedido tuyo): al crear un técnico o una empresa, la app solo dice *"Se envió la contraseña temporal a X. Al entrar por primera vez deberá crear su propia contraseña."*
- **Si el correo no sale** (por ejemplo, sin `.env` de Gmail), **la cuenta no se crea**: el servidor deshace todo (`@Transactional`) y responde 503. La app muestra *"No se pudo enviar la contraseña temporal a X. La cuenta no se creó: revisa la configuración del correo e inténtalo de nuevo."*, sin borrar lo escrito. Si era una solicitud, queda **pendiente**.
- **Por qué así:** si la clave no llega y nadie la ve, la cuenta quedaría creada sin forma de entrar. Es mejor avisar y reintentar.
- **Cambio de contraseña obligatorio:** la cuenta nueva queda marcada (`debe_cambiar_clave`, migración `V5__agregar_cambio_de_clave_obligatorio.sql`) y el login lo informa (`debeCambiarClave`). Al entrar con la clave temporal, la app muestra **"Crea tu contraseña"** antes de cualquier otra pantalla:
  - nueva contraseña con los 4 requisitos a la vista, más repetirla;
  - no acepta la misma clave temporal;
  - *Cerrar sesión* y el botón atrás vuelven al login;
  - al guardar, el servidor quita la marca y la app sigue a su pantalla normal. Restablecer la clave con el código de recuperación también quita la marca.
- **Detalle técnico:** si no hay cuenta de Gmail configurada, ni siquiera intenta conectarse. Antes esperaba unos 10 segundos hasta fallar y la pantalla se sentía colgada.
- **Un solo lugar para los correos:** `CorreoService` envía la clave temporal, el código de recuperación y el rechazo de solicitudes. `RecuperacionClaveService` ya no arma su propio correo: genera el código y le pide a `CorreoService` que lo envíe. Si falla la clave temporal, la cuenta no se crea; si falla el código de recuperación, responde 503 y el código no queda guardado.

### Punto 2: creación de clientes
- **Se eliminó el autoregistro** (`POST /auth/registro` y la pantalla *Regístrate aquí*). En su lugar, el login tiene el botón *"Solicitar cuenta para mi empresa"* (ver más abajo).
- **Por qué:** con el registro abierto, cualquiera que encontrara la app podía crear empresas falsas sin límite. Además, la clave enviada al correo **verifica de paso que el correo existe**.
- **El supervisor crea la empresa** con RUT, razón social, giro, contacto (nombre y cargo), teléfono y correo, **y elige su técnico en el mismo formulario**.
- **Validaciones** en la app y en el servidor: RUT con dígito verificador (no se aceptan números repetidos como 11.111.111-1), razón social, teléfono chileno de 9 dígitos y correo con letras.

#### Solicitud de cuenta desde el login (pedido tuyo)
- **El cliente** toca *"Solicitar cuenta para mi empresa"* y llena los mismos datos de *Nueva empresa* (aquí el nombre de contacto es obligatorio) más el **motivo** (de 10 a 500 caracteres). Al enviar ve *"Solicitud enviada"* y que la respuesta le llegará por correo.
- **El supervisor** ve *Solicitudes pendientes (n)* arriba de la lista en *Empresas*. Cada tarjeta muestra la empresa, el contacto, el motivo y la fecha.
  - **Revisar y crear** abre el mismo formulario de *Nueva empresa* ya relleno, con el motivo arriba. Elige el técnico y toca *Aprobar y crear empresa*: se crea la cuenta, la clave temporal va al correo y la solicitud queda aprobada.
  - **Rechazar** pide un motivo (de 5 a 255 caracteres), que se envía por correo al solicitante.
- **Se mantiene la creación directa** con *Nueva empresa*, para cuando el supervisor ya tiene los datos.
- **Por qué así y no el autoregistro de antes:** nadie entra sin que un supervisor lo revise, y el supervisor no tiene que escribir los datos a mano.
- **Protección contra abuso** (el formulario es público):
  - las mismas validaciones en la app y en el servidor;
  - solo una solicitud pendiente por RUT o correo, y no si ya existe una cuenta con ellos;
  - máximo 3 solicitudes por hora desde la misma IP (responde 429). Para que el servicio vea la IP real, el gateway ahora reenvía `X-Forwarded-For` (`trusted-proxies` en `api-gateway/application.yml`); sin eso, el límite se aplicaba a todos juntos. El servidor toma la última IP de la lista, así que un `X-Forwarded-For` falso no sirve para saltarse el límite;
  - no se envía correo de confirmación al solicitante, para que nadie pueda usar el formulario para mandar correos a terceros.
- **Backend (autenticación):** tabla nueva `solicitud_cuenta` (migración `V4__crear_solicitudes_de_cuenta.sql`), `POST /auth/solicitudes` (público), `GET /usuarios/solicitudes` y `POST /usuarios/solicitudes/{id}/rechazar` (solo supervisor). Para aprobar se usa el mismo `POST /usuarios/clientes` con el `idSolicitud`.
- **App:** las reglas de la empresa quedaron en un solo lugar (`ValidacionEmpresa`) y los campos en un componente compartido (`CampoEmpresaTexto`), así el formulario público y el del supervisor validan exactamente igual.

### Punto 3: equipos y subestaciones
- **El supervisor** (desde la oficina) crea subestaciones y equipos en **cualquier empresa**. **El técnico** (en terreno) puede crearlos solo en sus empresas asignadas. Los dos ven lo mismo.
- **Por qué los dos:** el supervisor deja todo listo antes de la visita, y el técnico no queda bloqueado si en terreno aparece un equipo que no estaba registrado.
- **Al crear una subestación**, los técnicos asignados a esa empresa la reciben solos (se les crea la visita, u orden de trabajo).
- **Validaciones nuevas** (en la app y en el servidor):
  - código de subestación en mayúsculas, solo letras, números y guiones;
  - TAG válido;
  - año de fabricación no futuro;
  - potencia mayor que 0;
  - tensión secundaria no mayor que la primaria;
  - **número de serie único** en todo el sistema.
- **Se borraron las subestaciones, equipos y protocolos de ejemplo**, con migraciones nuevas (`V4__eliminar_datos_de_ejemplo.sql`). Se mantienen los usuarios base y los tipos de equipo.
- **Bug corregido:** el teléfono guardaba en caché subestaciones y protocolos que ya no existían en el servidor (las `AUD-...` que viste). Ahora al actualizar se borran, **excepto lo que tenga mediciones sin enviar**, para no perder trabajo.

### Punto 4: orden de pantallas (se pensó antes de crear cada una)
| Cambio | ¿Se hizo? | Ventaja | Desventaja |
|---|---|---|---|
| Supervisor: *Empresas → detalle* (reemplaza la pestaña *Asignaciones*) | ✅ | Todo lo de una empresa en un lugar: datos, técnicos, subestaciones y equipos | Una pantalla nueva (el detalle) |
| Técnico: *Sincronizar* + historial pasan a **Protocolos**; *Más* pasa a **Perfil** | ✅ | Los protocolos ya no están repartidos y se eliminó una lista duplicada de pendientes | Cambia la navegación a la que estaban acostumbrados |
| Partir *Nueva medición* en pasos | ❌ | — | Agrega navegación y estado entre pantallas: sobreingeniería |
| Separar el archivo `ClienteSubScreens.kt` (491 líneas) | ❌ | Solo ordena el código, no cambia lo que ve el usuario | — |

### Punto 5: fotos en el servidor
- **Backend (protocolos):** `POST /protocolos/fotos` (solo técnico; JPG o PNG de hasta 5 MB; el tipo se revisa por los bytes reales, no por el nombre) y `GET /protocolos/fotos/{nombre}` (con token). Las fotos se guardan en un **volumen de Docker** para que no se pierdan al reiniciar.
- **En la base de datos se guarda solo la URL** (`/api/protocolos/fotos/<uuid>.jpg`). El servidor **rechaza** cualquier otra cosa, como una ruta del celular.
- **App:** al sincronizar, **primero sube la foto** y después el protocolo con la URL. Si no hay red, no se pierde nada y queda pendiente. El cliente y el técnico ven la foto descargándola del servidor.
- **Seguridad probada:** archivos que no son imagen, fotos de más de 5 MB, rutas como `../../etc/passwd` y descargas sin token se rechazan.

### Punto 6: protocolos pendientes en el técnico
- **No se creó una pantalla nueva:** se mejoró el historial que ya existía. Ahora tiene filtros por **estado de revisión** y etiquetas de color: Sin enviar (naranja), En revisión (azul), Aprobado (verde) y Rechazado (rojo).
- **Motivo del rechazo:** al rechazar, el supervisor **debe escribir el motivo** (de 5 a 255 caracteres). El técnico lo ve en rojo bajo el protocolo y también puede buscarlo.

### Pedidos tuyos durante el trabajo
- **El cliente ve a su técnico** con **correo y teléfono**, y al tocarlos se abre la app de correo o el marcador. Hay un endpoint nuevo, `GET /usuarios/tecnicos/{id}/contacto`, que solo entrega esos datos y solo de técnicos.
- **Quitar un técnico de una empresa pide confirmación.** Antes se borraba con un solo toque; era un hallazgo de la auditoría anterior.
- **Se quitó el mensaje "SQLite local sincronizado ✔"** de *Nueva medición* del técnico (era la única pantalla que lo tenía). Es un detalle técnico que no le sirve a quien usa la app. La tarjeta ahora solo aparece cuando hay mediciones por sincronizar, con su botón.

---

## 3. Pruebas realizadas (QA)

### Pruebas unitarias (todas pasan)
| Módulo | Pruebas | Cobertura de líneas |
|---|---|---|
| App (4 archivos en `app/src/test`) | 20 | — |
| Autenticación | 147 | 98,9 % (JaCoCo exige 80) |
| Instalaciones | 115 | sobre 80 % |
| Protocolos | 106 | sobre 80 % |

### Pruebas contra la API
- **21 de 21** pruebas específicas de los cambios: crear empresas y técnicos, fotos, rechazo con motivo, permisos por rol, archivos maliciosos.
- **23 de 23** pruebas de la solicitud de cuenta (con Docker): validaciones, duplicados por RUT y correo, permisos (sin token y técnico → rechazado), rechazo con motivo, aprobación con datos corregidos, solicitud inexistente o ya aprobada, y límite de 3 por hora por IP.
- **16 de 16** pruebas de la clave solo por correo (con Docker y sin Gmail configurado):
  - crear técnico, crear empresa y aprobar solicitud → 503 con el motivo;
  - en la base no queda ningún usuario nuevo y la solicitud sigue pendiente;
  - una cuenta marcada entra con `debeCambiarClave: true`; al cambiar la clave la marca queda en 0 y el siguiente login dice `false`;
  - una cuenta normal entra con `false`.
- **55 de 55** ataques de la auditoría anterior (datos inválidos, inyección SQL, sin token, un rol entrando a datos de otro). Esos se corrieron sobre la versión anterior.

### Pruebas en el emulador (como QA)
- Login sin enlace de registro.
- Supervisor:
  - *Empresas*: lista, detalle, asignar técnico y quitarlo con confirmación;
  - crear subestación con datos malos (muestra los errores) y con datos buenos;
  - crear equipo con 6 errores a la vez y luego con datos válidos.
- Técnico:
  - ve **solo** su subestación nueva;
  - mide, toma foto, guarda sin enviar y sincroniza;
  - ve *En revisión* y después *Rechazado* con el motivo.
- Supervisor: rechaza desde la app con el diálogo del motivo.
- Cliente: ve a sus 2 técnicos con correo y teléfono.
- Solicitud de cuenta:
  - el login muestra *"Solicitar cuenta para mi empresa"* y abre el formulario;
  - enviar vacío marca los 6 errores (RUT, razón social, contacto, teléfono, correo y motivo);
  - con datos válidos los errores desaparecen y el contador del motivo avanza (64/500);
  - sin servidor aparece *"No hay conexión con el servidor..."* y no se pierde lo escrito;
  - *Volver* y el botón atrás regresan al login, y el formulario vuelve a abrir vacío;
  - con Docker: se envió una solicitud desde la app, el supervisor la vio en *Solicitudes pendientes*, la aprobó con *Revisar y crear* (se creó la empresa con su técnico) y rechazó otra con motivo. El botón *Revisar y crear* se cambió a botón relleno porque se confundía con el fondo.
- Clave solo por correo y cambio obligatorio (con Docker):
  - aprobar una solicitud y crear un técnico sin Gmail configurado muestran el motivo en el formulario, y en la base no se crea nada;
  - el técnico marcado entra y ve **"Crea tu contraseña"** con su nombre;
  - guardar vacío marca *"no cumple los requisitos"* y *"no coinciden"*; repetir la clave temporal marca *"Debe ser distinta a la contraseña temporal"*;
  - con una clave nueva válida entra a su pantalla normal y la marca queda en 0 en la base;
  - el botón atrás en esa pantalla cierra la sesión y vuelve al login;
  - el supervisor, que no está marcado, entra directo como siempre.
- Correo real (Gmail de Induztek configurado en el `.env`). Se usaron direcciones `induztekapp+algo@gmail.com`, que llegan a la misma bandeja de Induztek, para no enviar correos a terceros:
  - crear el técnico *Tomas Prueba* desde la app → diálogo *"Cuenta creada"* con el aviso del correo, y la cuenta queda marcada para el cambio obligatorio;
  - aprobar la solicitud *Empresa QA 2423 SpA* (con el correo corregido por el supervisor) → diálogo *"Empresa creada"* con el técnico asignado, y la solicitud queda APROBADA;
  - rechazar una solicitud con motivo → queda RECHAZADA y el correo sale sin errores;
  - con la clave de 15 letras, Gmail respondía *"Username and Password not accepted"* y la cuenta no se creaba, como corresponde.
- **Error encontrado y corregido:** cuando el servidor respondía 503 con un motivo (el correo no salió), la app mostraba *"No hay conexión con el servidor"*. Ahora, si un error 5xx trae un mensaje del backend, la app muestra ese mensaje; si no trae mensaje (servidor apagado), sigue diciendo que no hay conexión.
- **Error encontrado y corregido:** si el servidor fallaba justo al entrar como supervisor, la app activaba el modo sin conexión (pensado para el técnico en terreno) sin token, y aparecían "No hay conexión con el servidor" y luego "Tu sesión expiró". Ahora el modo sin conexión es solo para técnico y cliente; el supervisor se queda en el login con el mensaje de conexión. Probado con autenticación apagada (supervisor bloqueado, técnico entra sin conexión) y encendida (supervisor entra normal).

---

## 4. Lo que NO hace o falta (con prioridad)

| Prioridad | Qué | Por qué importa | Cómo se resuelve |
|---|---|---|---|
| 🔴 Alta | **Configuración de firma en `build.gradle`** (rúbrica IE 3.3.1) | La rúbrica pide *"build.gradle, .jks"*. Hoy la firma se hace solo con el asistente de Android Studio | Agregar `signingConfigs` que lea un `keystore.properties` local (no se sube). Tú pones las claves |
| 🔴 Alta | **Subir las mejoras a GitHub** (rúbrica IE 2.3.2) | Los clones están desconectados, así que el profe no ve estos commits | Cuando lo decidas: llevar los cambios a los repos originales en commits chicos |
| ✅ Resuelto | **`.env` de Gmail** | Ya funciona con la contraseña de aplicación de 16 letras. Recuerda que **sin él no se pueden crear técnicos ni empresas**: en otro PC hay que repetir los pasos de la sección 7 | Falta revocar la clave que pegaste antes en el chat, si aún no lo hiciste |
| 🟡 Media | El cambio obligatorio lo exige la app, no el servidor | El servidor solo avisa con `debeCambiarClave`. Si alguien entra con la clave temporal, cierra la app en *"Crea tu contraseña"* y después entra **sin internet**, el modo sin conexión lo deja pasar. Al volver a entrar con internet se le pide de nuevo | Que el servidor rechace las demás llamadas mientras la marca esté activa |
| 🟡 Media | **APK release** con estos cambios | El APK firmado que existe es de la versión anterior | Generarlo de nuevo con *Build → Generate Signed APK → release* |
| 🟡 Media | La sesión no se recuerda al cerrar la app | El supervisor y el cliente tienen que volver a entrar | Guardar la sesión y validar el token al abrir |
| 🟢 Baja | El signo menos se borra en la temperatura | `-5` queda como `5` | Permitir el signo negativo en el filtro de temperatura |
| 🟢 Baja | El mensaje del TAG muy corto dice "Solo letras..." | Confunde: el problema real es el largo | Mensaje *"Entre 2 y 100 caracteres"* |
| 🟢 Baja | El teléfono se guarda tal como se escribió | Se ven formatos distintos (`987654321` y `+56 9 8765 4321`) | Normalizar a `+56 9 XXXX XXXX` al guardar |
| 🟢 Baja | La API de asignaciones acepta ids que no existen, y la de protocolos acepta temperatura y humedad fuera de rango | Desde la app no pasa, solo llamando directo a la API | Validar en el servidor |
| ℹ️ | **La base del clon tiene datos de mis pruebas** | Eléctrica Sur, Pedro Soto, SE-01, Transformador T-01, un protocolo rechazado, las empresas "Empresa QA 9959 SpA Ltda" y "Energia Austral SpA", y varias solicitudes "Empresa QA ..." pendientes | Puedo dejarla limpia si me dices (solo la base del clon) |

No se probó de punta a punta:
- **que los correos hayan llegado a la bandeja** de Induztek (Gmail los aceptó sin error, pero yo no puedo abrir esa bandeja) y el primer ingreso usando la clave real del correo;
- la creación de subestaciones o equipos **desde el técnico** en esta versión (usa la misma validación compartida que ya se probó con el supervisor);
- el APK release nuevo.

El resto quedó probado con Docker, en la API y en el emulador (sección 3). La app compila con sus 20 pruebas en verde.

---

## 5. Rúbrica: evidencia y estado

| Criterio | % | Evidencia | Estado |
|---|---|---|---|
| IE 1.3.1 POO | 10 | Clases, `sealed interface` (ResultadoLogin, ResultadoRemoto) con polimorfismo, herencia de `ViewModel` y excepciones propias en Java | ✅ |
| IE 2.3.1 Modularidad + persistencia local | 10 | MVVM (ViewModel / Repository / DAO), Room v8 con migraciones y caché local | ✅ |
| IE 2.3.2 Git colaborativo | 10 | Commits de ambos en GitHub | ⚠️ Faltan los commits de estas mejoras |
| IE 2.4.1 Dos recursos del dispositivo | 15 | Cámara (fotos) y GPS (ubicación). Bonus: marcador y correo del teléfono | ✅ |
| IE 3.1.1 App completa sin errores | 15 | 3 roles completos, probados en el emulador | ✅ (ver pendientes menores) |
| IE 3.1.2 Microservicios + BD + endpoints | 20 | 3 servicios con su propia base MySQL, Eureka, Gateway, Feign, Swagger, Flyway | ✅ |
| IE 3.1.3 API externa | 5 | Google Maps en *Nueva medición* (clave en `local.properties`) | ✅ |
| IE 3.2.1 Pruebas unitarias en la app | 10 | 20 pruebas en 4 archivos | ✅ |
| IE 3.3.1 APK firmado + build.gradle + .jks | 5 | APK firmado con tu certificado | ⚠️ Falta `signingConfigs` en build.gradle y regenerar el release |

---

## 6. Costo de ChatGPT 6.2 (openai/gpt-6.2-sol, razonamiento high, vía OpenRouter)

| Encargo | Tokens | USD | Archivos | Tiempo aprox. |
|---|---|---|---|---|
| Backend protocolos: fotos + motivo de rechazo | 45.423 | 0,31 | 14 | 4,8 min |
| App: fotos, rechazo con motivo, historial del técnico | 62.664 | 0,40 | 18 | 6,0 min |
| Backend autenticación: clave por correo + crear empresas | 38.148 | 0,24 | 11 | 3,7 min |
| App: formulario de usuarios | 37.073 | 0,23 | 10 | 3,6 min |
| Backend instalaciones: permisos, validaciones, borrar ejemplos | 37.230 | 0,23 | 7 | 3,5 min |
| Backend autenticación: quitar autoregistro | 25.529 | 0,15 | 5 | 2,1 min |
| App: datos, caché, validación compartida, sin registro | 49.496 | 0,30 | 16 | ~5 min |
| App: vista Empresas del supervisor | 42.953 | 0,26 | 8 | ~4 min |
| **Total** | **338.516** | **≈ 2,12** | **89** | **≈ 33 min de generación** |

- Los tiempos son aproximados. Los dos últimos corrieron uno después del otro, porque al principio OpenRouter rechazó los pedidos en paralelo por falta de saldo reservado.
- **El último cambio (pestañas del técnico) lo hice yo:** el *workspace* de OpenRouter tiene un **tope mensual de USD 2,00** que se superó. Hay saldo en la cuenta, pero el tope frena las llamadas. Se sube en *openrouter.ai → Workspaces → Settings → Budgets*.
- **Mi parte (Claude):** diseñé cada encargo con un "contrato" para que las partes encajaran, revisé los diffs, corregí 3 errores de ChatGPT (un nombre de función mal, un `trim()` que podía fallar y un archivo que devolvió de más), hice los ajustes chicos, compilé, corrí las pruebas, levanté Docker y probé todo en el emulador. El trabajo total tomó varias horas de reloj.

---

## 7. Cómo levantar la versión mejorada

```powershell
cd D:\microservicios_induztek_mejorado
```
```powershell
docker compose up -d --build
```

Usa una **base de datos propia**, separada de la original. En `Desktop\induztek mejorado\local.properties` la app apunta a `http://192.168.1.2:8080/api/`; si cambia la IP del PC, actualízala y recompila.

Usuarios: `supervisor@induztek.cl` / `Supervisor123!`, `tecnico@induztek.cl` / `Tecnico123!`, `cliente@mineranorte.cl` / `Cliente123!`.

### Configurar el correo (necesario para crear cuentas)
1. En la cuenta de Gmail de Induztek, activa la **verificación en 2 pasos**.
2. Entra a `myaccount.google.com/apppasswords` y crea una **contraseña de aplicación** (16 letras).
3. En `D:\microservicios_induztek_mejorado\.env` deja `MAIL_USUARIO=` con el correo de Induztek y `MAIL_CLAVE=` con las 16 letras **sin espacios**. Escríbelo tú: la clave no se guarda en ningún otro archivo ni se sube a GitHub.
4. Reinicia el servicio:
```powershell
docker compose up -d autenticacion
```
5. Revoca la contraseña que pegaste en el chat (en la misma página de contraseñas de aplicación, o cambiando la clave de la cuenta si era la normal).
