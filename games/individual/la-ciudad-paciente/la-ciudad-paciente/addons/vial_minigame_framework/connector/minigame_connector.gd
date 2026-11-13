extends Node
class_name MinigameConnector

const RoundContext = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const MultiplayerRoundResult = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const RoundResourcesType = preload("res://addons/vial_minigame_framework/core/runtime/round_resources.gd")
const SubmissionReceiptType = preload("res://addons/vial_minigame_framework/core/models/result_submission_receipt.gd")
const CONNECTOR_GROUP := "vial_minigame_connector"

## Public event consumed by a minigame scene when the Host starts its round.
signal round_context_received(context: RoundContext)
signal multiplayer_result_submitted(result: MultiplayerRoundResult)
signal individual_result_submitted(result: IndividualLevelResult)
signal reward_notification_requested(player_id: String, points: int)
signal next_turn_requested
signal active_player_changed(player_id: String)
signal lives_changed(remaining: int, maximum: int)
signal lives_depleted
signal timer_changed(remaining_seconds: float, duration_seconds: float)
signal timer_expired
signal development_notification_requested(message: String, duration_seconds: float)
signal shared_component_visibility_requested(component: int, visible: bool)
signal home_edge_change_requested(edge: int)
signal audio_toggle_edge_change_requested(edge: int)
signal status_hud_edge_change_requested(edge: int)
signal home_edge_changed(edge: int)
signal audio_toggle_edge_changed(edge: int)
signal status_hud_edge_changed(edge: int)
signal game_region_changed(region: Rect2)
signal corner_action_pressed(player_id: String)

var _round_context: RoundContext
var _active_player_id := ""
var _round_resources: RoundResourcesType
var _multiplayer_result_receiver: Callable
var _individual_result_receiver: Callable

func _init() -> void:
	add_to_group(CONNECTOR_GROUP, true)

## Entry point for the Host-to-minigame round boundary.
func _begin_round(context: RoundContext) -> void:
	_round_context = context.duplicate_snapshot()
	_active_player_id = context.active_player_id
	round_context_received.emit(get_round_context())
	active_player_changed.emit(_active_player_id)

## Public inspection point used by a consumer and by the contract test.
func get_round_context() -> RoundContext:
	return null if _round_context == null else _round_context.duplicate_snapshot()

## Detaches this round from resources before completion, cancellation or replacement.
func _end_round() -> void:
	_bind_round_resources(null)

func _can_request_runtime_action() -> bool:
	return _round_context != null and is_instance_valid(_round_resources) and _round_resources.is_round_active()

## Host publication of a validated player corner input.
func _publish_corner_action(player_id: String) -> void:
	if not _can_request_runtime_action() or _round_context.individual_mode or not is_shared_component_selected(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS) or player_id not in _round_context.active_player_ids:
		return
	corner_action_pressed.emit(player_id)

## Returns the Host-selected active player, or empty when turns are disabled.
func get_active_player_id() -> String:
	return _active_player_id

## Returns the stable platform player IDs present in the active round.
func get_active_player_ids() -> Array[String]:
	return [] if _round_context == null else _round_context.active_player_ids.duplicate()

## Returns the display name supplied for a player, including their seat number.
func get_player_display_name(player_id: String) -> String:
	if _round_context == null:
		return ""
	return str(_round_context.player_display_names.get(player_id, ""))

## Returns the framework seat used by this player's corner control.
func get_player_seat(player_id: String) -> int:
	if _round_context == null:
		return -1
	return int(_round_context.player_seats.get(player_id, -1))

## Returns the shared Home control's current edge.
func get_home_edge() -> int:
	return MinigameDefinitionType.HomeEdge.TOP if _round_context == null else _round_context.home_edge

## Returns the shared speaker button's current edge.
func get_audio_toggle_edge() -> int:
	return MinigameDefinitionType.HomeEdge.RIGHT if _round_context == null else _round_context.audio_toggle_edge

## Returns the current lives/timer HUD edge.
func get_status_hud_edge() -> int:
	return MinigameDefinitionType.StatusHudEdge.BOTTOM if _round_context == null else _round_context.status_hud_edge

## Returns the full safe viewport in viewport coordinates. Framework UI overlays
## the minigame and never reduces its bounds.
func get_game_region_rect() -> Rect2:
	return Rect2() if _round_context == null else _round_context.game_region_rect

## Requests moving the shared Home control during this round.
func request_home_edge(edge: int) -> bool:
	if not _can_request_runtime_action() or edge not in [
		MinigameDefinitionType.HomeEdge.TOP,
		MinigameDefinitionType.HomeEdge.RIGHT,
		MinigameDefinitionType.HomeEdge.BOTTOM,
		MinigameDefinitionType.HomeEdge.LEFT,
	]:
		return false
	home_edge_change_requested.emit(edge)
	return _round_context.home_edge == edge

