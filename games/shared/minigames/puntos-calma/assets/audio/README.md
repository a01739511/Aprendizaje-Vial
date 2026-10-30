# Audio de La Ciudad Paciente

Los cuatro archivos fueron entregados para este minijuego. Se eliminaron sus
extremos silenciosos conservando márgenes cortos de seguridad para que ningún
ataque ni cola audible quede cortado. La música conserva los cuadros MP3
originales; los efectos se decodificaron a WAV PCM de 16 bits para permitir un
recorte preciso sin otra compresión con pérdida.

| Recurso | Archivo de origen | Recorte | Nivel medido | Ganancia del reproductor |
|---|---|---:|---:|---:|
| Música | `la-ciudad-paciente-musica.mp3.mpeg` | 0,27–115,35 s | -11,5 LUFS | -14,5 dB |
| Frenado | `car_brake.mp3.mpeg` | 0–5,64 s | -9,8 LUFS | -8,2 dB |
| Notificación | `pop_distracion.mp3.mpeg` | 0,21–0,42 s | -18,2 LUFS | +0,2 dB |
| Deslizar distracción | `slide_distraction.mp3.mpeg` | 0,48–0,75 s | -12,5 LUFS | -5,5 dB |

El bus `CiudadPaciente` aplica la misma ganancia de mezcla de Memorama
(+13,9 dB) y el mismo techo del limitador (-1 dB). La música queda en torno a
-12,1 LUFS, igual que la música de plataforma con su ganancia nativa de 0,6.
Los efectos se ajustan a -18 LUFS antes de la ganancia común, la misma
referencia de los efectos de Memorama. Todos se envían a `Master`, así que el
control compartido de bocina afecta a la música y a los efectos por igual.

La música inicia al comenzar la ronda y se detiene al presentar el resultado.
Las seis notificaciones de la ráfaga inicial comparten un solo sonido de
aparición, evitando que sus picos simultáneos saturen la mezcla.
