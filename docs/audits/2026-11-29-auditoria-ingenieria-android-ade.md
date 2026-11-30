# Auditoría de ingeniería Android y del entorno de desarrollo agéntico de NoScroll

| Referencia | Valor |
| --- | --- |
| Fecha | 29 de noviembre de 2026 |
| Repositorio | [tomas010101/NoScroll](https://github.com/tomas010101/NoScroll) |
| Rama y commit auditados | `main` · `570081614971bc0a76b3db58464e4e2e9ccf37eb` (`Beta`) |
| Estado al inicio | Árbol e índice limpios. `main` coincidía con la referencia local `origin/main`. |
| Versiones declaradas | `1.3.1` y `1.3.1-beta.3`, con `versionCode=7`, `minSdk=26`, `compileSdk=36` y `targetSdk=36`. |
| Método | Lectura del árbol local y su historial, trazado de rutas de producción, revisión de pruebas, comprobaciones estáticas y contraste con documentación primaria. Los intentos de ejecución de la auditoría original se detallan en §12. |
| Alcance revisado del roadmap | Beta para el mantenedor, sin publicación prevista en Google Play. Validación en el entorno de desarrollo existente y, con autorización específica, en el HyperOS que ya tiene el mantenedor. |

## 1. Resumen ejecutivo

NoScroll tiene una arquitectura proporcionada para una beta mantenida por una persona. Un solo módulo Android, un lector dirigido por IDs, reglas que admiten nodos sintéticos y tres capas de cubiertas independientes permiten evolucionar el producto sin una reescritura. La aplicación mantiene una frontera de datos razonable y el manifiesto fuente carece de permiso de Internet. El bloqueo al cambiar de ventana, la compatibilidad entre dispositivos y la continuidad de actualizaciones necesitan evidencia adicional.

La prioridad es **evitar cubiertas y solicitudes de Atrás fuera de una situación confirmada**. Una transición de ventana puede ocurrir antes de que el lector invalide su sesión. La detección puede elegir un candidato ambiguo, y el respaldo periódico puede detenerse con la sesión registrada como vigente. El primer lote recupera una línea base local de compilación y atiende el aviso que afecta a Gradle 8.13. Los siguientes corrigen la identidad de sesión, la continuidad del bucle, la selección de superficies y la confirmación de salida.

El registro conserva **22 hallazgos**. Para el alcance de la beta, cuatro son de severidad **Alta**, trece **Media**, tres **Baja** y dos **Informativo**. El roadmap usa pruebas JVM sintéticas para intercalados y reglas, y reserva el teléfono disponible para comprobar efectos observables de Android y HyperOS. La publicación en tienda, las credenciales y firmas de distribución, las decisiones de licencia y la ampliación del laboratorio quedan fuera del plan. La explicación de Accesibilidad y la reducción del diagnóstico operativo conservan valor para la beta.

La auditoría original es principalmente estática. El wrapper encontró el JDK 21 tras configurar `JAVA_HOME`, pero se detuvo al resolver `services.gradle.org`. Las tareas de compilación, empaquetado, Lint y tests quedaron sin ejecutar. La revisión del roadmap añade prioridades y criterios de aceptación, sin nueva evidencia de ejecución o de dispositivo.

## 2. Arquitectura actual

```mermaid
flowchart LR
  apps["Instagram y YouTube"]
  os["Android Accessibility y WindowManager"]
  main["Main thread · servicio"]
  reader["NoScrollReader · sesión y lectura"]
  obs["ProtectionObservation · metadatos"]
  present["ProtectionPresenter · cubiertas y estado"]
  ui["MainActivity y Compose"]
  prefs["SharedPreferences · blocking"]
  apps -->|ventanas y nodos| os
  os -->|eventos| main
  main -->|señal de cambio| reader
  reader -->|consultas delimitadas| os
  reader --> obs
  obs -->|vigencia en main| present
  present -->|cubiertas por región| os
  present -->|ServiceHealth| ui
  reader -->|solicitud de Atrás| main
  main -->|acción global| os
  ui --> prefs
  prefs --> reader
```

El proceso de NoScroll contiene el servicio, la actividad y el worker del servicio. Android vincula el servicio bajo `BIND_ACCESSIBILITY_SERVICE`. El manifest declara la actividad launcher exportada y el servicio exportado con permiso de binding. El servicio recibe eventos de ventana, elige una raíz enfocada o usa la raíz activa como respaldo, comprueba las preferencias y obtiene una observación. Las apps oficiales permanecen fuera de la frontera de control del proyecto. Sus nodos son entradas de compatibilidad, sujetas a cambios de versión, variantes y latencia.

| Responsabilidad | Implementación y límites observados |
| --- | --- |
| Entrada, sesión y programación | `NoScrollAccessibilityService` mantiene `screen`, `generation`, `interactionRevision`, `sessionRevision` y un `HandlerThread` llamado `NoScrollReader`. `InspectionLoop` conserva la cita más temprana. `EntryRetryScheduler` mantiene una tarea por candidato con plazos a 100, 250 y 500 ms. |
| Lectura y datos | `ForegroundWindowReader` selecciona ventana y presta la raíz. `StructuralReader` adapta nodos y `TargetedReader` produce geometría, clasificación y estados. `AccessibilityNodes` centraliza el reciclado anterior a API 33. `ControlLabels` convierte etiquetas transitorias en `ControlToken`. |
| Detección | Instagram usa IDs de pestañas, geometría de barra, contexto de Reels con dos grupos de controles y, para Explorar, búsqueda seleccionada con un control accionable en el pager. YouTube usa `pivot_bar` y etiquetas delimitadas, tres contenedores específicos coincidentes o un contenedor grande con señales de controles. Los estantes se seleccionan por ID y geometría. |
| Cubiertas | `ProtectionPresenter` reconcilia en main navegación, reproductor y tarjetas. `OverlayRegions` conserva handles por capa y alcance. `ContentCover` usa una ventana `TYPE_ACCESSIBILITY_OVERLAY` por región, táctil dentro de ella y sin tomar foco. |
| Atrás | Una segunda lectura comprueba el mismo tipo de superficie. En main vuelve a resolverse la ventana y se comprueban vigencia, interacción y antigüedad. `GLOBAL_ACTION_BACK` es global. El worker contabiliza el intento y solicita verificar el efecto. |
| Presentación y configuración | `MainActivity` escribe las cuatro claves existentes de `SharedPreferences`, se suscribe a `ServiceHealth` y entrega estado y callbacks a `NoScrollScreen`. El diagnóstico de la última salida usa un worker temporal de la actividad y muestra motivo y fecha devueltos por Android. |

Los puntos de entrada son el [servicio](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L42), el [lector dirigido](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L14), el [presentador](../../app/src/main/java/com/tomas/noscroll/accessibility/ProtectionPresenter.kt#L14) y la [actividad](../../app/src/main/java/com/tomas/noscroll/ui/MainActivity.kt#L37).

**Idoneidad.** Accesibilidad es una vía proporcionada para observar controles de las apps oficiales y reaccionar sin integrar sus APK ni sus APIs. `UsageStatsManager` puede informar uso de paquetes y carece de la estructura requerida. Una VPN trabaja en tráfico y `MediaProjection` añadiría captura y otro flujo de autorización sin dar por sí misma controles semánticos. La comparación es una inferencia a partir de las capacidades documentadas. El enfoque actual es viable con detección conservadora, verificación de identidad y una política clara frente a incertidumbre. Su eficacia sigue dependiendo de lo que cada app y Android publiquen. [AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService) · [UsageStatsManager](https://developer.android.com/reference/android/app/usage/UsageStatsManager) · [MediaProjection](https://developer.android.com/media/grow/media-projection).

Dentro de este diseño conviene conservar el módulo único, las políticas JVM pequeñas y la separación entre selección, lectura y presentación. La complejidad que merece reducirse está en el protocolo entre hilos y en el significado de los resultados. Compose ya recibe estado elevado y callbacks explícitos. Sustituir `HandlerThread`, el almacenamiento o la UI por otro framework sería una decisión independiente que requiere una necesidad demostrada.

## 3. Trazabilidad de requisitos de producto

| Contrato documentado | Código y evidencia al SHA auditado | Evaluación |
| --- | --- | --- |
| R1. Operar sobre Instagram y YouTube oficiales, sin APK modificadas, credenciales o APIs privadas de esas apps. | Paquetes fijos en `MonitoringPolicy` y `TargetedReader`, consultas vía Accesibilidad. El acceso directo opcional a HyperOS apunta a un componente del fabricante y tiene fallback. | Alineación estática. La estabilidad del acceso directo OEM requiere validación. |
| R2. Cubrir accesos y contenido identificado de Reels, Explorar/búsqueda y Shorts. Mantener feed y videos comunes. | Reglas de ID, contexto, selección y geometría en `TargetedReader` (125–204, 241–398). Pruebas sintéticas positivas y negativas de esa clase. | Implementado de forma reactiva y parcial por variante. Ambigüedad y arbitraje pendientes (NS-03, NS-08, NS-10). |
| R3. Tres capas independientes. Tarjetas sin memoria tras scroll. `hide_content` controla cubiertas y mantiene la salida automática. | `ContentCover` (42–64), `ProtectionPresenter.show` (40–62), servicio (210–240, 395–420). | Alineación estructural. Hay lagunas de identidad, retención y retiro efectivo (NS-02, NS-09, NS-10). |
| R4. Una app seleccionada habilita las lecturas periódicas. Detener bucle y entrada al salir, pausar o bloquear. | `MonitoringPolicy`, `refreshSession`, `stopSession`, receiver de pantalla y schedulers. Eventos de ventana son globales. | Implementado como política; cancelación y estado dependen del orden de señales y del hilo lector (NS-02, NS-04, NS-12). |
| R5. Comprobar vigencia y limitar Atrás a tres intentos por superficie con separación de 1.200 ms. | Servicio (399–419, 476–514), `ActionTicket`, `BlockAttempts` y `BlockCooldown`. Los helpers tienen pruebas directas. | Implementación parcial del contrato de extremo a extremo (NS-06, NS-07, NS-11). |
| R6. Diferenciar autorización, conexión, lectura, capacidades y resultado de Atrás. | `MainActivity.refreshAccessibilityState` (133–150), `ProtectionPresenter` (68–110), `ProtectionSummary` (166–217). | La UI diferencia permiso y conexión. Debe expresar incertidumbre, vigencia por sesión y resultado de la acción (NS-07, NS-13). |
| R7. Operar localmente, sin cuentas, anuncios propios, red ni historial de pantalla. | Manifest fuente, dependencias declaradas, cuatro preferencias privadas, adaptador `ControlToken`, logs DEBUG limitados, `dump()` y diagnóstico del propio proceso. | Frontera local respaldada en fuente. Pendientes de alcance del diagnóstico, backup OEM y verificación de artefactos (NS-14, NS-17, NS-20). |
| R8. Funcionar desde Android 8 y aspirar a batería recomendada, incluyendo HyperOS. | `minSdk=26`, guards por API, diagnóstico desde API 30, enlace OEM opcional, servicio vinculado sin FGS adicional. | Compatibilidad declarada. La evidencia prevista se limita al HyperOS disponible con batería recomendada (NS-11, NS-12, NS-22). |
| R9. Preservar ajustes y aplicación al actualizar con firma compatible. | `com.tomas.noscroll`, preferencias `blocking`, beta y release con `versionCode=7`, beta firmada mediante `debug`. | Claves estables en fuente. La comprobación prevista es una actualización local con la misma firma de desarrollo (NS-15). |

Fuentes de requisitos: [README](../../README.md), [uso](../USO.md), [arquitectura](../FUNCIONAMIENTO.md), [privacidad](../PRIVACIDAD.md), [reglas del repositorio](../../AGENTS.md) y sus versiones inglesas.

## 4. Registro de hallazgos

La severidad combina impacto y probabilidad para la beta de NoScroll. **Alta** identifica correcciones prioritarias del producto o de la cadena de compilación. **Media** cubre fallos funcionales acotados, de fiabilidad, privacidad o verificabilidad. **Baja** trata mantenimiento y garantías de alcance limitado. **Informativo** ubica contexto fuera del trabajo de corrección. La confianza califica la evidencia original. «Confirmado estáticamente» indica que puede trazarse en el código o las versiones. «Impacto pendiente» indica que falta observar el efecto en Android o en apps oficiales. La complejidad es baja para un cambio localizado, media para uno que cruza componentes y alta cuando exige coordinación significativa con el framework.

En los enlaces del registro, los archivos Kotlin se refieren al prefijo `app/src/main/java/com/tomas/noscroll/` salvo cuando el enlace apunta a tests.

### NS-02 · Una observación puede instalar cubiertas después de perderse su ventana

**Alta · Alta confianza en la brecha de validación · Defecto de coordinación estático, efecto visible pendiente · Complejidad alta.** [`onAccessibilityEvent`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L210-L240), [`startSession` y `stopSession`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L319-L349), [`publishObservation`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L439-L459), [`ContentCover.createRegion`](../../app/src/main/java/com/tomas/noscroll/accessibility/ContentCover.kt#L86-L128).

`TYPE_WINDOWS_CHANGED` encola una resolución y conserva la generación para evitar invalidaciones debidas a las cubiertas propias. Hasta que el lector procesa el aviso, `isCurrentSession` usa el `screen` anterior. Una publicación ya encolada puede pasar esa comprobación y crear una ventana táctil con coordenadas antiguas. Además, la orientación del `OverlayScope` se toma al aplicar la observación, mientras que el rectángulo se capturó en el lector. Un cambio de geometría entre ambos momentos puede mezclar épocas. Las ventanas actuales están posicionadas en el display, por lo que una cubierta tardía podría interceptar un control ajeno durante una transición.

**Remediación y aceptación.** Usar paquete, ventana, sesión y revisión de geometría capturados con la observación. Ante cambio relevante, invalidar la presentación de forma conservadora en main y pedir nueva lectura. Diferenciar eventos de la cubierta propia sólo cuando se pueda hacerlo con evidencia. Usar el backend existente. Con dos colas sintéticas, simular A → B → A con el mismo ID, un resultado retenido y una revisión geométrica intermedia. Una observación anterior no debe crear, mover ni retirar cubiertas de la sesión actual. Comprobar una transición de app y una rotación en el HyperOS disponible cuando se autorice.

### NS-03 · Reels y algunos Shorts aceptan el primer candidato confirmado aunque haya conflicto

**Alta · Alta confianza en la selección, media en la incidencia · Defecto de decisión estático, falso positivo real pendiente · Complejidad media.** [`TargetedReader.player`](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L241-L287), [`youtubePlayerStructure` y `confirmedPlayer`](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L305-L375), [`requestBack`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L476-L503).

La ruta genérica conserva el primer rectángulo confirmado y deja de consultar otros IDs. La salida `PLAYER_GEOMETRY_AMBIGUOUS` se aplica sólo cuando ninguno alcanza confirmación. Explorar también sobrescribe el rectángulo con el último pager coincidente. En la ruta plana de Shorts, identidades de nodos sólo se correlacionan por rectángulo e inclusión geométrica, dentro del paquete y ventana. Dos candidatos solapados o capas salientes todavía visibles pueden parecer válidos. El segundo pase confirma el tipo de superficie, independientemente de si su ancla cambió. Esto puede poner un escudo en una región elegida arbitrariamente o causar navegación involuntaria.

**Remediación y aceptación.** Identificar anclas compatibles con la interpretación de cada regla, admitir alias equivalentes en la misma geometría y tratar múltiples candidatos incompatibles como incertidumbre. Revalidar el ancla de la acción con tolerancia explícita, además del tipo. Añadir casos sintéticos con dos candidatos confirmados en un mismo ID, candidatos en IDs diferentes, capas salientes y geometría plana válida de Shorts. Los conflictos dejan la región fuera del conjunto táctil y no emiten Atrás.

### NS-04 · Una transición transitoria puede apagar el respaldo y dejar registrada la sesión

**Alta · Alta confianza · Defecto de control de flujo confirmado estáticamente · Complejidad media.** [`inspect` y `startSession`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L365-L390), [inicio de sesión](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L319-L335), [`InspectionLoop.run/start/request`](../../app/src/main/java/com/tomas/noscroll/accessibility/InspectionLoop.kt#L23-L63).

Secuencia mínima: una inspección de A detecta otra ventana y llama a `refreshSession` de forma síncrona. Si A vuelve a ser la ventana válida durante esa resolución, `startSession(A)` mantiene el mismo `screen` y el mismo bucle, que sigue marcado como activo. `inspect` retorna `null`. El bucle, con igual revisión, ejecuta `stop()` y cancela la cita que pudo programarse para A. Cambios de contenido posteriores sólo llaman a `request`, que ignora solicitudes si el bucle está detenido. Una nueva resolución de ventana puede recuperar el servicio, pero hasta entonces pueden quedar cubiertas sin actualizar.

**Remediación y aceptación.** Hacer explícito el resultado de reconciliar primer plano, distinguiendo detener, continuar en la misma sesión y sustituir la sesión. Probar A → lectura de B → resolución de A dentro de la misma pasada. A debe conservar exactamente una revisión pendiente. Probar también salida verdadera y bloqueo, que deben quedar con cero revisiones pendientes, y verificar que una pasada antigua no cancele la cita de una sesión nueva.

### NS-05 · Gradle afectado por un aviso de cadena de suministro

**Alta · Alta confianza en el rango y el control ausente · Riesgo confirmado por versión, sin evidencia de compromiso · Complejidad media.** [`gradle-wrapper.properties`](../../gradle/wrapper/gradle-wrapper.properties#L1-L7), [`settings.gradle.kts`](../../settings.gradle.kts#L1-L7), `gradle/wrapper/gradle-wrapper.jar`, inventario Git.

`distributionUrl` fija Gradle 8.13, afectado por **GHSA-j5m7-59rp-24f5**. Gradle publica que ciertos errores TLS pueden hacer que la resolución continúe a un repositorio posterior. El impacto exige control de un repositorio alternativo relevante y un fallo en el anterior. El proyecto usa Google, Maven Central y Gradle Plugin Portal según el ámbito, sin filtros de contenido estrictos ni `verification-metadata.xml`. El wrapper tampoco fija `distributionSha256Sum`. El SHA-256 del JAR inspeccionado coincide con un wrapper oficial anterior (por ejemplo 7.0.2), y difiere del publicado para 8.13. La diferencia identifica un binario viejo. El aviso concierne a la herramienta de build y a sus artefactos.

**Remediación y aceptación.** En un lote de herramientas separado del código de la app, usar una versión corregida de Gradle compatible con el proyecto. Para este aviso, 8.14.6 es el mínimo corregido de la rama 8.x. Verificar el JAR y la distribución contra los checksums oficiales, fijar `distributionSha256Sum` y revisar el diff del wrapper. Al arrancar desde el entorno local, la distribución verificada debe permitir compilar y ejecutar los checks de §11. El inventario completo de transitivas y un pipeline externo quedan fuera de esta entrega. [Aviso de Gradle](https://github.com/gradle/gradle/security/advisories/GHSA-j5m7-59rp-24f5) · [Checksums oficiales](https://gradle.org/release-checksums/).

### NS-01 · La beta abre los ajustes sin una explicación inmediata del alcance de Accesibilidad

**Media · Alta confianza · Mejora de privacidad confirmada en fuente · Complejidad baja.** [`MainActivity.onCreate`](../../app/src/main/java/com/tomas/noscroll/ui/MainActivity.kt#L67-L86), [`NoScrollScreen`](../../app/src/main/java/com/tomas/noscroll/ui/NoScrollScreen.kt#L69-L96), [XML del servicio](../../app/src/main/res/xml/accessibility_service_config.xml#L3-L10), [preferencias](../../app/src/main/java/com/tomas/noscroll/preferences/BlockPreferences.kt#L15-L30).

El botón abre directamente los ajustes del sistema. Las cuatro preferencias empiezan activadas y el motor puede actuar cuando Android vincula el servicio. La descripción del servicio y el texto de la pantalla informan parte del alcance, pero el paso hacia Ajustes no explica de manera conjunta la lectura de controles, las cubiertas, Atrás y la revocación.

**Remediación y aceptación.** Antes de abrir Ajustes desde la app, mostrar un aviso breve que explique la lectura local de controles, las cubiertas táctiles, Atrás y cómo deshabilitar el servicio. La persona puede cancelar o continuar a la autorización de Android. Conservar las claves existentes y los ajustes de instalaciones previas. Verificar esos dos caminos en la UI y mantener el aviso coherente con la descripción del servicio y las guías ES/EN.

### NS-06 · El presupuesto de Atrás puede perderse en transiciones y reentradas

**Media · Alta confianza en el condicionamiento, media en la frecuencia · Riesgo de concurrencia sustentado por intercalado estático · Complejidad media.** [acuse de `requestBack`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L488-L514), [reinicio de sesión](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L319-L351), [`BlockAttempts`](../../app/src/main/java/com/tomas/noscroll/accessibility/BlockAttempts.kt#L25-L54).

El principal invoca la acción y el lector aplica `mark()` sólo si el ticket todavía pertenece a la sesión y la superficie. Eso protege el contador de una sesión nueva, pero también condiciona el registro del cooldown global. Si una resolución ya en curso cambia la sesión antes del acuse, una llamada ya emitida queda sin registrar. Por otra parte, una ausencia según IDs conocidos reinicia el contador (NS-07) y un toque manual reinicia el presupuesto aunque todavía no pueda emitirse otra acción.

**Remediación y aceptación.** Registrar toda invocación real para el cooldown global y atribuir el contador únicamente a su ticket, con dueño de estado y orden claros. Definir el efecto del botón manual y el caso `performGlobalAction=false`. Probar salida y retorno al mismo ID antes del acuse, cambio a otra app objetivo, rechazo de Android y reintento manual. Entre invocaciones de cualquier sesión deben mediar 1.200 ms y una superficie continua no debe superar tres intentos automáticos.

### NS-07 · Una ausencia de IDs equivale a una salida verificada y puede producir un estado optimista

**Media · Alta confianza · Defecto semántico confirmado en fuente · Complejidad media.** [`TargetedReader.player` y `cards`](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L278-L286), [`hasKnownLayout`](../../app/src/main/java/com/tomas/noscroll/accessibility/StructuralObservation.kt#L92-L99), [`inspect`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L397-L419), [`ProtectionPresenter.show`](../../app/src/main/java/com/tomas/noscroll/accessibility/ProtectionPresenter.kt#L68-L110), [`ProtectionSummary`](../../app/src/main/java/com/tomas/noscroll/ui/NoScrollScreen.kt#L173-L217).

`NO_KNOWN_PLAYER` devuelve `verified=true` y `kind=null`. Si había una verificación pendiente, el servicio registra `EXIT_VERIFIED` aun cuando el mismo reproductor haya dejado temporalmente de publicar sus IDs. Del mismo modo, un ancla de barra o una tarjeta basta para `hasKnownLayout()`, y la ausencia del reproductor puede contar como lectura válida. `ATTEMPT_LIMIT` y `BACK_FAILED` carecen de una presentación diferenciada para el usuario. El texto «Monitor activo» describe actividad del motor, pero puede aparecer mientras la función esperada sigue sin demostrarse.

**Remediación y aceptación.** Separar presencia confirmada, evidencia positiva de que se salió, falta de señales conocidas e incertidumbre. Mantener separado el estado de detección del de aplicación de una cubierta o del efecto de Atrás. Una omisión temporal de IDs debe conservar pendiente la verificación o agotarla como no concluyente. Una pantalla de destino reconocida o la pérdida de la ventana deben registrarse con resultados diferenciados. Probar transiciones y los textos de estado, incluidos fallo y límite de intentos.

### NS-08 · Explorar puede eclipsar la detección de Reels y reutilizar una selección ambigua

**Media · Alta confianza en las ramas, media en compatibilidad · Defecto de arbitraje estático, alcance real pendiente · Complejidad media.** [`instagramNavigation`](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L125-L155), [`player`](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L241-L277), [tests vigentes](../../app/src/test/java/com/tomas/noscroll/accessibility/TargetedReaderTest.kt#L131-L157).

`searchSelected` se asigna durante la inspección de celdas y puede sobrevivir a `AMBIGUOUS_NAVIGATION`. Cuando la búsqueda figura seleccionada, el jugador retorna `EXPLORE_UNCONFIRMED` si falta su pager o control, antes de probar Reels. También es posible combinar la selección de una pestaña entre duplicados con un pager que mantenga el control en una transición. La selección de un ajuste puede disminuir la cobertura de otro o contribuir a confirmar Explorar de forma ambigua.

**Remediación y aceptación.** Calcular evidencia de Explorar y Reels de manera independiente dentro del presupuesto, usar selección inequívoca y arbitrar el resultado una vez por observación. Pruebas con pestaña seleccionada retenida, dos pestañas con distinto estado, Reels abierto desde Explorar y las cuatro combinaciones de habilitación de Instagram. Ante conflicto debe abstenerse de aplicar geometría o Atrás, y Reels confirmado debe seguir detectable cuando Explorar sólo quede sin confirmar.

### NS-09 · La retención puede mantener una cubierta sobre otro control

**Media · Alta confianza en los criterios, media en el efecto · Riesgo de geometría estático · Complejidad media.** [`NavigationCoverState.observe`](../../app/src/main/java/com/tomas/noscroll/accessibility/NavigationCoverState.kt#L25-L51), [celdas de Instagram](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L125-L155), [`PlayerCoverState.observe`](../../app/src/main/java/com/tomas/noscroll/accessibility/PlayerCoverState.kt#L17-L34).

La barra retiene una celda durante tres observaciones ausentes con ancla igual y sólo detecta un ocupante conflictivo entre las celdas devueltas y habilitadas. Inicio es ancla y otras celdas legítimas no participan en esa comprobación. El reproductor retiene el escudo con mismo alcance, tipo y rectángulo aunque falten controles, sin límite temporal. Estos casos pueden dejar zonas táctiles sobre controles reutilizados o un reproductor legítimo con la misma geometría. La retención del reproductor por sí sola no autoriza Atrás.

**Remediación y aceptación.** Invalidar retención con evidencia de otro ocupante, cambios de interacción relevantes o pérdida del ancla. Dar al escudo un límite de antigüedad explícito con criterio documentado. Probar reemplazo por una pestaña libre, pérdida sostenida de controles y lectura transitoria corta; conservar la estabilidad de las otras capas.

### NS-10 · El retiro fallido pierde la referencia de la cubierta

**Media · Alta confianza en el manejo, media en la persistencia física · Riesgo de recursos confirmado en fuente · Complejidad media.** [`ContentCover.createRegion` y `regionParams`](../../app/src/main/java/com/tomas/noscroll/accessibility/ContentCover.kt#L86-L128), [`OverlayRegions.show/clear/release`](../../app/src/main/java/com/tomas/noscroll/accessibility/OverlayScope.kt#L52-L112), [publicación de fallos](../../app/src/main/java/com/tomas/noscroll/accessibility/ProtectionPresenter.kt#L22-L39).

Un handle se marca `released=true` antes de `removeViewImmediate`. La reconciliación descarta su registro aunque la operación falle. Si la vista seguía adjunta, el servicio pierde su vía de retiro y puede quedar una zona táctil hasta que Android limpie el token. También se pierde el fallo de limpieza anterior cuando `show` reinicia `overlayFailure`. El orden en solapamientos depende del backend y de la secuencia de creación. El campo `OverlayLayer.z` no interviene en esa secuencia.

**Remediación y aceptación.** Distinguir vista ya retirada de fallo con vista posiblemente adjunta. Conservar el handle para un retiro adicional acotado en main e informar degradación si no se puede confirmar su retiro. Probar add, move y remove fallidos, cleanup repetido e independencia de capas con handles falsos. En el HyperOS disponible, comprobar sólo geometría y retiro observables al cambiar app, bloquear y, si corresponde, rotar. Las ramas de API sin equipo se revisan en fuente.

### NS-11 · Foco, ventana activa, display y destino de Atrás no forman una identidad consistente

**Media · Alta confianza en el alcance, media en el efecto · Riesgo de integración Android · Complejidad alta.** [`ForegroundWindowReader.read`](../../app/src/main/java/com/tomas/noscroll/accessibility/ForegroundWindowReader.kt#L29-L59), [`TargetWindow`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L87-L89), [`requestBack`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L476-L505), [`StructuralReader.AndroidNode.displayId`](../../app/src/main/java/com/tomas/noscroll/accessibility/StructuralReader.kt#L29-L37).

`service.windows` informa el display principal. El filtro acepta cualquier ventana activa de tipo `TYPE_ACCESSIBILITY_OVERLAY` y admite que no haya ventana activa. La raíz de fallback puede provenir de cualquier display cuando falta ventana enfocada. El servicio no consume `ForegroundWindow.displayId`, ni exige coincidencia entre ventana activa y enfocada cuando ambas son aplicaciones. Eso deja sin definir el comportamiento con otras ayudas de Accesibilidad, IME, diálogos y pantalla secundaria. Una coincidencia de la raíz enfocada no vincula la acción global a esa ventana.

**Remediación y aceptación.** Tratar el display principal como alcance de validación de esta beta. Ante display desconocido, foco contradictorio o ventana ajena al contexto de la sesión, abstenerse. Verificar con dobles una overlay propia, una ventana ajena, teclado o diálogo, y cambio de foco. En HyperOS usar transiciones normales en la pantalla principal. Conservar guardas existentes de versiones de Android, y registrar las configuraciones no verificadas.

### NS-12 · El límite del bucle no acota la cola de señales ni las consultas de revalidación

**Media · Alta confianza en las rutas, media en el costo · Riesgo de rendimiento y frescura · Complejidad media.** [suscripciones y eventos](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L192-L240), [`inspect`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L365-L425), [`readMeasured/requestBack`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L462-L503), [`TargetedReader.check/matches`](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L57-L93).

El XML y el código piden un timeout de notificación de 80 ms, pero el servicio publica en el worker un runnable por callback aceptado. Cada evento de ventana puede resolver primer plano, también los generados por cubiertas. `InspectionLoop` agrupa lecturas programadas, mientras que las tareas de entrada y los `post` de refresh siguen teniendo colas propias. Durante Atrás se repite el pipeline completo para confirmar sólo `player`, y la validación final usa ventanas y raíz en main. El reloj de 500 ms se inicia después de la segunda lectura, por lo que la edad de las señales tomadas al principio de esa lectura puede ser mayor. Los 450 ms son cooperativos y las listas se han pedido al framework antes de controlar su tamaño. Hay posibles ráfagas, latencia, descartes repetidos por interacciones, y bloqueo de UI ante IPC lento. Su magnitud queda por medir.

**Remediación y aceptación.** Reproducir por separado la acumulación de señales y la antigüedad de la evidencia. En el reloj falso debe quedar trabajo pendiente acotado y la pérdida de foco debe invalidar sin esperar el watchdog. Usar el tiempo de la evidencia para el límite de la acción y mantener la consulta estructural fuera de main. Considerar una revalidación específica de reproductor únicamente si el costo del pipeline se observa en el entorno disponible. Mantener los intervalos configurados durante esta corrección.

### NS-13 · La UI puede heredar frescura de otra sesión y el permiso se refresca sólo por rutas puntuales

**Media · Alta confianza en la propagación del estado · Defecto de presentación y riesgo de reconexión estáticos · Complejidad media.** [variables y ciclo del servicio](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L66-L84), [sesión y publicación](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L319-L357), [desconexión y reconexión](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L518-L546), [`MainActivity`](../../app/src/main/java/com/tomas/noscroll/ui/MainActivity.kt#L90-L117), [`refreshAccessibilityState`](../../app/src/main/java/com/tomas/noscroll/ui/MainActivity.kt#L133-L171).

`lastValidReadAt` conserva su valor entre apps y sesiones, y se publica junto al nuevo target incluso si su primera lectura falla. La pantalla puede mostrar como reciente una comprobación de la otra app. La actividad refresca autorización en `onResume` y en el botón de diagnóstico, y observa el estado de conexión por otra vía. Un cambio del ajuste mientras la actividad permanece visible puede dejar información discrepante. En una reconexión de la misma instancia, `subscribedEvents` es una caché local y `onServiceConnected` puede omitir reconfigurar si la máscara coincide. La necesidad de ese reenvío depende del estado que retenga el framework.

**Remediación y aceptación.** Vincular tiempos, fases y capacidades a la sesión. Modelar autorización, conexión y vigencia como señales independientes y refrescar el permiso de manera proporcionada al ciclo de vida. Volver a establecer la suscripción esperada al conectar y probar revocación, volver de Ajustes, recreación, proceso nuevo y revinculación. Una primera lectura fallida debe anunciar ausencia de comprobación propia para esa sesión.

### NS-14 · El diagnóstico de producción revela actividad y el de navegación DEBUG se salta la selección

**Media · Alta confianza en el código, acceso y efectos pendientes de empaque · Limitación documentada y alcance DEBUG confirmado · Complejidad baja a media.** [`dump/dumpNavigation`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L549-L581), [`ServiceLogger`](../../app/src/main/java/com/tomas/noscroll/debug/ServiceLogger.kt#L12-L26), [`ProcessExitReader`](../../app/src/main/java/com/tomas/noscroll/diagnostics/ProcessExitReader.kt#L40-L63), [privacidad](../PRIVACIDAD.md#diferencia-entre-debug-y-release).

Sin DEBUG, `dump()` aún imprime app objetivo, ID de ventana, estado, contadores y tiempos. Combinados, pueden describir actividad de uso para quien tenga acceso al diagnóstico del sistema. La ruta DEBUG `navigation` consulta IDs y rectángulos de Instagram por demanda, comprobando pantalla y paquete, pero sin pasar por `shouldMonitor` ni exigir sesión vigente. Además, la lectura de contadores de capas desde `dump()` no toma un snapshot del dueño main. El diagnóstico propio de `ProcessExitReader` es otro camino y consulta sólo razón y fecha, sin descripciones ni trazas.

**Remediación y aceptación.** Quitar de `dump()` de beta los identificadores de ventana y señales de uso que sobran. Revisar si la consulta puntual `navigation` de DEBUG tiene un uso actual. Retirarla si carece de consumidor, o aplicar la misma selección y vigencia que al lector. Conservar el diagnóstico local del propio proceso. Revisar los campos emitidos y el manifest fusionado con datos sintéticos, sin volcados del teléfono.

### NS-15 · La beta depende de una clave local de desarrollo y comparte código de versión

**Media · Alta confianza · Riesgo de actualización local confirmado en Gradle · Complejidad media.** [variantes](../../app/build.gradle.kts#L7-L31), [README beta](../../README.md#beta-para-compartir), [actualización y firma](../USO.md#pausar-actualizar-y-quitar).

`beta` hereda release, se marca no debuggable y adopta la firma `debug`. El sufijo `-beta.3` sólo cambia el nombre visible. Debug, beta y release comparten `applicationId` y `versionCode=7`; release no configura firma final. Dos máquinas pueden producir betas con certificados distintos. Con una transición a otra clave, puede perderse la capacidad de actualización directa y una desinstalación borra configuración. La cadena de versiones y sus APK anteriores no pudieron verificarse.

**Remediación y aceptación.** Conservar la configuración de firma de desarrollo existente. Cuando se prepare otra APK beta, incrementar `versionCode` según la secuencia local y verificar `applicationId`, versión y `debuggable` en el artefacto. Con autorización y firma ya compatible, comprobar que una actualización conserva las cuatro preferencias. Si la firma es incompatible, documentar el bloqueo de actualización. [Firma y actualizaciones de Android](https://developer.android.com/studio/publish/app-signing).

### NS-16 · La suite no cubre la orquestación completa y agrega tests de un motor retirado

**Media · Alta confianza · Brecha de cobertura confirmada por inventario, ejecución pendiente · Complejidad media a alta.** [`SessionResultTest`](../../app/src/test/java/com/tomas/noscroll/accessibility/SessionResultTest.kt#L11-L34), [`TargetedReaderTest.FakeNode`](../../app/src/test/java/com/tomas/noscroll/accessibility/TargetedReaderTest.kt#L359-L389), [`HidingPlannerTest`](../../app/src/test/java/com/tomas/noscroll/detector/HidingPlannerTest.kt#L55-L64), [desarrollo](../DESARROLLO.md#código-anterior-y-pruebas-conservadas).

Hay 81 anotaciones `@Test` sobre piezas actuales y 51 sobre el motor legado. `SessionResultTest` prueba `ActionTicket` y retención, pero no ejecuta la interacción real de servicio, lector, main y WindowManager. El fake busca recursivamente resultados perfectos y entrega tokens ya clasificados. Su contador de etiquetas aumenta después del guard, por lo que un test negativo que sólo mira contador y ausencia de rectángulo puede confundir una excepción por una lectura indebida con abstención correcta. El motor legado prueba incluso un escudo del tamaño de toda la ventana y encabezados que la lógica actual descarta como requisito. No hay fuente `androidTest` ni pipeline CI versionado.

**Remediación y aceptación.** Cubrir las regresiones de coordinación desde entradas de producción con dobles pequeños para primer plano, reloj, colas y actuador, un caso por corrección. Registrar intentos de acceso a texto antes de cualquier excepción y afirmar resultado y accesos por separado. El legado puede seguir como referencia, identificado en el informe local. Portar únicamente casos que aporten una garantía faltante en el motor activo. La aceptación se verifica en JUnit local.

### NS-17 · La combinación de herramientas sale de la matriz completa de Kotlin y falta una línea base reproducible

**Media · Alta confianza · Riesgo de compatibilidad y reproducibilidad confirmado por versiones y archivos · Complejidad media.** [plugins raíz](../../build.gradle.kts#L1-L5), [build de app](../../app/build.gradle.kts#L16-L42), [wrapper](../../gradle/wrapper/gradle-wrapper.properties#L1-L7), [guía de desarrollo](../DESARROLLO.md#preparar-el-entorno-y-compilar).

El SDK 36 entra en el rango de AGP 8.13 y AGP acepta Gradle 8.13 con JDK mínimo 17. El proyecto usa JDK 21 como referencia y apunta a bytecode 17. La tabla de Kotlin 2.2.20–2.2.21 lista compatibilidad plena con AGP hasta 8.11.1, por debajo de 8.13.2. Es una combinación fuera de su matriz completa, con éxito de compilación actual desconocido. Las versiones directas y el BOM están fijados. La comprobación pendiente para la beta es reproducir la compilación local y revisar su manifest fusionado. El checkout frío depende de bootstrap y acceso a repositorios.

**Remediación y aceptación.** Confirmar una combinación Gradle/AGP/Kotlin/Compose compatible con SDK 36 y la corrección de NS-05. Partir del JDK y SDK disponibles. Validar primero el wrapper en un cambio aislado, y justificar cualquier actualización adicional de plugins por compatibilidad comprobada. Documentar bootstrap local, ejecución con caché y verificación del manifest de la beta. [Compatibilidad AGP 8.13](https://developer.android.com/build/releases/agp-8-13-0-release-notes) · [Compatibilidad de Kotlin Gradle Plugin](https://kotlinlang.org/docs/gradle-configure-project.html) · [Compose BOM](https://developer.android.com/develop/ui/compose/bom).

### NS-19 · Las guías duplicadas carecen de una referencia de vigencia y validación por cambio

**Baja · Alta confianza · Deuda documental y ADE observada · Complejidad baja.** [`AGENTS.md`](../../AGENTS.md#L5-L12), [`AGENTS.en.md`](../../AGENTS.en.md#L5-L12), [contexto ES](../CONTEXTO_LLM.md#contratos-del-motor), [contexto EN](../en/LLM_CONTEXT.md#engine-contracts), [reescritura ES](../REESCRITURA.md#alcance-de-la-comprobación), [reescritura EN](../en/REWRITE.md#scope-of-verification).

Ambos idiomas explican la arquitectura y sus límites. Repiten contratos, requieren sincronización manual y el relato histórico de compilación carece de SHA y comando asociado. La incorporación de beta.3 cambió lector y tests después de la reescritura. Un lector o agente puede atribuir aquella comprobación al árbol actual. El detalle de las discrepancias está en §8.

**Remediación y aceptación.** Mantener las dos versiones, identificar el documento dueño de cada contrato y enlazar desde los resúmenes. Registrar comprobaciones con commit, comando y alcance. Asegurar que un nuevo agente pueda hallar la prueba vigente y distinguir requisitos, implementación y verificación en ambos idiomas, sin necesitar conversaciones anteriores.

### NS-20 · La garantía escrita de backup supera lo que expresa el manifiesto

**Baja · Alta confianza en plataforma y configuración · Discrepancia documental confirmada, transferencia real pendiente · Complejidad baja.** [manifest](../../app/src/main/AndroidManifest.xml#L3-L8), [persistencia ES](../PRIVACIDAD.md#qué-sale-del-lector-y-qué-se-guarda), [persistencia EN](../en/PRIVACY.md#what-leaves-the-reader-and-what-is-stored).

`android:allowBackup=false` excluye Auto Backup en la nube, pero Android documenta fabricantes que aún permiten transferencia dispositivo a dispositivo en Android 12 o superior. El árbol carece de reglas explícitas de extracción. El alcance observado son cuatro preferencias, sin persistencia de superficies, texto o historial de la app.

**Remediación y aceptación.** Acotar las dos guías al alcance de `allowBackup=false` y distinguir instalación/actualización en el mismo teléfono de transferencia dispositivo a dispositivo. Para esta beta basta la corrección documental y la comprobación local del manifest fusionado. [Android Auto Backup](https://developer.android.com/identity/data/autobackup#include-exclude-files).

### NS-21 · La experiencia accesible y el manejo de ajustes dependen de supuestos sin prueba

**Baja · Alta confianza en el inventario, media en el efecto · Deuda de UX y adaptador Android · Complejidad baja a media.** [`PreferenceSwitch`](../../app/src/main/java/com/tomas/noscroll/ui/NoScrollScreen.kt#L220-L227), [textos y ajustes](../../app/src/main/java/com/tomas/noscroll/ui/NoScrollScreen.kt#L64-L108), [`MainActivity`](../../app/src/main/java/com/tomas/noscroll/ui/MainActivity.kt#L174-L195), [escudo](../../app/src/main/java/com/tomas/noscroll/accessibility/ContentCover.kt#L131-L154).

La fila `toggleable` con rol de switch y un `Switch` visual sin callback propio es un buen punto de partida. Las cadenas Compose se escriben en español en el código. La guía inglesa ya explica que la UI está en español. Las cubiertas simples consumen toques y omiten su vista del árbol accesible, lo que no demuestra cómo interactúan con el foco de TalkBack en la app de abajo. El botón del escudo requiere verificación con TalkBack, teclado y fuente ampliada, con especial cuidado por el padding bruto en píxeles. El lanzador de ajustes OEM tolera fallos específicos y el flujo general de ajustes públicos da por hecho que hay un handler.

**Remediación y aceptación.** Comprobar con las opciones del HyperOS disponible que **Volver**, la configuración y el mensaje degradado siguen siendo legibles y accionables, con escala de fuente mayor si se puede habilitar en el equipo autorizado. Corregir el hallazgo que se observe, conservando la revalidación de Atrás. Extraer texto a recursos sólo en la zona que lo necesite. [Semántica de Compose](https://developer.android.com/develop/ui/compose/accessibility/semantics).

### NS-18 · El análisis de políticas de Google Play queda fuera del roadmap beta

**Informativo · Alta confianza en el alcance del código · Contexto de la auditoría original.** [Reglas de detección](../../app/src/main/java/com/tomas/noscroll/accessibility/TargetedReader.kt#L241-L375) · [acción global](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L476-L505).

Las reglas intervienen según estructura y geometría. La auditoría original no verificó qué ocurre con anuncios de terceros. El canal Play queda fuera del alcance acordado. La parte de corrección que sí corresponde a la beta sigue en NS-02, NS-03 y NS-08: las señales ambiguas no justifican cubrir contenido ni navegar. Basta con los casos sintéticos de control legítimo y contenido desconocido.

### NS-22 · Compatibilidad, recuperación en HyperOS y energía siguen sin validación física independiente

**Informativo · Alta confianza en los límites de la evidencia · Limitación documentada · Complejidad media de validación.** [guía de Accesibilidad](../ACCESIBILIDAD.md#hyperos-e-instalación-manual), [arquitectura y energía](../FUNCIONAMIENTO.md#energía-y-límites-del-sistema), [`ProcessExitReader.readSupported`](../../app/src/main/java/com/tomas/noscroll/diagnostics/ProcessExitReader.kt#L53-L90), [`onInterrupt/disconnect`](../../app/src/main/java/com/tomas/noscroll/accessibility/NoScrollAccessibilityService.kt#L518-L546).

Los datos del último proceso terminado tienen valor diagnóstico y no observan un proceso que permanece congelado. Ni esa consulta ni el ajuste de autostart son una garantía de reconexión. App oficial, versión, cuenta experimental del proveedor, idioma, OEM y modo de energía cambian las condiciones de la heurística. El proyecto no aporta evidencia física reproducible al SHA auditado.

**Remediación y aceptación.** Hacer una comprobación manual acotada, con autorización específica, en el HyperOS del mantenedor y con batería recomendada. Registrar versión de NoScroll, Android/HyperOS y, si se pudieron abrir sin credenciales, las versiones de las apps objetivo. Distinguir permiso revocado, servicio sin conexión y fallo al intervenir. Anotar condiciones que el equipo no permita comprobar. La comprobación en un teléfono sólo respalda las condiciones probadas. [Android cached apps freezer](https://source.android.com/docs/core/perf/cached-apps-freezer) · [ApplicationExitInfo](https://developer.android.com/reference/android/app/ApplicationExitInfo).

## 5. Seguridad, permisos y privacidad Android

| Frontera | Evaluación |
| --- | --- |
| Declaraciones del sistema | `BIND_ACCESSIBILITY_SERVICE` protege el servicio exportado; la actividad exportada cumple la función de launcher y no toma decisiones a partir de extras del intent. `<queries>` da visibilidad al paquete de ajustes de Xiaomi. El intent OEM es explícito y tiene fallback. El manifiesto fuente carece de `INTERNET`, `SYSTEM_ALERT_WINDOW`, acceso de uso, grabación, notificaciones, wake lock o componentes propios para reiniciar en boot. Falta verificar qué declaran los manifests fusionados. [Manifest](../../app/src/main/AndroidManifest.xml#L3-L24). |
| Mínimo privilegio dentro de Accesibilidad | `canRetrieveWindowContent`, `flagReportViewIds` y `flagRetrieveInteractiveWindows` sirven a funciones concretas. La suscripción global en espera permite observar entrada y salida, pero también entrega metadatos de apps ajenas. Durante sesión, Android envía eventos adicionales sin restricción por paquete a nivel de suscripción. El callback filtra por paquete/ventana y toma metadatos, sin encolar el evento, leer `source` ni recorrer apps ajenas. `ForegroundWindowReader` sí puede recibir una raíz ajena antes de conocer su paquete. La API es amplia incluso con filtrado en código. [XML](../../app/src/main/res/xml/accessibility_service_config.xml#L3-L10) · [API de configuración](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo). |
| Datos transitorios | `StructuralReader.AndroidNode` sólo expone un token al lector. Consulta `contentDescription` o `text` cuando se llama a `controlToken`, con 128 caracteres de entrada a la normalización. En YouTube, la etiqueta de navegación se inspecciona también en descendientes de la celda y la rama del reproductor se basa en geometría, clase, accionalidad y exclusión por IDs conocidos. El framework puede transportar texto transitorio y variantes nuevas pueden cambiar qué control ocupa ese espacio. Verificar esa frontera con dobles que registren intentos de lectura. [Adaptador](../../app/src/main/java/com/tomas/noscroll/accessibility/StructuralReader.kt#L28-L61) · [clasificador](../../app/src/main/java/com/tomas/noscroll/accessibility/ControlLabels.kt#L13-L35). |
| Custodia y persistencia | Los nodos y listas se liberan normalmente en `finally` y los resultados conservan sólo IDs de paquete/ventana, rectángulos, enums, estados y contadores. La raíz permanece propiedad del servicio. En API 33 se eliminó el pooling que motivaba `recycle()`. `SharedPreferences` guarda únicamente las cuatro selecciones en la fuente actual. `ServiceHealth` conserva el último estado en memoria. Los únicos logs explícitos de app revisados son DEBUG y acotados a 40 entradas de historial propio. [Nodos](https://developer.android.com/reference/android/view/accessibility/AccessibilityNodeInfo#recycle()) · [preferencias](../../app/src/main/java/com/tomas/noscroll/preferences/BlockPreferences.kt#L15-L41). |
| Acciones y overlays | Tratar árbol y eventos como entradas transitorias. Las reglas y la revalidación reducen la intervención, con las brechas de NS-02, NS-03, NS-06 y NS-11. Las ventanas por región son preferibles para limitar toques. Su alcance efectivo depende de la geometría y el ciclo de adjunción. En Android, una llamada a Back apunta a una acción global y la aceptación del sistema no certifica el resultado de negocio. [Global actions](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#performGlobalAction(int)). |
| Artefacto local | Verificar identidad de app, `debuggable` y permisos del manifest fusionado al crear la siguiente beta. El canal de instalación disponible en el HyperOS puede exigir la autorización de Android para habilitar Accesibilidad. La firma existente se conserva y la actualización se prueba sólo cuando ya hay compatibilidad. [Firma y actualizaciones de Android](https://developer.android.com/studio/publish/app-signing) · [Ajustes restringidos](https://support.google.com/android/answer/12623953). |

Para la beta, la explicación de Accesibilidad va junto al acceso a Ajustes. La revocación sigue la vía de Android. El diagnóstico de desconexión puede conservar motivo y fecha del propio proceso al reducir `dump()`.

## 6. Rendimiento, fiabilidad y energía

| Identificable en código | Comprobación proporcionada para la beta |
| --- | --- |
| El respaldo se agenda a 600 ms del fin de cada pasada y los eventos pueden adelantarlo con demora de 120 ms. Una cola de señales puede seguir creciendo aunque el bucle tenga una única tarea pendiente. | Ráfaga sintética con reloj falso, transición de foco y retorno a la misma ventana. Contar trabajo pendiente y comprobar que la pérdida de la sesión invalida inmediatamente los resultados anteriores. |
| Las búsquedas de IDs y obtención de hijos se contabilizan. Las consultas y listas del framework pueden consumir tiempo antes de que el lector recupere el control. | Casos sintéticos de raíz fallida, presupuesto agotado y observación vencida. Mantener límites existentes y abrir un cambio de rendimiento sólo si hay un síntoma reproducible. |
| WindowManager y la resolución final de Atrás operan en main. `clearCache()` y los cambios de cubiertas pueden generar consultas adicionales. | En el HyperOS autorizado, observar lag evidente, parpadeo, cubiertas que persisten y acciones no deseadas al cambiar de app, hacer scroll o bloquear. Si se reproduce un problema, registrar únicamente el escenario y señales agregadas disponibles en el entorno local. |
| El ciclo de vida distingue errores de lectura, permiso, conexión y salida del proceso. | Comprobar bloqueo, desbloqueo y revocación desde la UI de Android. Una observación acotada con batería recomendada aporta evidencia sobre ese equipo. La medición formal de energía y la atribución de congelamientos quedan abiertas. |

## 7. Pruebas y aseguramiento de calidad

El inventario original cuenta **132 anotaciones `@Test` en 14 clases JUnit 4**. De ellas, 81 pertenecen a 11 clases del motor en uso y 51 a tres clases del motor anterior. Son conteos de fuente. `TargetedReaderTest` aporta 29 escenarios de producción, con negativos de geometría, privacidad y ventana. Los tests de estado cubren plazos de entrada, cancelación, cooldown, retención y reutilización de handles. Los primeros cambios deben comprobar que el servicio usa esos helpers correctamente.

| Nivel | Cobertura existente | Siguiente evidencia |
| --- | --- | --- |
| JVM, reglas | Lector, etiquetas, ventanas simuladas, scheduling y política. Fixtures escritos en Kotlin. | Candidatos ambiguos confirmados, salida con IDs ausentes, transición de Explorar a Reels e intentos de acceso a etiquetas. |
| JVM, coordinación | Helpers aislados y aserciones de ticket. | Reloj, colas, primer plano y actuador falsos conectados a la ruta productiva. Probar observación tardía, salida/reentrada, cambio de preferencias, bloqueo y cooldown. |
| Compilación y Lint locales | Hay wrapper y tareas Gradle. El bootstrap impidió ejecutarlas durante la auditoría original. | Ejecutarlas con el JDK y SDK del entorno existente, guardar resultados por SHA y comprobar el manifest fusionado de la beta. |
| Smoke test en HyperOS | La documentación describe límites y diagnóstico de proceso. | Sólo el teléfono disponible y con autorización específica. Reproducir transiciones del sistema y superficies observables sin autenticación, siguiendo §11. |

**TDD por riesgo.** Antes de cambiar comportamiento, reproducir el fallo con un caso sintético y observarlo fallar. Corregir lo mínimo, ejecutar de nuevo el caso y pasar la suite local autorizada. Afirmar efectos y contratos, incluyendo cuántas acciones se emitieron, qué superficies se conservaron y qué datos se consultaron. Portar una prueba del motor anterior sólo si cubre un riesgo del motor en uso. Para esta beta, el harness de pruebas es la suite JVM existente. [Fundamentos de pruebas Android](https://developer.android.com/training/testing/fundamentals) · [Dobles de prueba Android](https://developer.android.com/training/testing/fundamentals/test-doubles).

## 8. Repositorio y documentación

El layout estándar de Gradle encaja con una app pequeña. El directorio `java/` contiene Kotlin y es válido como origen del módulo. `accessibility/` alberga el núcleo, con nombres funcionales y comentarios bilingües sobre propiedad de recursos y temporización. `detector/` de producción conserva modelos, mientras el motor anterior vive en el source set de test y comparte el namespace de esos modelos. Los símbolos pequeños de tiempo y scheduling tienen utilidades verificables. `OverlayLayer.z`, `ForegroundWindow.displayId` y las rutas `hidePlayer/hideNavigation` son ejemplos de deuda de interfaz o código sin consumidor en el árbol actual. Resolver esa deuda al cambiar sus contratos evita ruido transversal.

El historial local tiene nueve commits, sin tags y con referencias a `main` y su seguimiento remoto. Mensajes como `Beta` o `mejoras` hacen poco visible qué contrato cambió o qué se comprobó. La copia local no permite inferir la configuración de protección de ramas ni los entornos externos del mantenedor. `.gitignore` cubre salidas Gradle, SDK local y patrones de diagnósticos. No incluye patrones generales de artefactos de firma. La beta usa la configuración de firma de desarrollo existente. El escaneo de nombres de objetos del historial disponible no mostró APK, keystores, logs ni medios entre los patrones revisados. Ese escaneo no es una certificación de contenido ni un análisis completo de secretos. [`.gitignore`](../../.gitignore#L1-L17) · [`.gitattributes`](../../.gitattributes#L1-L2).

| Guías comparadas | Coincidencia y brecha |
| --- | --- |
| `README.md` / `README.en.md` | Igual versión beta, advertencia de firma, objetivo y límites reactivos. Los READMEs presentan JDK 21 como requisito; las guías de desarrollo lo tratan como entorno de referencia y bytecode 17. Diferenciar versión probada, requisito del repo y mínimo de AGP. |
| `AGENTS.md` / `AGENTS.en.md` | Las mismas salvaguardas y jerarquía práctica. La referencia repetida a «la tarea de refactorización» pertenece a un contexto anterior. El contrato general puede expresarse por tipo de tarea y aclarar que una auditoría puede autorizar tests sin autorizar instalación ni inspección física. |
| `FUNCIONAMIENTO.md` / `en/ARCHITECTURE.md` | Ambos afirman que la sesión conserva orientación (ES 21, EN 36–39), pero `TargetWindow` conserva paquete/ventana y la orientación se obtiene en main al presentar. Ambos describen invalidación por celda conflictiva (ES 82–86, EN 109–113). La implementación sólo ve el subconjunto de tabs devueltos y habilitados. |
| `CONTEXTO_LLM.md` / `en/LLM_CONTEXT.md` | Ambos incluyen el mapa y distinguen lectura vigente, salida e incertidumbre. El límite de tres intentos y cooldown global es una intención; el camino de acuse descrito en NS-06 deja un hueco. Anotar estado implementado y verificación cerca de la referencia normativa. |
| `PRIVACIDAD.md` / `en/PRIVACY.md` | Ambas reconocen diagnóstico operativo release y consentimiento pendiente. «Deshabilita la copia de seguridad» requiere matiz de transferencia OEM (ES 38–40, EN 49–51). La nota de material fuera del proyecto (ES 74–78, EN 88–96) debe especificar temporal/laboratorio frente a `app/build/` regenerable documentado en los READMEs. |
| `DESARROLLO.md` / `en/DEVELOPMENT.md` | Responsabilidades, versiones y distinción entre la suite actual y legado concuerdan. Añadir los comandos Windows usados en el entorno local, el bootstrap, las tareas de la variante beta y el alcance de Lint y JUnit. |
| `ACCESIBILIDAD.md` / `en/ACCESSIBILITY.md` | Comparación consistente de permiso, binding, freezer y autostart. Los enlaces AOSP apuntan a ramas móviles y los informes físicos externos quedan fuera de esta revisión. Fijar la revisión o tag de la referencia cuando el comportamiento depende de versión. |
| `USO.md` / `en/USAGE.md` | Equivalencia operativa. La versión inglesa añade una aclaración útil sobre etiquetas españolas (EN 5–6). Ambas describen «protección limitada» como falta de confirmación o de cobertura. El estado actual muestra con menor detalle los intentos fallidos y las variantes de reproductor desconocidas (NS-07). |
| `REESCRITURA.md` / `en/REWRITE.md` | Ambas son relatos históricos de la reorganización y su comprobación de compilación. El título y la evidencia no ubican de forma reproducible el commit base. Mantener su carácter histórico y consignar el alcance cuando se haga una nueva validación. |

La divergencia principal está entre ambas versiones y el código, y no entre idiomas. Las ampliaciones inglesas identificadas son explicativas. Se comprobó que los destinos de enlaces relativos de los 18 Markdown previos existen. La existencia de un destino no certifica la correspondencia técnica del texto.

## 9. Madurez ADE y entorno objetivo

ADE es el contexto versionado, los permisos y las comprobaciones que permiten delegar una tarea y verificarla. La madurez observada sigue siendo **contexto disponible con verificación manual**. El objetivo para un mantenedor es volver reproducible esa verificación en local.

| Capacidad | Hoy | Objetivo para la beta |
| --- | --- | --- |
| Descubrir contexto | `AGENTS`, README y mapa LLM en ambos idiomas. | Mantener la entrada existente y enlazar desde el resumen al documento que describe cada contrato. |
| Preservar invariantes | Guías de privacidad, sesión y capas. | Etiquetar requisitos, decisiones, comportamiento observado y puntos pendientes de prueba. |
| Ejecutar y revisar | Wrapper, comprobación Kotlin y suite JVM aislada. | Comandos locales reproducibles por clase de check, pruebas sintéticas que ejerzan código productivo y revisión de diff. |
| Traspasar contexto | El mapa describe el motor sin depender del chat original. | Una nota breve por tarea con SHA, alcance, decisión, archivos, comandos, resultados y pendientes. |

```mermaid
flowchart LR
  task["Tarea y criterio de aceptación"]
  scope["Leer contratos y revisar el diff"]
  test["Reproducir con datos sintéticos"]
  impl["Cambio mínimo y guías ES/EN"]
  checks["Comprobaciones locales autorizadas"]
  handoff["Resultado por SHA y pendientes"]
  task --> scope
  scope -->|cambio de comportamiento| test
  scope -->|documentación o refactor puro| impl
  test --> impl
  impl --> checks
  checks --> handoff
```

El encargo y las autorizaciones vigentes definen qué ejecutar. `AGENTS.md` y su par inglés contienen las reglas de trabajo. Las guías contienen los contratos aplicables y el código muestra la implementación. Ante una discrepancia, registrar la evidencia y actualizar las guías afectadas en el mismo lote que la corrección. Para una decisión difícil de revertir, como el significado de una salida verificada, empezar con un párrafo en la guía técnica que describa la decisión y su caso sintético.

Git, `rg`, wrapper, Android Lint y JUnit alcanzan para el flujo inicial. Se usa revisión humana del diff y una sola persona integra los cambios. Trabajo en dispositivo, instalación, ampliación de acceso y publicación tienen su propia autorización. El reporte local de una tarea debe contener datos sintéticos o resultados agregados.

## 10. Estructura propuesta del repositorio

```text
NoScroll/
├── AGENTS.md / AGENTS.en.md
├── README.md / README.en.md
├── app/src/
│   ├── main/     # App Android y fronteras existentes
│   └── test/     # Reglas y escenarios sintéticos JVM
├── gradle/wrapper/
└── docs/
    ├── guías actuales y en/
    └── audits/   # Informes, alcance, decisiones y evidencia por SHA
```

El lote de herramientas puede añadir la comprobación de hash del wrapper y documentar el arranque local en las guías de desarrollo. Los lotes funcionales se mantienen dentro de los paquetes actuales. Si una transición real requiere un punto de prueba, extraer sólo la decisión de sesión que se va a ejercitar. Valorar el costo de conservar código duplicado antes de moverlo o sustituirlo.

## 11. Roadmap priorizado

El objetivo es una beta local que conserve sus tres bloqueos y sus ajustes, intervenga sólo con evidencia vigente y comunique con precisión cuándo está esperando, cuándo la protección está limitada y qué ocurrió con Atrás. Cada lote debe poder revisarse por separado. Los criterios de cierre son evidencia local por SHA, con pruebas de comportamiento autorizadas en el encargo de implementación.

### Decisiones de alcance

| Recomendación original | Disposición para esta beta |
| --- | --- |
| Declaración de Accesibilidad, revisión de anuncios y requisitos de Google Play | Fuera del roadmap. La abstención ante estructuras ambiguas sigue siendo una garantía del producto (NS-02/03/08). |
| Consentimiento formal previo a distribución | Acotado a un aviso claro antes de abrir Ajustes, con opción de cancelar. Android conserva el control de habilitación y revocación. No hace falta agregar una preferencia persistente de consentimiento para esta entrega (NS-01). |
| Firma de publicación, credenciales, gestión de certificados y licencias | Fuera del roadmap. Se preservan la configuración local de firma, `applicationId`, claves de preferencias y licencia vigente. Si se arma otra beta, verificar su versión. Probar actualización sólo con la firma de desarrollo compatible ya instalada (NS-15). |
| CI remota, emuladores, laboratorio multi-API, tests instrumentados y matriz de fabricantes | Sustituidos por Gradle/JUnit/Lint locales y una comprobación manual sobre el HyperOS que ya está disponible. Compatibilidad fuera de lo observado queda sin afirmar (NS-16/17/22). |
| Backend alternativo de overlays, soporte multidisplay y benchmarks de batería | Fuera de estos lotes. Conservar las capas acotadas y tratar ventana, display o geometría inciertos como razón para abstenerse. Cambiar intervalos sólo si un problema reproducible lo justifica (NS-02/11/12/22). |
| Transferencia entre dispositivos y reglas nuevas de backup | Resolver la discrepancia de las guías en ambos idiomas. La prueba de actualización local cubre la continuidad de las preferencias que importa para el equipo disponible (NS-20). |

### Fase 0 · Línea base local y correcciones de mayor riesgo

| Lote y orden | Archivos y cambio | Criterio de cierre |
| --- | --- | --- |
| **0A. Recuperar la validación** · NS-05/17 | `gradle/wrapper/`, scripts del wrapper y, sólo si la compatibilidad lo exige, plugins en `build.gradle.kts`. Anotar JDK, SDK 36 y resultado de las tareas en el entorno del mantenedor. Usar distribución corregida y comprobada por hash. Separar ese diff de todos los cambios del motor. | Wrapper y APK beta generables localmente. La ejecución de build, Lint y JUnit de referencia queda registrada. Si un check falla antes de arrancar, registrar el bloqueo concreto. La lectura de código puede avanzar y el cierre de los lotes funcionales espera evidencia de prueba. |
| **0B. Ventana, sesión y bucle** · NS-02/04/11 | `NoScrollAccessibilityService.kt`, `ForegroundWindowReader.kt`, `InspectionLoop.kt` y, sólo si hace falta transportar la identidad, `OverlayScope.kt`. Primero reproducir el retorno A → B → A y corregir el retorno que detiene el watchdog. Después validar la identidad y revisión geométrica capturadas en origen antes de tocar cubiertas. Conservar el backend y suspender la intervención ante una resolución contradictoria. | Transición A → B → A mantiene una sola tarea para la sesión actual. Salida y bloqueo dejan cero tareas de esa sesión. Un resultado viejo no crea, mueve ni retira cubiertas. Un aviso atribuible a una cubierta propia no provoca una secuencia infinita de retiros y altas. |
| **0C. Elegir superficie sin ambigüedad** · NS-03/08 | `TargetedReader.kt` y `TargetedReaderTest.kt`. Considerar alias compatibles, descartar candidatos incompatibles y comprobar Explorar y Reels de forma independiente antes de resolver conflictos. Aplicar la misma identidad de superficie a la revalidación de Atrás. Puede avanzar una vez fijado el contrato de 0B. | Casos sintéticos de dos candidatos confirmados, IDs alias, selección de búsqueda ambigua, Reels abierto desde Explorar y video normal. Los conflictos producen incertidumbre, sin cubiertas nuevas ni Atrás. Un candidato único que cumple la regla sigue habilitado. |

### Fase 1 · Intentos, estado y retiro de cubiertas

| Lote y dependencia | Archivos y cambio | Criterio de cierre |
| --- | --- | --- |
| **1A. Contabilizar Atrás** · NS-06 · tras 0B/0C | `NoScrollAccessibilityService.kt`, `BlockAttempts.kt`, `BlockCooldown.kt` y `ActionTicket.kt`. Actualizar la separación global cuando se invoca realmente la API, aunque el acuse ya sea de otra sesión. Atribuir intentos al ticket que los emitió. Medir los 500 ms desde el inicio de la revalidación estructural que produjo la evidencia. El botón **Volver** sigue pidiendo revalidación. | Tres intentos automáticos como máximo para la misma superficie y al menos 1.200 ms entre invocaciones, incluso al salir/reentrar, si Android devuelve `false` o tras reintento manual. Un acuse tardío no consume los intentos de una nueva sesión. La evidencia vencida impide invocar Atrás. |
| **1B. Comunicar lo observado** · NS-07/13 · tras 1A | `ServiceHealth.kt`, `ProtectionPresenter.kt` y puntos de publicación y UI en el servicio, `MainActivity.kt` y `NoScrollScreen.kt`. Separar detección, estado de la cubierta y efecto de Atrás. Asociar reloj de validez a una sesión. Volver a establecer la suscripción esperada al conectar y refrescar el permiso al volver a Ajustes. | Una desaparición temporal de IDs no da salida verificada ni reinicia los intentos. Primera lectura fallida de otra sesión no hereda frescura. Permiso habilitado, servicio sin conexión, acción rechazada y límite agotado tienen estados distinguibles. |
| **1C. Retirar cubiertas sin arrastrar otras capas** · NS-09/10 · tras 0B | `NavigationCoverState.kt`, `PlayerCoverState.kt`, `OverlayScope.kt` y `ContentCover.kt`. Retener sólo con ancla vigente y sin evidencia de reemplazo. Acotar antigüedad del escudo y guardar el handle que requiera un segundo intento de retiro. Ambos límites se prueban con reloj o handles falsos. | Una cubierta se retira ante otra celda, pérdida de identidad o geometría y cuando vence la retención. Un fallo de retiro conserva el control del handle, agota el reintento y reporta degradación si persiste. Los fallos de tarjetas dejan intactas navegación y reproductor. |

### Fase 2 · Verificación local y beta en HyperOS

**2A. Suite local** · NS-16. Añadir los casos de regresión dentro de cada lote anterior y cerrar aquí la verificación conjunta. Usar los helpers de scheduler y las entradas productivas existentes siempre que se pueda. Si el servicio impide reproducir un intercalado de prioridad alta, extraer el punto de decisión más pequeño que permita pasar dos colas y un actuador falsos. Etiquetar el motor legado como referencia. En lotes de cambio de comportamiento, comprobar el fallo antes de la corrección, repetir el caso después y ejercer la suite actual.

Comandos previstos en PowerShell cuando el entorno esté preparado y el encargo autorice su ejecución. En el primer bootstrap el wrapper necesita su distribución y dependencias disponibles. Después puede añadirse `--offline` para repetir con caché.

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:compileBetaKotlin --no-daemon
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug --no-daemon
.\gradlew.bat :app:assembleBeta :app:lintBeta --no-daemon
git diff --check
```

**2B. Comprobación manual en el equipo disponible** · NS-15/21/22. Instalar y comprobar una beta local con autorización explícita del mantenedor. Tras cambios posteriores, repetir sólo los casos físicos afectados. Mantener el modo de batería recomendado. Si el equipo ya tiene una beta firmada de forma compatible, probar una actualización conservando la configuración. Si la actualización falla por firma, registrar que se bloqueó y conservar la instalación existente.

| Comprobación | Resultado esperado |
| --- | --- |
| Habilitar desde Ajustes, volver a NoScroll, revocar y habilitar de nuevo | La UI distingue permiso y conexión. Con el servicio deshabilitado, cesa la intervención. |
| Cambiar de app, bloquear/desbloquear, volver al objetivo y rotar en el display principal | Las cubiertas salen de la ventana anterior. El motor retoma sólo si la nueva sesión está confirmada. |
| Feed o video normal, y una superficie objetivo accesible sin autenticación | Se conserva la interacción legítima. En una superficie confirmada se respeta la elección del usuario y la configuración de ocultamiento. |
| Botón **Volver**, texto ampliado y un intervalo de uso con batería recomendada, según las opciones ya disponibles | Los controles siguen siendo utilizables, la acción se revalida y cualquier pérdida de conexión o anomalía queda descrita sin atribuir causas sin evidencia. |

Usar sólo ajustes y superficies que se puedan abrir sin credenciales. Si una app exige inicio de sesión, marcar su caso como **no observado** y conservar los casos JVM sintéticos como evidencia del contrato. Anotar versión de la beta, Android/HyperOS, caso y resultado. Conservar sólo un resumen de observaciones, sin pantallas, árboles, chats ni material personal. Registrar el resultado como evidencia del modelo y la configuración usados.

### Fase 3 · Rendimiento y diagnóstico proporcionados

**3A. Ráfagas y antigüedad** · NS-12 · después de 0B y 1A. Usar el test sintético de ráfaga para comprobar si hay más de una resolución equivalente encolada y si una señal de pérdida de foco la invalida a tiempo. Si reproduce la acumulación, fusionar señales sin descartar la invalidación. Conservar los intervalos existentes. El cierre exige un test con cola acotada que preserve la cancelación por pérdida de foco. Perfilar o cambiar frecuencia sólo si la beta observada muestra una regresión concreta.

**3B. Metadatos operativos** · NS-14. Este lote es independiente y puede adelantarlo un mantenedor si quiere reducir la salida de una beta de uso habitual. Revisar `NoScrollAccessibilityService.dump()` y la salida de `ServiceLogger`. Mantener diagnóstico del propio proceso y reducir el resto a estados necesarios. Si no se usa el camino DEBUG `navigation`, retirarlo. Aceptar con revisión de los campos y casos sintéticos de visibilidad de diagnóstico, sin extraer datos del teléfono.

Las extracciones de código se limitan a las decisiones que una corrección o su prueba necesiten ejercer.

### Fase 4 · Documentación, permiso y traspaso

**4A. Explicación de Accesibilidad** · NS-01. Mostrar el aviso en `NoScrollScreen.kt` y conservar en `MainActivity.kt` la apertura de Ajustes. Nombrar la lectura local de controles, cubiertas, Atrás y revocación. Verificar cancelar y continuar. La revisión del texto puede acompañar 1B y la comprobación manual puede agruparse con 2B.

**4B. Guías ES/EN y entrega** · NS-19/20/21. Corregir cada contrato en la guía correspondiente durante su lote: funcionamiento, privacidad, uso y desarrollo. Resolver ahora la afirmación de backup mediante el alcance real del manifest y limitar el eventual cambio de UX a problemas observados en el teléfono disponible. Registrar por SHA qué se compiló, qué pruebas se ejecutaron, qué se verificó en ese HyperOS y qué queda pendiente. Con la documentación y código en el mismo diff, se puede retomar la tarea sin un entorno agéntico adicional.

**Orden recomendado para empezar.** Preparar la línea base 0A y reproducir el caso A → B → A de 0B. La continuidad del bucle tiene un intercalado preciso que puede probarse localmente. El siguiente diff debe proteger la identidad de la ventana antes de aplicar cubiertas, seguido por el rechazo de candidatos ambiguos de 0C. Incorporar las pruebas y sincronizar las guías según se complete cada lote. NS-18 queda fuera del alcance por decisión de canal.

## 12. Validaciones, preguntas abiertas y límites

### Entorno de la auditoría original

PowerShell en Windows, copia local de `main` y Microsoft OpenJDK **21.0.8**. El primer intento de compilación salió con código 1 porque `JAVA_HOME` estaba vacío y `java` no estaba en `PATH`. Se repitió con `JAVA_HOME` apuntando al JDK instalado bajo `C:/Program Files/Android/openjdk/jdk-21.0.8` y `GRADLE_USER_HOME` en un directorio temporal externo al proyecto. Tampoco se encontró Android SDK 36 en las rutas comprobadas y no había `local.properties`, `ANDROID_HOME` ni una distribución Gradle 8.13 disponible en el caché inspeccionado. La ausencia de SDK es una condición adicional por resolver. El fallo que efectivamente se observó fue anterior, durante el bootstrap del wrapper.

`--offline` controla la resolución que realiza Gradle después de iniciarse. El wrapper sigue necesitando obtener la distribución si falta en su caché. Todos los reintentos con Java terminaron con código 1 y `java.net.UnknownHostException: services.gradle.org`. El error impidió que Gradle configurara el proyecto y seleccionara las tareas solicitadas. No demuestra un error de compilación, un fallo de Lint o una prueba fallida.

### Compilación Kotlin

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:compileReleaseKotlin --offline --no-daemon
```

**Resultado:** dos intentos, primero por falta de Java en el entorno y después por fallo de resolución del host del wrapper. Cero tareas iniciadas.

### Empaquetado Android

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleBeta :app:assembleRelease --offline --no-daemon
```

**Resultado:** código 1 durante el bootstrap. Sin APK verificable en este entorno.

### Android Lint

```powershell
.\gradlew.bat :app:lintDebug :app:lintBeta :app:lintRelease --offline --no-daemon
```

**Resultado:** código 1 durante el bootstrap. Sin resultados de Lint.

### Pruebas unitarias

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:testBetaUnitTest :app:testReleaseUnitTest --offline --no-daemon
```

**Resultado:** código 1 durante el bootstrap. Cero pruebas ejecutadas. Se revisaron los casos existentes en fuente.

### Comprobaciones estáticas y cobertura de lectura

| Área | Evidencia revisada |
| --- | --- |
| Git y alcance | `git status --short --branch`, diff de índice y árbol, `git rev-parse HEAD`, `git log`, `git branch -a`, `git tag --list`, `git ls-files` y nombres de objetos de `git rev-list --objects --all`. La referencia auditada es local. La consulta de la página/API del remoto no pudo corroborar su estado. |
| Implementación | 26 archivos de producción Kotlin. Incluyen servicio, todos los lectores y estados, Compose, preferencias, logger y diagnóstico. Se contrastaron con los flujos descritos en las guías. |
| Configuración y recursos | Manifest, los cuatro XML de `res/`, configuración Gradle, wrapper y metadatos de Git. Los cinco XML se parsearon correctamente como XML. Esto deja pendientes resolución de recursos Android, `manifest merger`, Lint y APK. El SHA-256 medido del JAR es `e996d452d2645e70c01c11143ca2d3742734a28da2bf61f25c82bdc288c9e637`. |
| Tests y guías | 22 ficheros Kotlin del source set de test, más ambos AGENTS, ambos READMEs y los 14 Markdown de guías ES/EN. Se verificaron los destinos de enlaces relativos de los documentos y las referencias de archivo/línea incorporadas al informe. |
| Diagramas | Dos diagramas Mermaid en Markdown, preparados con el esquema y el validador estático de Mermaid Diagrams, perfil 11.16.1. El render del host queda sin comprobar. |

### Decisiones de producto que podrían afectar la implementación

- Ante una transición ambigua, el roadmap propone abstenerse de crear cubiertas o pedir Atrás. Un resultado positivo requiere evidencia de la sesión actual. Para **Volver**, la propuesta conserva la revalidación y el cooldown global.
- La validación física propuesta cubre sólo el HyperOS disponible, display principal y batería recomendada. La implementación puede cubrir otras rutas por guardas de versión y tests sintéticos, con su estado de validación documentado.
- La beta conserva su configuración local de firma. La prueba de actualización depende de una instalación previa compatible y de autorización específica del mantenedor.

### Límites de la evidencia

Los comandos de §12 corresponden a la auditoría original del SHA anotado. La revisión de alcance actualizó el registro y la hoja de ruta. No se ejecutaron nuevas tareas de Gradle, Lint, JUnit ni comprobaciones de dispositivo. Siguen pendientes el manifest fusionado y el APK local de una nueva build, los efectos físicos del motor en el HyperOS disponible y las superficies objetivo que no se puedan observar sin credenciales. Las condiciones fuera de ese entorno y las mediciones formales de latencia, consumo y compatibilidad quedan sin validar.
