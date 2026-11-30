# Aprendizaje Vial para iOS

Cliente nativo Swift/SwiftUI para iPhone y iPad. El target requiere iOS 15.0 y admite únicamente orientación horizontal. La carpeta `ios/` mantiene su navegación, estado y presentación nativos; Android permanece como referencia de contratos, assets y contenido Godot.

## Alcance

La app incluye intro ADO, HOME, INFO, mapa individual v5 con progreso general, setup multijugador con nombres, selector responsive y el contenido Godot actual de `main`. Las vistas locales de tienda e inicio de sesión no se muestran desde HOME y no conectan con servicios. La configuración, los nombres y el progreso siguen en memoria; no hay backend ni sincronización.

El puente Swift–Godot conserva el contrato versión 1. El PCK de Android se prepara durante el build en una copia derivada e incorpora un autoload GDScript para el protocolo iOS; los archivos Android no se modifican. La [guía de Godot](docs/godot-boundary.md) describe el empaquetado y las diferencias de arquitectura de simulador/dispositivo.

## Documentación

- [Vista general](docs/overview.md)
- [Arquitectura](docs/architecture.md)
- [Mapa de pantallas y estado](docs/screen-state-map.md)
- [Contratos de dominio](docs/domain-contracts.md)
- [Layouts responsive](docs/responsive-layouts.md)
- [Pipeline de assets](docs/asset-pipeline.md)
- [Audio y movimiento](docs/audio-motion.md)
- [Integración Godot](docs/godot-boundary.md)
- [Build y pruebas](docs/build-test.md)
- [Aceptación manual](docs/manual-acceptance.md)
- [Desviaciones conocidas](docs/known-deviations.md)
- [Trazabilidad Android–iOS](docs/traceability.md)
- [Matriz de aceptación](docs/acceptance-matrix.md)
- [Inventario histórico de Android `main` (`cf1a1de`)](docs/android-main-inventory-cf1a1de.md)
- [Referencia DocC](<Aprendizaje Vial/Aprendizaje Vial/AprendizajeVial.docc/AprendizajeVial.md>)

## Desarrollo

Abre `Aprendizaje Vial/Aprendizaje Vial.xcodeproj` con Xcode y usa el scheme `Aprendizaje Vial`. Godot 4.7.2 y sus export templates son requisitos para compilar. Los comandos para simulador iPad, dispositivo y pruebas están en [Build y pruebas](docs/build-test.md).
