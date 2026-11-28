extends Resource
class_name MinigameDefinition

## The Host-facing identity and scene entry point for one minigame.

enum HomeEdge {
	TOP,
	RIGHT,
	BOTTOM,
	LEFT,
}

enum StatusHudEdge {
	TOP,
	BOTTOM,
}

enum DevelopmentNotificationEdge {
	TOP,
	BOTTOM,
}

## Shared visual components provided by the framework in every round. A
## minigame selects which ones it uses for this round; the Home control remains
## persistent because it is the framework's cancel action.
enum SharedComponent {
	PLAYER_CARDS = 1,
	CORNER_ACTIONS = 2,
	REWARD_CHARACTERS = 4,
	STATUS_HUD = 8,
}

const ALL_SHARED_COMPONENTS := 15

@export var game_id: String = ""
@export var display_name: String = ""
@export var scene: PackedScene
## Optional deferred scene path; only the active round is held in memory.
@export var scene_path: String = ""
@export var uses_turns: bool = false
@export var home_edge: HomeEdge = HomeEdge.TOP
@export var audio_toggle_edge: HomeEdge = HomeEdge.RIGHT
@export var status_hud_edge: StatusHudEdge = StatusHudEdge.BOTTOM
@export_group("Componentes compartidos")
@export_flags("Tarjetas de jugador:1", "Botones de esquina:2", "Festejo de puntos:4", "HUD de vidas y tiempo:8") var selected_shared_components: int = 0
@export_flags("Tarjetas de jugador:1", "Botones de esquina:2", "Festejo de puntos:4", "HUD de vidas y tiempo:8") var initially_hidden_shared_components: int = 0
@export_range(0.0, 1.0, 0.01) var shared_component_transition_duration_seconds: float = 0.3
## Compatibility alias for definitions created with framework alpha versions.
@export_storage var enabled_shared_components: int:
	get:
		return selected_shared_components
	set(value):
		selected_shared_components = value
@export var uses_development_notifications: bool = true
@export var development_notification_edge: DevelopmentNotificationEdge = DevelopmentNotificationEdge.TOP
@export_group("Recursos de ronda")
@export var uses_lives: bool = false
@export_range(1, 99, 1) var starting_lives: int = 3
@export var uses_timer: bool = false
@export_range(1.0, 3600.0, 1.0) var timer_duration_seconds: float = 60.0
@export_multiline var development_principle: String = ""

func _init() -> void:
	pass

func is_shared_component_available(component: int) -> bool:
	if component not in [
		SharedComponent.PLAYER_CARDS,
		SharedComponent.CORNER_ACTIONS,
		SharedComponent.REWARD_CHARACTERS,
		SharedComponent.STATUS_HUD,
	]:
		return false
	return (ALL_SHARED_COMPONENTS & component) != 0

func is_shared_component_selected(component: int) -> bool:
	return is_shared_component_available(component) and (selected_shared_components & component) != 0

func is_shared_component_enabled(component: int) -> bool:
	return is_shared_component_selected(component)

func is_shared_component_initially_visible(component: int) -> bool:
	return is_shared_component_selected(component) and (initially_hidden_shared_components & component) == 0
