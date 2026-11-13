# Carrera de Reacciones

Minijuego multijugador de 2 a 4 participantes, integrado en el marco Godot de Aprendizaje Vial. La escena usa `MinigameConnector` para recibir jugadores, tomar los botones compartidos de esquina y enviar el resultado oficial. El Host conserva la recapitulación y el podio.

## Mecánica

Cada jugador conduce en un carril durante cinco subrondas. Al aparecer un obstáculo, frena con su botón de esquina. Una pulsación antes de tiempo impone una pausa de 0.5 segundos; un choque hace perder el punto de esa subronda, pero el jugador sigue compitiendo. Cada frenado correcto suma un punto con la animación compartida del marco. El tiempo de reacción y la espera entre obstáculos disminuyen en cada subronda.

Las teclas Q, P, Z y M se conservan para ejecutar la escena en un proyecto de escritorio. En la plataforma, cada pulsación procede del componente compartido `corner_actions`; el marco aporta las tarjetas de jugador y la animación de puntos.

## Audio

Los seis WAV originales se separaron de la carpeta `prototype` de la rama del desarrollador; el reproductor de música vuelve a iniciar el bucle y los cinco efectos se disparan por evento. La mezcla crea un bus propio de juego con +13.9 dB y limitador a −1 dB, enviado a `Master` para obedecer al control global de silencio.

| Recurso | Nivel medido | Ganancia del reproductor |
| --- | ---: | ---: |
| Música (ebur128) | −24.9 LUFS | −1.1 dB |
| Aviso de obstáculo (RMS) | −12.3 dBFS | −5.7 dB |
| Colisión suave (RMS) | −19.6 dBFS | +1.6 dB |
| Frenado (RMS) | −20.0 dBFS | +2.0 dB |
| Freno anticipado (RMS) | −11.9 dBFS | −6.1 dB |
| Victoria (ebur128) | −18.5 LUFS | +0.5 dB |

La referencia de la música es −12.1 LUFS después de la ganancia de bus, igual que los demás minijuegos. En efectos muy cortos, FFmpeg no abre la ventana de medición EBU R128; se anotó su nivel RMS. Los efectos se ajustan a aproximadamente −18 dBFS antes del bus.

## Archivos

- `scenes/Main.tscn`: escena de la carrera, con el conector del marco.
- `scripts/reaction_race.gd`: fases, entrada y resultado.
- `scripts/race_standings.gd`: clasificación y desempates.
- `scripts/road_hazard_catalog.gd`: obstáculos visuales.
- `scripts/audio_controller.gd`: mezcla, música y efectos.
- `assets/generated/`: pista, vehículos y seis obstáculos.
- `assets/audio/`: música y efectos de sonido.