## Requests moving the shared speaker button during this round.
func request_audio_toggle_edge(edge: int) -> bool:
	if not _can_request_runtime_action() or edge not in [
		MinigameDefinitionType.HomeEdge.TOP,
		MinigameDefinitionType.HomeEdge.RIGHT,
		MinigameDefinitionType.HomeEdge.BOTTOM,
		MinigameDefinitionType.HomeEdge.LEFT,
	]:
		return false
	audio_toggle_edge_change_requested.emit(edge)
	return _round_context.audio_toggle_edge == edge

## Requests moving the shared lives/timer HUD to the top or bottom edge.
func request_status_hud_edge(edge: int) -> bool:
	if not _can_request_runtime_action() or not is_shared_component_selected(MinigameDefinitionType.SharedComponent.STATUS_HUD) or edge not in [
		MinigameDefinitionType.StatusHudEdge.TOP,
		MinigameDefinitionType.StatusHudEdge.BOTTOM,
	]:
		return false
	status_hud_edge_change_requested.emit(edge)
	return _round_context.status_hud_edge == edge

## Host-only state publication after an accepted layout change.
func _publish_home_edge(edge: int) -> void:
	if not _can_request_runtime_action():
		return
	_round_context.home_edge = edge
	home_edge_changed.emit(edge)

## Host-only state publication after an accepted speaker-button layout change.
func _publish_audio_toggle_edge(edge: int) -> void:
	if not _can_request_runtime_action():
		return
	_round_context.audio_toggle_edge = edge
	audio_toggle_edge_changed.emit(edge)

## Host-only state publication after an accepted HUD layout change.
func _publish_status_hud_edge(edge: int) -> void:
	if not _can_request_runtime_action():
		return
	_round_context.status_hud_edge = edge
	status_hud_edge_changed.emit(edge)

## Host-only publication of the latest shared playfield rectangle.
func _publish_game_region(region: Rect2) -> void:
	if not _can_request_runtime_action():
		return
	_round_context.game_region_rect = region
	game_region_changed.emit(region)

## Returns every recipient the minigame must include in its complete round result.
func get_score_recipient_ids() -> Array[String]:
	return [] if _round_context == null else _round_context.score_recipient_ids.duplicate()

## Resolves a player to its scoreboard recipient, including a shared team.
func get_score_recipient_id(player_id: String) -> String:
	if _round_context == null:
		return ""
	return str(_round_context.player_score_recipients.get(player_id, ""))

func is_individual_mode() -> bool:
	return _round_context != null and _round_context.individual_mode

func is_team_mode() -> bool:
	return _round_context != null and _round_context.team_mode

## Reads the current shared life pool, or zero when lives are disabled.
func get_lives_remaining() -> int:
	return 0 if _round_resources == null else _round_resources.lives_remaining

func get_lives_maximum() -> int:
	return 0 if _round_resources == null else _round_resources.lives_maximum

## Removes shared lives. Reaching zero freezes resources and notifies the minigame.
func lose_life(amount: int = 1) -> bool:
	return _can_request_runtime_action() and _round_context.uses_lives and _round_resources.lose_life(amount)

## Restores lives, up to the initial configured amount.
func restore_life(amount: int = 1) -> bool:
	return _can_request_runtime_action() and _round_context.uses_lives and _round_resources.restore_life(amount)

func get_timer_remaining_seconds() -> float:
	return 0.0 if _round_resources == null else _round_resources.timer_remaining_seconds

func pause_timer() -> bool:
	return _can_request_runtime_action() and _round_context.uses_timer and _round_resources.pause_timer()

func resume_timer() -> bool:
	return _can_request_runtime_action() and _round_context.uses_timer and _round_resources.resume_timer()

func reset_timer(start_immediately: bool = true) -> bool:
	return _can_request_runtime_action() and _round_context.uses_timer and _round_resources.reset_timer(start_immediately)

func stop_timer() -> bool:
	return pause_timer()

## Requests a short, non-interactive shared notification.
func show_development_notification(message: String, duration_seconds: float = 3.2) -> bool:
	if not _can_request_runtime_action() or not _round_context.uses_development_notifications or message.strip_edges().is_empty() or not is_finite(duration_seconds) or duration_seconds <= 0.0:
		return false
	development_notification_requested.emit(message, duration_seconds)
	return true

## Shows or hides one selected shared component with the round's configured animation.
func set_shared_component_visible(component: int, visible: bool) -> bool:
	if not _can_request_runtime_action() or not is_shared_component_selected(component):
		return false
	shared_component_visibility_requested.emit(component, visible)
	return true

