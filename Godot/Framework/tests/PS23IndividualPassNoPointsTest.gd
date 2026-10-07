extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

var _completion_count := 0
var _passed_from_signal := false

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	if not _require(host_probe.has_method("get_individual_result"), "Host exposes individual result getter"):
		host_probe.free()
		return
	if not _require(host_probe.has_signal("individual_result_received"), "Host exposes individual result signal"):
		host_probe.free()
		return
	host_probe.free()

	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps23-individual-pass"
	var player := PlayerInput.new()
	player.player_id = "SOLO"
	player.player_name = ""
	if not _require(config.set_individual_roster([player]), "individual roster accepts blank name"):
		return
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps23-individual-level"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts individual activity"):
		return
	await process_frame
	if not _require(host.get_accumulated_scores() == null, "individual activity has no accumulated scores"):
		return
	if not _require(host.get_podium() == null, "individual activity has no multiplayer podium"):
		return
	if not _require(host.get_individual_result() == null, "individual result starts empty"):
		return
	var connector = host.get_active_connector()
	if not _require(connector.has_method("submit_individual_result"), "connector exposes individual result method"):
		return
	if not _require(host.connect("individual_result_received", Callable(self, "_on_individual_result_received")) == OK, "test observes individual result"):
		return
	var result_script = load("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
	var result = result_script.new()
	result.passed = true
	connector.call("submit_individual_result", result)
	await process_frame
	var accepted_result = host.get_individual_result()
	if not _require(accepted_result != null and accepted_result.passed, "Host exposes passed individual result"):
		return
	if not _require(_completion_count == 1 and _passed_from_signal, "individual completion emits passed result once"):
		return
	if not _require(host.get_accumulated_scores() == null, "individual pass does not create accumulated scores"):
		return
	if not _require(host.get_podium() == null, "individual pass does not create multiplayer podium"):
		return
	print("PS23_INDIVIDUAL_PASS_NO_POINTS_GREEN")
	quit(0)

func _on_individual_result_received(result) -> void:
	_completion_count += 1
	_passed_from_signal = result.passed

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS23_INDIVIDUAL_PASS_NO_POINTS_FAIL: " + message)
		quit(1)
		return false
	return true
