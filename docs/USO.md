# Instalación y uso

[Español](USO.md) | [English](en/USAGE.md)

1. Instalá el APK y abrí NoScroll. Una actualización con el mismo identificador y firma conserva las preferencias; desinstalar borra la configuración local.
2. Elegí qué bloquear: Reels, Explorar de Instagram y Shorts de YouTube. La opción de ocultar contenido controla las cubiertas visuales.
3. Entrá a Ajustes → Accesibilidad → NoScroll y habilitá **Usar NoScroll**. El nombre y la ubicación del menú dependen del fabricante.
4. Volvé a NoScroll y distinguí el permiso habilitado de la conexión efectiva del servicio.
5. En HyperOS, el botón **Revisar inicio automático** intenta abrir el ajuste del fabricante. Habilitá únicamente NoScroll si necesitás ese inicio automático. Si el acceso directo no existe, se abren los ajustes de la aplicación.

El inicio automático y el modo de batería son ajustes diferentes. Abrir sus pantallas no confirma su estado ni garantiza que el firmware mantenga el servicio disponible. NoScroll no modifica el modo de batería. El modo recomendado debe conservarse cuando sea el requisito de uso.

## Estados de la pantalla

| Estado | Qué significa |
| --- | --- |
| Protección desactivada | Accesibilidad no está habilitada. |
| Servicio sin conexión | El permiso puede seguir habilitado, pero el servicio no está conectado. |
| Bloqueos pausados | No hay bloqueos seleccionados. |
| En espera | El servicio espera un aviso de entrada a una aplicación seleccionada. |
| Comprobando aplicación | Hay una entrada pendiente con reintentos acotados. |
| Monitor activo | El motor está trabajando en una ventana objetivo y reconoce su estructura. |
| Protección limitada | Falta confirmar alguna estructura o aplicar una cubierta. |

La pantalla informa por separado la barra, el reproductor, las tarjetas y la última comprobación válida. Un permiso habilitado o una solicitud de Atrás no acreditan por sí solos que el contenido haya quedado bloqueado.

## Si deja de proteger

Antes de reactivar el servicio, comprobá si **Usar NoScroll** está apagado o si
sigue encendido con una advertencia. Esa diferencia ayuda a investigar la causa;
no hace falta capturar la pantalla. Ver [desactivación y conexión](ACCESIBILIDAD.md).

Revisá el permiso y la conexión por separado. Si el servicio está desconectado, desactivá y reactivá **Usar NoScroll** desde Accesibilidad. Abrir solamente la pantalla de NoScroll no garantiza la reconexión.

Un proceso suspendido o detenido por el sistema no puede ejecutar la protección. El inicio automático puede ser relevante según el fabricante, pero no asegura inmunidad frente a cierres. NoScroll no depende del cable USB.

Para pausar la protección, apagá los bloqueos o deshabilitá el servicio de Accesibilidad.

## Diagnóstico de la última salida

Desde la beta 1.3.1-beta.2, el panel **Última salida de NoScroll** muestra categoría
y fecha del último registro disponible de Android. Se actualiza al volver a esta
pantalla o pulsar **Actualizar diagnóstico**. Requiere Android 11; en versiones
anteriores la protección conserva su alcance, pero esta consulta no está disponible.

El registro puede pertenecer a una versión anterior o a la actualización que acabás
de instalar. Una detención solicitada no identifica quién la ordenó; una fecha
anterior al fallo no explica ese fallo. Sin registros o ante error, la causa sigue
sin confirmarse. Esta consulta tampoco identifica un proceso aún congelado.

Si ocurre un fallo, comprobá primero el interruptor de Accesibilidad y después abrí
NoScroll para consultar el motivo: abrirla podría reactivar un proceso suspendido.
El panel no solicita permisos nuevos ni guarda historial o contenido de otras apps.

## Qué cambia cada opción

| Opción | Comportamiento |
| --- | --- |
| Bloquear Instagram Reels | Habilita reconocimiento y salida de Reels, y sus cubiertas si el ocultamiento está activo. |
| Bloquear Explorar y búsqueda de Instagram | Habilita reconocimiento y salida de la sección Explorar/búsqueda, y la cubierta de su pestaña si está identificada. |
| Bloquear YouTube Shorts | Habilita reconocimiento y salida de Shorts, y sus cubiertas si el ocultamiento está activo. |
| Ocultar accesos y contenido | Controla las cubiertas visuales y táctiles de las secciones seleccionadas. Apagarla no desactiva la salida automática de esas secciones. |

Las cuatro opciones comienzan activadas en una instalación nueva. Si apagás todos
los bloqueos, no se inicia una sesión de lectura aunque el servicio siga conectado.
La app no cambia el volumen general ni modifica las publicaciones originales.

## Qué esperar durante el uso

La app espera eventos de Android. Al entrar en una aplicación seleccionada intenta
reconocer sus controles. Las cubiertas de pestañas interceptan toques en esa región;
las tarjetas identificadas se cubren con sus coordenadas actuales. Un reproductor
confirmado puede tener un escudo con el botón **Volver**.

El motor también solicita Atrás automáticamente cuando confirma una superficie
bloqueada. Si no consiguió salir, el botón permite un nuevo intento con las mismas
comprobaciones de seguridad. No es un botón para cerrar Instagram entero.

El ocultamiento no elimina controles internos de Instagram o YouTube. Puede aparecer
contenido antes de que llegue la detección, y una variante desconocida puede quedar
visible. El usuario puede desactivar cada bloqueo o el servicio cuando quiera.

## Cómo interpretar un problema

| Lo que ves | Qué revisar |
| --- | --- |
| Permiso activo, servicio sin conexión | Android conserva el ajuste, pero el servicio no está vinculado. Reactivarlo puede solicitar una nueva conexión. |
| Monitor activo, pero una sección sigue accesible | La estructura puede haber cambiado. Identificar barra, reproductor o tarjetas ayuda a ubicar la regla que falta. |
| Protección limitada | Hay una lectura incompleta, geometría ambigua o error de cubiertas. No equivale a protección confirmada. |
| Cubierta sobre un control incorrecto | Desactivar temporalmente el bloqueo o Accesibilidad para recuperar ese control y describir el caso sin capturas personales. |
| Dejó de actuar tras bloquear o cerrar apps | El sistema puede haber suspendido o terminado el proceso; no asumir que el cable USB sea necesario para funcionar. |

Para informar un problema sirven la versión de NoScroll, Android/fabricante, versión
de la app objetivo, componente afectado y pasos reproducibles con datos inventados.
No hacen falta chats, perfiles, notificaciones ni registros crudos del teléfono.

## Pausar, actualizar y quitar

Podés pausar una sola sección desde sus opciones. Para detener todo, apagá los tres
bloqueos o deshabilitá el servicio en Accesibilidad. Para quitar NoScroll, desinstalalo
desde los ajustes de Android; no necesita borrar contenido dentro de las otras apps.

Un APK firmado con otra clave puede requerir una instalación distinta; no asumir que
reemplazará a una versión anterior. La firma y los artefactos oficiales deben quedar
documentados al preparar una distribución pública.
