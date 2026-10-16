extends Resource
class_name PodiumEntry

const PodiumEntryType = preload("res://addons/vial_minigame_framework/core/models/podium_entry.gd")

## One ranked player or team in the completed multiplayer podium.

@export var rank: int = 0
@export var recipient_id: String = ""
@export var display_name: String = ""
@export var points: int = 0
@export var member_ids: Array[String] = []
@export var member_names: Array[String] = []
@export var is_team: bool = false

func duplicate_snapshot() -> PodiumEntryType:
	var snapshot := PodiumEntryType.new()
	snapshot.rank = rank
	snapshot.recipient_id = recipient_id
	snapshot.display_name = display_name
	snapshot.points = points
	snapshot.member_ids = member_ids.duplicate()
	snapshot.member_names = member_names.duplicate()
	snapshot.is_team = is_team
	return snapshot
