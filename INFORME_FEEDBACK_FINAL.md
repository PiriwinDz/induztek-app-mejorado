# Informe: feedback final del profe (versión mejorada)

Carpetas de trabajo, **solo locales y sin GitHub**:
- App: `C:\Users\Admin\Desktop\induztek mejorado`
- Microservicios: `D:\microservicios_induztek_mejorado`

Las carpetas originales **no se tocaron**.

---

## 1. Resumen en una tabla

| # | Feedback del profe | Estado | Dónde se nota en la app |
|---|---|---|---|
| 1 | Enviar la clave temporal al correo | ✅ Hecho (falta tu `.env` de Gmail para que salga el correo) | Al crear un técnico o una empresa |
| 2 | Mejorar la creación de clientes | ✅ Hecho | Supervisor → *Empresas* → *Nueva empresa* (con técnico asignado de inmediato). Se eliminó el autoregistro público |
| 3 | Mejorar la creación y asignación de equipos | ✅ Hecho | Supervisor → *Empresas* → empresa → subestaciones → equipos. El técnico también puede crear en terreno |
| 4 | Mejor orden y separación de pantallas | ✅ Hecho (solo lo necesario) | Supervisor: *Empresas · Protocolos · Técnicos*. Técnico: *Protocolos* y *Perfil* separados |
| 5 | Fotos en el servidor y en la BD solo la URL | ✅ Hecho y probado de punta a punta | La foto se sube al sincronizar; el cliente la ve en el detalle del protocolo |
| 6 | Protocolos pendientes visibles para el técnico | ✅ Hecho | Técnico → *Protocolos*: filtros Sin enviar / En revisión / Aprobados / Rechazados, con el motivo del rechazo |
| + | Pedidos tuyos durante el trabajo | ✅ Hecho | Sin autoregistro; el supervisor asigna el técnico al crear la empresa; el cliente ve el correo y el teléfono de su técnico; se borraron los datos de ejemplo |

---

## 2. Qué se hizo, punto por punto, y por qué

### Punto 1: clave temporal por correo
- **Backend (autenticación):** nuevo `CorreoService`, que envía un correo con el tipo de cuenta, el correo de acceso y la contraseña temporal (formato `Tec123456!` para técnicos y `Cli123456!` para empresas, que siempre cumple la política de claves).
- **Si el correo no sale** (por ejemplo, sin `.env` de Gmail), la cuenta **se crea igual** y la clave aparece **una sola vez** en pantalla para que el supervisor la entregue.
- **Por qué así:** la defensa no depende de que Gmail funcione ese día, y nunca queda una cuenta creada sin forma de entrar.
- **Detalle técnico:** si no hay cuenta de Gmail configurada, ni siquiera intenta conectarse. Antes esperaba unos 10 segundos hasta fallar y la pantalla se sentía colgada.

### Punto 2: creación de clientes
- **Se eliminó el autoregistro** (`POST /auth/registro` y la pantalla *Regístrate aquí*). En el login ahora dice *"¿Tu empresa aún no tiene cuenta? Solicítala a tu supervisor de Induztek."*
- **Por qué:** con el registro abierto, cualquiera que encontrara la app podía crear empresas falsas sin límite. Además, la clave enviada al correo **verifica de paso que el correo existe**.
- **El supervisor crea la empresa** con RUT, razón social, giro, contacto (nombre y cargo), teléfono y correo, **y elige su técnico en el mismo formulario**.
- **Validaciones** en la app y en el servidor: RUT con dígito verificador (no se aceptan números repetidos como 11.111.111-1), razón social, teléfono chileno de 9 dígitos y correo con letras.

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

---

## 3. Pruebas realizadas (QA)

### Pruebas unitarias (todas pasan)
| Módulo | Pruebas | Cobertura de líneas |
|---|---|---|
| App (4 archivos en `app/src/test`) | 20 | — |
| Autenticación | 118 | sobre 80 % (JaCoCo exige 80) |
| Instalaciones | 115 | sobre 80 % |
| Protocolos | 106 | sobre 80 % |

### Pruebas contra la API
- **21 de 21** pruebas específicas de los cambios: crear empresas y técnicos, fotos, rechazo con motivo, permisos por rol, archivos maliciosos.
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

---

## 4. Lo que NO hace o falta (con prioridad)

| Prioridad | Qué | Por qué importa | Cómo se resuelve |
|---|---|---|---|
| 🔴 Alta | **Configuración de firma en `build.gradle`** (rúbrica IE 3.3.1) | La rúbrica pide *"build.gradle, .jks"*. Hoy la firma se hace solo con el asistente de Android Studio | Agregar `signingConfigs` que lea un `keystore.properties` local (no se sube). Tú pones las claves |
| 🔴 Alta | **Subir las mejoras a GitHub** (rúbrica IE 2.3.2) | Los clones están desconectados, así que el profe no ve estos commits | Cuando lo decidas: llevar los cambios a los repos originales en commits chicos |
| 🔴 Alta | **`.env` de Gmail** | Sin él no salen la clave temporal ni la recuperación de contraseña | Crearlo tú con el comando que te di (y revocar la clave que pegaste en el chat) |
| 🟡 Media | **APK release** con estos cambios | El APK firmado que existe es de la versión anterior | Generarlo de nuevo con *Build → Generate Signed APK → release* |
| 🟡 Media | La sesión no se recuerda al cerrar la app | El supervisor y el cliente tienen que volver a entrar | Guardar la sesión y validar el token al abrir |
| 🟢 Baja | El signo menos se borra en la temperatura | `-5` queda como `5` | Permitir el signo negativo en el filtro de temperatura |
| 🟢 Baja | El mensaje del TAG muy corto dice "Solo letras..." | Confunde: el problema real es el largo | Mensaje *"Entre 2 y 100 caracteres"* |
| 🟢 Baja | El teléfono se guarda tal como se escribió | Se ven formatos distintos (`987654321` y `+56 9 8765 4321`) | Normalizar a `+56 9 XXXX XXXX` al guardar |
| 🟢 Baja | La API de asignaciones acepta ids que no existen, y la de protocolos acepta temperatura y humedad fuera de rango | Desde la app no pasa, solo llamando directo a la API | Validar en el servidor |
| ℹ️ | **La base del clon tiene datos de mis pruebas** | Eléctrica Sur, Pedro Soto, SE-01, Transformador T-01 y un protocolo rechazado | Puedo dejarla limpia si me dices (solo la base del clon) |

No se probó de punta a punta: el envío real de correos (falta el `.env`), la creación de subestaciones o equipos **desde el técnico** en esta versión (usa la misma validación compartida que ya se probó con el supervisor) y el APK release nuevo.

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
