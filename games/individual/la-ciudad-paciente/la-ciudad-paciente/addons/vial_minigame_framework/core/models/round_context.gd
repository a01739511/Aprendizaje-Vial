extends Resource
class_name RoundContext

const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")

## Snapshot of the Host-provided identity and declared round capabilities.

@export var activity_id: String = ""
@export var game_id: String = ""
@export var game_display_name: String = ""
@export var round_index: int = 0
@export var total_rounds: int = 0
@export var uses_turns: bool = false
@export var home_edge: int = MinigameDefinitionType.HomeEdge.TOP
@export var audio_toggle_edge: int = MinigameDefinitionType.HomeEdge.RIGHT
@export var status_hud_edge: int = MinigameDefinitionType.StatusHudEdge.BOTTOM
## Full safe viewport; shared framework controls may overlay it.
@export var game_region_rect: Rect2 = Rect2()
@export var available_shared_components: int = 15
@export var selected_shared_components: int = 0
@export var initially_hidden_shared_components: int = 0
@export var shared_component_transition_duration_seconds: float = 0.3
## Compatibility alias for consumers built against framework alpha versions.
@export_storage var enabled_shared_components: int:
	get:
		return selected_shared_components
	set(value):
		selected_shared_components = value
@export var uses_development_notifications: bool = true
@export var development_notification_edge: int = MinigameDefinitionType.DevelopmentNotificationEdge.TOP
@export var uses_lives: bool = false
@export var starting_lives: int = 0
@export var uses_timer: bool = false
@export var timer_duration_seconds: float = 0.0
@export var development_principle: String = ""
@export var active_player_id: String = ""
@export var level: int = 1
@export var difficulty: String = "default"
@export var activity_seed: int = 0
@export var place_id: String = ""
@export var individual_mode: bool = false
@export var team_mode: bool = false
@export var active_player_ids: Array[String] = []
@export var player_display_names: Dictionary = {}
@export var player_seats: Dictionary = {}
@export var score_recipient_ids: Array[String] = []
@export var player_score_recipients: Dictionary = {}

func _init() -> void:
	pass

func duplicate_snapshot() -> RoundContext:
	return duplicate(true) as RoundContext
