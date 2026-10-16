extends RefCounted

const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

## Demo-only policy: 1st through 4th place award 4, 3, 2, and 1 points.
## Competition ties share points and skip the occupied places.
static func result_from_internal_scores(
		recipient_ids: Array[String],
		internal_scores: Dictionary
) -> MultiplayerRoundResultType:
	if recipient_ids.size() < 2 or recipient_ids.size() > 4:
		return null

	var seen: Dictionary = {}
	var ranked: Array[Dictionary] = []
	for recipient_id in recipient_ids:
		if recipient_id.is_empty() or seen.has(recipient_id) or not internal_scores.has(recipient_id):
			return null
		seen[recipient_id] = true
		ranked.append({
			"recipient_id": recipient_id,
			"score": int(internal_scores[recipient_id]),
		})

	ranked.sort_custom(func(left: Dictionary, right: Dictionary) -> bool:
		return int(left.score) > int(right.score)
	)

	var result := MultiplayerRoundResultType.new()
	var previous_score: int = 0
	var previous_place: int = 0
	for index in ranked.size():
		var score: int = int(ranked[index].score)
		var place := previous_place if index > 0 and score == previous_score else index + 1
		var entry := ScoreEntryType.new()
		entry.recipient_id = str(ranked[index].recipient_id)
		entry.points = 5 - place
		result.entries.append(entry)
		previous_score = score
		previous_place = place

	return result
