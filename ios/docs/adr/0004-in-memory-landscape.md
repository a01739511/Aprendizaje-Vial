# ADR 0004: estado in-memory y orientación landscape

- Estado: aceptado para el checkpoint.
- Fecha: 2026-10-06.

## Contexto

El alcance actual no incluye cuentas, sincronización ni persistencia. Las
pruebas de target verifican iOS 15 como mínimo y orientaciones landscape para
iPhone/iPad. Una composición viva retiene sesión al reconstruir consumidores;
una composición nueva inicia con defaults.

## Decisión

Mantener el progreso, configuración, copa y audio en memoria durante la
composición del proceso, configurar únicamente landscape y no guardar estado de
producto en disco. El force-quit puede omitir callbacks de cleanup del sistema;
ningún dato de producto depende de esos callbacks para guardarse.

## Consecuencias

- La recreación de vista mantiene al dueño vivo y su sesión; nueva composición
  empieza vacía.
- Background/interrupciones pausan o reanudan audio mediante la política de
  ciclo de vida, sin persistir progreso.
- La inspección física de iPhone/iPad sigue siendo parte de aceptación manual.

## Evidencia

[Desviaciones conocidas](../known-deviations.md), [layouts](../responsive-layouts.md),
[pruebas de lifecycle](../traceability.md#lifecycle-audio-state).
