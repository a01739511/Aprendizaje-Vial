extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")

var _callback_host: ActivityHostType
var _completion_count := 0
var _terminal_state_seen := false
var _terminal_result: IndividualLevelResultType

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var probe := ActivityHostType.new()
	if not _require(probe.has_signal("individual_level_completed"), "Host exposes terminal individual completion signal"):
		probe.free()
		return
	probe.free()
	if not await _run_case(true):
		return
	if not await _run_case(false):
		return
	print("PS25_INDIVIDUAL_COMPLETION_EXTERNAL_RESULT_GREEN")
	quit(0)

func _run_case(passed: bool) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	_callback_host = host
	_completion_count = 0
	_terminal_state_seen = false
	_terminal_result = null
	var config = ActivityConfigType.new()
	config.activity_id = "ps25-individual-%s" % ("pass" if passed else "fail")
	var player = load("res://addons/vial_minigame_framework/core/models/player_input.gd").new()
	player.player_id = "SOLO"
	player.player_name = ""
	if not _require(config.set_individual_roster([player]), "individual roster accepts blank name"):
		return false
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps25-individual-level"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts individual case"):
		return false
	await process_frame
	if not _require(host.connect("individual_level_completed", Callable(self, "_on_individual_level_completed")) == OK, "test observes terminal individual result"):
		return false
	var result_script = load("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
	var result = result_script.new()
	result.passed = passed
	host.get_active_connector().call("submit_individual_result", result)
	await process_frame
	var accepted_result = host.get_individual_result()
	if not _require(accepted_result != null and accepted_result.passed == passed, "Host exposes terminal result value"):
		return false
	if not _require(_completion_count == 1, "terminal individual result emits once"):
		return false
	if not _require(_terminal_result != null, "terminal callback receives a result payload"):
		return false
	if not _require(_terminal_result is IndividualLevelResultType, "terminal callback receives typed IndividualLevelResult"):
		return false
	if not _require(_terminal_result.passed == passed, "terminal callback receives the correct passed value"):
		return false
	if not _require(_terminal_state_seen, "terminal callback observes completed activity"):
		return false
	if not _require(host.is_activity_complete(), "individual execution is terminal after result"):
		return false
	if not _require(host.get_accumulated_scores() == null, "individual terminal result has no scoreboard"):
		return false
	if not _require(host.get_podium() == null, "individual terminal result has no podium"):
		return false

	host.get_active_connector().call("submit_individual_result", result)
	await process_frame
	if not _require(_completion_count == 1, "duplicate individual result emits no second terminal event"):
		return false
	return true

func _on_individual_level_completed(result: IndividualLevelResultType) -> void:
	_completion_count += 1
	_terminal_result = result
	_terminal_state_seen = _callback_host.is_activity_complete()

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS25_INDIVIDUAL_COMPLETION_EXTERNAL_RESULT_FAIL: " + message)
		quit(1)
		return false
	return true
