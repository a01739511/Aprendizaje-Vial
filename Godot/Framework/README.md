# Vial Minigame Framework para Godot

Paquete compartido para conectar escenas de minijuegos con un `ActivityHost`.
El paquete es independiente de Android y iOS: se integra como recursos Godot y
se puede probar en cualquier proyecto Godot 4.7.

**Versión fuente:** `1.0.0-alpha.1`. La [guía breve para integrarlo en un
minijuego](addons/vial_minigame_framework/docs/INTEGRACION_ES.md) viaja dentro
del add-on. Revisa también las [reglas de versionado](addons/vial_minigame_framework/docs/VERSIONADO.md).

## Instalación

1. Crea o abre el proyecto Godot que contendrá el minijuego.
2. Copia la carpeta `addons/vial_minigame_framework/` de este paquete dentro de
   la carpeta `addons/` del proyecto consumidor.
3. Comprueba que el proyecto pueda cargar, por ejemplo:

   ```gdscript
   const ActivityHost = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
   ```

El paquete se instala una sola vez por proyecto anfitrión. Cada minijuego se
entrega como una escena y su conector específico.

La superficie pública del Host usada por un consumidor es `start_activity`,
`get_active_connector`, `multiplayer_round_result_received`,
`is_round_complete` y `get_accumulated_scores`.

## Escena consumidora

La raíz de la escena puede ser `Node2D`, `Control` u otro nodo de juego. Añade
un único nodo con un script que extienda el conector compartido:

```gdscript
extends "res://addons/vial_minigame_framework/connector/minigame_connector.gd"
class_name MiMinijuegoConnector
```

El Host descubre ese conector por su grupo público. La escena de referencia
[`demo/PS42Consumer.tscn`](demo/PS42Consumer.tscn) muestra una raíz `Node2D` con
un conector hijo y no depende de Memorama.

El conector expone estas entradas y señales:

- `round_context_received(context: RoundContext)`: contexto de la ronda.
- `submit_multiplayer_result(result: MultiplayerRoundResult)`: resultado de una
  ronda multiplayer.
- `submit_individual_result(result: IndividualLevelResult)`: resultado de un
  nivel individual.
- `request_next_turn() -> bool`: solicita el siguiente turno cuando el contexto
  indica que hay turnos.
- `notify_points_awarded(player_id, points) -> bool`: solicita la animación
  compartida del jugador premiado. Solo activa el efecto visual; la puntuación
  oficial sigue entrando una vez mediante el resultado tipado de la ronda.
- `get_round_context() -> RoundContext` y `get_active_player_id() -> String`:
  lecturas del contexto entregado por el Host.

El minijuego escucha el contexto desde su propio nodo conector:

```gdscript
const RoundContext = preload(
    "res://addons/vial_minigame_framework/core/models/round_context.gd"
)

func _ready() -> void:
    $Connector.round_context_received.connect(_on_round_context_received)

func _on_round_context_received(context: RoundContext) -> void:
    # Preparar aquí el estado específico de esta ronda.
    print(context.game_id, " / ronda ", context.round_index)
```

## Definir y arrancar una actividad

El código anfitrión crea un `MinigameDefinition`, una `ActivityConfig` y un
roster tipado. `start_activity` valida todo antes de instanciar la escena y
devuelve un `ActivityStartResult` con `success`, `code` y `message`.

```gdscript
const ActivityConfig = preload(
    "res://addons/vial_minigame_framework/core/models/activity_config.gd"
)
const ActivityHost = preload(
    "res://addons/vial_minigame_framework/host/activity_host.gd"
)
const MinigameDefinition = preload(
    "res://addons/vial_minigame_framework/core/models/minigame_definition.gd"
)
const PlayerInput = preload(
    "res://addons/vial_minigame_framework/core/models/player_input.gd"
)

var definition := MinigameDefinition.new()
definition.game_id = "mi-minijuego"
definition.scene = preload("res://games/mi_minijuego.tscn")
definition.uses_turns = false
# Opcional: la casa se centra en este borde. Si se omite, queda arriba.
definition.home_edge = MinigameDefinition.HomeEdge.LEFT

var config := ActivityConfig.new()
config.activity_id = "actividad-001"
config.definition = definition
config.team_mode = false

for data in [["p1", "Ana"], ["p2", "Luis"]]:
    var player := PlayerInput.new()
    player.player_id = data[0]
    player.player_name = data[1]
    config.player_inputs.append(player)

var host := ActivityHost.new()
add_child(host)
var started = host.start_activity(config)
if not started.success:
    push_error(started.message)
```

Para una entrada multiplayer usa de 2 a 4 jugadores con `player_id` únicos y
un nombre por jugador. `set_player_roster(roster)` es la forma recomendada de
asignar el arreglo tipado. Para un nivel individual usa
`set_individual_roster([player])`; acepta exactamente un jugador y su nombre
puede estar vacío.

## Reportar el resultado

Un juego multiplayer crea un `MultiplayerRoundResult` con una entrada
`ScoreEntry` por destinatario válido y lo entrega mediante el conector:

