# Permisos, privacidad y diagnósticos

## Acceso de la aplicación

NoScroll necesita que el usuario habilite Accesibilidad para recibir eventos de ventana, reconocer controles y mostrar cubiertas. No solicita Internet, acceso de uso, contactos, mensajes, notificaciones, cámara, micrófono, almacenamiento, VPN, root ni `SYSTEM_ALERT_WINDOW`.

El permiso de Accesibilidad es amplio. Android puede entregar campos de texto y descripción en objetos del sistema aunque el código no los consulte. NoScroll limita las consultas propias a identificadores, estructura y geometría; las etiquetas necesarias se reducen a categorías en controles delimitados. Esto minimiza los datos utilizados y no equivale a garantizar ausencia absoluta de texto transitorio en memoria.

Solo persiste preferencias de configuración. En compilaciones de depuración, los diagnósticos propios contienen estados, contadores, tiempos, códigos de error y señales estructurales. Se mantienen en memoria y en `logcat`; el motor no los exporta automáticamente a archivos. No deben incluir nombres de cuentas, publicaciones, conversaciones, descripciones completas, capturas ni árboles de pantalla.

## Contenido del repositorio

El repositorio conserva código, recursos de la aplicación, escenarios sintéticos y documentación de funcionamiento y uso. No se incorporan capturas, grabaciones, volcados de pantalla, respuestas crudas de ADB, registros de sesiones personales ni muestras extraídas de un teléfono, aunque se las denomine anonimizadas. Tampoco se añaden esos datos al historial de Git.

Los archivos generados al compilar son regenerables. Las exclusiones de Git ayudan a evitar incorporaciones accidentales y no sustituyen la revisión del contenido.

## Material técnico separado

Las compilaciones y el material auxiliar necesario se guardan fuera del proyecto, en una carpeta de laboratorio independiente. Se conservan únicamente datos sintéticos o resúmenes técnicos sin datos personales. No se archivan capturas personales como alternativa a eliminarlas.

Las comprobaciones sobre un teléfono personal deben ajustarse al alcance autorizado. Perfiles, conversaciones y notificaciones personales quedan fuera. Una tarea de limpieza o una autorización de instalación no autoriza pruebas funcionales adicionales.
