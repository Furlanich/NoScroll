# Guía de desarrollo

[Español](DESARROLLO.md) | [English](en/DEVELOPMENT.md)

## Mantener los dos idiomas

Conservar el comentario en español y su traducción inglesa en el mismo bloque KDoc
o junto al comentario de línea, marcada `EN:`. Actualizar ambos al cambiar la lógica.
Las guías españolas tienen su equivalente en `docs/en/`; `README` y `AGENTS` tienen
versiones `.en.md` en la raíz. Mantener contenido y enlaces sincronizados.

## Qué problema resuelve cada parte

NoScroll cubre accesos y contenido identificados de Reels, Explorar y Shorts, y pide
Atrás para salir de una superficie bloqueada. El motor actual consulta estructuras
conocidas mediante Accesibilidad. No interpreta un volcado completo de la pantalla.

El recorrido de una intervención es:

```text
evento de Android
  → NoScrollAccessibilityService: resolver sesión y vigencia
  → ForegroundWindowReader: obtener la raíz de la ventana enfocada
  → StructuralReader: adaptar nodos de Android
  → TargetedReader: identificar barra, reproductor y tarjetas
  → ProtectionObservation: devolver sólo metadatos
  → ProtectionPresenter / ContentCover: actualizar cubiertas en el hilo principal
  → requestBack: revalidar y pedir Atrás cuando corresponde
  → siguiente lectura: comprobar si se salió
```

## Mapa del código

Las rutas de esta tabla parten de `app/src/main/java/com/tomas/noscroll/`.

| Archivo o grupo | Responsabilidad | No debe hacer |
| --- | --- | --- |
| `accessibility/NoScrollAccessibilityService.kt` | Ciclo de vida, sesión, coordinación, validación de acciones y diagnóstico | Construir árboles generales de texto |
| `accessibility/ForegroundWindowReader.kt` | Seleccionar la ventana enfocada y obtener su raíz | Decidir si un contenido es Reels o Shorts |
| `accessibility/StructuralReader.kt` | Adaptar `AccessibilityNodeInfo` a `StructuralNode` | Conservar nodos después de la lectura |
| `accessibility/TargetedReader.kt` | Consultas específicas, reglas y presupuestos de lectura | Administrar vistas o ejecutar Atrás |
| `accessibility/StructuralObservation.kt` | Contratos de entrada y resultados inmutables | Guardar texto o referencias de Android |
| `accessibility/ProtectionPresenter.kt` | Estados de cubiertas y publicación del resultado visible | Consultar el contenido de otras apps |
| `accessibility/ContentCover.kt` | Crear, mover y retirar ventanas de Accesibilidad | Elegir qué contenido bloquear |
| `accessibility/OverlayScope.kt` | Validar y reconciliar regiones por capa y ventana | Aceptar regiones fuera del área observada |
| `accessibility/NavigationCoverState.kt`, `PlayerCoverState.kt` | Retención acotada de posiciones confirmadas | Autorizar Atrás por una posición recordada |
| `accessibility/InspectionLoop.kt` | Una sola lectura pendiente y su respaldo | Mantenerse activo sin sesión |
| `accessibility/EntryRetry*.kt` | Reintentar entradas cuya raíz aún no está disponible | Extender indefinidamente los plazos |
| `accessibility/BlockAttempts.kt`, `BlockCooldown.kt`, `ActionTicket.kt` | Límite, separación y pertenencia de acciones | Considerar una acción aceptada como salida comprobada |
| `accessibility/ServiceHealth.kt` | Último estado y observadores en memoria | Persistir historial de uso |
| `detector/ProtectionModels.kt` | Geometría y selección de bloqueos | Acceder al sistema |
| `preferences/BlockPreferences.kt` | Preferencias persistentes y sus notificaciones | Hacer detección |
| `ui/MainActivity.kt` | Ciclo de vida, preferencias y apertura de ajustes | Leer Instagram o YouTube |
| `ui/NoScrollScreen.kt` | Composición de la pantalla y textos de estado | Guardar configuración directamente |
| `debug/ServiceLogger.kt` | Diagnóstico DEBUG acotado de estados y contadores | Registrar texto de pantalla |
| `diagnostics/ProcessExitReader.kt` | Categoría y fecha de la última salida del propio paquete | Leer trazas, otros paquetes, mantener sondeo o persistir historial |

