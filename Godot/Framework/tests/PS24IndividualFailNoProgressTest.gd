extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")

var _result_received_count := 0
var _cup_completion_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps24-individual-fail"
	var player = load("res://addons/vial_minigame_framework/core/models/player_input.gd").new()
	player.player_id = "SOLO"
	player.player_name = ""
	if not _require(config.set_individual_roster([player]), "individual roster accepts blank name"):
		return
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps24-individual-level"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts individual activity"):
		return
	await process_frame
	if not _require(host.get_accumulated_scores() == null, "failed individual level has no accumulated scores"):
		return
	if not _require(host.get_podium() == null, "failed individual level has no multiplayer podium"):
		return
	if not _require(host.connect("individual_result_received", Callable(self, "_on_individual_result_received")) == OK, "test observes individual result"):
		return
	if not _require(host.connect("activity_completed", Callable(self, "_on_activity_completed")) == OK, "test observes terminal activity signal"):
		return
	var result_script = load("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
	var result = result_script.new()
	result.passed = false
	host.get_active_connector().call("submit_individual_result", result)
	await process_frame
	var received_result = host.get_individual_result()
	if not _require(received_result != null and not received_result.passed, "Host exposes failed individual result"):
		return
	if not _require(_result_received_count == 1, "failed individual result is received once"):
		return
	if not _require(_cup_completion_count == 0, "failed individual level emits no multiplayer cup activity_completed signal"):
		return
	if not _require(host.get_accumulated_scores() == null, "failed individual level does not create scores"):
		return
	if not _require(host.get_podium() == null, "failed individual level does not create podium"):
		return
	host.get_active_connector().call("submit_individual_result", result)
	await process_frame
	if not _require(_result_received_count == 1, "failed individual result is not accepted twice"):
		return
	if not _require(_cup_completion_count == 0, "failed individual level leaves multiplayer cup completion untouched"):
		return

	print("PS24_INDIVIDUAL_FAIL_NO_PROGRESS_GREEN")
	quit(0)

func _on_individual_result_received(_result) -> void:
	_result_received_count += 1

func _on_activity_completed(_final_scores) -> void:
	_cup_completion_count += 1

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS24_INDIVIDUAL_FAIL_NO_PROGRESS_FAIL: " + message)
		quit(1)
		return false
	return true
