# Induztek: resumen de estudio (Sumativa 3)

Este archivo junta todo lo que conversamos sobre el proyecto, los DTO, el proyecto del profe y las pruebas unitarias de la app. Sirve para estudiar en el notebook.

> No hay que subirlo a git. Es material de estudio.

---

## 1. Contexto del proyecto

| | App Android | Microservicios |
|---|---|---|
| Carpeta | `C:\Users\Admin\Desktop\induztek original proyecto` | `D:\microservicios_induztek` |
| Repo | `josecontrerasss/APP_Induztek` (rama `main`) | `josecontrerasss/microservicios_induztek` (rama `main`) |
| Tecnología | Kotlin, Jetpack Compose, Material 3, Room, Retrofit, MVVM | Spring Boot 4, Java 21, Eureka, Gateway, Feign, MySQL, JWT |
| Pruebas | 13 pruebas unitarias en 4 archivos (`app/src/test`) | 264 pruebas, más del 98 % de cobertura con JaCoCo |

### Qué exige el instructivo
- **Microservicios:** 3 o más servicios, cada uno con su propia MySQL, Feign o WebClient, Swagger, API Gateway, Eureka y **80 % de cobertura** (JaCoCo).
- **App:**
  - **10 o más pruebas unitarias** en 3 o 4 archivos, solo en `app/src/test`. No pide pruebas de pantalla ni `androidTest`.
  - Nombre, logo, splash y APK firmado (.jks).
- **Defensa:** cada integrante defiende sus pruebas de forma individual.

### Usuarios de prueba
| Rol | Correo | Clave |
|---|---|---|
| Técnico | `tecnico@induztek.cl` | `Tecnico123!` |
| Cliente | `cliente@mineranorte.cl` | `Cliente123!` |
| Supervisor | `supervisor@induztek.cl` | `Supervisor123!` |

### Datos de prueba en la base
- Las 6 **"Empresa Prueba Auditoria"** y **"Constructora Andes Ltda"** las creó Claude al correr las pruebas de API y probar el registro. **No son datos precargados.**
- Los precargados son solo **Minera del Norte SpA**, **Juan Pérez** (técnico) y **María González** (supervisor).
- Hay 2 formas de limpiarlo:
  - **A.** Borrar solo los datos de prueba (recomendada).
  - **B.** `docker compose down -v`. **Ojo:** borra **todo**, también los usuarios creados por ustedes.
- Sigue pendiente elegir A o B.

---

## 2. DTO: Request y Response

La diferencia es **la dirección** en que viaja el dato.

| | Request (petición) | Response (respuesta) |
|---|---|---|
| Dirección | Cliente → servidor | Servidor → cliente |
| Qué lleva | Lo que el usuario envía | Lo que el servidor devuelve |
| Ejemplo | `LoginRequest(correo, clave)` | `LoginResponse(token, id, rol, nombre)` |
| Validaciones | Sí: `@NotBlank`, `@Email`, `@Size` | Normalmente no |
| Nunca lleva | `id`, `rol`, `fechaCreacion` (los decide el servidor) | La clave o el hash |

### Por qué se separan
1. **Seguridad:** el cliente no puede mandar un `rol: "SUPERVISOR"` ni un `id` ajeno, porque esos campos no existen en el Request.
2. **No se filtran datos internos:** el `claveHash` nunca sale en el JSON.
3. **Cada uno cambia por separado.**

El flujo es siempre **Request → Entidad (BD) → Response**. La entidad nunca entra ni sale directo de la API.

**Frase para la defensa:** "El DTO es el contrato de la API: define qué entra y qué sale. Por eso hay uno para cada sentido."

---

## 3. El proyecto del profe (MiRegistro) comparado con el nuestro

