extends Resource
class_name PodiumResult

const PodiumEntry = preload("res://addons/vial_minigame_framework/core/models/podium_entry.gd")
const PodiumResultType = preload("res://addons/vial_minigame_framework/core/models/podium_result.gd")

## Ordered multiplayer podium for a completed cup.

@export var entries: Array[PodiumEntry] = []

func duplicate_snapshot() -> PodiumResultType:
	var snapshot := PodiumResultType.new()
	for entry in entries:
		snapshot.entries.append(entry.duplicate_snapshot())
	return snapshot
