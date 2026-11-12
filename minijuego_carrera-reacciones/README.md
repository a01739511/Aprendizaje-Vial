# Seguridad vial

Minijuego para Godot 4.7, de 2 a 4 jugadores. Cada participante frena ante
obstáculos simultáneos; el tiempo disponible disminuye en cada ronda válida.
Si todos chocan, la ronda se repite. Gana el último participante en carrera.

## Ejecutar este proyecto

Abre `project.godot` y ejecuta el proyecto. La escena principal es
`res://scenes/reaction_race.tscn` y comienza directamente con 4 jugadores.
Puedes cambiar `player_count` en el Inspector antes de ejecutar la escena.

| Jugador | Acción de entrada | Tecla física |
| --- | --- | --- |
| 1 | `brake_1` | Q |
| 2 | `brake_2` | P |
| 3 | `brake_3` | Z |
| 4 | `brake_4` | M |

También se puede jugar con los botones táctiles. El proyecto habilita
`pointing/emulate_touch_from_mouse` para probarlos con el ratón.

## Archivos del minijuego

- `scenes/reaction_race.tscn`: escena completa.
- `scripts/reaction_race.gd`: lógica de la partida y API de integración.
- `scripts/race_standings.gd`: clasificación y tiempos de reacción.
- `scripts/road_hazard_catalog.gd`: catálogo y ajuste visual de obstáculos.
- `assets/generated/`: las nueve imágenes utilizadas por el juego.
- `assets/audio/prototype/`: cinco efectos y una música conservados para su
  futura integración. Actualmente el minijuego no reproduce estos audios.

Los archivos `.uid` y `.import` acompañan a sus scripts y recursos. La carpeta
`.godot/` es caché local regenerable y está excluida de Git.
`export_presets.cfg` conserva la configuración de exportación a Android.

## Integrar en otro proyecto

1. Copia `scenes/reaction_race.tscn`, los tres scripts y `assets/generated/`,
   con sus archivos `.uid` y `.import`. Copia también `assets/audio/prototype/`
   para disponer de los sonidos.
2. Conserva esas rutas dentro de `res://`. Si cambias la ubicación, actualiza
   las referencias de la escena y los `preload()` de los scripts.
3. Agrega las cuatro acciones de entrada de la tabla en el proyecto destino.
   Las teclas se pueden reasignar; conserva los nombres de las acciones.
4. El diseño usa un área de 1280 × 900. Configura ese tamaño de viewport y
   el modo de escalado `canvas_items`, o aloja el minijuego en un viewport
   propio con esas dimensiones.
5. Comprueba que el proyecto destino no declare otras clases globales llamadas
   `ReactionRace`, `RaceStandings` o `RoadHazardCatalog`.

No es necesario reemplazar el `project.godot`, el icono ni la configuración de
exportación del proyecto destino. Revisa también la emulación táctil si quieres
usar los botones con el ratón.

Ejemplo de un nodo anfitrión que inicia una partida y conserva el resultado:

```gdscript
extends Node

const RACE_SCENE = preload("res://scenes/reaction_race.tscn")

var race: ReactionRace
var last_winner: int = 0
var last_standings: Array[Dictionary] = []

func start_minigame(count: int) -> void:
	if is_instance_valid(race):
		return
	last_winner = 0
	last_standings.clear()
	race = RACE_SCENE.instantiate() as ReactionRace
	race.auto_start = false
	race.standings_ready.connect(_on_standings_ready)
	race.match_finished.connect(_on_match_finished)
	add_child(race)
	race.start_match(count)

func _on_standings_ready(standings: Array[Dictionary]) -> void:
	last_standings = standings.duplicate(true)

func _on_match_finished(winner_player: int) -> void:
	last_winner = winner_player
	race.queue_free()
	race = null
	# El anfitrión decide qué pantalla mostrar después.
```

Establece `auto_start = false` antes de añadir la escena al árbol y llama a
`start_match(count)` después. El número de jugadores se limita al rango 2–4.
`restart_match()` reinicia la partida con el número de jugadores actual.

Al terminar, primero se emite `standings_ready(standings)` y después
`match_finished(winner_player)`. El ganador se identifica del 1 al 4.
También puedes consultar `get_standings()`, que devuelve una copia independiente
de los resultados y está vacía mientras la partida no haya finalizado.

Cada resultado contiene:

| Campo | Significado |
| --- | --- |
| `player_id` | Identificador del participante, desde 1. |
| `place` | Puesto final; los empates comparten puesto (por ejemplo, 1, 2, 2, 4). |
| `eliminated_round` | Ronda de eliminación; 0 para el ganador. |
| `reaction_total_ms` | Suma de reacciones exitosas en rondas válidas, en milisegundos. |

La clasificación prioriza la supervivencia; entre jugadores eliminados en la
misma ronda, gana quien acumula menor tiempo de reacción. Las rondas en las que
todos chocan no suman tiempos ni eliminaciones.