| | MiRegistro (profe) | Induztek (nuestro) |
|---|---|---|
| Tamaño | Chica: login, registro, perfil y lista | Grande: 3 roles, sincronización, mediciones, mapa y PDF |
| Datos | Solo Retrofit | Room (caché sin conexión) + Retrofit |
| Repository | `UsuarioRepository(usuarioApi, rolApi)`: recibe **interfaces** | `InduztekRepository(database, remote, tokenStore)`: recibe **clases concretas** |
| ViewModels | `LoginViewModel()`, sin parámetros | `LoginViewModel(repository, session, messages)` |
| Estado | `StateFlow` síncrono | `StateFlow` + `viewModelScope.launch` (asíncrono) |
| Librerías de prueba | Solo JUnit 4 | JUnit 4 + Kotest + MockK + coroutines-test + vintage |
| Cómo simula | `FakeUsuarioApi`, escrito a mano | `mockk()` |
| Corrutinas | `runBlocking` | `Dispatchers.setMain(UnconfinedTestDispatcher())` |
| Pruebas | 4 archivos, 16 pruebas | 4 archivos, 13 pruebas |

### Por qué nosotros necesitamos MockK y coroutines-test
- Nuestro Repository depende de **Room**. No se puede crear sin una base de datos, así que se **simula** con `mockk<InduztekRepository>()`.
- Nuestros ViewModels usan `viewModelScope.launch`, que corre en `Dispatchers.Main` (el hilo principal de Android). En un PC ese hilo **no existe**. Por eso `Dispatchers.setMain(...)` lo reemplaza por uno de prueba.

### Qué copiamos del profe
1. El patrón **AAA** y `@Before` para que cada prueba parta limpia.
2. La técnica de **"romper solo una cosa"**.
3. Pruebas de código puro, como las de validaciones, que no necesitan nada extra.

---

## 4. Patrón AAA y la técnica de "romper solo una cosa"

Son dos ideas distintas que se usan juntas.

### Patrón AAA: el **orden** de la prueba
1. **Arrange (preparar):** dejar todo listo.
2. **Act (ejecutar):** llamar a la función.
3. **Assert (verificar):** comprobar el resultado.

```kotlin
viewModel.onLoginEmailChange("a@b.cl")   // Arrange
viewModel.iniciarSesion()                // Act
viewModel.uiState.value.passwordError shouldBe "Ingresa tu contraseña"   // Assert
```

### "Romper solo una cosa": **qué** puede fallar
1. Se llena **todo bien**.
2. Se daña **un solo campo**.
3. Se verifica que falla **por esa razón**.

Así, si la prueba se cae, se sabe **exactamente** qué regla dejó de funcionar.

| | AAA | Romper una cosa |
|---|---|---|
| Ordena | Los pasos | Los datos de entrada |
| Se usa | En todas las pruebas | En validaciones |

---

## 5. Cómo correr las pruebas

- **En Android Studio:** clic derecho en `app/src/test`, luego **Run 'Tests in...'**. También sirve el triángulo verde al lado de cada `@Test`.
- **En la terminal:**

```powershell
.\gradlew.bat testDebugUnitTest
```

- **Resultado actual:** las 13 pasan, con 0 fallas y 0 omitidas.
- **Gradle** (`app/build.gradle.kts`):
  - `testImplementation`: kotest-runner-junit5 6.2.5, kotest-assertions-core, mockk 1.14.5 y kotlinx-coroutines-test 1.10.2.
  - `testRuntimeOnly`: junit-vintage-engine 5.13.4. Sirve para que JUnit 5 ejecute las pruebas escritas con JUnit 4.
  - `testOptions { unitTests.all { it.useJUnitPlatform() } }`

### Advertencia "Java 25 is not supported by Byte Buddy"
- **No es un error.** Si aparece `BUILD SUCCESSFUL`, la prueba pasó.
- Sale porque Android Studio corre las pruebas con **Java 25**, y Byte Buddy, que MockK usa por dentro, declara soporte oficial solo hasta Java 24.
- **Arreglo:** File → Settings → Build Tools → Gradle → **Gradle JDK = 21**.
- Otra opción es agregar `-Dnet.bytebuddy.experimental=true` a las pruebas en Gradle. No está hecho.

---

## 6. Las 13 pruebas, explicadas

