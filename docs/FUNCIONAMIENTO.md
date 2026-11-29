# Funcionamiento interno y energía

[Español](FUNCIONAMIENTO.md) | [English](en/ARCHITECTURE.md)

## Activación y estados

Android entrega eventos de cambio de ventana al servicio de Accesibilidad. Fuera de Instagram y YouTube seleccionados, y con pantalla apagada o bloqueada, el motor detiene las consultas periódicas y retira las cubiertas. El servicio permanece vinculado para recibir los próximos eventos del sistema.

El motor distingue desconectado, en espera, entrada pendiente, sesión activa y protección degradada. Si una entrada confirmada todavía no ofrece una raíz accesible, admite reintentos acotados a 100, 250 y 500 ms. Salir de la ventana o bloquear la pantalla cancela esos intentos.

## Lectura y planificación

Un trabajador consulta identificadores de controles, selección, visibilidad y geometría. Las etiquetas se consultan únicamente en controles delimitados de navegación o reproductor y se reducen a categorías. No se construye una copia general de los textos de la pantalla.

Los eventos de una sesión se agrupan durante 120 ms. Hay una comprobación estructural de respaldo a los 600 ms de terminar la operación anterior, únicamente durante una sesión activa. Los límites del lector acotan consultas y tiempo; una llamada al sistema ya iniciada puede terminar después de cancelar la sesión, pero su resultado se descarta si perdió vigencia.

## Cubiertas y salida

Navegación, reproductor y tarjetas tienen estados independientes. Se usan ventanas `TYPE_ACCESSIBILITY_OVERLAY` de tamaño limitado con `FLAG_NOT_FOCUSABLE` y `FLAG_NOT_TOUCH_MODAL`. Cada ventana intercepta toques dentro de su región y permite conservar el foco en la aplicación objetivo. Las coordenadas son de pantalla y se actualizan a partir de controles identificados.

La sesión conserva aplicación, ventana, orientación y generación. Un resultado atrasado no puede aplicar ni retirar cubiertas de una sesión posterior. Las tarjetas se invalidan cuando pueden haberse movido. Una región ambigua se retira; no se conservan coordenadas sin confirmación sobre otros controles. La colocación es reactiva y requiere volver a comprobar la geometría tras movimientos o cambios de ventana.

Cuando el reproductor o Explorar se reconocen, el servicio vuelve a comprobar la superficie antes de solicitar Atrás. Hay como máximo tres intentos y una separación temporal entre acciones. La aceptación de la acción por Android se distingue de una salida verificada posteriormente.

## Energía y límites del sistema

El motor no incorpora acceso de uso, servicio adicional en primer plano, alarmas ni bloqueo de suspensión para mantenerse despierto. El trabajador espera eventos fuera de las sesiones. Permanecer vinculado a Accesibilidad no significa leer pantallas permanentemente ni supone consumo literalmente cero.

El consumo debe medirse en condiciones equivalentes. El modo recomendado y los controles de inicio automático pertenecen al sistema o al fabricante. Si el firmware congela o detiene el proceso, el propio código suspendido no puede recuperarse por sí solo. La aplicación debe mostrar sus límites sin atribuir protección confirmada únicamente al permiso.

## Secuencia completa de una sesión

1. Android conecta el servicio. En espera sólo se suscribe a cambios de ventana.
2. Un aviso dispara la consulta de metadatos de la ventana enfocada. Se comprueban
   pantalla, bloqueo y preferencias antes de empezar una sesión.
3. Si la raíz pertenece a una app seleccionada, el motor guarda paquete y ventana,
   invalida trabajos anteriores y habilita los eventos de contenido de la sesión.
4. `StructuralReader` adapta la raíz y `TargetedReader` busca superficies conocidas.
5. El resultado se aplica en el hilo principal sólo si aún corresponde a la sesión.
6. Una superficie bloqueada confirmada inicia la revalidación de Atrás. La lectura
   siguiente debe comprobar la salida; la respuesta de Android no la acredita.
7. Al salir, pausar los bloqueos o apagar/bloquear la pantalla se cancelan bucle y
   reintentos, se invalidan resultados y se retiran las cubiertas.

Los avisos de otras aplicaciones son necesarios para reconocer la salida. La app
consulta sus metadatos de ventana; no inicia un recorrido estructural de su contenido.

## Qué reconoce el lector

