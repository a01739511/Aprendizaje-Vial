# Vial Minigame Framework para Godot

Paquete común para integrar escenas de minijuegos en Godot 4.7. **Versión:
`1.4.0-alpha.35`.** No incluye código Android ni iOS.

## Integración

1. Copia `addons/vial_minigame_framework/` dentro de `addons/` del proyecto.
2. Añade a la escena un único nodo con un script que extienda
   `connector/minigame_connector.gd`.
3. Recibe el `RoundContext` por `round_context_received`.
4. Al terminar, envía un `MultiplayerRoundResult` o un
   `IndividualLevelResult` por el conector.

La [guía de integración](addons/vial_minigame_framework/docs/INTEGRACION_ES.md)
describe el contrato, las opciones de ronda y ejemplos. La
[guía de versión](addons/vial_minigame_framework/docs/VERSIONADO.md) explica
cómo actualizar el paquete.

## Responsabilidades

- El `ActivityHost` conserva jugadores, equipos, orden de rondas y puntaje
  acumulado. Controla la recapitulación y el podio.
- El minijuego conserva su mecánica y criterio de evaluación. En multiplayer
  calcula y entrega puntos finales de **1 a 4** por jugador o equipo.
- El Host valida cada entrega; solo una entrega completa y válida modifica el
  marcador. Los empates comparten los puntos del puesto y los siguientes
  puestos se saltan.
- En individual, el minijuego entrega solo aprobado o no aprobado. No hay copa
  ni acumulado entre niveles.
- Cada escena usa un `MinigameConnector`; no necesita acceder al Host ni a la
  shell. Las tarjetas de jugador no muestran puntaje durante la ronda; la
  recapitulación y el podio muestran el resultado oficial.

La GUI compartida se superpone al minijuego y no reduce ni desplaza su espacio.
La actividad debe ejecutarse en orientación horizontal.

## Proyectos de referencia

- `demo/consumer_example/`: controlador para revisar opciones y flujo.
- `../Memorama/`: consumidor con mecánica propia y el mismo conector.

Para mantener las copias de referencia:

```powershell
.\Sync-ConsumerExample.ps1
.\Sync-Memorama.ps1
.\Verify-ConsumerExample.ps1
```
