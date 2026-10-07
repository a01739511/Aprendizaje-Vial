# ADR 0003: mantener el seam de gameplay y diferir Godot

- Estado: aceptado para este checkpoint.
- Fecha: 2026-10-06.

## Contexto

Android integra Godot/PCK. Este checkpoint iOS valida contexto, resultado,
progresión, cancelación y navegación; no contiene ni ejecuta el PCK.

## Decisión

Conservar `GameplayHosting` y `CupGameplayHosting` como contratos con host
placeholder y fake host de pruebas. No añadir framework, bridge, PCK ni juego
real en esta entrega.

## Consecuencias

- Las reglas de sesión pueden probarse sin motor, red, audio perceptible ni PCK.
- El placeholder no se presenta como un minijuego jugable.
- Una integración futura debe revisar licencia, ciclo de vida, build, tamaño y
  pruebas de artefactos como un alcance separado.

## Evidencia

[Límite Godot](../godot-boundary.md), [contratos de dominio](../domain-contracts.md),
[test de bundle](<../../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>).
