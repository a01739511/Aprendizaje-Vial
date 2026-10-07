extends Resource
class_name MinigameDefinition

## The Host-facing identity and scene entry point for one minigame.

enum HomeEdge {
	TOP,
	RIGHT,
	BOTTOM,
	LEFT,
}

@export var game_id: String = ""
@export var scene: PackedScene
@export var uses_turns: bool = false
@export var home_edge: HomeEdge = HomeEdge.TOP

func _init() -> void:
	pass
