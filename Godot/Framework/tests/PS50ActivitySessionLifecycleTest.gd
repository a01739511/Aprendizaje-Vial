extends SceneTree

const ConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const DefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const EntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const IndividualResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var session_script = load("res://addons/vial_minigame_framework/core/runtime/activity_session.gd")
	if not _require(session_script != null, "activity session supports a lifecycle without scene/UI nodes"):
		return
	var session = session_script.new()
	if not _require(session.start_activity(_config()).success, "session starts a two-round cup"):
		return
	if not _require(session.get_accumulated_scores().get_total("P1").points == 0 and not session.is_round_complete(), "session starts at zero with an open round"):
		return
	if not _require(not session.advance_to_next_round().success, "unfinished round cannot advance"):
		return
	if not _require(session.submit_multiplayer_result(_result(4, 3)).accepted, "session accepts final points for the first round"):
		return
	var recap = session.get_round_recap()
	if not _require(recap.accumulated_before.get_total("P1").points == 0 and recap.round_scores.get_total("P1").points == 4 and recap.accumulated_after.get_total("P1").points == 4, "first recap records previous, round, and current points"):
		return
	if not _require(session.is_round_complete() and not session.is_activity_complete() and not session.advance_to_next_round().success, "completion waits for the recap before advancing"):
		return
	if not _require(session.complete_round_recap().success and session.advance_to_next_round().success, "completed recap opens the next round"):
		return
	if not _require(session.get_current_round_scores().get_total("P1").points == 0 and session.get_accumulated_scores().get_total("P1").points == 4 and session.get_round_recap() == null, "next round resets local state and preserves cup points"):
		return
	if not _require(session.submit_multiplayer_result(_result(3, 4)).accepted and session.is_activity_complete(), "last round completes the cup"):
		return
	var podium = session.get_podium()
	if not _require(podium.entries.size() == 2 and podium.entries[0].rank == 1 and podium.entries[1].rank == 1 and podium.entries[0].points == 7, "podium retains accumulated totals and shared ranks"):
		return
	podium.entries[0].points = 99
	if not _require(session.get_podium().entries[0].points == 7, "public result snapshots cannot mutate session totals"):
		return
	if not _require(not session.cancel_activity().success, "a completed cup retains its final result"):
		return
	session.start_activity(_config())
	session.submit_multiplayer_result(_result(4, 3))
	if not _require(session.cancel_activity().success and session.is_activity_cancelled(), "a cup may be cancelled during recap"):
		return
	if not _require(session.get_accumulated_scores() == null and session.get_current_round_scores() == null and session.get_round_recap() == null and session.get_podium() == null, "cancellation discards points and progression"):
		return
	if not _require(not session.submit_multiplayer_result(_result(4, 3)).accepted and not session.advance_to_next_round().success, "cancelled sessions reject completion and advancement"):
		return
	if not _require(session.start_activity(_config()).success and not session.is_activity_cancelled() and session.get_accumulated_scores().get_total("P1").points == 0, "restarting creates an open activity at zero"):
		return
	var individual_config := _config()
	individual_config.rounds.resize(1)
	individual_config.player_inputs.resize(1)
	individual_config.mode = ConfigType.Mode.INDIVIDUAL
	if not _require(session.start_activity(individual_config).success, "the same state module supports a single individual level"):
		return
	var individual_result := IndividualResultType.new()
	individual_result.passed = true
	if not _require(session.submit_individual_result(individual_result).accepted and session.is_activity_complete(), "individual completion records approval only"):
		return
	if not _require(session.get_individual_result().passed and session.get_accumulated_scores() == null and session.get_podium() == null, "individual approval never creates cup scores or podium"):
		return
	print("PS50_ACTIVITY_SESSION_LIFECYCLE_GREEN")
	quit(0)

func _config() -> ConfigType:
	var config := ConfigType.new()
	config.activity_id = "ps50-session"
	for index in 2:
		var definition := DefinitionType.new()
		definition.game_id = "ps50-round-%d" % index
		definition.scene = load("res://demo/PS01Consumer.tscn")
		config.rounds.append(definition)
		var player := PlayerType.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _result(first: int, second: int) -> ResultType:
	var result := ResultType.new()
	for index in 2:
		var entry := EntryType.new()
		entry.recipient_id = "P%d" % (index + 1)
		entry.points = first if index == 0 else second
		result.entries.append(entry)
	return result

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS50_ACTIVITY_SESSION_LIFECYCLE_FAIL: " + message)
		quit(1)
		return false
	return true