**Regla que decidimos:** comparar siempre con **valores escritos a mano**, nunca con la misma variable que entra a la prueba. Si se compara el objeto consigo mismo, la prueba pasa siempre y no detecta nada.

**Nombres:** quedaron en camelCase (`rutConDigitoVerificadorCorrectoEsValido`), porque se ve más profesional que los nombres con espacios.

### 6.1 `security/ValidacionesSeguridadTest.kt` (5 pruebas, código puro)

No tiene `@Before` ni `mockk` porque `RutValidator`, `PasswordPolicy` y `FiltrosEntrada` son `object`: no hay nada que construir.

```kotlin
package com.example.app_induztek.security

import com.example.app_induztek.ui.util.FiltrosEntrada
import io.kotest.matchers.shouldBe
import org.junit.Test

class ValidacionesSeguridadTest {

    @Test
    fun rutConDigitoVerificadorCorrectoEsValido() {
        RutValidator.esValido("12.345.678-5") shouldBe true
    }

    @Test
    fun rutConDigitoVerificadorIncorrectoEsInvalido() {
        RutValidator.esValido("12.345.678-9") shouldBe false
    }

    @Test
    fun claveSinMayusculaNiNumeroNiEspecialNoCumpleLaPolitica() {
        val resultado = PasswordPolicy.evaluar("abcdefgh")

        resultado.longitudOk shouldBe true
        resultado.tieneMayuscula shouldBe false
        resultado.tieneNumero shouldBe false
        resultado.tieneEspecial shouldBe false
        resultado.valida shouldBe false
    }

    @Test
    fun claveConTodosLosRequisitosCumpleLaPolitica() {
        PasswordPolicy.evaluar("Tecnico123!").valida shouldBe true
    }

    @Test
    fun filtroDecimalAceptaComaLimitaEnterosYDecimales() {
        FiltrosEntrada.decimal("1234,567", maxEnteros = 3, maxDecimales = 2) shouldBe "123.56"
    }
}
```

| Prueba | Qué demuestra |
|---|---|
| RUT correcto | `12.345.678-5` es válido: el dígito 5 sale del módulo 11 |
| RUT incorrecto | Con el dígito cambiado a 9 se rechaza. El validador no acepta cualquier cosa |
| Clave débil | `abcdefgh` cumple el largo (8), pero no tiene mayúscula, número ni especial, así que `valida` es `false` |
| Clave fuerte | `Tecnico123!` cumple las 4 condiciones |
| Filtro decimal | `1234,567` → `123.56`: cambia la coma por punto y deja 3 enteros y 2 decimales |

**Cálculo del RUT 12.345.678:**
- Productos, de derecha a izquierda: 8×2 + 7×3 + 6×4 + 5×5 + 4×6 + 3×7 + 2×2 + 1×3 = 138.
- 138 % 11 = 6.
- 11 − 6 = **5**.

### 6.2 `iu/LoginViewModelTest.kt` (3 pruebas, con MockK)

```kotlin
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private lateinit var repository: InduztekRepository
    private lateinit var session: SessionManager
    private lateinit var viewModel: LoginViewModel

    @Before
    fun preparar() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = mockk()
        session = SessionManager(mockk<TokenStore>(relaxed = true))
        viewModel = LoginViewModel(repository, session, UserMessages())
    }

    @After
    fun limpiar() {
        Dispatchers.resetMain()
    }

    @Test
    fun conCamposVaciosMuestraErroresYNoConsultaAlServidor() {
        viewModel.iniciarSesion()

        viewModel.uiState.value.emailError shouldBe "Ingresa tu correo"
        viewModel.uiState.value.passwordError shouldBe "Ingresa tu contraseña"
        coVerify(exactly = 0) { repository.autenticar(any(), any()) }
    }

    @Test
    fun conCredencialesCorrectasAbreSesionConElRolDelServidor() {
        val usuario = UsuarioEntity(id_usuario = 10, id_rol = 2, rut = "76.123.456-7", nombre = "Minera del Norte SpA", correo = "cliente@mineranorte.cl")
        coEvery { repository.autenticar("cliente@mineranorte.cl", "Cliente123!") } returns
            ResultadoLogin.Exito(usuario, InduztekRepository.ROL_CLIENTE, sinConexion = false)
        viewModel.onLoginEmailChange("cliente@mineranorte.cl")
        viewModel.onLoginPasswordChange("Cliente123!")

        viewModel.iniciarSesion()

        session.user.value?.id_usuario shouldBe 10
        session.user.value?.correo shouldBe "cliente@mineranorte.cl"
        session.role.value shouldBe UserRole.CLIENTE
        viewModel.uiState.value.error.shouldBeNull()
    }

    @Test
    fun conCredencialesInvalidasMuestraErrorYNoAbreSesion() {
        coEvery { repository.autenticar(any(), any()) } returns ResultadoLogin.CredencialesInvalidas
        viewModel.onLoginEmailChange("falso@induztek.cl")
        viewModel.onLoginPasswordChange("Incorrecta1!")

        viewModel.iniciarSesion()

        viewModel.uiState.value.error shouldBe "Correo o contraseña incorrectos."
        session.user.value.shouldBeNull()
    }
}
```

