# AppMovilesCarab V2 — ESFOCAR

Aplicación Android de apoyo al estudio para estudiantes en formación. Es un **MVP académico** para DSY1105 — Desarrollo de Aplicaciones Móviles, no un producto institucional aprobado ni conectado a sistemas productivos de Carabineros, ESFOCAR o Duoc UC.

Esta es la **segunda versión del proyecto** (`AppMovilesCarab_V2`). La versión Android indicada por Gradle se mantiene por separado (`versionName 1.0`).

La app permite guardar material de estudio en el dispositivo, practicar con preguntas construidas desde los PDF y gestionar aula entre perfiles ficticios. El microservicio propio Spring Boot/Java administra sesiones de demo, almacena los bytes PDF en el servidor y permite que profesores los compartan con estudiantes. Room conserva la copia local para trabajar sin conexión.

> **Datos de prueba solamente.** No usar RUT, correos reales, información institucional confidencial ni documentos sin autorización.

## Estado actual

- Android nativo en Kotlin, Jetpack Compose y Material 3.
- `applicationId`: `com.example.appcarab`; versión actual `1.0` (`versionCode 1`).
- El idioma predeterminado de la app es español, aunque el sistema Android esté en otro idioma; inglés queda disponible como selección manual en Ajustes.
- Navegación inferior: **Inicio**, **Aula**, **Material** y **Repaso**; el perfil se abre desde el icono superior.
- La vista docente permite vincular estudiantes una vez y luego seleccionar al destinatario para compartir un PDF, enviar mensajes o asignar tareas.
- El acceso incluye recuperación local de contraseña para la demostración: genera un código temporal visible en la app y actualiza la clave guardada en Room.
- Las preguntas de trivia se generan localmente desde texto extraído de los PDF del usuario; ese contenido nunca se envía a servicios externos.
- En Repaso se añade un buscador complementario de libros desde Open Library; no sustituye la trivia privada basada en PDF.
- Los perfiles y secciones mantienen sincronización best-effort con una bandeja Room y WorkManager.
- Los PDF se almacenan localmente y en el backend cuando hay sesión/conectividad; el profesor puede compartirlos entre instalaciones y el estudiante los descarga para uso offline.
- Mensajes y tareas se envían a rutas de aula protegidas por sesión y se descargan al abrir Aula; Room conserva la copia local para continuar sin conexión.
- Los bearer tokens limitan las rutas de recursos al perfil/rol de una sesión de demo, pero no sustituyen autenticación de producción: el login/contraseña se valida localmente y el endpoint que emite sesión solo comprueba perfil/rol sincronizados.

## Funcionalidades por rol

### Estudiante

- Crear una cuenta ficticia, iniciar sesión y editar nombre/correo.
- Ver su ID de perfil.
- Consultar mensajes y tareas locales; recibir PDF que el profesor comparta desde otra instalación.
- Cargar PDF, ver resumen, cambiar categoría, abrir y eliminar documentos.
- Escanear una hoja y guardarla como PDF.
- Crear preguntas de práctica basadas en texto seleccionable de sus documentos.

### Profesor

- Crear perfil de profesor con el código demo `DOCENTE-DEMO-2026`.
- Vincular estudiantes por su ID de perfil; la relación remota queda disponible para compartir desde otras instalaciones.
- Seleccionar un estudiante vinculado y cambiar entre **Compartir**, **Mensaje** y **Tarea**.
- Cargar PDF propios en el servidor y compartirlos con estudiantes vinculados; también puede enviar mensajes y asignar tareas en la copia local.

## Requisitos

- Android Studio con **JDK 21**.
- Android SDK 37 y emulador/dispositivo con Android 13 o superior (`minSdk 33`).
- Para probar la integración local, ADB conectado y backend iniciado.
- Linux/macOS: los comandos usan `./gradlew`. En Windows, usar `gradlew.bat`.

## Ejecutar la app y el backend

### 1. Iniciar el backend

Desde la raíz del repositorio, en una terminal que se mantenga abierta:

```bash
./gradlew -p backend bootRun
```

El backend escucha en `http://localhost:8081`. `bootRun` es un proceso de servidor: la terminal queda ocupada mientras se ejecuta y eso es esperado. Comprueba que arrancó con:

