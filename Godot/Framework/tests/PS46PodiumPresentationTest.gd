extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const MULTIPLAYER_SHELL_SCENE = preload("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var visual_layer := CanvasLayer.new()
	root.add_child(visual_layer)
	var shell = MULTIPLAYER_SHELL_SCENE.instantiate()
	visual_layer.add_child(shell)
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := ActivityConfigType.new()
	config.activity_id = "ps46-podium-presentation"
	config.player_inputs = _build_roster()
	config.definition = _definition()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the cup"):
		return
	host.set_shared_shell(shell)
	shell.bind_to_host(host)
	await process_frame
	host.get_active_connector().submit_multiplayer_result(_result())
	await process_frame
	var podium = host.create_podium_view()
	visual_layer.add_child(podium)
	await process_frame
	if not _require(podium.has_method("get_title_text"), "shared podium exposes its visible title"):
		return
	if not _require(podium.get_title_text() == "Podio final", "terminal view identifies the final podium"):
		return
	if not _require(podium.get_node("Backdrop").color.a >= 0.9, "podium obscures the completed game scene"):
		return
	var entries: Array[String] = podium.get_visible_entry_texts()
	if not _require(entries.size() == 2 and entries[0].contains("Beto (J2)") and entries[1].contains("Ana (J1)"), "podium keeps the Host ranking visible and ordered"):
		return
	var home = host.get_home_hold_control()
	if not _require(home.visible and home.z_index > podium.z_index, "persistent home remains available above the podium"):
		return
	podium.refresh_layout(Vector2(844.0, 390.0))
	if not _require(podium.position == Vector2.ZERO and podium.size == Vector2(844.0, 390.0), "podium root fills the narrow mobile viewport"):
		return
	var entries_layer: Control = podium.get_node("Stages/PodiumEntries")
	var stages_fit := entries_layer.get_child_count() == 2
	for child in entries_layer.get_children():
		var stage := child as Control
		var stage_end: Vector2 = stage.position + stage.size
		stages_fit = stages_fit and stage.position.x >= 0.0 and stage_end.x <= 844.0 and stage.size.y == 390.0
	if not _require(stages_fit, "podium platforms fit within the narrow mobile viewport"):
		return
	print("PS46_PODIUM_PRESENTATION_GREEN")
	quit(0)

func _definition() -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps46-game"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _build_roster() -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for data in [["P1", "Ana"], ["P2", "Beto"]]:
		var player := PlayerInput.new()
		player.player_id = data[0]
		player.player_name = data[1]
		roster.append(player)
	return roster

func _result():
	var result = load("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd").new()
	for data in [["P1", 3], ["P2", 4]]:
		var entry := ScoreEntryType.new()
		entry.recipient_id = data[0]
		entry.points = data[1]
		result.entries.append(entry)
	return result

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS46_PODIUM_PRESENTATION_FAIL: " + message)
		quit(1)
		return false
	return true
