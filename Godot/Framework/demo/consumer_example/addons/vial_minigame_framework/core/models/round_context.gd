extends Resource
class_name RoundContext

## Read-only-by-convention context delivered by the ActivityHost to a round.
## The first vertical slice only carries identity and round position.

@export var activity_id: String = ""
@export var game_id: String = ""
@export var round_index: int = 0
@export var total_rounds: int = 0
@export var uses_turns: bool = false
@export var active_player_id: String = ""

func _init() -> void:
	pass
