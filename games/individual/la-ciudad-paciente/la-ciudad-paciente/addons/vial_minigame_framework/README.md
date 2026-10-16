# Vial Minigame Framework

Paquete Godot 4.7 para conectar minijuegos al Host de actividad.

**Versión:** `1.4.0-alpha.35`

1. Copia esta carpeta completa en `addons/vial_minigame_framework/`.
2. Usa un `MinigameConnector` por escena.
3. Lee `docs/INTEGRACION_ES.md` para configurar la ronda y entregar resultados.

El minijuego decide sus criterios y convierte su resultado multiplayer a
puntos de copa de 1 a 4. El Host valida, acumula y presenta recapitulación y
podio. Individual solo informa aprobado o no aprobado.

La GUI compartida se superpone al minijuego. No altera su tamaño ni su
distribución.
