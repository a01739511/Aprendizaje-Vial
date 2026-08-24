# Aprendizaje Vial

Producto educativo de Fundación ADO para promover una movilidad más segura y responsable.

El proyecto Android se desarrolla de forma nativa con Android Studio, Kotlin y Jetpack Compose. La versión iOS se añadirá posteriormente como una aplicación nativa independiente en Xcode, Swift y SwiftUI.

## Estado actual

- Aplicación Android en desarrollo.
- Interfaz inicial, navegación principal, pantalla de ruta individual, configuración multijugador, tienda e intro animada.
- El motor gráfico y la lógica completa de juego todavía están por implementar.

## Desarrollo Android

Abrir la raíz del repositorio en Android Studio y ejecutar:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

No se deben versionar `local.properties`, `.idea`, `build` ni otros archivos generados o específicos de la máquina.

## Organización prevista

La aplicación Android permanece en la raíz mientras solo exista esta plataforma. Cuando comience la versión iOS, se añadirá como carpeta hermana (`ios/`). Las reglas del juego, contratos de datos, assets fuente y especificaciones de animación deberán mantenerse separados de las implementaciones visuales específicas de cada plataforma.

## Uso

Repositorio privado. Código y assets destinados al desarrollo del producto de Fundación ADO.
