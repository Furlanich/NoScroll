# Accesibilidad: desactivación y pérdida de conexión

[Español](ACCESIBILIDAD.md) | [English](en/ACCESSIBILITY.md)

Revisión de código y fuentes públicas: 28 de noviembre de 2026, base 1.3.1.
Describe mecanismos del sistema y el diagnóstico añadido desde 1.3.1-beta.2,
también presente en beta.3. No contiene registros de dispositivos ni establece
una causa única para incidentes particulares. Las comprobaciones físicas autorizadas
se documentan fuera del repositorio; no prueban inmunidad frente a desactivaciones.

## Distinguir el síntoma

| Lo que ocurre | Qué permite concluir |
| --- | --- |
| «Usar NoScroll» aparece apagado en Android | La autorización quedó desactivada; no es sólo un fallo del detector. |
| Sigue encendido, pero el servicio no conecta | La configuración y la ejecución difieren. Investigar conexión y proceso. |
| El servicio conecta, pero una sección queda visible | Investigar lectura, reconocimiento y cubiertas. |
| Aparece «no funciona correctamente» | La advertencia sola no identifica la causa ni demuestra que el interruptor esté apagado. |

## Mecanismos confirmados de Android

Una **detención forzada** puede deshabilitar Accesibilidad: en el AOSP consultado,
`onPackagesForceStoppedLocked` retira los servicios del paquete de la lista
habilitada y persiste el cambio. Es una explicación posible del interruptor apagado.
No demuestra que un limpiador concreto ejecute esa operación ni que cualquier
cierre desde Recientes sea una detención forzada.
[Código de Android](https://android.googlesource.com/platform/frameworks/base/%2B/master/services/accessibility/java/com/android/server/accessibility/AccessibilityManagerService.java).

La muerte de la conexión tiene otra ruta: `binderDied()` marca el servicio como
fallado y limpia su conexión; ese callback no elimina por sí mismo la autorización.
[Conexión del servicio en AOSP](https://android.googlesource.com/platform/frameworks/base/%2B/master/services/accessibility/java/com/android/server/accessibility/AccessibilityServiceConnection.java).

El congelador suspende los hilos sin necesariamente terminar el proceso. Un
vigilante dentro de ese proceso tampoco puede ejecutarse mientras esté congelado.
Eso, por sí solo, no demuestra que se haya apagado el interruptor.
[Congelador de Android](https://source.android.com/docs/core/perf/cached-apps-freezer).

Son mecanismos del Android público consultado, no una inspección del firmware
particular de cada fabricante.

## Resultado de revisar NoScroll

- No hay llamadas a `disableSelf()`, escrituras de
  `ENABLED_ACCESSIBILITY_SERVICES` ni código que deshabilite el componente del
  servicio. `MainActivity.refreshAccessibilityState()` sólo consulta el ajuste.
- El manifiesto conserva `BIND_ACCESSIBILITY_SERVICE`, filtro y metadatos
  requeridos. La beta mantiene el paquete y la clase del servicio.
- `stopSession()` cancela lecturas y cubiertas al salir o bloquear la pantalla;
  no deshabilita el servicio. `onInterrupt()` intenta resolver la sesión otra vez.
- `ServiceHealth` sólo vive en memoria. Desde la beta.2, la actividad consulta a
  Android el último motivo de salida disponible. `ServiceLogger` no conserva historial en la beta
  porque la depuración está desactivada; `dump()` sigue teniendo metadatos operativos.
- Actividad, lector y servicio comparten proceso. Un fallo no controlado de
  NoScroll puede afectar al conjunto. La revisión estática no prueba que ocurriera.
- Capturar errores de lectura y cubiertas no demuestra que todas las rutas de
  inicio y callbacks estén libres de fallos.

Puntos de entrada: `NoScrollAccessibilityService.kt`, `ServiceHealth.kt`,
`ForegroundWindowReader.kt`, `OverlayScope.kt` y `ui/MainActivity.kt`, bajo
`app/src/main/java/com/tomas/noscroll/`. El diagnóstico está en
`diagnostics/ProcessExitReader.kt`; no modifica el motor de bloqueo ni recupera permisos.

## HyperOS e instalación manual

Xiaomi documenta **inicio automático en segundo plano** como un ajuste propio.
Puede ser relevante para el arranque; no garantiza que Accesibilidad permanezca
habilitada ni identifica quién la desactivó.
[Soporte de Xiaomi](https://www.mi.com/global/support/faq/details/KA-497677/).

Android puede restringir ajustes sensibles de apps instaladas por APK. Revisarlo
si impide habilitar Accesibilidad; no basta para explicar que funcione y después
se apague durante el uso.
[Ajustes restringidos](https://support.google.com/android/answer/12623953?hl=es).

Se conserva el requisito de batería recomendada. «Sin restricciones» no es una
corrección demostrada. No hay evidencia suficiente para atribuir este incidente a
Instagram, a la firma de desarrollo o a un componente concreto de HyperOS.

## Diagnóstico implementado desde la beta.2

1. Al volver a la pantalla de NoScroll o pulsar **Actualizar diagnóstico**, se consulta
   una sola salida de **su propio paquete** con
   `getHistoricalProcessExitReasons`, desde Android 11. Consulta acotada, sin
   sondeo permanente ni acceso a otras apps.
   [API de ActivityManager](https://developer.android.com/reference/android/app/ActivityManager#getHistoricalProcessExitReasons(java.lang.String,%20int,%20int)).
2. Se muestra sólo motivo y momento de la última salida: excepción, ANR, poca memoria,
   actualización u otra categoría disponible. `REASON_USER_REQUESTED` no identifica
   al actor y, antes de Android 14, también podía representar una actualización.
   No permite explicar un proceso aún congelado.
   [ApplicationExitInfo](https://developer.android.com/reference/android/app/ApplicationExitInfo).
3. La autorización y conexión se informan por separado. Sin registros se indica
   su ausencia; ante error se informa causa desconocida. No se leen descripciones
   libres, trazas, pantallas ni registros de otras apps, ni se crea historial.
4. Un trabajador temporal hace la consulta fuera de la interfaz. `onStop` cancela
   el trabajo pendiente y una revisión descarta resultados tardíos. No hay sondeo.

La siguiente corrección depende de confirmar la causa. Si hay un fallo de NoScroll,
corregir su ruta; si hay detención del fabricante, documentar compatibilidad por
modelo y firmware, conservando el modo de batería requerido y sin prometer inmunidad.

Android administra la vinculación y requiere activación explícita del usuario;
abrir la actividad o llamar a `startService()` no sustituye esa autorización.
[Ciclo de vida](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService).
NoScroll tampoco tiene `WRITE_SECURE_SETTINGS`, que Android no destina a apps
comunes. No se propone modificar ajustes protegidos para recuperar el permiso.
[Permiso del sistema](https://developer.android.com/reference/android/Manifest.permission#WRITE_SECURE_SETTINGS).

## Información mínima para un informe

Versión de NoScroll, modelo, versión de Android/HyperOS, interruptor encendido o
apagado, advertencia y relación temporal con instalación, reinicio, limpieza,
cierre o bloqueo. Bastan descripciones escritas; no hacen falta perfiles, chats,
notificaciones, capturas personales ni volcados.

**La investigación identifica mecanismos posibles y la beta.2 añade diagnóstico.
Eso no demuestra una corrección ni una causa única del problema.**
