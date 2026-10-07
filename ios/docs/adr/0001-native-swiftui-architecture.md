# ADR 0001: arquitectura nativa SwiftUI

- Estado: aceptado para el checkpoint.
- Fecha: 2026-10-06.

## Contexto

El checkpoint de iOS debe reproducir recorridos observables del cliente Android,
mantener estado de ejecución y poder probar políticas sin iniciar dependencias
externas. El proyecto declara Swift 5, deployment iOS 15 y usa SwiftUI con
bridges UIKit puntuales.

## Decisión

Las pantallas y layouts se construyen nativamente en SwiftUI. `AppComposition`
es dueño del estado y navegación; reglas de setup, selección, progresión y copa
se mantienen en tipos de dominio y los límites externos se inyectan.

## Consecuencias

- XCTest puede verificar reglas sin cargar pantallas y XCUITest recorre la UI.
- La orientación y layouts responden al target iOS y al espacio disponible.
- No se introduce un runtime multiplataforma para el checkpoint.
- Un futuro cambio de arquitectura requiere revisar las pruebas de navegación,
  lifecycle, hosts y la [matriz de trazabilidad](../traceability.md).

## Evidencia

[Arquitectura](../architecture.md), [rutas](../screen-state-map.md),
[test de destinos](<../../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>).
