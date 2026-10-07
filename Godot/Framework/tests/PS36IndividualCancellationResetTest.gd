extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

var _cancel_count := 0
var _terminal_result_count := 0
var _received_result_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var start_result = host.start_activity(_config())
	if not _require(start_result.success, "Host starts individual activity"):
		return
	await process_frame
	host.activity_cancelled.connect(_on_activity_cancelled)
	host.individual_level_completed.connect(_on_individual_level_completed)
	host.individual_result_received.connect(_on_individual_result_received)

	var cancel_result = host.cancel_activity()
	if not _require(cancel_result.success, "Host cancels individual attempt"):
		return
	if not _require(host.is_activity_cancelled(), "Host marks individual attempt cancelled"):
		return
	if not _require(_cancel_count == 1, "individual cancellation emits once"):
		return
	if not _require(host.get_individual_result() == null, "cancelled attempt has no individual result"):
		return
	if not _require(host.get_accumulated_scores() == null, "individual cancellation has no multiplayer scores"):
		return
	if not _require(host.get_podium() == null, "individual cancellation has no multiplayer podium"):
		return
	if not _require(_terminal_result_count == 0 and _received_result_count == 0, "cancellation reports no result"):
		return

	if not _require(not host.cancel_activity().success, "individual attempt cannot cancel twice"):
		return
	if not _require(not host.advance_to_next_round().success, "cancelled individual attempt cannot advance"):
		return

	var passed_result := IndividualLevelResultType.new()
	passed_result.passed = true
	host.get_active_connector().submit_individual_result(passed_result)
	await process_frame
	if not _require(host.is_activity_cancelled(), "late individual result keeps cancellation terminal"):
		return
	if not _require(host.get_individual_result() == null, "late individual result is discarded"):
		return
	if not _require(not host.is_activity_complete(), "late individual result does not reactivate progress"):
		return
	if not _require(_terminal_result_count == 0 and _received_result_count == 0, "late result emits no individual result"):
		return
	if not _require(_cancel_count == 1, "late result does not repeat cancellation"):
		return
	print("PS36_INDIVIDUAL_CANCELLATION_RESET_GREEN")
	quit(0)

func _on_activity_cancelled() -> void:
	_cancel_count += 1

func _on_individual_level_completed(_result: IndividualLevelResultType) -> void:
	_terminal_result_count += 1

func _on_individual_result_received(_result: IndividualLevelResultType) -> void:
	_received_result_count += 1

func _config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps36-individual-cancel"
	var player := PlayerInput.new()
	player.player_id = "SOLO"
	player.player_name = ""
	if not config.set_individual_roster([player]):
		return config
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps36-individual-level"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	return config

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS36_INDIVIDUAL_CANCELLATION_RESET_FAIL: " + message)
		quit(1)
		return false
	return true
