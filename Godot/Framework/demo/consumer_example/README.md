# Proyecto consumidor de ejemplo

Este proyecto representa una entrega limpia de un equipo de minijuego: contiene
el add-on compartido instalado en `addons/vial_minigame_framework`, sus escenas
propias bajo `scenes/` y sus conectores bajo `scripts/`.

Ábrelo con Godot 4.7 y ejecuta la escena principal. En el ejemplo multiplayer,
asigna puntos a Ana y Beto, cierra cada ronda y continúa desde la recapitulación.
Al terminar ambas rondas aparece el podio. Para revisar el flujo individual,
ejecuta el proyecto con el argumento `--individual`.

Validación automatizada desde la raíz del marco:

```powershell
.\Verify-ConsumerExample.ps1
```

La validación vuelve a copiar el add-on fuente al proyecto y recorre los flujos
multiplayer e individual con Godot en modo headless.