#### Línea por línea de la preparación
| Línea | Para qué |
|---|---|
| `@OptIn(ExperimentalCoroutinesApi::class)` | Permite usar funciones de corrutinas marcadas como experimentales |
| `lateinit var` | La variable se asigna después, en `preparar()` |
| `@Before` | Corre **antes de cada** prueba, así cada una parte con un ViewModel nuevo |
| `Dispatchers.setMain(UnconfinedTestDispatcher())` | Reemplaza el hilo principal de Android, que no existe en el PC. Ejecuta las corrutinas al instante y en orden |
| `repository = mockk()` | Repositorio **falso**. Si se llama sin configurarlo, lanza un error |
| `SessionManager(mockk<TokenStore>(relaxed = true))` | La sesión es **real**, porque queremos ver si guarda el usuario. Solo el `TokenStore` es falso. `relaxed` hace que sus funciones no hagan nada |
| `@After` + `resetMain()` | Devuelve el hilo principal a la normalidad después de cada prueba |

#### Las 3 pruebas
1. **Campos vacíos:** muestra los dos errores y `coVerify(exactly = 0)` comprueba que **no** se llamó al servidor.
2. **Login correcto:**
   - `coEvery ... returns Exito(...)` le enseña al falso qué responder.
   - Se simula al usuario: escribe el correo, escribe la clave y toca el botón.
   - Se verifica con valores fijos: id `10`, el correo, el rol `CLIENTE` y que no haya error.
3. **Credenciales inválidas:** el falso responde `CredencialesInvalidas` para cualquier dato (`any()`). Debe aparecer el mensaje y la sesión debe quedar en `null`.

**Qué prueba en realidad la prueba 2:** no prueba los datos del usuario, que son inventados. Prueba **lo que hace el ViewModel con la respuesta**: que llama a `session.login`, que convierte `ROL_CLIENTE` en `UserRole.CLIENTE` y que no deja ningún error. Si en el código se cambia `ROL_CLIENTE -> UserRole.TECNICO`, la prueba se pone roja.

### 6.3 `iu/SupervisorViewModelTest.kt` (2 pruebas)

La preparación es igual a la de Login. Además tiene una función de apoyo, `protocolo(id, numero)`, que fabrica un `ProtocoloDto` con datos fijos. No lleva `@Test`, así que no es una prueba.