```bash
curl --fail http://localhost:8081/api/v1/health
```

Respuesta esperada:

```json
{"status":"ok","service":"ESFOCAR academic API"}
```

**No inicies una segunda instancia** sobre el mismo directorio: H2 usa el archivo `backend/data/esfocar.mv.db` y puede bloquearlo si dos procesos intentan abrirlo.

### 2. Instalar/ejecutar Android Debug

Con un emulador abierto o un dispositivo Android conectado por ADB:

```bash
./gradlew installDebug
```

También se puede usar **Run ▶** desde Android Studio. La tarea `installDebug` crea el reenvío ADB del puerto 8081 (`adb reverse tcp:8081 tcp:8081`); la app Debug usa `http://127.0.0.1:8081/api/v1/`.

El reenvío se pierde al reiniciar el emulador. Tras reiniciarlo, vuelve a ejecutar desde Android Studio o `./gradlew installDebug`; abrir únicamente el icono de una app que ya estaba instalada no recrea el puente.

Si hay más de un dispositivo ADB conectado, selecciona uno:

```bash
ANDROID_SERIAL=emulator-5554 ./gradlew installDebug
```

Para cambiar la dirección compilada:

```bash
./gradlew installDebug -PapiBaseUrl=http://<host>:8081/api/v1/
```

En un teléfono por USB/ADB se puede usar el puente de igual forma. Si se utiliza una dirección LAN, ambos dispositivos deben estar en la misma red y el firewall debe permitir el puerto 8081.

> El APK Android no se instala en iPhone. Para probar la app hace falta un emulador Android o un teléfono Android.

## API académica

Spring Boot 3.5.7, Java 21, Spring Data JPA y **H2**. El backend de este repositorio no está configurado para PostgreSQL: usa H2 persistente al ejecutar y H2 en memoria en sus pruebas. La API almacena registros JSON genéricos identificados por tipo y clave; el `contenido` se guarda como texto JSON opaco, sin un esquema de dominio rígido.

El código del backend está organizado por capas: los `controller` exponen la API, los `service` contienen las reglas de negocio, los `repository` acceden a H2 mediante Spring Data JPA, los `model` representan las entidades y los `dto` definen los datos de entrada/salida. Los endpoints y contratos HTTP se mantienen iguales.

Tipos permitidos:

- `perfiles`
- `secciones`
- `materiales`

Mensajes y tareas no usan el CRUD genérico: requieren `Authorization: Bearer <token>` y se limitan al profesor/alumno y relación de aula de la sesión.

Endpoints:

| Método | Endpoint | Uso |
|---|---|---|
| `GET` | `/api/v1/health` | Estado del servicio |
| `POST` | `/api/v1/sesiones` | Emitir una sesión bearer de demo para un perfil sincronizado |
| `GET` | `/api/v1/sesiones/actual` | Validar sesión |
| `DELETE` | `/api/v1/sesiones/actual` | Revocar sesión |
| `GET` | `/api/v1/{tipo}` | Listar registros |
| `POST` | `/api/v1/{tipo}` | Crear registro |
| `GET` | `/api/v1/{tipo}/{clave}` | Obtener uno |
| `PUT` | `/api/v1/{tipo}/{clave}` | Reemplazar su contenido |
| `DELETE` | `/api/v1/{tipo}/{clave}` | Eliminar |
| `POST` | `/api/v1/aula/alumnos` | Vincular alumno al profesor de la sesión |
| `GET` | `/api/v1/aula/alumnos` | Consultar alumnos vinculados |
| `POST` | `/api/v1/aula/mensajes` | Enviar mensaje a un alumno vinculado |
| `GET` | `/api/v1/aula/mensajes` | Profesor consulta un alumno vinculado; estudiante consulta sus mensajes |
| `POST` | `/api/v1/aula/tareas` | Asignar tarea a un alumno vinculado |
| `GET` | `/api/v1/aula/tareas` | Profesor consulta un alumno vinculado; estudiante consulta sus tareas |
| `POST` | `/api/v1/documentos` | Subir un PDF con multipart/form-data |
| `GET` | `/api/v1/documentos/mios` | Listar los PDF del perfil autenticado |
| `GET` | `/api/v1/documentos/compartidos` | Listar PDF recibidos por el estudiante |
| `POST` | `/api/v1/documentos/{id}/compartir` | Compartir un PDF con un alumno vinculado |
| `GET` | `/api/v1/documentos/{id}/contenido` | Descargar un PDF propio o compartido |
| `DELETE` | `/api/v1/documentos/{id}` | Eliminar un PDF propio y sus enlaces compartidos |

