# Trabajar en NoScroll

[Español](AGENTS.md) | [English](AGENTS.en.md)

## Antes de editar

1. Leé `README.md`, `docs/CONTEXTO_LLM.md` y los archivos relacionados con la tarea.
2. Para decisiones de arquitectura, consultá `docs/DESARROLLO.md` y
   `docs/FUNCIONAMIENTO.md`. La guía de uso está en `docs/USO.md`.
3. Revisá `git status --short --branch` y el diff existente. Conservá el trabajo ajeno.
4. Si el código contradice una explicación, investigá y corregí la documentación;
   no supongas que una afirmación de un chat o un informe demuestra funcionamiento.

## Reglas del producto

- Se usan las apps oficiales. No modificar sus APK ni incorporar APIs privadas,
  credenciales, inyección de código o mecanismos para eludir controles del sistema.
- Sólo las apps seleccionadas pueden tener consultas estructurales periódicas.
  Al salir o bloquear la pantalla se detienen el bucle y los reintentos.
- Mantener la validación de paquete, ventana, generación e interacción antes de
  aplicar resultados o ejecutar Atrás. Conservar el límite de intentos.
- Las capas de navegación, reproductor y tarjetas son independientes. No sustituirlas
  por una superficie táctil transparente que ocupe toda la pantalla.
- Una estructura desconocida no autoriza a cubrir videos normales ni otros controles.
- Conservar las claves de preferencias, el identificador de aplicación y la licencia.
  No elegir entre GPL-3.0-only y GPL-3.0-or-later por cuenta propia.

## Privacidad y dispositivos

- No incorporar capturas, grabaciones, árboles de pantalla, volcados crudos, cuentas,
  conversaciones, notificaciones ni muestras extraídas de un teléfono al repositorio.
- Los casos de prueba deben ser sintéticos. No convertir una captura personal en un
  fixture, aunque se cambien algunos nombres.
- La tarea de refactorización no autoriza pruebas en dispositivos. No usar ADB ni abrir
  apps del teléfono sin autorización específica. Instalar no autoriza inspeccionar.
- No ejecutar ni añadir pruebas salvo que la tarea lo solicite. La compilación de
  Kotlin se puede usar para comprobar que una refactorización compila.
- No guardar nodos de Accesibilidad ni textos en observaciones o logs. Las etiquetas
  permitidas sólo cruzan el adaptador como `ControlToken`.
- Los materiales auxiliares autorizados deben ir fuera del repositorio. La carpeta
  externa tampoco es un lugar para conservar contenido personal.

## Herramientas y forma de trabajar

- Usar `rg` para búsquedas y el wrapper `./gradlew` para compilar; no agregar otra
  herramienta o dependencia para resolver una tarea que Kotlin ya cubre claramente.
- Comprobación de compilación, sin ejecutar tests:
  `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --offline --no-daemon`.
  Requiere dependencias previamente descargadas. Un fallo de caché no es un fallo del código.
- Hacer cambios pequeños por responsabilidad. Explicar por qué existen los límites y
  validaciones; evitar comentarios que sólo traduzcan la instrucción siguiente.
- Mantener nombres de código en inglés y comentarios en español e inglés. Las guías
  en español están en la raíz y `docs/`; sus versiones inglesas están en
  `README.en.md`, `AGENTS.en.md` y `docs/en/`. Actualizar ambos idiomas juntos.
  No crear abstracciones genéricas para un único detalle fácil de expresar localmente.
- Actualizar los documentos afectados junto al código. No copiar logs de pruebas como
  documentación y no afirmar que compilación equivale a validación funcional.
- No hacer commit, push, reescritura de historial, publicación ni cambio de visibilidad
  como consecuencia automática de una modificación de código.

## Límites que deben seguir visibles

La protección es reactiva. La compatibilidad con HyperOS y batería recomendada, el
consumo y la estabilidad física necesitan validación autorizada. El consentimiento
dentro de la app, el alcance del diagnóstico release y la revisión de anuncios,
licencias de dependencias y políticas de distribución siguen pendientes. No presentar
este refactor como una corrección de esos problemas ni como una certificación legal.

Al terminar, informar cambios, compilaciones realizadas, pruebas ejecutadas o no
ejecutadas y limitaciones pendientes. No inventar resultados.