## Dos hilos, con responsabilidades concretas

El hilo principal recibe los callbacks de Android, modifica cubiertas y ejecuta la
acción global Atrás. `NoScrollReader`, un `HandlerThread`, ejecuta consultas
estructurales, reintentos y seguimiento de acciones.

El servicio no mantiene un segundo lector periódico en el hilo principal. La última
comprobación de la ventana antes de Atrás sí ocurre allí; obtiene metadatos de raíz,
sin recorrer el contenido. El diagnóstico DEBUG de navegación también es una ruta
puntual separada del bucle habitual.

Tres revisiones evitan actuar con información vieja:

- `generation`: invalida un resultado de lectura tras cambios relevantes.
- `interactionRevision`: invalida una acción preparada antes de una interacción.
- `sessionRevision`: distingue sesiones aunque Android reutilice el mismo paquete
  y número de ventana al salir y volver a entrar.

`@Volatile` hace visibles algunos valores entre hilos, pero no vuelve atómicas las
operaciones compuestas. No mover mutaciones entre hilos sin revisar su propietario.
Los estados de cubiertas pertenecen al principal; los intentos pertenecen al lector.

## Leer los pequeños algoritmos de estado

| Clase | Estado que conserva | Decisión importante |
| --- | --- | --- |
| `EntryRetry` | Candidato, instante inicial e índice del siguiente plazo | Los plazos se cuentan desde la entrada original. Repetir el mismo candidato no renueva intentos. |
| `InspectionLoop` | Si está activo, revisión y próxima ejecución | Conserva la cita más cercana. Una lectura antigua no reprograma una sesión nueva. |
| `BlockCooldown` | Instante del último intento | Recibe tiempos monotónicos del llamador; no consulta la hora civil. |
| `BlockAttempts` | Superficie, intentos y salida pendiente | Cambiar de superficie reinicia el contador, conservando la separación temporal. El reintento manual también la conserva. |
| `PlayerCoverState` | Alcance, tipo y rectángulo confirmados | Una lectura incompleta sólo retiene el escudo si esos datos siguen coincidiendo. Esa retención no autoriza Atrás. |

En `OverlayRegions`, una región sin cambios conserva su ventana. Si sólo cambia el
rectángulo, se mueve esa ventana; al cambiar el alcance completo se descartan todas
las anteriores. Mantener separados esos casos permite revisar qué recursos se crean,
cuáles se reutilizan y cuáles se liberan.

## Propiedad de nodos y datos

Quien obtiene una raíz de `ForegroundWindowReader.read()` debe liberarla en `finally`.
`TargetedReader` libera los resultados de búsquedas y los hijos que consulta, pero
no libera la raíz prestada por su llamador. `AccessibilityNodes.release()` concentra
la diferencia de reciclado anterior a Android 13.

El servicio no encola `AccessibilityEvent` para usarlo después: copia paquete y número
de ventana. Del mismo modo, el lector devuelve rectángulos, categorías, estados y
contadores; no devuelve objetos de Accesibilidad ni etiquetas sin clasificar.

La interfaz `StructuralNode` no ofrece propiedades generales `text` o
`contentDescription`. Sólo permite `controlToken()`, usado bajo controles acotados.
Esta decisión limita lo que puede pedir el lector; no evita que Android incluya texto
transitorio dentro de sus propios objetos. Ver [privacidad](PRIVACIDAD.md).

## Cómo cambiar una regla de compatibilidad

1. Identificar qué superficie falla: barra, reproductor o tarjeta. Una barra visible
   no demuestra que se reconozca el reproductor, y viceversa.
2. Localizar la regla en `TargetedReader`. La navegación de Instagram y la de YouTube
   tienen métodos separados; reproductores y estantes tienen listas de IDs al final.
3. Describir la estructura con datos inventados mediante `StructuralNode`, si se
   autoriza escribir pruebas. No usar dumps de cuentas reales.
4. Mantener comprobaciones de paquete, ventana, visibilidad y geometría. Un nuevo ID
   por sí solo no justifica retirar otras condiciones ni bloquear todos los videos.
