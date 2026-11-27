# NoScroll

Aplicación Android para reducir el consumo de Reels, Explorar y Shorts en las aplicaciones oficiales. Cubre accesos y contenido identificados y solicita **Atrás** al reconocer una sección bloqueada. El feed y los videos normales siguen disponibles.

Funciona sin cuentas, servidores, anuncios ni permiso de Internet. Requiere Android 8.0 o posterior y que el usuario habilite su servicio de Accesibilidad.

## Documentación

- [Instalación, configuración y uso](docs/USO.md).
- [Funcionamiento interno y energía](docs/FUNCIONAMIENTO.md).
- [Permisos, privacidad y tratamiento de diagnósticos](docs/PRIVACIDAD.md).

## Alcance

Accesibilidad permite colocar cubiertas e interceptar toques en regiones concretas. No elimina las vistas internas de Instagram o YouTube. La protección es reactiva y depende de que el sistema mantenga el servicio disponible y de que se reconozca la estructura de la aplicación. Puede existir un intervalo visible al cambiar de pantalla.

Las tarjetas se cubren únicamente cuando están identificadas. Las estructuras desconocidas y los videos normales no se bloquean de forma general. La compatibilidad con cada versión de Android, HyperOS, Instagram o YouTube debe comprobarse por separado. La frecuencia de consultas no acredita un porcentaje de consumo de batería.

## Desarrollo

Se necesita Android SDK 36 y JDK 21. La configuración local del SDK se guarda en `local.properties`, que está excluido de Git.

```bash
./gradlew assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. Las pruebas unitarias conservadas usan escenarios escritos en código; no deben cargar capturas ni muestras de un teléfono personal. Los resultados, archivos auxiliares y diagnósticos de desarrollo se mantienen fuera del repositorio, según la política de privacidad.

## Licencia

Software libre bajo [GNU GPLv3](LICENSE).
