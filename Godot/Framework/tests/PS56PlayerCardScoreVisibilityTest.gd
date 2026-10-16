extends SceneTree

const PLAYER_CARD_SCENE: PackedScene = preload("res://addons/vial_minigame_framework/ui/player_card.tscn")
const MULTIPLAYER_SHELL_SCENE: PackedScene = preload("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")

func _initialize() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var card := PLAYER_CARD_SCENE.instantiate()
	var shell := MULTIPLAYER_SHELL_SCENE.instantiate()
	if not _require(card.get_node_or_null("ProfileContent/Points") == null, "player cards do not render a points label during a round"):
		return
	if not _require(not card.has_method("set_points") and not card.has_method("get_points"), "PlayerCard exposes no score mutation or read API"):
		return
	if not _require(not shell.has_method("set_player_points"), "MultiplayerShell exposes no dead per-player score publishing API"):
		return
	card.free()
	shell.free()
	print("PS56_PLAYER_CARD_SCORE_VISIBILITY_GREEN")
	quit(0)

func _require(condition: bool, message: String) -> bool:
	if condition:
		return true
	push_error("PS56_PLAYER_CARD_SCORE_VISIBILITY_FAIL: " + message)
	quit(1)
	return false
