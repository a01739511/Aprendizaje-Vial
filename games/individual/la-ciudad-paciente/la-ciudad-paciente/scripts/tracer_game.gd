extends Node2D
class_name TracerGame

const GameProtocol = preload("res://scripts/game_protocol.gd")
const MinigameConnectorType = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")
const RoundContextType = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const LOGICAL_SIZE := Vector2(2560.0, 1600.0)
const SAFE_HORIZONTAL_MARGIN := 96.0

signal protocol_message(message: Dictionary)

var _connector: MinigameConnectorType
var _round_context: RoundContextType
var _start_message: Dictionary = {}
var _terminal_emitted := false
var _safe_rect := Rect2(Vector2.ZERO, LOGICAL_SIZE)

func _ready() -> void:
	get_viewport().size_changed.connect(_on_viewport_size_changed)
	_connector = get_node_or_null("Connector") as MinigameConnectorType
	if _connector != null and not _connector.round_context_received.is_connected(_on_round_context_received):
		_connector.round_context_received.connect(_on_round_context_received)
	_update_safe_rect()
	queue_redraw()

## Compatibility entry point for the standalone tracer contract.
## In the app, ActivityHost supplies the typed RoundContext through Connector.
func start_game(start_message: Dictionary) -> void:
	_start_message = start_message.duplicate(true)
	_round_context = null
	_terminal_emitted = false
	_update_safe_rect()
	queue_redraw()

func cancel_game() -> void:
	if _connector == null:
		_finish_legacy(GameProtocol.CANCELLED, {})

func _on_round_context_received(context: RoundContextType) -> void:
	_round_context = context
	_start_message = {
		"session_id": context.activity_id,
		"game_id": context.game_id,
		"flow": "INDIVIDUAL" if context.individual_mode else "MULTIPLAYER",
		"level": context.level,
		"difficulty": context.difficulty,
	}
	_terminal_emitted = false
	_update_safe_rect()
	queue_redraw()

func _on_viewport_size_changed() -> void:
	_update_safe_rect()
	queue_redraw()

func _unhandled_input(event: InputEvent) -> void:
	if _start_message.is_empty() or _terminal_emitted:
		return
	if event is InputEventScreenTouch and event.pressed:
		_finish_round()
	elif event is InputEventMouseButton and event.pressed:
		_finish_round()
	elif event is InputEventKey and event.pressed and event.keycode == KEY_SPACE:
		_finish_round()

func _finish_round() -> void:
	if _connector != null and _round_context != null:
		if _connector.is_individual_mode():
			var individual_result := IndividualLevelResultType.new()
			individual_result.passed = true
			_terminal_emitted = true
			_connector.submit_individual_result(individual_result)
			return
		var multiplayer_result := MultiplayerRoundResultType.new()
		var recipients := _connector.get_score_recipient_ids()
		var players := _connector.get_active_player_ids()
		var awarded_recipient := ""
		if not players.is_empty():
			awarded_recipient = _connector.get_score_recipient_id(players[0])
		for recipient_id in recipients:
			var entry := ScoreEntryType.new()
			entry.recipient_id = recipient_id
			entry.points = 1 if recipient_id == awarded_recipient else 0
			multiplayer_result.entries.append(entry)
		_terminal_emitted = true
		_connector.submit_multiplayer_result(multiplayer_result)
		return
	_finish_legacy(GameProtocol.COMPLETED, _default_points())

func _default_points() -> Dictionary:
	var active_players = _start_message.get("active_players", [])
	if active_players is Array and not active_players.is_empty():
		var first_player = active_players[0]
		if first_player is Dictionary:
			var team_id := str(first_player.get("team_id", ""))
			if not team_id.is_empty():
				return {team_id: 1}
			var player_id := str(first_player.get("player_id", "P1"))
			if not player_id.is_empty():
				return {player_id: 1}
	return {"P1": 1}

func _draw() -> void:
	var viewport_size: Vector2 = get_viewport_rect().size
	draw_rect(Rect2(Vector2.ZERO, viewport_size), Color("182235"))
	draw_rect(_safe_rect, Color("243B53"), false, 4.0)
	draw_circle(_safe_rect.get_center(), 120.0, Color("4FB5A5"))
	draw_string(
		ThemeDB.fallback_font,
		_safe_rect.get_center() + Vector2(-270.0, 230.0),
		"TRAZADOR · toca o presiona espacio",
		HORIZONTAL_ALIGNMENT_LEFT,
		-1.0,
		42,
		Color("F5F7FA")
	)
	draw_string(
		ThemeDB.fallback_font,
		Vector2(_safe_rect.position.x, _safe_rect.position.y + 70.0),
		"2560 × 1600 · expansión horizontal · zona segura",
		HORIZONTAL_ALIGNMENT_LEFT,
		-1.0,
		30,
		Color("B9C6D3")
	)

func _finish_legacy(message_type: String, points: Dictionary) -> void:
	if _terminal_emitted:
		return
	_terminal_emitted = true
	protocol_message.emit({
		"protocol_version": GameProtocol.VERSION,
		"type": message_type,
		"session_id": str(_start_message.get("session_id", "")),
		"game_id": str(_start_message.get("game_id", "")),
		"points": points,
	})

func _update_safe_rect() -> void:
	var viewport_size: Vector2 = get_viewport_rect().size
	var horizontal_margin: float = min(SAFE_HORIZONTAL_MARGIN, viewport_size.x * 0.12)
	_safe_rect = Rect2(
		Vector2(horizontal_margin, 0.0),
		Vector2(max(0.0, viewport_size.x - horizontal_margin * 2.0), viewport_size.y)
	)
