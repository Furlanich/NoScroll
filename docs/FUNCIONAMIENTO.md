# Funcionamiento interno y energía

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
