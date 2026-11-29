# Contexto para un asistente de programación

[Español](CONTEXTO_LLM.md) | [English](en/LLM_CONTEXT.md)

Este documento permite trabajar sin acceso a conversaciones previas. Las reglas de
trabajo están en [AGENTS.md](../AGENTS.md); los detalles para personas, en
[DESARROLLO.md](DESARROLLO.md). Leerlos antes de proponer otra arquitectura.

Mantener comentarios y guías en español e inglés. Las versiones inglesas están en
`README.en.md`, `AGENTS.en.md` y `docs/en/`; los comentarios traducidos llevan `EN:`.

## Producto y alcance

NoScroll es una app Android local que cubre controles y contenido identificados de
Instagram Reels, Explorar/búsqueda y YouTube Shorts. Puede solicitar Atrás al confirmar
una superficie bloqueada. Debe conservar el resto de las apps oficiales, incluidos
videos comunes. No modifica sus APK ni usa sus API, credenciales o SDK.

Sin Internet, servidor, telemetría, cuentas propias, anuncios, root, VPN, acceso de
uso, MediaProjection, servicio adicional en primer plano ni bloqueo de suspensión.
El mecanismo es Accesibilidad con `isAccessibilityTool=false` y
`TYPE_ACCESSIBILITY_OVERLAY`. El permiso lo habilita el usuario en Android.

## Dónde intervenir

| Tarea | Punto de entrada |
| --- | --- |
| Arranque, salida, eventos o resultados atrasados | `NoScrollAccessibilityService` |
| Elección de ventana/raíz | `ForegroundWindowReader` |
| Compatibilidad con una estructura de Instagram/YouTube | `TargetedReader` |
| Frontera de datos con Android | `StructuralReader`, `StructuralNode`, `ControlLabels` |
| Cubiertas persistentes o región táctil | `ProtectionPresenter`, estados de capa, `ContentCover`, `OverlayRegions` |
| Reintentos de entrada | `EntryRetry`, `EntryRetryScheduler` |
| Agrupación y respaldo | `InspectionLoop` |
| Reintentos de Atrás | `BlockAttempts`, `BlockCooldown`, `ActionTicket`, `requestBack` |
| Estado mostrado al usuario | `ServiceHealth`, `NoScrollScreen`, `MainActivity` |
| Motivo de salida del propio proceso | `diagnostics/ProcessExitReader`, `MainActivity`, `NoScrollScreen` |
| Preferencias | `BlockPreferences` y `BlockingOptions` |

Los archivos Kotlin de producción están en `app/src/main/java/com/tomas/noscroll/`.
Los modelos compartidos están en `detector/ProtectionModels.kt`. El resto del antiguo
paquete `detector` se trasladó a `src/test/.../detector/legacy/`: no es el motor activo.

## Contratos del motor

- Principal: eventos, ventanas de cubiertas, publicación y validación final de Atrás.
- `NoScrollReader`: lecturas estructurales, sesión, reintentos y seguimiento de Atrás.
- Servicio vinculado en espera no equivale a lector periódico activo.
- Fuera de apps habilitadas o con pantalla bloqueada/apagada, detener bucle y entrada.
- Una sola lectura pendiente; eventos agrupados en 120 ms; respaldo de 600 ms después
  de una pasada. Los eventos pueden adelantar una lectura, no retrasar el respaldo.
- Entrada sin raíz: plazos de 100, 250 y 500 ms desde el candidato inicial. Eventos
  repetidos no reinician el presupuesto.
- Lectura: máximo 180 consultas, presupuesto de 450 ms y hasta 16 coincidencias por ID.
  No son límites de tiempo duro sobre una llamada del framework ya iniciada.
- Atrás: hasta tres intentos, separación de 1.200 ms, comprobación posterior a 200 ms
  y antigüedad máxima de 500 ms para la validación preparada. El botón manual permite
  reintentar, sin saltarse la separación ni las comprobaciones estructurales.
- `EntryRetry` calcula plazos absolutos desde la entrada inicial; su índice consume
  cada plazo aunque el callback llegue tarde. No convertirlos en esperas acumuladas.
