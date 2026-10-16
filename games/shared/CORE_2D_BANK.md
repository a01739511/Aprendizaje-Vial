# Banco común 2D/2.5D para minijuegos

Este banco contiene únicamente helpers de presentación reutilizables. Su resolución lógica de referencia es `2560x1600`; el contenido se escala conservando la relación de aspecto y se expande horizontalmente cuando el viewport es más ancho. `MiniGameLayout2D.frame_for()` devuelve un `MiniGameLayoutFrame` con el `scale`, el rectángulo visible y el `safe_rect` calculado.

`safe_insets` usa `Rect2(position=(left, top), size=(right, bottom))` en píxeles del viewport. El banco aplica además un margen horizontal mínimo de 96 píxeles lógicos, escalado al viewport. Los puntos pueden convertirse con `logical_to_viewport()` y `viewport_to_logical()`.

## Uso opcional

Un juego puede usar solo el helper puro:

```gdscript
const Layout2D = preload("res://layout/MiniGameLayout2D.gd")

var frame = Layout2D.new().frame_for(get_viewport_rect().size)
```

Si necesita reaccionar al cambio de tamaño, puede añadir `MiniGameSurface2D` como un `Node2D`. El componente no crea hijos obligatorios, no contiene HUD y emite `layout_changed(frame)` después de cada actualización. Un juego puede omitirlo y conservar únicamente el cálculo puro.

## Límites

- El banco usa GDScript, `Node2D`, `CanvasItem` y `RefCounted`.
- No incluye navegación Android, protocolo de host, HUD global, audio, reglas de copa ni estado de juego.
- No se permiten `Node3D`, `Camera3D`, físicas 3D, modelos, iluminación 3D, partículas masivas, shaders costosos ni assets pesados.
- La expansión horizontal no cambia la resolución lógica ni obliga a colocar contenido fuera de `safe_rect`.
- Los juegos deben registrar o empaquetar estos scripts con su propio proyecto; no deben copiar un host, una navegación Android ni una segunda instancia del motor.

El tracer de PS-03 no se modifica ni se vuelve a empaquetar en PS-04: no necesita este contrato para funcionar y su PCK separado continúa siendo responsabilidad del host Godot único. El banco tampoco toca ni mezcla `android/app/src/main/assets/individual-map`.

## Verificación

Desde la raíz del repositorio, con el ejecutable oficial Godot `4.7.2.stable.official.ed1daf0bf`:

```powershell
$godot = 'C:\Users\Giorgio\AppData\Local\Programs\Godot\4.7.2\Godot_v4.7.2-stable_win64_console.exe'
$project = (Resolve-Path 'games/shared/core').Path
& $godot --headless --path $project --script res://tests/PS04ContractTest.gd --quit-after 1 --verbose
```

La salida válida contiene `PS04_CONTRACT_GREEN` y termina con código `0`. La prueba cubre expansión horizontal, safe-area, escalado estrecho y la opcionalidad del wrapper `Node2D`.
