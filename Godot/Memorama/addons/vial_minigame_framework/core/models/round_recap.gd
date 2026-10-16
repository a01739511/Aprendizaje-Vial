extends Resource
class_name RoundRecap

const ActivityScoreboard = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")
const RoundRecapType = preload("res://addons/vial_minigame_framework/core/models/round_recap.gd")

## Immutable-at-the-boundary snapshots used to render a completed round recap.

@export var accumulated_before: ActivityScoreboard
@export var round_scores: ActivityScoreboard
@export var accumulated_after: ActivityScoreboard

## Returns a deep typed copy so consumers cannot mutate Host-owned state.
func duplicate_snapshot() -> RoundRecapType:
	var snapshot := RoundRecapType.new()
	snapshot.accumulated_before = _duplicate_scoreboard(accumulated_before)
	snapshot.round_scores = _duplicate_scoreboard(round_scores)
	snapshot.accumulated_after = _duplicate_scoreboard(accumulated_after)
	return snapshot

func _duplicate_scoreboard(scoreboard: ActivityScoreboard) -> ActivityScoreboard:
	if scoreboard == null:
		return null
	return scoreboard.duplicate_snapshot()
