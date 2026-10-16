# Integrar un minijuego

Guía breve para Godot 4.7 · Marco `1.4.0-alpha.35`.

## 1. Instala el paquete

Copia `addons/vial_minigame_framework/` al proyecto anfitrión y configura la
orientación horizontal. Cada escena incluye un único nodo con el conector:

```gdscript
extends "res://addons/vial_minigame_framework/connector/minigame_connector.gd"
class_name MiMinijuegoConnector

func _ready() -> void:
	round_context_received.connect(_on_round_context_received)

func _on_round_context_received(context) -> void:
	# Preparar la mecánica para esta ronda.
	pass
```

El Host crea la actividad, conserva sus datos y cambia las escenas. El
minijuego no accede directamente a `ActivityHost` ni a la shell.

## 2. Declara lo que usa la ronda

Antes de iniciar, configura su `MinigameDefinition`:

- Turnos: `uses_turns`.
- Componentes: `selected_shared_components` y,
  opcionalmente, `initially_hidden_shared_components`.
- Recursos: `uses_lives`, `starting_lives`, `uses_timer` y
  `timer_duration_seconds`.
- Aviso: `development_principle`,
  `development_notification_edge` y
  `uses_development_notifications`.
- Posición: `home_edge` y `status_hud_edge`.

La casa para cancelar siempre está disponible. La GUI se superpone al
minijuego y no reduce ni desplaza su área. Las tarjetas no muestran puntaje
durante la ronda.

## 3. Usa el conector durante la ronda

`round_context_received` entrega modalidad, jugadores, destinatarios de puntaje,
turno activo y opciones. Consulta nombres e IDs desde el conector; para el
marcador usa `get_score_recipient_ids()` y
`get_score_recipient_id(player_id)`.

Solicita turnos con `request_next_turn()`, mueve la casa con
`request_home_edge(edge)` y el HUD con `request_status_hud_edge(edge)`.
`set_shared_component_visible(component, visible)` anima los componentes
seleccionados. El conector también controla vidas y timer y permite enviar
avisos. Si las vidas o el tiempo llegan a cero, termina la ronda y entrega su
resultado.

## 4. Entrega el resultado multiplayer

El minijuego conserva su evaluación y asigna puntos finales por puesto:

| Puesto | Puntos |
| --- | ---: |
| 1.º | 4 |
| 2.º | 3 |
| 3.º | 2 |
| 4.º | 1 |

Los empates comparten los puntos y se saltan puestos ocupados: dos primeros
reciben 4 cada uno y el siguiente recibe 2. Con equipos, cada equipo es un
destinatario. El Host no convierte la puntuación interna del juego: valida
una entrega completa, con cada destinatario una vez y de 1 a 4 puntos. Si la
rechaza, el marcador no cambia.

```gdscript
const MultiplayerRoundResult = preload(
	"res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd"
)
const ScoreEntry = preload(
	"res://addons/vial_minigame_framework/core/models/score_entry.gd"
)

func submit_round(points_by_recipient: Dictionary):
	var result := MultiplayerRoundResult.new()
	for recipient_id in get_score_recipient_ids():
		var entry := ScoreEntry.new()
		entry.recipient_id = recipient_id
		entry.points = int(points_by_recipient[recipient_id])
		result.entries.append(entry)
	return submit_multiplayer_result(result)
```

Revisa `receipt.accepted` y `receipt.message`. El Host acumula rondas y presenta
la recapitulación; al final muestra el podio.

## 5. Entrega el resultado individual

Individual es un nivel aislado: una persona, sin equipos, esquinas, turnos,
marcador acumulado ni podio.

```gdscript
const IndividualLevelResult = preload(
	"res://addons/vial_minigame_framework/core/models/individual_level_result.gd"
)

func submit_level(passed: bool):
	var result := IndividualLevelResult.new()
	result.passed = passed
	return submit_individual_result(result)
```

## Referencias

- `connector/minigame_connector.gd`: interfaz de la escena.
- `core/models/minigame_definition.gd`: opciones por ronda.
- `tests/PS42PublicConsumerIntegrationTest.gd`: consumidor de referencia.
- `docs/VERSIONADO.md`: reglas de versión.