```gdscript
const MultiplayerRoundResult = preload(
    "res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd"
)
const ScoreEntry = preload(
    "res://addons/vial_minigame_framework/core/models/score_entry.gd"
)

var result := MultiplayerRoundResult.new()
for data in [["p1", 4], ["p2", 7]]:
    var entry := ScoreEntry.new()
    entry.recipient_id = data[0]
    entry.points = data[1]
    result.entries.append(entry)
$Connector.submit_multiplayer_result(result)
```

El Host recibe el resultado mediante `multiplayer_round_result_received` y
expone el acumulado con `get_accumulated_scores()`. Al terminar la ronda,
`round_completed` permite leer `get_round_recap()`, que contiene acumulado
anterior, puntos de la ronda y acumulado nuevo. La copia devuelta por estos
getters es un snapshot y puede leerse sin mutar el estado del Host.

En modo individual, crea `IndividualLevelResult`, asigna `passed` y llama a
`submit_individual_result`. El Host expone `get_individual_result()` y emite
`individual_result_received` y `individual_level_completed`. Esta modalidad no
crea acumulado multiplayer.

## Rondas y turnos

Para una actividad de varias rondas, asigna `config.rounds` con una lista
ordenada de `MinigameDefinition`. Después de registrar el shell compartido con
`host.set_shared_shell(shell)`, el Host presenta automáticamente la pantalla de
recapitulación al terminar cada ronda intermedia. Muestra para cada jugador o
equipo el marcador anterior, los puntos de esa ronda y el total actualizado.
El botón **Continuar** cierra la recapitulación y carga la ronda siguiente. El
Host emite `round_recap_presented(view)` cuando abre esa pantalla.

Si un consumidor no instala el shell visual, debe cerrar la barrera de forma
explícita con `complete_round_recap()` y después llamar a
`advance_to_next_round()`.

Si `definition.uses_turns` es `true`, el contexto incluye
`active_player_id`. El minijuego solicita el cambio con
`request_next_turn()`; el Host decide el siguiente jugador y emite
`active_player_changed`. Si es `false`, no existe jugador activo.

## Convenciones compartidas

- Asientos multiplayer, en orden del roster: J1 abajo derecha, J2 abajo
  izquierda, J3 arriba izquierda y J4 arriba derecha.
- Con `team_mode = true`, la columna derecha usa `TEAM_RIGHT` y la izquierda
  `TEAM_LEFT`, solo con jugadores presentes.
- `get_player_display_name(player_id)` devuelve `Nombre (J#)`.
- `get_player_character_texture(player_id)` resuelve la textura individual y,
  si falta, la textura compartida de `ActivityConfig`.
- `get_home_hold_control()` devuelve el único control persistente de casa del
  Host. El control ocupa 144 × 144 unidades lógicas, requiere mantener pulsado
  dos segundos y llama a `request_home()`.
- `MinigameDefinition.home_edge` permite escoger `TOP`, `RIGHT`, `BOTTOM` o
  `LEFT`. La casa queda centrada sobre ese borde seguro; si no se configura,
  usa `TOP`.

## Ejemplo ejecutable

El proyecto de esta carpeta contiene una escena determinista de referencia en
`demo/PS42Consumer.tscn` y una prueba de integración en
`tests/PS42PublicConsumerIntegrationTest.gd`. La prueba usa únicamente las
interfaces públicas descritas arriba: arranca la escena, recibe el contexto y
reporta un resultado tipado al Host.

## Componentes visuales compartidos

Para mostrar perfiles y turnos, el proyecto anfitrión instancia
`ui/multiplayer_shell.tscn`, lo añade sobre la escena activa y lo enlaza con
`shell.bind_to_host(activity_host)`. Registra esa instancia con
`activity_host.set_shared_shell(shell)` para que la escena pueda consultar el
área de juego, actualizar los puntos visibles mediante
`shell.set_player_points(player_id, points)` y presentar las recapitulaciones.
El shell coloca los perfiles y los ilumina según el turno que comunica el Host;
el botón de casa permanece visible por encima de la recapitulación. Es una capa
de GUI transparente, sin un borde alrededor del minijuego; el área de juego
ocupa el espacio seguro disponible y deja libre el espacio del borde elegido
para la casa.
El fondo, el nombre y los puntos de cada jugador se orientan juntos en diagonal
hacia su esquina.

Para la animación del jugador que obtiene puntos, instancia
`ui/reward_character_effect.tscn` por jugador y llama
`effect.bind_to_host(activity_host, player_id)`. El Host resuelve la textura
individual o compartida y el componente escucha sus asignaciones. El personaje
entra desde la esquina asignada, girado como el perfil y con un área visual
predeterminada de 280 × 360 unidades lógicas. Añade el efecto detrás del shell
para que la etiqueta permanezca visible durante la animación.

El proyecto `demo/consumer_example` es una copia limpia con el add-on instalado;
se puede abrir directamente en Godot para revisar el flujo de varias rondas.

Para ejecutar `Verify-ConsumerExample.ps1`, instala Godot 4.7 y agrega su CLI
al `PATH`, o define `GODOT_BIN` con la ruta al ejecutable de consola.
