# Recursos del podio

Los SVG de `android/` son las ilustraciones vectoriales de la pantalla de podio Android, conservadas en sus colores originales. La última versión Android con esa pantalla está en el commit `fe300b1` (2026-09-30).

Los PNG de `android/pattern/` son máscaras de íconos. `PodiumView` les aplica los tonos y opacidades de Android; el podio conserva el fondo oscuro de la recapitulación.

Los PNG `player_j*.png` usados por la recapitulación son sprites raster con fondo magenta; el shader `podium_chroma_key.gdshader` quita ese fondo.
