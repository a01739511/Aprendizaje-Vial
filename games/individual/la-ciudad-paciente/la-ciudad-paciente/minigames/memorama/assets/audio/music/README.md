# Música de fondo de Memorama

El archivo `background_music.mp3` se reproduce en bucle mediante `AudioStreamMP3`. Se conserva el MP3 original para evitar una segunda compresión con pérdida. No se detectaron segmentos vacíos en sus extremos. El reproductor aplica -2,5 dB y el bus Memorama añade +13,9 dB comunes a la mezcla. El nivel resultante de la música se alinea con la música de plataforma de Android; el limitador del bus limita los picos a -1 dB y conserva la proporción entre música y efectos.
