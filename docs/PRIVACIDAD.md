# Permisos, privacidad y diagnósticos

[Español](PRIVACIDAD.md) | [English](en/PRIVACY.md)

## Acceso de la aplicación

NoScroll necesita que el usuario habilite Accesibilidad para recibir eventos de ventana, reconocer controles y mostrar cubiertas. No solicita Internet, acceso de uso, contactos, mensajes, notificaciones, cámara, micrófono, almacenamiento, VPN, root ni `SYSTEM_ALERT_WINDOW`.

El permiso de Accesibilidad es amplio. Android puede entregar campos de texto y descripción en objetos del sistema aunque el código no los consulte. NoScroll limita las consultas propias a identificadores, estructura y geometría; las etiquetas necesarias se reducen a categorías en controles delimitados. Esto minimiza los datos utilizados y no equivale a garantizar ausencia absoluta de texto transitorio en memoria.

Solo persiste preferencias de configuración. En compilaciones de depuración, los diagnósticos propios contienen estados, contadores, tiempos, códigos de error y señales estructurales. Se mantienen en memoria y en `logcat`; el motor no los exporta automáticamente a archivos. No deben incluir nombres de cuentas, publicaciones, conversaciones, descripciones completas, capturas ni árboles de pantalla.

## Qué habilita Android

| Declaración | Para qué se usa |
| --- | --- |
| `BIND_ACCESSIBILITY_SERVICE` en el servicio | Restringe quién puede vincularse al servicio: Android. No es una autorización de Meta o YouTube. |
| `canRetrieveWindowContent` | Permite obtener nodos de Accesibilidad para reconocer controles. Es una capacidad amplia. |
| `flagReportViewIds` | Pide identificadores de recursos de los controles. |
| `flagRetrieveInteractiveWindows` | Permite consultar ventanas interactivas y distinguir la app enfocada. |
| Eventos de ventana | Detectan entrada y salida, incluidos avisos de otras apps. |
| Eventos adicionales en sesión | Actualizan controles cuando cambia contenido, hay scroll, selección o clics. |
| Visibilidad de `com.miui.securitycenter` | Permite comprobar si se puede abrir el ajuste de inicio automático de HyperOS; no concede acceso a sus datos. |

Las cubiertas usan el permiso del propio servicio de Accesibilidad, sin solicitar
`SYSTEM_ALERT_WINDOW`. La app no recibe un permiso específico para leer notificaciones
o conversaciones. Sin embargo, Accesibilidad puede exponer contenido de pantalla:
la protección de privacidad depende también de los límites del lector y de no
ampliarlos a contenido personal.

## Qué sale del lector y qué se guarda

Las observaciones contienen identificadores de aplicación y ventana, rectángulos,
estados de verificación, categorías, motivos técnicos, número de consultas y duración.
No contienen nodos ni etiquetas originales. Las etiquetas permitidas se acotan y se
convierten inmediatamente a categorías como Shorts, Like o Compartir.

La persistencia de NoScroll se limita a las preferencias. El manifiesto deshabilita
la copia de seguridad de sus datos. La aplicación no transmite observaciones a un
servidor; tampoco incluye una función de exportación automática de diagnósticos.

## Diferencia entre DEBUG y release

Desde la beta 1.3.1-beta.2, la pantalla consulta el último motivo de salida de su
propio paquete mediante `ApplicationExitInfo` en Android 11 o posterior. Sólo lee
categoría y fecha. Se consulta fuera del hilo de interfaz al volver a la pantalla
o tocar **Actualizar diagnóstico**; no hay sondeo periódico. Al ocultar la actividad
se cancela el trabajo pendiente y se descarta cualquier resultado tardío.

Este panel también está disponible sin DEBUG. El registro pertenece a Android;
NoScroll no lo persiste, exporta ni transmite. No lee descripciones libres, trazas,
registros de otras apps ni contenido de pantalla para este diagnóstico. No añade permisos.

`ServiceLogger` sólo funciona en DEBUG: conserva hasta 40 entradas en memoria y
escribe metadatos propios en `logcat`, con reducción de mensajes repetidos. El
diagnóstico puntual de navegación también está condicionado a DEBUG.

El método `dump()` del servicio **todavía incluye metadatos operativos en release**,
como ventana objetivo, contadores, estado y tiempos. No son textos del feed, pero
pueden revelar uso de las apps seleccionadas. Reducir esa salida es un trabajo
pendiente; no afirmar que todo diagnóstico desaparece en producción. Una herramienta
externa puede guardar lo que consulta: eso no autoriza a incluirlo en el repositorio.

El consentimiento destacado y una política integrada en la interfaz también siguen
pendientes. Este documento describe el código actual; no acredita aprobación de
una tienda ni cumplimiento jurídico completo.

## Contenido del repositorio

El repositorio conserva código, recursos de la aplicación, escenarios sintéticos y documentación de funcionamiento y uso. No se incorporan capturas, grabaciones, volcados de pantalla, respuestas crudas de ADB, registros de sesiones personales ni muestras extraídas de un teléfono, aunque se las denomine anonimizadas. Tampoco se añaden esos datos al historial de Git.

Los archivos generados al compilar son regenerables. Las exclusiones de Git ayudan a evitar incorporaciones accidentales y no sustituyen la revisión del contenido.

## Material técnico separado

Las compilaciones y el material auxiliar necesario se guardan fuera del proyecto, en una carpeta de laboratorio independiente. Se conservan únicamente datos sintéticos o resúmenes técnicos sin datos personales. No se archivan capturas personales como alternativa a eliminarlas.

Las comprobaciones sobre un teléfono personal deben ajustarse al alcance autorizado. Perfiles, conversaciones y notificaciones personales quedan fuera. Una tarea de limpieza o una autorización de instalación no autoriza pruebas funcionales adicionales.
