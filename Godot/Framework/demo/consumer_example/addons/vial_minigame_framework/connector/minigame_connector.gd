extends Node
class_name MinigameConnector

const RoundContext = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const MultiplayerRoundResult = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const CONNECTOR_GROUP := "vial_minigame_connector"

## Public event consumed by a minigame scene when the Host starts its round.
signal round_context_received(context: RoundContext)
signal multiplayer_result_submitted(result: MultiplayerRoundResult)
signal individual_result_submitted(result: IndividualLevelResult)
signal reward_notification_requested(player_id: String, points: int)
signal next_turn_requested
signal active_player_changed(player_id: String)

var _round_context: RoundContext
var _active_player_id := ""

func _init() -> void:
	add_to_group(CONNECTOR_GROUP, true)

## Entry point for the Host-to-minigame round boundary.
func begin_round(context: RoundContext) -> void:
	_round_context = context
	_active_player_id = context.active_player_id
	round_context_received.emit(context)
	active_player_changed.emit(_active_player_id)

## Public inspection point used by a consumer and by the contract test.
func get_round_context() -> RoundContext:
	return _round_context

## Returns the Host-selected active player, or empty when turns are disabled.
func get_active_player_id() -> String:
	return _active_player_id

## Reports the completed local multiplayer result to the Host.
func submit_multiplayer_result(result: MultiplayerRoundResult) -> void:
	multiplayer_result_submitted.emit(result)

## Reports the completed individual level result to the Host.
func submit_individual_result(result: IndividualLevelResult) -> void:
	individual_result_submitted.emit(result)

## Requests the shared points animation for a player without submitting a result.
func notify_points_awarded(player_id: String, points: int = 1) -> bool:
	if _round_context == null or player_id.is_empty() or points <= 0:
		return false
	reward_notification_requested.emit(player_id, points)
	return true

## Requests the Host to advance the turn when this round supports turns.
func request_next_turn() -> bool:
	if _round_context == null or not _round_context.uses_turns:
		return false
	next_turn_requested.emit()
	return true

## Delivers the Host-selected next player to the minigame scene.
func publish_active_player(player_id: String) -> void:
	_active_player_id = player_id
	if _round_context != null:
		_round_context.active_player_id = player_id
	active_player_changed.emit(player_id)