```kotlin
@Test
fun asignarSinElegirEmpresaNiTecnicoMuestraErrorYNoLlamaAlServidor() {
    viewModel.asignar()

    viewModel.uiState.value.error shouldBe "Elige una empresa y un técnico"
    coVerify(exactly = 0) { repository.crearAsignacion(any(), any()) }
}

@Test
fun alAprobarUnProtocoloDesapareceDeLosPendientes() {
    val pendientes = listOf(
        ProtocoloSyncDto(protocolo(1, "PRT-001"), null),
        ProtocoloSyncDto(protocolo(2, "PRT-002"), null)
    )
    coEvery { repository.usuariosPorRol(any()) } returns ResultadoRemoto.Exito(emptyList())
    coEvery { repository.asignaciones() } returns ResultadoRemoto.Exito(emptyList())
    coEvery { repository.protocolosPendientes() } returns ResultadoRemoto.Exito(pendientes)
    coEvery { repository.revisarProtocolo(1, true) } returns ResultadoRemoto.Exito(protocolo(1, "PRT-001"))
    viewModel.cargar()

    viewModel.revisarProtocolo(1, aprobar = true)

    viewModel.uiState.value.pendientes.map { it.protocolo.numero } shouldBe listOf("PRT-002")
}
```

1. **Asignar sin elegir:** muestra el error y **no** le pide al servidor que cree la asignación.
2. **Aprobar un protocolo:**
   - `cargar()` deja 2 pendientes.
   - Se aprueba el 1.
   - Solo queda `PRT-002`.
   - El `map` solo extrae los números del estado. El lado derecho (`listOf("PRT-002")`) es el valor fijo.

### 6.4 `iu/MedicionViewModelTest.kt` (3 pruebas)

El repositorio falso no se configura, porque estas pruebas no llegan a usarlo: la sesión no tiene usuario y no se consulta nada.

```kotlin
@Test
fun temperaturaSobre45GradosActivaLaAlerta() {
    viewModel.onTemperaturaChange("50")
    viewModel.formState.value.isTemperaturaAlerta shouldBe true
}

@Test
fun temperaturaBajoElUmbralNoActivaLaAlerta() {
    viewModel.onTemperaturaChange("40")
    viewModel.formState.value.isTemperaturaAlerta shouldBe false
}

@Test
fun humedadMayorA100EsInvalida() {
    viewModel.onHumedadChange("150")
    viewModel.formState.value.isHumedadOk shouldBe false
}
```

- Si el aceite pasa de **45 °C**, la alerta se enciende. Con 50 se enciende y con 40 no. Entre las dos pruebas queda definido dónde está el límite.
- La humedad es un porcentaje y debe estar entre **0 y 100**, así que 150 es inválido.

---

## 7. Conceptos que pregunta el profe

| Concepto | Respuesta corta |
|---|---|
| `@Test` | Marca la función como prueba. Sin esto no se ejecuta |
| `@Before` / `@After` | Antes y después de **cada** prueba. Las deja independientes |
| `shouldBe` | La verificación (Assert). Falla si los valores no son iguales |
| `shouldBeNull()` | Verifica que el valor sea `null` |
| `mockk()` | Objeto falso, para no depender de Room ni del servidor |
| `relaxed = true` | El falso no da error si lo llaman sin haberlo configurado |
| `coEvery { } returns` | Define qué responde el falso. Lleva `co` porque la función es `suspend` |
| `coVerify(exactly = 0)` | Comprueba que la función **nunca** se llamó |
| `any()` | "Cualquier valor". No importa qué argumento llegue |
| `Dispatchers.setMain` | Reemplaza el hilo principal de Android, que no existe en el PC |
| `UnconfinedTestDispatcher` | Ejecuta las corrutinas al instante, sin esperar |

### `coVerify(exactly = 0)` en detalle
- `verify` comprueba que se llamó a una función. El `co` es para funciones `suspend`.
- `exactly = 0` significa **cero veces**. Sin esa opción, `coVerify` exige al menos una llamada.
- Otras variantes:
  - `coVerify(exactly = 1)`: una sola vez.
  - `coVerify(atLeast = 2)`: dos o más veces.
  - `coVerify { }`: al menos una vez.
- **Frase:** "El ViewModel valida primero y no hace la petición de red si faltan datos."

### ¿Qué devuelve una prueba?
- **`Unit`** (nada). Una prueba no devuelve un valor: **pasa** si termina sin lanzar una excepción y **falla** si un `shouldBe` o un `coVerify` lanza una.
- `iniciarSesion()` tampoco devuelve nada: **cambia el estado** (`uiState`). Por eso la prueba revisa el estado después de llamarla.
- **Frase:** "En MVVM, las funciones del ViewModel no retornan datos, actualizan un `StateFlow`. La prueba verifica ese estado."

