extends Resource
class_name ActivityScoreboard

const ScoreTotal = preload("res://addons/vial_minigame_framework/core/models/score_total.gd")
const ActivityScoreboardType = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")

## Session accumulation, kept separate from MultiplayerRoundResult.

@export var totals: Array[ScoreTotal] = []

func get_total(recipient_id: String) -> ScoreTotal:
	for total in totals:
		if total.recipient_id == recipient_id:
			return total
	return null

func get_recipient_ids() -> Array[String]:
	var ids: Array[String] = []
	for total in totals:
		ids.append(total.recipient_id)
	return ids

## Returns a deep typed snapshot; mutating it cannot change this scoreboard.
func duplicate_snapshot() -> ActivityScoreboardType:
	var snapshot := ActivityScoreboardType.new()
	for total in totals:
		var copied_total := ScoreTotal.new()
		copied_total.recipient_id = total.recipient_id
		copied_total.points = total.points
		snapshot.totals.append(copied_total)
	return snapshot
