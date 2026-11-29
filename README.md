# NoScroll

[Español](README.md) | [English](README.en.md)

Aplicación Android para reducir el consumo de Reels, Explorar y Shorts en las aplicaciones oficiales. Cubre accesos y contenido identificados y solicita **Atrás** al reconocer una sección bloqueada. El feed y los videos normales siguen disponibles.

Funciona sin cuentas, servidores, anuncios ni permiso de Internet. Requiere Android 8.0 o posterior y que el usuario habilite su servicio de Accesibilidad.

## Documentación para personas

- [Instalación, configuración y uso](docs/USO.md).
- [Funcionamiento interno y energía](docs/FUNCIONAMIENTO.md).
- [Desactivación de Accesibilidad y pérdida de conexión](docs/ACCESIBILIDAD.md).
- [Permisos, privacidad y tratamiento de diagnósticos](docs/PRIVACIDAD.md).
- [Guía de desarrollo y mapa del código](docs/DESARROLLO.md).
- [Etapas y alcance de la reescritura](docs/REESCRITURA.md).

Para entender el proyecto, empezá por uso y funcionamiento; para modificarlo, seguí
con desarrollo. Los comentarios del código explican las decisiones que no se ven
en los nombres: hilos, cancelación, propiedad de nodos y límites de las cubiertas.

## Contexto para asistentes de programación

[AGENTS.md](AGENTS.md) contiene las instrucciones de trabajo y
[CONTEXTO_LLM.md](docs/CONTEXTO_LLM.md) resume arquitectura, herramientas y límites.
Ambos apuntan al código actual: no dependen de conversaciones privadas ni de
registros de un dispositivo.

Un encargo inicial puede ser: «Leé AGENTS.md y docs/CONTEXTO_LLM.md, ubicá los archivos
relacionados con este cambio y conservá los contratos de privacidad y sesión».

## Alcance

Accesibilidad permite colocar cubiertas e interceptar toques en regiones concretas. No elimina las vistas internas de Instagram o YouTube. La protección es reactiva y depende de que el sistema mantenga el servicio disponible y de que se reconozca la estructura de la aplicación. Puede existir un intervalo visible al cambiar de pantalla.

Las tarjetas se cubren únicamente cuando están identificadas. Las estructuras desconocidas y los videos normales no se bloquean de forma general. La compatibilidad con cada versión de Android, HyperOS, Instagram o YouTube debe comprobarse por separado. La frecuencia de consultas no acredita un porcentaje de consumo de batería.

## Desarrollo

Se necesita Android SDK 36 y JDK 21. La configuración local del SDK se guarda en `local.properties`, que está excluido de Git.

```bash
./gradlew assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. Las pruebas unitarias conservadas usan escenarios escritos en código; no deben cargar capturas ni muestras de un teléfono personal. Los resultados, archivos auxiliares y diagnósticos de desarrollo se mantienen fuera del repositorio, según la política de privacidad.

### Beta para compartir

```bash
./gradlew assembleBeta
```

Genera `app/build/outputs/apk/beta/app-beta.apk`, versión `1.3.1-beta.3`, con modo
de depuración desactivado y la firma de desarrollo local. Conserva el identificador
de aplicación y las preferencias al actualizar una instalación con firma compatible.
Las actualizaciones para los testers deben conservar esa misma firma; la clave
permanece fuera del repositorio y no se incluye al compartir el código fuente.
Esta variante aún no configura una clave definitiva de publicación. El alcance del
diagnóstico operativo está descrito en [privacidad](docs/PRIVACIDAD.md).
Incluye el panel **Última salida de NoScroll**, para consultar el motivo de salida
del propio proceso. Este diagnóstico no corrige por sí solo la desactivación de Accesibilidad.

## Licencia

Software libre bajo [GNU GPLv3](LICENSE).
