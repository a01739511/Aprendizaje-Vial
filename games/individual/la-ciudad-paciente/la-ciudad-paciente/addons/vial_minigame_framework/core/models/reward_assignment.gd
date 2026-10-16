extends Resource
class_name RewardAssignment

const RewardAssignmentType = preload("res://addons/vial_minigame_framework/core/models/reward_assignment.gd")

## Points assigned to one visible player reward target.

@export var player_id: String = ""
@export var points: int = 0
@export var character_texture: Texture2D

func duplicate_snapshot() -> RewardAssignmentType:
	var snapshot := RewardAssignmentType.new()
	snapshot.player_id = player_id
	snapshot.points = points
	snapshot.character_texture = character_texture
	return snapshot