Ejemplo de creación:

```bash
curl -X POST http://localhost:8081/api/v1/secciones \
  -H 'Content-Type: application/json' \
  -d '{"clave":"demo-01","contenido":"{\"profesorId\":1,\"alumnoId\":2}"}'
```

`clave` es única por tipo y tiene un máximo de 120 caracteres. Los errores principales son `400` para tipo/cuerpo inválido, `404` para registro inexistente y `409` para una clave ya creada.

### Desplegar el backend en Railway

El repositorio incluye un `Dockerfile` y configuración de Railway para compilar y ejecutar únicamente el backend. Para conservar la base H2 y los PDF entre despliegues:

1. Crea un proyecto Railway desde este repositorio y despliega desde la raíz.
2. En el servicio, agrega un **Volume** con mount path `/data`.
3. Define la variable `SPRING_PROFILES_ACTIVE=railway`.
4. Genera un dominio público y confirma que `/api/v1/health` responda correctamente.

El perfil `railway` guarda H2 en `/data/esfocar`, los PDF en `/data/documentos` y deshabilita la consola H2. Railway entrega el puerto mediante `PORT`. Al compilar la app Android para usar ese backend, especifica la URL generada:

```bash
./gradlew assembleDebug -PapiBaseUrl=https://<dominio-railway>/api/v1/
```

En Windows:

```powershell
.\gradlew.bat assembleDebug "-PapiBaseUrl=https://<dominio-railway>/api/v1/"
```

La URL por defecto de `API_BASE_URL` es `http://127.0.0.1:8081/api/v1/`, destinada al desarrollo local. Compilar con Railway no despliega el backend y desplegar el backend no actualiza un APK ya generado.

Este proyecto es un MVP académico: usa sesiones de demo, no autenticación de producción. No publiques datos reales ni documentos confidenciales.

### Sesión de demo y PDF del usuario

Tras login local, la app abre `POST /api/v1/sesiones` con el código/rol del perfil que ya se sincronizó. El backend devuelve un bearer opaco con caducidad de 12 horas; se envía en `Authorization: Bearer <token>`. Los tokens viven en memoria: reiniciar Spring Boot los invalida y el usuario debe iniciar sesión de nuevo. Si el perfil estaba pendiente de sincronización porque el backend no estaba disponible, se puede reintentar la conexión desde la app.

El registro e inicio de sesión locales siguen disponibles si Railway falla. El aviso de sesión distingue falta de conexión, perfil no sincronizado (`401`), rol incorrecto (`403`) y error del servidor; los documentos y demás datos locales permanecen en Room. Al volver a tener sesión, abrir Aula vuelve a descargar mensajes/tareas y el profesor reintenta los mensajes/tareas locales pendientes.

Ejemplo de sesión y carga de un PDF:

```bash
curl -X POST http://localhost:8081/api/v1/sesiones \
  -H 'Content-Type: application/json' \
  -d '{"codigoPerfil":"PROF-<UUID>","rol":"PROFESOR"}'

curl -X POST http://localhost:8081/api/v1/documentos \
  -H 'Authorization: Bearer <token>' \
  -F 'archivo=@unidad.pdf;type=application/pdf' \
  -F 'resumen=Material de prueba' \
  -F 'categoria=Clases'
```

Los bytes se guardan fuera de H2 en `backend/data/documentos/<perfil>/<uuid>.pdf`; H2 conserva propietario, metadatos y comparticiones. El servicio valida la firma `%PDF-`, acepta PDF de hasta 20 MiB y guarda los archivos usando nombres internos generados por el servidor. El profesor debe vincular al alumno antes de compartir. El estudiante lista los PDF recibidos y la app descarga/guarda la copia en Room/almacenamiento privado. Al borrar el documento del profesor se borra la copia del servidor y se revoca el enlace; una copia que el estudiante ya descargó puede seguir en su dispositivo hasta que la elimine.

