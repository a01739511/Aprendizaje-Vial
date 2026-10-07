extends Resource
class_name MultiplayerRoundResult

const ScoreEntry = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

## Complete local result reported by one multiplayer minigame round.

@export var entries: Array[ScoreEntry] = []