5. Si hace falta una etiqueta, restringir primero el control que puede consultarla
   y convertirla inmediatamente a `ControlToken` en el adaptador.
6. Actualizar el funcionamiento documentado y distinguir regla implementada de
   compatibilidad verificada físicamente.

Los umbrales geométricos son heurísticas: barra en el 30 % inferior, celdas pequeñas,
contenedores grandes y varios controles asociados. No son un contrato de Meta o
YouTube ni una garantía frente a cambios de sus interfaces.

## Cómo cambiar preferencias o interfaz

Las claves persistentes están en `BlockPreferences`: `instagram_reels`,
`instagram_explore`, `youtube_shorts` y `hide_content`, dentro del archivo `blocking`.
Todas tienen valor inicial `true`. Renombrarlas sin migración pierde la configuración
de instalaciones existentes.

`BlockingOptions` agrupa los valores que presenta Compose. `NoScrollScreen` emite
intenciones mediante callbacks; `MainActivity` escribe únicamente las claves cambiadas.
Al volver de ajustes, la actividad recarga preferencias y consulta el permiso. La
conexión del servicio se informa por otra vía, `ServiceHealth`.

El reloj de un segundo de la actividad sólo actualiza la antigüedad del estado mientras
la pantalla de NoScroll es visible y corresponde mostrarla. No realiza consultas a las
apps objetivo. `onStop` retira observadores y cancela ese reloj.

## Código anterior y pruebas conservadas

`app/src/test/java/com/tomas/noscroll/detector/legacy/` contiene el motor anterior
basado en `TreeSnapshot`, puntuación y `HidingPlanner`. Se conserva como referencia
junto a sus pruebas sintéticas; **no se compila dentro del APK ni se llama desde el
servicio actual**. Sus resultados no validan automáticamente `TargetedReader`.

Los casos de `accessibility/` cubren piezas del motor actual: planificación, entrada,
geometría, lectura y cancelación. Son escenarios sintéticos. Las reglas de YouTube incluyen grupos intermedios de
barra y contenedores con geometría coincidente, con casos negativos de privacidad,
tamaño y ventana. Añadir o ejecutar pruebas requiere autorización de la tarea.

## Preparar el entorno y compilar

El wrapper usa Gradle 8.13, Android Gradle Plugin 8.13.2 y Kotlin 2.2.21. Se necesita
SDK 36 y un JDK compatible; el entorno de referencia usa JDK 21. El bytecode de la
app apunta a Java 17. El mínimo de Android es API 26.

Con dependencias ya descargadas, desde la raíz:

```bash
./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --offline --no-daemon
```

Seleccioná un JDK compatible mediante `JAVA_HOME` si tu sistema usa otra versión
por defecto; no hace falta cambiar el Java global. Ese comando compila Kotlin; no
ejecuta tests ni instala nada. Para generar un APK de
depuración, `./gradlew assembleDebug` escribe
`app/build/outputs/apk/debug/app-debug.apk`. La configuración local del SDK pertenece
a `local.properties`, excluido de Git. Una compilación correcta no demuestra que las
cubiertas funcionen en una versión concreta de Instagram o HyperOS.

## Diagnóstico responsable y publicación

`diagnostics/ProcessExitReader` consulta una sola salida del propio paquete mediante
`ActivityManager`. `MainActivity` la ejecuta fuera del hilo de interfaz y descarta el
resultado si cambió la revisión o terminó su visibilidad. El ejecutor se cierra en
`onStop`; no forma parte del monitor ni añade trabajo periódico. Sólo se exponen
categoría y fecha, también en beta/release. No leer `description`, trazas ni otros paquetes.

`ServiceLogger` sólo genera historial y `logcat` en DEBUG. El `dump()` del servicio
todavía expone metadatos operativos también en release; su reducción sigue pendiente.
No copiar salidas crudas al repositorio ni convertirlas en manuales. Para informar un
problema, describir versión, componente, estado y pasos con contenido sintético.

Antes de distribuir quedan pendientes la revisión de licencias de dependencias,
consentimiento dentro de la app, tratamiento del diagnóstico de producción, posibles
efectos sobre anuncios y políticas de cada canal. GPLv3 no sustituye esa revisión.