La configuración de almacenamiento es `APP_DOCUMENTOS_DIRECTORIO` (por defecto `./data/documentos`, relativo al directorio desde donde corre Spring Boot); el tamaño máximo se configura con `APP_DOCUMENTOS_MAX_BYTES` (20 MiB por defecto).

> **Seguridad del MVP:** abrir una sesión valida que el perfil exista en `perfiles` y que su rol coincida, pero el backend no verifica la contraseña. Es un mecanismo de aislamiento de demo, no autenticación segura. No expongas este servicio a Internet ni guardes PDFs sensibles o reales.

La consola H2, habilitada para desarrollo local, está en `http://localhost:8081/db-console`:

- JDBC URL: `jdbc:h2:file:./data/esfocar`
- Usuario: `sa`
- Contraseña: vacía

La interfaz ya no muestra un botón de “Comprobar conexión”. La API se usa internamente al sincronizar datos; para comprobar el servidor en desarrollo se usa `/api/v1/health` desde `curl` o el navegador del computador.

### API externa complementaria: Open Library

En la sección **Repaso** hay un buscador de libros complementarios que consume Open Library directamente desde Android con Retrofit:

- Endpoint: `https://openlibrary.org/search.json`
- Parámetros usados: `q`, `limit=10` y `fields=key,title,author_name,first_publish_year,cover_i,subject`.
- Permite escribir una búsqueda o usar sugerencias como Derecho, Seguridad Pública, Criminología y Constitución.
- Muestra título, autores, año, temas y un enlace a la ficha del libro en Open Library.
- Es un catálogo externo complementario, **no material oficial de ESFOCAR**. La trivia principal sigue generándose localmente desde los PDF; el contenido de esos PDF nunca se envía a Open Library.
- Requiere Internet; si falla, la biblioteca local, el material propio y la trivia PDF siguen funcionando.