| Superficie | Señales utilizadas |
| --- | --- |
| Barra de Instagram | IDs de inicio, Reels y búsqueda; celdas pequeñas en la parte inferior y geometría consistente de barra. Inicio sirve como referencia, no se cubre. |
| Barra de YouTube | Contenedor `pivot_bar`; celdas delimitadas y etiqueta Shorts clasificada, con profundidad acotada. |
| Reproductor Reels | Contenedor específico suficientemente grande, componente de contexto y al menos dos grupos de controles asociados. |
| Explorar | Pestaña de búsqueda seleccionada, pager principal y control de búsqueda accionable dentro de él. |
| Reproductor Shorts | Tres contenedores específicos y geometría coincidente, o contenedor grande con combinación suficiente de controles/contexto. La alternativa por etiquetas sólo visita controles pequeños y delimitados. |
| Tarjetas/estantes | IDs específicos de estantes Reels/Shorts y geometría compatible; no se decide por palabras de una publicación. |

Estas reglas son heurísticas del código, no estructuras garantizadas por las otras
apps. Se consultan hasta 180 operaciones, con un presupuesto de 450 ms y hasta 16
coincidencias por búsqueda. No es un plazo duro: una llamada ya iniciada a Android
puede tardar más antes de que el lector pueda comprobar cancelación o presupuesto.

La barra de YouTube puede contener hasta dos grupos intermedios antes de sus celdas.
El lector atraviesa esos grupos sólo dentro de `pivot_bar`; consulta etiquetas
únicamente en celdas con geometría de pestaña. Una etiqueta pequeña aislada no
autoriza a cubrir toda una pestaña, y dos regiones Shorts distintas son ambiguas.

En la variante estructural de Shorts se consultan `reel_watch_fragment_root`,
`reel_watch_player` y `reel_recycler` desde la raíz. Las búsquedas dentro de un nodo
pueden no devolver descendientes. Se exige que video y recycler tengan el mismo
rectángulo grande, contenido en el fragmento, con paquete, ventana y visibilidad
válidos. Esta ruta no consulta etiquetas; un ID aislado, geometrías diferentes,
ventanas distintas o un estante pequeño no bastan para confirmar el reproductor.

## Ausencia, incertidumbre y retención

Una lectura verificada puede informar que no encontró una estructura conocida. Eso
no significa que conozca todas las variantes de esa versión de Instagram o YouTube.
Una lectura no verificada no confirma ni presencia ni salida.

La navegación recuerda una pestaña ausente durante un máximo de tres observaciones
si se reconfirman la misma ventana, ancla y geometría de barra. La cuarta ausencia,
una celda conflictiva o un cambio de alcance retiran esa región. El reproductor puede
conservar escudo si su contenedor mantiene clase de superficie y coordenadas; esa
retención nunca autoriza por sí sola Atrás. Las tarjetas no tienen esa memoria.

Un error aislado de tarjetas no invalida la barra. Una raíz inaccesible en la pasada
del servicio sí publica fallo y retira todas las cubiertas de la sesión. Esta ruta
sigue siendo una posible causa de discontinuidad; la refactorización no demuestra
haber resuelto el parpadeo.

## Salida automática y comprobación

Hay hasta tres intentos por superficie y una separación de 1.200 ms que se conserva
al cambiar de aplicación. Antes de actuar se vuelve a leer la estructura, y en el
principal se comprueba ventana, revisión de interacción y antigüedad máxima de 500 ms
de la validación. La comprobación de salida se solicita a los 200 ms.

`BACK_REQUESTED` indica que Android aceptó la petición. `EXIT_VERIFIED` sólo aparece
si una lectura posterior verificada ya no encuentra una superficie bloqueada. No
interpretar aceptación, cubierta visible o permiso habilitado como éxito equivalente.

## Estado, pantalla y persistencia

`ServiceHealth` comunica el último estado dentro del proceso. No es un historial
persistente ni una prueba externa de que un proceso suspendido sigue actuando. Los
tiempos usan el reloj monotónico del arranque actual.

La actividad escucha ese estado mientras está visible. Su reloj de un segundo muestra
la antigüedad de una comprobación; no lee las apps. Un estado activo con comprobación
válida de más de seis segundos se presenta como protección limitada. Al ocultar la
actividad se retiran observadores y reloj.

La actividad también consulta la última salida del propio paquete mediante
`ProcessExitReader`, desde Android 11. Es una operación puntual al volver a la
pantalla o pulsar actualizar, con un trabajador temporal que se cierra en `onStop`.
Sólo pasan categoría y fecha a la interfaz; no se guardan ni recuperan permisos.
Esto no explica un proceso aún congelado ni cambia el bucle de protección.

Sólo se guardan cuatro preferencias. Una actualización compatible conserva sus
claves. La explicación de clases, hilos y puntos de extensión está en
[DESARROLLO.md](DESARROLLO.md).
