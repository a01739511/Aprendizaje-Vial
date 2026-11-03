# Cruza la Calle

Paquete Godot individual para el lugar ESCUELA (`G2`, `cruza-calle`) del mapa
individual. El jugador camina por una cuadrícula (vista superior, horizontal),
cruza calles con autos, taxis y camiones (camión > taxi > carro en velocidad) y
carreteras rápidas con cebra y semáforo peatonal, hasta llegar a la escuela.

## Contrato con el marco

- Escena: `scenes/Main.tscn`, con un único `MinigameConnector` (`Connector`).
- Vidas compartidas del marco (`uses_lives`, 3). Al ser alcanzado por un
  vehículo el personaje parpadea, pierde una vida y regresa a la última zona
  segura. Sin vidas, el nivel termina como no aprobado.
- Sin temporizador. Al llegar a la puerta de la escuela se entrega
  `IndividualLevelResult.passed = true`; el marco muestra "Nivel aprobado" y
  el botón para regresar al mapa del modo individual.
- El nivel (1 a 5) cuadruplica la distancia: genera 16, 24, 28, 36 y 40 cruces
  en total; 0, 0, 4, 8 y 12 son carreteras rápidas con semáforo. La densidad
  del tráfico, la proporción de camiones y taxis y los
  obstáculos de pasto y banqueta aumentan con la dificultad
  (`scripts/config.gd`, constante `LEVELS`). La semilla de la actividad hace
  reproducible el recorrido.
- El minijuego es dueño de sus efectos de sonido (`scripts/sfx.gd`) y los
  libera al salir; el silencio global lo controla el marco.
- La música de fondo comienza al recibir el contexto de una ronda y se detiene
  al terminarla o salir. El bus `CruzaCalle` conserva el mute y volumen global
  del marco y aplica la calibración de música compartida (`assets/sounds/AUDIO.md`).

## Controles

Tocar avanza; deslizar mueve a la izquierda, derecha o atrás. En PC: flechas o
WASD.

## Origen

Proyecto independiente "Cruza la Calle" (Godot 4.7.2 + plugin Kotlin),
adaptado al contrato del marco `vial_minigame_framework`. Texturas SVG con
estilo 2D Soft-Volume Vector Cartoon (`svg/scale = 2`). Fuente Fredoka (OFL,
`assets/fonts/OFL.txt`).