Referencia: [Open Library Search API](https://openlibrary.org/developers/api). Esta API externa no debe confundirse con el microservicio propio Spring Boot para usuarios y PDF.

## Sincronización, almacenamiento y límites

### Android / Room

Room conserva localmente:

- cuentas y perfiles de prueba;
- documentos, su resumen, texto extraído y categoría;
- relaciones profesor–estudiante;
- mensajes, tareas y materiales compartidos;
- registros pendientes de enviar al backend.

La sincronización remota de perfiles/secciones se intenta después de guardar localmente. Si falla, el registro queda en una bandeja Room. WorkManager reintenta con requisito de conectividad, backoff exponencial desde 15 segundos y vuelve a programar pendientes al abrir la app. Los PDF que sí se suben se asocian al perfil remoto y cada descarga compartida se importa a la biblioteca local del estudiante.

La sincronización multi-dispositivo está implementada para perfiles vinculados, PDF compartidos, mensajes y tareas. El backend protege estas dos últimas colecciones por bearer y solo devuelve el contenido de un alumno vinculado al profesor o del propio perfil estudiante. En modo offline, mensajes y tareas siguen guardándose localmente; se reintentan cuando el profesor vuelve a abrir Aula con sesión remota.

### PDF y trivia

- Los bytes se copian al almacenamiento privado de la app bajo `filesDir/documentos/{usuarioId}`. Con sesión remota disponible también se suben al almacenamiento propio del backend para compartirlos; la copia local se mantiene para offline.
- Se extrae texto seleccionable de hasta las primeras **20 páginas** y **40.000 caracteres**.
- El resumen local usa hasta cuatro oraciones y un máximo de 700 caracteres.
- La trivia selecciona una oración, oculta un término y ofrece alternativas obtenidas del vocabulario del mismo documento.
- Es un generador heurístico local, no un modelo de IA; documentos breves pueden no tener suficientes oraciones o términos distintos para formar alternativas.
- Las preguntas se crean en el dispositivo. Se indica el nombre del PDF fuente y su contenido no se envía a otra API.
- Los PDF escaneados o de imagen requieren OCR, que **no está incluido**. Sin texto seleccionable, no se puede crear trivia a partir de ese archivo.
- Al compartir se envía una referencia al PDF almacenado, no se vuelve a subir el archivo.

### Cuentas, privacidad y seguridad

- Nombre: 2–5 palabras válidas.
- Correo con formato válido; la cuenta se crea localmente.
- Contraseña: 8–64 caracteres, con mayúscula, minúscula, número y símbolo, sin espacios. La contraseña local se deriva con PBKDF2 y salt; no forma parte del JSON enviado para sincronizar el perfil.
- Recuperación de demostración: el código de seis dígitos vence en 10 minutos, permite hasta cinco intentos y se conserva solo en memoria. No se envía correo; la pantalla muestra el código para probar el flujo con cuentas ficticias.
- ID de perfil: `EST-<UUID>` o `PROF-<UUID>` para cuentas nuevas. Para compatibilidad, el validador acepta también IDs antiguos `EST-######`.
- Código docente de demo: `DOCENTE-DEMO-2026`.
- El bearer de demo limita operaciones por perfil/rol, pero el backend no autentica credenciales locales ni cifra su token en el almacenamiento de app. H2 y su consola son de desarrollo. No exponer este servicio a Internet ni usar datos reales.
- La recuperación de contraseña también es exclusivamente local y de demostración. Al mostrar el código dentro de la app, no verifica la titularidad de una dirección de correo y no debe usarse con cuentas ni contraseñas reales.
- El manifiesto habilita HTTP claro **solo en Debug**; una distribución Release requiere endpoint HTTPS y configuración de seguridad apropiada.

## Arquitectura y directorios

```text
app/src/main/java/com/example/appcarab/
├── modelo/       # Room, DAO, repositorios, Retrofit, PDF y trivia local
├── vistaModelo/  # Estado y lógica observable con ViewModel/StateFlow
├── vista/        # Pantallas y componentes Compose
└── ui/theme/     # Colores, tema y tipografía ESFOCAR

backend/
├── src/main/java/cl/esfocar/api/
│   ├── controller/  # Endpoints REST: registros, aula, documentos y sesiones
│   ├── service/     # Lógica de negocio y validaciones
│   ├── repository/  # Persistencia con Spring Data JPA
│   ├── model/       # Entidades JPA y estado de sesión
│   └── dto/         # Solicitudes y respuestas de la API
├── src/main/resources/ # Configuración H2/puerto
└── src/test/           # Pruebas de integración de la API
```

Tecnologías:

- Android: Kotlin, Jetpack Compose, Material 3, MVVM, Room/SQLite, Retrofit, OkHttp, WorkManager y PDFBox Android.
- Backend: Java 21, Spring Boot, Spring Data JPA y H2.
- Diseño: navegación móvil de cuatro secciones, perfil desde menú superior y paleta verde/dorada de ESFOCAR.

## Compilar y probar

```bash
# App Android
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug

# Backend
./gradlew -p backend test
./gradlew -p backend bootJar
```

### Cobertura de pruebas disponible

Hay 40 pruebas JVM para validadores, resumen/trivia local, repositorios de usuario/API/aula, sincronización y clasificación de errores de sesión. También hay 7 pruebas instrumentadas de Room/Compose y una integración que sincroniza un perfil ficticio, abre/cierra una sesión y comprueba el rechazo de un rol incorrecto en la API indicada por `API_BASE_URL`.

- `testDebugUnitTest`: pruebas JVM de la app (incluye repositorios, validadores y Open Library).
- `compileDebugAndroidTestKotlin`: comprueba que compilen las pruebas instrumentadas.
- `connectedDebugAndroidTest`: pruebas de Room/Compose y la integración HTTP de perfil/sesión; usar un APK compilado con la URL correcta de Railway.
- `./gradlew -p backend test`: 17 pruebas MockMvc de salud, CRUD, sesiones, mensajes/tareas protegidos y ciclo de vida/aislamiento de PDF con H2 en memoria.
- Integración Android contra Railway: `.\gradlew.bat connectedDebugAndroidTest "-PapiBaseUrl=https://<dominio-railway>/api/v1/"` en Windows; usa un perfil ficticio, comprueba el rol y elimina ese perfil al terminar.

JaCoCo genera dos métricas Android para no confundir cobertura de lógica con Compose/Room generado: `jacocoDebugUnitTestReport` informa el proyecto completo y `jacocoCoreLogicReport` mide clases de lógica de usuario, aula, sincronización, validadores, trivia y Open Library. `jacocoCoreLogicCoverageVerification` exige ≥80% de líneas en ese alcance. La última medición fue 87,1% de líneas en lógica core y 84,5% en el backend; el reporte completo Android, que incluye pantallas/UI y código generado no cubierto por JVM, fue 11,5%. Reportes HTML: `app/build/reports/jacoco/jacocoCoreLogicReport/html/index.html` y `backend/build/reports/jacoco/test/html/index.html`. El reporte completo se conserva como contexto, no se presenta como 80% global.

El APK release se firma solo si `APP_RELEASE_SIGNING_PROPERTIES_FILE` apunta a un archivo externo con `storeFile`, `storePassword`, `keyAlias` y `keyPassword`. No guardes ese archivo ni el `.jks` en este repositorio; el `.gitignore` también excluye keystores. Una clave local de demostración no es una clave institucional ni debe compartirse por chat.

Para usar PostgreSQL hace falta configuración y credenciales propias. El PostgreSQL que pudiera estar instalado en el equipo no forma parte del proyecto y no se usa en estas pruebas; no se conecta ni modifica sin que se proporcione la configuración autorizada.

APK Debug:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### APK Release de demostración firmado

Se puede generar un keystore de entrega fuera del repo y guardar sus cuatro propiedades en `$HOME/.android/appcarab-release.properties`. El archivo de propiedades debe apuntar al `.jks` mediante una ruta absoluta. No compartas ni subas ninguno de los dos archivos; conserva una copia segura, porque perder la clave impediría actualizar la misma instalación.

En Windows, con el archivo externo ya preparado:

```powershell
$env:APP_RELEASE_SIGNING_PROPERTIES_FILE="$HOME\.android\appcarab-release.properties"
.\gradlew.bat assembleRelease "-PapiBaseUrl=https://<dominio-railway>/api/v1/"
```

El archivo de propiedades externo contiene `storeFile`, `storePassword`, `keyAlias` y `keyPassword`; no lo copies al árbol del repo. Define `APP_RELEASE_SIGNING_PROPERTIES_FILE` en la terminal antes de compilar. El keystore de esta estación se guarda en el directorio privado `.android` del usuario.

El APK queda en `app/build/outputs/apk/release/app-release.apk`. Esta firma local sirve para la defensa académica y no equivale a una clave institucional o de distribución pública.

## Diagnóstico frente a la rúbrica de Evaluación Parcial 4

Revisión basada en la pauta adjunta de DSY1105. Es un diagnóstico del estado del repositorio, no una nota estimada:

| Indicador | Estado observado | Qué falta para evidenciar el nivel destacado |
|---|---|---|
| **IE 3.1.1 — Pantallas, formularios y flujos (15%)** | Implementación sustancial: acceso, Inicio, Aula, Material, Repaso y perfil. La bienvenida tiene pruebas instrumentadas; el flujo docente se probó en emulador. | Hacer regresión completa de navegación, validación, edición, PDFs, tareas, mensajes y trivia en un dispositivo de defensa. Las pruebas actuales no cubren todos los flujos de UI. |
| **IE 3.1.2 — Microservicio y base de datos (15%)** | Spring Boot/Java, H2 persistente, CRUD genérico y API de archivos; pruebas del backend pasan. | El repositorio usa H2, no PostgreSQL. Si la pauta/defensa exige PostgreSQL, falta acordar y configurar esa base y probar contra ella. |
| **IE 3.1.3 — Integración y CRUD desde la app (15%)** | Sesiones bearer de demo; vinculación, PDF y mensajes/tareas remotos protegidos por perfil/rol. Hay pruebas MockMvc de los ciclos remotos. | Completar la demostración manual desde dos instalaciones: vincular, subir, compartir, descargar y eliminar un PDF; demostrar mensajes y tareas entre perfiles. |
| **IE 3.1.4 — API externa visible (15%)** | Open Library se consume con Retrofit y se muestra en Repaso como fuente complementaria; los PDF permanecen locales. | Demostrarla durante la defensa con Internet y explicar que su catálogo no es material oficial institucional. |
| **IE 3.2.1 — Cobertura lógica ≥80% (15%)** | JaCoCo mide 87,1% de líneas en el alcance `jacocoCoreLogicReport`; backend 84,5% de líneas. Ambos tienen verificación con mínimo 80%. | El reporte completo de Android, que incluye UI y código generado de Android/Room, es más bajo; la pauta debe aclarar el alcance de “lógica”. Ampliar pruebas de ViewModel/Room si exige cobertura global. |
| **IE 3.3.1 — APK Release firmado (10%)** | Se generó `app-release.apk` firmado con clave RSA local externa; `apksigner verify` confirmó firma v2. | Instalar/probar el APK firmado en el dispositivo de defensa y conservar respaldos seguros del `.jks` y sus credenciales. No subirlos al repo público. |
| **IE 3.3.2 — GitHub y Trello (15%)** | Hay historial de commits de Daniel y Hernán; existe la rama `hernan-desarrollo`. | Falta evidencia de tablero/Trello, tareas distribuidas y capturas/enlace para AVA. La integración local de `hernan-desarrollo` debe subirse a `Daniel-Branch` para que esté consolidada en la rama a entregar. |

### Prioridad recomendada

1. Probar desde dos instalaciones la vinculación profesor→estudiante y el ciclo PDF completo.
2. Demostrar mensajes y tareas remotos y revisar la conservación local/offline.
3. Instalar el APK Release firmado y guardar evidencia de la defensa.
4. Conservar los reportes JaCoCo y ejecutar las suites instrumentadas en el emulador.
5. Completar regresión manual de pantallas y guardar evidencia.
6. Añadir enlace/capturas de Trello y GitHub al README y revisar requisitos AVA.

La pauta advierte que cambios al repositorio después de la fecha límite pueden implicar nota 1.0; confirmar el plazo antes de publicar la entrega.

## Historial de interfaces

- `Daniel-Branch`: interfaz móvil actual y desarrollo vigente.
- `diseno-antiguo`: rama con la interfaz anterior, guardada antes del rediseño.
- Etiqueta local `backup/interfaz-anterior` apunta al checkpoint previo a la interfaz nueva.

## Equipo

- Daniel Pinto
- Hernán García

## Créditos de fotografías de bienvenida

Las fotografías del fondo animado se empaquetan en WebP para que la bienvenida funcione sin conexión:

- [El Ovallino — reconocimiento al cuerpo docente de ESFOCAR Grupo Ovalle](https://www.elovallino.cl/articulo/esfocar-grupo-ovalle-reconoce-labor-su-cuerpo-docente/)
- [Dirección de Educación, Doctrina e Historia — Escuela de Formación](https://decarcarabineros.cl/sitio/estate/7)
- [Fotografía publicada en Blogger](https://blogger.googleusercontent.com/img/b/R29vZ2xl/AVvXsEgjCD95PqeHjBdhAIJGFUkIhzzbw9HDGcsmIC76-m_XVA-iAXJGySpDTQ2GFyKJ0dPcBCBqdG1ZOW7AMIhULpXB6x2nYMMBdgz27grcFnID__B6IKI_J0gGQsnRf2J_z3QA5NUg1DtZ0DU3IUSi2rR8dF08Yj-L6FFD6mbSZmLZ4gRibt_h4zqymA_Y/s1600/3%204.jpg)
- [Comité para la Prevención de la Tortura — visita a ESFOCAR](https://mnpt.cl/2025/10/29/visita-preventiva-del-cpt-a-la-escuela-de-formacion-de-carabineros-esfocar/)
- [Sitio oficial de ESFOCAR](https://siga.esfocar.carabineros.cl/es)

La URL de Instagram compartida en el trabajo original correspondía al perfil, no a una publicación de imagen; por eso no se usó su foto de perfil como fondo.
