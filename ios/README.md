# iOS

Aplicación nativa de Aprendizaje Vial para iPhone y iPad, construida con Xcode, Swift y SwiftUI.

## Estado actual

La primera vertical funcional ya incluye:

- Intro animada de Fundación ADO.
- Home responsive para iPhone/iPad, con formato vertical y horizontal.
- Fondo de movilidad animado, accesos de Individual, Multijugador, Tienda, Guardar, Info y música.
- Configuración multijugador, selección de minijuegos y podio.
- Primera versión nativa del mapa del modo Individual.
- Target mínimo iOS 15.0 y familia de dispositivos `1,2` (iPhone y iPad).

Los minijuegos reales, persistencia, autenticación y el resto de la lógica de producto se incorporarán por etapas siguiendo la implementación Android.

## Desarrollo

Abrir `Aprendizaje Vial.xcodeproj` en Xcode. La raíz del proyecto está dentro de esta carpeta; no añadir archivos Gradle, módulos Android ni código Kotlin aquí.

Los cambios de esta plataforma deben usar ramas `ios/<tema>` y commits `ios: ...`.