### "Probar la prueba"
Se rompe el código a propósito y se comprueba que la prueba se pone roja. Si sigue en verde, la prueba no sirve.

---

## 8. Por qué estas pruebas y no otras

### Por qué estas
1. Son **reglas de negocio** que se rompen sin que nadie lo note: RUT, clave, login, rol, asignaciones, aprobación y alertas.
2. Corren en el PC **en segundos**, sin emulador ni servidor. Eso es una prueba unitaria.
3. Cada una verifica **una sola regla**.
4. Hay de los dos tipos: **código puro** (como las del profe) y **ViewModels con MockK** (lo que pide nuestro diseño).
5. Cubren las partes que defiende cada integrante.

### Por qué no otras
- **Pantallas Compose:** el instructivo no las pide y son frágiles.
- **Room o Retrofit reales:** necesitan emulador o servidor, y eso ya no es unitario.
- **Getters, DTOs y entidades:** son relleno y no prueban ninguna regla.
- **`PasswordHasher`:** usa `android.util.Base64`, que no existe en la JVM.

**Límite:** las pruebas de ViewModel reemplazan el repositorio. Prueban que el ViewModel reacciona bien a cada respuesta, **no** que la red funcione. Eso lo cubren las 56 pruebas de API.

---

## 9. Ensayo de la prueba en vivo

**Ejercicio del profe:** "En `ValidacionesSeguridadTest`, escribe una prueba que demuestre que `RutValidator.formatear("123456785")` devuelve `"12.345.678-5"`. Tienes 5 minutos. Después la corres y me muestras que pasa."

### Lo que evalúa
1. Que tenga `@Test`.
2. Que el nombre diga qué prueba, en camelCase como las demás.
3. Que compare con un valor escrito a mano.
4. Que la corras y pase.

### Preguntas de seguimiento
- ¿Por qué esta prueba no necesita `@Before` ni `mockk`, y la de Login sí?
- Si alguien borra la línea que pone los puntos en `formatear`, ¿qué pasa con tu prueba?
- ¿Qué otro caso del RUT probarías? Pista: un dígito verificador `K`.

### Ejercicio extra
En `LoginViewModelTest`: cuando el servidor responde `ResultadoLogin.SinConexion`, la pantalla debe mostrar `InduztekRepository.MENSAJE_SIN_CONEXION`.

> Hazlo sin mirar las respuestas. Después compáralo con el estilo de las pruebas de la sección 6.

---

## 10. Pendientes

1. **Commit de las 13 pruebas.** Están sin subir y el commit se hace solo con su permiso.
2. **Limpieza de las empresas de prueba:** elegir A o B (sección 1).
3. Quitar `androidTestImplementation(libs.androidx.compose.ui.test.junit4)` de Gradle, porque no se pide androidTest.
4. **APK firmado (.jks):**
   - Ustedes crean el `.jks` y la contraseña. Después se configura `signingConfigs`.
   - El release bloquea http, así que hace falta HTTPS (Port Forwarding de VS Code) o permitirlo.
5. Ensayar el sistema **sin Docker** (Laragon o XAMPP). Orden de arranque: Eureka → servicios → gateway.
6. **API externa (IE 3.1.4):** falta `MAPS_API_KEY` o usar Open-Meteo. Confirmar con el profe.
7. **Trello (IE 3.3.2).**
8. José debe cambiar la rama por defecto del repo de microservicios de `parte-1-base` a `main`.
9. Crear el `.env` con Gmail para la recuperación de contraseña. Sin él, responde 503.
10. **IP del PC:** si cambia, hay que actualizar `API_BASE_URL` en `local.properties` (hoy `192.168.1.2`) y recompilar.
11. **Menores:**
    - `.gitattributes` para el build con Docker en Windows.
    - Límite de intentos del código de recuperación.
    - Eliminar asignación sin pedir confirmación.
