# Integrar un minijuego

Guía breve para equipos que trabajan en un proyecto Godot 4.7.

## 1. Instala el marco

Copia `addons/vial_minigame_framework/` completa a la carpeta `addons/` de tu
proyecto. Mantén esa ruta: los scripts públicos la usan para cargar el marco.

## 2. Crea la escena y el conector

La escena del minijuego puede tener cualquier nodo raíz, pero debe contener un
solo nodo conector. Su script extiende el conector común:

```gdscript
extends "res://addons/vial_minigame_framework/connector/minigame_connector.gd"
class_name MiMinijuegoConnector
```

Escucha el contexto antes de iniciar la partida:

```gdscript
func _ready() -> void:
    round_context_received.connect(_on_round_context)

func _on_round_context(context) -> void:
    print("Ronda ", context.round_index + 1, " de ", context.total_rounds)
    if context.uses_turns:
        print("Turno de ", context.active_player_id)
```

## 3. Configura e inicia la actividad

El proyecto anfitrión crea `ActivityHost`, `ActivityConfig` y una definición
para cada escena. El modo multijugador acepta de 2 a 4 jugadores con IDs únicos y
nombres. El orden de la lista define los asientos: abajo derecha, abajo
izquierda, arriba izquierda y arriba derecha. En modo equipo, J1/J4 forman el
equipo derecho y J2/J3 el izquierdo; solo cuentan los jugadores presentes.

```gdscript
const ActivityHost = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ActivityConfig = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const MinigameDefinition = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

func _ready() -> void:
    var definition := MinigameDefinition.new()
    definition.game_id = "mi-minijuego"
    definition.scene = preload("res://scenes/MiMinijuego.tscn")
    definition.uses_turns = true
    definition.home_edge = MinigameDefinition.HomeEdge.TOP # Opcional.

    var config := ActivityConfig.new()
    config.activity_id = "partida-001"
    config.definition = definition
    config.team_mode = false
    var players: Array[PlayerInput] = []
    for data in [["P1", "Ana"], ["P2", "Luis"]]:
        var player := PlayerInput.new()
        player.player_id = data[0]
        player.player_name = data[1]
        players.append(player)
    config.set_player_roster(players)

    var host := ActivityHost.new()
    add_child(host)
    var started := host.start_activity(config)
    if not started.success:
        push_error(started.message)
```

Para una actividad individual, usa `config.set_individual_roster([player])` y
una definición de una sola ronda. Los niveles individuales no usan equipos ni
turnos. Para una copa, asigna una lista ordenada a `config.rounds`.

## 4. Reporta el resultado

Al terminar una ronda multiplayer, envía un resultado completo una sola vez.
El marco inicia los puntos en cero y acumula las rondas; el minijuego reporta
solo los puntos obtenidos en su ronda.

```gdscript
const MultiplayerRoundResult = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntry = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const ActivityConfig = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")

func _finish_round() -> void:
    var result := MultiplayerRoundResult.new()
    var points_by_player := {"P1": 3, "P2": 0}
    for player_id in ["P1", "P2"]:
        var entry := ScoreEntry.new()
        entry.recipient_id = player_id
        entry.points = points_by_player[player_id]
        result.entries.append(entry)
    submit_multiplayer_result(result)
```

Incluye una entrada por destinatario válido. Con `team_mode = true`, usa
`ActivityConfig.TEAM_RECIPIENT_RIGHT_ID` y `ActivityConfig.TEAM_RECIPIENT_LEFT_ID`;
si está desactivado, usa los IDs de jugador. Para activar el efecto visual al
dar puntos, llama `notify_points_awarded(player_id, points)`; esto no sustituye
el reporte del resultado. En individual, reporta aprobación o reprobación así:

```gdscript
const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

func _finish_level(passed: bool) -> void:
    var result := IndividualLevelResult.new()
    result.passed = passed
    submit_individual_result(result)
```

## 5. Turnos y GUI compartida

Si `definition.uses_turns` es `true`, solicita avanzar después de la acción del
jugador con `request_next_turn()`. El marco decide quién sigue y actualiza
`active_player_changed`. Si no hay turnos, no llames ese método.

Para mostrar perfiles, turnos y recapitulación, instancia
`ui/multiplayer_shell.tscn` en una capa GUI sobre el juego, llama
`shell.bind_to_host(host)` y `host.set_shared_shell(shell)`. El botón de casa lo
crea el Host; su ubicación se configura con `definition.home_edge` (`TOP`,
`RIGHT`, `BOTTOM` o `LEFT`). La recapitulación aparece entre rondas de una
copa. Al terminar todas las rondas, escucha `activity_completed` y crea la
vista con `host.create_podium_view()`. Para individual, escucha
`individual_level_completed` y crea la vista con
`host.create_individual_result_view()`.

## Ejemplo completo

Abre `demo/consumer_example` para ver una integración funcional multiplayer e
individual. El [README del add-on](../README.md) resume el paquete y su versión.
