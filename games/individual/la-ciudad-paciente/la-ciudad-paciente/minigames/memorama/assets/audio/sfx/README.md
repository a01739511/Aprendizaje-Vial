# Efectos de sonido de Memorama

- `card_flip.wav`: voltear tarjeta. Se conserva el efecto de [Playing Card Sounds](https://opengameart.org/content/playing-card-sounds), archivo `contact1.wav` de BMacZero (CC0; crédito opcional). El reproductor aplica +10,4 dB antes de la ganancia general de la mezcla, sin alterar el archivo fuente.
- `match_correct.wav`: combinación correcta. Procesado desde el archivo `correct.mp3` proporcionado desde Pixabay; se recortaron 0,24 s de silencio de inicio y final, manteniendo un margen corto para conservar el ataque y la cola. PCM de 24 bits, normalizado a -18 LUFS, pico -1,5 dBFS.
- `match_incorrect.wav`: combinación incorrecta. Procesado desde `wrong.mp3` proporcionado desde Pixabay; se retiraron 1,61 s de silencio final y se conservó toda la señal hasta el margen de silencio. PCM de 24 bits, normalizado a -18 LUFS, pico -1,1 dBFS.

El nivel de música de fondo queda 8 dB por debajo del nivel integrado de los efectos, para mantenerla audible sin taparlos. Godot aplica una ganancia común de +13,9 dB al bus Memorama, calculada para igualar el nivel integrado de la música de plataforma de Android; el limitador del bus limita los picos a -1 dB.