func is_shared_component_available(component: int) -> bool:
	if _round_context == null or component not in [
		MinigameDefinitionType.SharedComponent.PLAYER_CARDS,
		MinigameDefinitionType.SharedComponent.CORNER_ACTIONS,
		MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS,
		MinigameDefinitionType.SharedComponent.STATUS_HUD,
	]:
		return false
	return (_round_context.available_shared_components & component) != 0

func is_shared_component_selected(component: int) -> bool:
	return is_shared_component_available(component) and (_round_context.selected_shared_components & component) != 0

func is_shared_component_enabled(component: int) -> bool:
	return is_shared_component_selected(component)

## Reports final cup points for every recipient and returns the Host's decision.
func submit_multiplayer_result(result: MultiplayerRoundResult) -> SubmissionReceiptType:
	if not _multiplayer_result_receiver.is_valid():
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.NOT_BOUND, "The connector has no active Host.")
	var receipt: SubmissionReceiptType = _multiplayer_result_receiver.call(result)
	if receipt.accepted:
		multiplayer_result_submitted.emit(result)
	return receipt

## Host-only binding for synchronous, atomic result acceptance.
func _bind_multiplayer_result_receiver(receiver: Callable) -> void:
	_multiplayer_result_receiver = receiver

func _bind_individual_result_receiver(receiver: Callable) -> void:
	_individual_result_receiver = receiver

## Reports the completed individual level result to the Host.
func submit_individual_result(result: IndividualLevelResult) -> SubmissionReceiptType:
	if not _individual_result_receiver.is_valid():
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.NOT_BOUND, "The connector has no active Host.")
	var receipt: SubmissionReceiptType = _individual_result_receiver.call(result)
	if receipt.accepted:
		individual_result_submitted.emit(result)
	return receipt

## Requests the shared points animation for a player without submitting a result.
func notify_points_awarded(player_id: String, points: int = 1) -> bool:
	if (
		not _can_request_runtime_action()
		or _round_context.individual_mode
		or not is_shared_component_selected(MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS)
		or player_id not in _round_context.active_player_ids
		or points <= 0
	):
		return false
	if _round_context.uses_turns and player_id != _active_player_id:
		return false
	reward_notification_requested.emit(player_id, points)
	return true

## Requests the Host to advance the turn when this round supports turns.
func request_next_turn() -> bool:
	if (
		not _can_request_runtime_action()
		or _round_context.individual_mode
		or not _round_context.uses_turns
	):
		return false
	next_turn_requested.emit()
	return true

## Delivers the Host-selected next player to the minigame scene.
func _publish_active_player(player_id: String) -> void:
	if not _can_request_runtime_action():
		return
	_active_player_id = player_id
	if _round_context != null:
		_round_context.active_player_id = player_id
	active_player_changed.emit(player_id)

## Supplies the Host-owned round resources and relays their current state.
func _bind_round_resources(resources: RoundResourcesType) -> void:
	if _round_resources != null:
		if _round_resources.lives_changed.is_connected(_on_lives_changed):
			_round_resources.lives_changed.disconnect(_on_lives_changed)
		if _round_resources.lives_depleted.is_connected(_on_lives_depleted):
			_round_resources.lives_depleted.disconnect(_on_lives_depleted)
		if _round_resources.timer_changed.is_connected(_on_timer_changed):
			_round_resources.timer_changed.disconnect(_on_timer_changed)
		if _round_resources.timer_expired.is_connected(_on_timer_expired):
			_round_resources.timer_expired.disconnect(_on_timer_expired)
	_round_resources = resources
	if _round_resources == null:
		return
	_round_resources.lives_changed.connect(_on_lives_changed)
	_round_resources.lives_depleted.connect(_on_lives_depleted)
	_round_resources.timer_changed.connect(_on_timer_changed)
	_round_resources.timer_expired.connect(_on_timer_expired)
	if _round_resources.has_lives():
		lives_changed.emit(_round_resources.lives_remaining, _round_resources.lives_maximum)
	if _round_resources.has_timer():
		timer_changed.emit(_round_resources.timer_remaining_seconds, _round_resources.timer_duration_seconds)

func _on_lives_changed(remaining: int, maximum: int) -> void:
	lives_changed.emit(remaining, maximum)

func _on_lives_depleted() -> void:
	lives_depleted.emit()

func _on_timer_changed(remaining_seconds: float, duration_seconds: float) -> void:
	timer_changed.emit(remaining_seconds, duration_seconds)

func _on_timer_expired() -> void:
	timer_expired.emit()
