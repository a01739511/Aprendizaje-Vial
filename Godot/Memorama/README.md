# Memorama

Minijuego de memoria vial hecho en Godot 4.7.2. Memorama es un proyecto
consumidor del paquete compartido; no contiene una copia de la sesión,
asientos, equipos, turnos, marcador ni cierre de actividad.

## Arquitectura

- `scenes/MemoramaHost.tscn` crea el `ActivityHost` del paquete y prepara la
  configuración de la partida.
- `minigames/memorama/` es el paquete importable: manifest, escena, scripts y
  assets. La escena conserva el tablero, las definiciones, las cartas y la
  animación de volteo.
- `minigames/memorama/scripts/MemoramaConnector.gd` es el único conector de
  Memorama. Recibe el
  `RoundContext`, solicita turnos y entrega el `MultiplayerRoundResult`.
- `addons/vial_minigame_framework/` es la copia instalada de la alfa
  `1.4.0-alpha.35`. Su guía para desarrolladores está en
  `addons/vial_minigame_framework/docs/INTEGRACION_ES.md`. Se actualiza desde
  `Godot/Framework` mediante `Framework/Sync-Memorama.ps1`.
- `scenes/MemoramaHost.tscn` conserva el ejecutor local para trabajar el juego
  por separado con el Host compartido de Godot.

El Host inicia Memorama con 2 a 4 jugadores, nombres, modo equipo y la textura
policial compartida. Los equipos, asientos, etiquetas, turnos, marcador
acumulado y resultado final los resuelve el paquete.

## Partida

- Tablero de 20 cartas con diez definiciones y sus íconos.
- Cartas con animación de volteo.
- Una pareja correcta registra un punto para el destinatario de la ronda.
- Un fallo solicita el siguiente turno mediante el conector.
- Al encontrar todas las parejas, Memorama convierte los aciertos locales a
  puntos finales de 1 a 4 y entrega un resultado tipado por jugador o equipo.
- El Host valida y acumula el resultado; la recapitulación y el podio muestran
  los puntos oficiales. Las tarjetas no muestran puntaje durante la partida.
- El orden de la baraja usa la semilla y el índice de ronda recibidos por el
  `RoundContext`.

## Ejecución local

La escena principal es `scenes/MemoramaHost.tscn` y arranca con dos jugadores.
Se puede probar desde consola:

```powershell
godot --headless --path . --quit-after 2 -- --players=4 --team-mode
```

La integración determinista se ejecuta con:

```powershell
godot --headless --path . --script res://tools/PS43FrameworkIntegrationTest.gd
```

El importador de paquetes Android/Godot está en
`games/shared/core/import_godot_minigame.ps1`. La fuente importable de este
juego y su portada viven en `minigames/memorama/`; las copias históricas de
arte en `assets/art/` se conservan para las herramientas locales anteriores.
