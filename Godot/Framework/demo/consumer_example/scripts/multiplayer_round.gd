extends Control
class_name ConsumerExampleMultiplayerRound

const DemoRoundEvaluatorType = preload("res://scripts/demo_round_evaluator.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")

var _connector

func _ready() -> void:
	_connector = get_node("Connector")

## Keeps a tiny deterministic entry point for the consumer verification run.
func submit_points(player_one_points: int, player_two_points: int):
	if _connector == null:
		return null
	var context = _connector.get_round_context()
	if context == null:
		return null
	var internal_scores: Dictionary = {}
	for player_id in ["P1", "P2"]:
		var recipient_id: String = _connector.get_score_recipient_id(player_id)
		if not recipient_id.is_empty():
			var player_score: int = player_one_points if player_id == "P1" else player_two_points
			internal_scores[recipient_id] = maxi(player_score, int(internal_scores.get(recipient_id, player_score)))
	var result: MultiplayerRoundResultType = DemoRoundEvaluatorType.result_from_internal_scores(
		context.score_recipient_ids,
		internal_scores
	)
	if result == null:
		return null
	return _connector.submit_multiplayer_result(result)
