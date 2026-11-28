# Reescritura por etapas

[Español](REESCRITURA.md) | [English](en/REWRITE.md)

## Objetivo y criterio

Facilitar que una persona pueda comprender, revisar y modificar NoScroll sin conocer
el historial de su creación. Se priorizan nombres claros, responsabilidades acotadas
y comentarios que expliquen las decisiones.

Esta primera pasada reorganiza la base existente. No añade bloqueos, permisos,
dependencias ni una promesa de compatibilidad. Las etapas son separables para revisar
sus diferencias, aunque se entregan juntas en el árbol de trabajo.

## Estado de las cuatro etapas

Las cuatro etapas siguientes tienen una primera implementación terminada. Retomar
la reescritura significa revisar y aclarar esa base, no volver a empezar desde cero.
La validación funcional en dispositivos continúa siendo un trabajo separado.

## Etapa 1 — Responsabilidades del servicio

- Extraer selección de ventana a `ForegroundWindowReader`.
- Extraer cubiertas y estado mostrado a `ProtectionPresenter`.
- Nombrar los plazos y aclarar revisiones de sesión, lectura e interacción.
- Renombrar el antiguo ayudante `AccessibilityTreeReader` a `AccessibilityNodes`:
  sólo libera recursos, no lee árboles.
- Renombrar el logger a `ServiceLogger` y retirar su entrada de decisiones del motor
  anterior, que no tenía llamadas en producción.

## Etapa 2 — Lectura y código anterior

- Separar navegación de Instagram y YouTube dentro del lector específico.
- Explicar presupuestos, búsquedas delimitadas, descarte de ambigüedad y liberación.
- Mantener datos geométricos y selección en `ProtectionModels`.
- Sacar del APK el motor de puntuación anterior. Se conserva en las fuentes de test
  junto a los escenarios sintéticos existentes, claramente marcado como referencia.

## Etapa 3 — Pantalla y preferencias

- Extraer Compose a `NoScrollScreen`, con estado recibido y callbacks de cambios.
- Agrupar selección visible en `BlockingOptions`.
- Mantener ciclo de vida, escritura de preferencias y accesos a ajustes en la actividad.
- Explicar por qué el reloj de la pantalla no es un monitor de Instagram/YouTube.
- Conservar claves, valores iniciales, textos y comportamiento de las opciones.

## Etapa 4 — Dos recorridos de documentación

- Personas: `USO`, `FUNCIONAMIENTO`, `PRIVACIDAD` y `DESARROLLO`.
- Asistentes: `AGENTS.md` y `CONTEXTO_LLM`, con mapa, herramientas y límites.
- Comentarios en el código donde importan propiedad de recursos, concurrencia,
  heurísticas y acciones; evitar repetir cada asignación en lenguaje natural.

## Comprobación y siguientes cambios

### Segunda revisión de legibilidad

Se aclararon los nombres y transiciones de `EntryRetry`, `InspectionLoop`,
`BlockCooldown`, `BlockAttempts` y `PlayerCoverState`. Los comentarios explican
plazos absolutos, conservación de la separación entre acciones y condiciones para
retener un escudo. También se expandieron instrucciones comprimidas de creación,
movimiento y retirada de ventanas en `ContentCover` y `OverlayRegions`.

Esta revisión conserva los plazos, límites, condiciones de retención e interfaces
que utiliza el servicio. No incorpora reglas nuevas de detección.

### Alcance de la comprobación

La compilación de Kotlin en debug y release terminó correctamente con JDK 21. La
revisión del diff no detectó errores de espacios. Este resumen no incluye salidas
crudas ni información de dispositivos. Compilar no acredita comportamiento en un
teléfono. No se añadieron ni ejecutaron pruebas, y no se instaló la app.

Los defectos funcionales y requisitos de privacidad/distribución pendientes están
descritos en las guías. Deben tratarse como trabajos separados, con cambios de
comportamiento identificables. No presentar una reorganización del código como una
solución demostrada a la suspensión del proceso o al parpadeo de cubiertas.