- Cambiar de superficie en `BlockAttempts` o habilitar el reintento manual no reinicia
  `BlockCooldown`. Conservar esa separación al reorganizar los estados.
- Validar paquete, ventana y `generation` antes de aplicar resultados. Para acciones,
  comprobar también `interactionRevision` y pertenencia a `sessionRevision`.
- Liberar nodos en `finally`. La raíz es prestada; búsquedas e hijos son temporales.

`verified=true` significa que una consulta terminó y pudo decidir presencia o ausencia
según estructuras conocidas. No significa que se hayan reconocido todas las variantes
posibles. `kind=null` con lectura verificada puede confirmar la salida de una superficie.
Una acción aceptada por Android sólo produce `BACK_REQUESTED`; la salida requiere una
observación posterior (`EXIT_VERIFIED`).

Navegación, reproductor y tarjetas tienen ciclos independientes. Un scroll invalida
tarjetas; no retira por sí solo las otras capas. La barra puede recordar una celda
durante tres ausencias si mantiene ancla y geometría; la cuarta la retira. El
reproductor puede conservar escudo con idéntico contenedor, pero eso no autoriza Atrás.
Una raíz fallida o una ventana ajena sí pueden retirar todas las cubiertas.

## Datos y configuración

`ProtectionObservation` transporta paquete/ventana, geometría, categorías, capacidades,
motivos, contadores y duración. No añadirle nodos, textos, descripciones o capturas.
`controlToken()` sólo se llama sobre controles delimitados. Android puede incluir
texto transitorio en sus objetos: no prometer ausencia absoluta de datos personales.

Archivo de preferencias `blocking`; claves `instagram_reels`, `instagram_explore`,
`youtube_shorts`, `hide_content`; todas por defecto `true`. No renombrar sin migración.
Apagar `hide_content` retira cubiertas, pero no apaga las reglas de salida de secciones.

El historial de `ServiceLogger` es DEBUG, acotado a 40 entradas y sin contenido. El
`dump()` del servicio conserva metadatos en release: no afirmar que todo diagnóstico
está deshabilitado en producción.

## Herramientas disponibles en un checkout normal

```bash
git status --short --branch
git diff --stat
rg --files app/src/main docs
rg -n 'requestBack|generation|stopSession' app/src/main/java
./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --offline --no-daemon
```

No se necesita ADB para leer o refactorizar. No asumir teléfono, red, credenciales,
emulador, caché de dependencias ni permisos de publicación. Usar SDK 36; el wrapper
fija las versiones de herramientas. Consultar el build antes de sugerir actualizaciones.

## Qué no está demostrado ni resuelto

Para desactivaciones del permiso y pérdida de conexión, leer
[ACCESIBILIDAD.md](ACCESIBILIDAD.md). Distinguir detención forzada, fallo y
congelamiento. La beta 1.3.1-beta.3 consulta la categoría y fecha de la última salida
del propio paquete al volver a la actividad o por acción manual, sin persistirlas.
No tiene sondeo periódico ni lee descripciones o trazas. `onStop` cancela el trabajo
pendiente y su revisión descarta resultados atrasados. No atribuir un incidente al
fabricante sin evidencia ni confundir este diagnóstico con una recuperación del permiso.

La reescritura mejora organización y explicación; no acredita estabilidad física,
reconexión autónoma de HyperOS en batería recomendada ni un consumo concreto. Un
proceso congelado no puede ejecutar su propia recuperación. La protección es reactiva
y puede dejar ver un fotograma inicial.

Siguen pendientes consentimiento destacado dentro de la app, política integrada,
reducción de diagnóstico release, auditoría completa de dependencias y análisis de
interferencia con anuncios y condiciones de distribución. No convertir estas
limitaciones en supuestas funcionalidades implementadas o aprobaciones legales.

## Entrega de un cambio

Explicar el problema, los archivos que lo resuelven y qué comportamiento cambia.
Indicar qué se compiló y qué se probó realmente. Actualizar las guías afectadas,
conservar cambios ajenos y no publicar automáticamente. No pedir pantallas o registros
personales para completar un informe de mantenimiento.
