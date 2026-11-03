# Audio de Cruza La Calle

## Música de fondo

- Archivo empaquetado: `background_music.mp3`.
- Fuente: archivo proporcionado por el usuario, `WhatsApp Audio 2026-11-03 at 09.20.55.mpeg`; se conserva el contenido y se cambia la extensión para que Godot detecte MPEG Layer III.
- SHA-256 de la fuente y del archivo empaquetado: `f6971c90212dd98cf2765926dc171cf29bfc9ee799f4cb1378b4f3b6debf610e`.
- Formato medido: MP3, 44.1 kHz, estéreo, 224 kbit/s, 86.122948 s.
- Medición EBU R128 (`ffmpeg ebur128=peak=true`): −13.5 LUFS integrados; pico verdadero −1.2 dBFS.
- Mezcla: reproductor a −12.5 dB, bus de juego a +13.9 dB, limitador con umbral y techo a −1.0 dB y envío a `Master`. La ganancia neta de +1.4 dB coloca el integrado cerca del objetivo común de −12.1 LUFS antes de limitación. El mute y volumen del marco siguen controlando `Master`.
- El stream se repite durante la ronda. Se detiene al llegar a la escuela, quedarse sin vidas o salir del minijuego. No se afirma una escucha subjetiva de la mezcla.

## Efectos

Los siete efectos WAV existentes permanecen en `Master` con sus niveles actuales; así el nuevo bus de música no eleva su volumen. El control de silencio del marco continúa afectando a música y efectos.
