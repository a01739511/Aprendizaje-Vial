extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var probe := ActivityHostType.new()
	var has_advance_method := probe.has_method("advance_to_next_round")
	var has_local_scores_method := probe.has_method("get_current_round_scores")
	probe.free()
	if not _require(has_advance_method, "Host exposes advance_to_next_round"):
		return
	if not _require(has_local_scores_method, "Host exposes get_current_round_scores"):
		return

	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps15-cup"
	config.player_inputs = _build_roster()
	var first_definition = MinigameDefinitionType.new()
	first_definition.game_id = "ps15-round-one"
	first_definition.scene = load("res://demo/PS01Consumer.tscn")
	var second_definition = MinigameDefinitionType.new()
	second_definition.game_id = "ps15-round-two"
	second_definition.scene = load("res://demo/PS01Consumer.tscn")
	var ordered_rounds: Array[MinigameDefinitionType] = [first_definition, second_definition]
	config.rounds = ordered_rounds
	config.definition = first_definition
	config.total_rounds = 2
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the cup"):
		return
	await process_frame
	var first_context = host.get_active_connector().get_round_context()
	if not _require(first_context.game_id == "ps15-round-one", "first round uses first definition"):
		return
	if not _require(first_context.round_index == 0, "first round has index zero"):
		return

	var first_result := MultiplayerRoundResultType.new()
	first_result.entries = _score_entries(2, 1)
	host.get_active_connector().submit_multiplayer_result(first_result)
	await process_frame
	if not _require(host.get_accumulated_scores().get_total("P1").points == 2, "cup keeps first P1 score"):
		return
	if not _require(host.get_current_round_scores().get_total("P1").points == 2, "first local P1 score is applied"):
		return

	var recap_completion_result = host.complete_round_recap()
	if not _require(recap_completion_result.success, "first round recap completes"):
		return
	var advance_result = host.advance_to_next_round()
	if not _require(advance_result.success, "Host advances to the second round"):
		return
	await process_frame
	var second_context = host.get_active_connector().get_round_context()
	if not _require(second_context.game_id == "ps15-round-two", "second round uses second definition"):
		return
	if not _require(second_context.round_index == 1, "second round has index one"):
		return
	if not _require(second_context.total_rounds == 2, "context preserves cup round count"):
		return
	if not _require(host.get_accumulated_scores().get_total("P1").points == 2, "cup preserves first P1 score"):
		return
	if not _require(host.get_accumulated_scores().get_total("P2").points == 1, "cup preserves first P2 score"):
		return
	if not _require(host.get_current_round_scores().get_total("P1").points == 0, "second local P1 score resets"):
		return
	if not _require(host.get_current_round_scores().get_total("P2").points == 0, "second local P2 score resets"):
		return

	var second_result := MultiplayerRoundResultType.new()
	second_result.entries = _score_entries(4, 1)
	host.get_active_connector().submit_multiplayer_result(second_result)
	await process_frame
	if not _require(host.get_accumulated_scores().get_total("P1").points == 6, "second P1 delta joins cup score"):
		return
	if not _require(host.get_current_round_scores().get_total("P1").points == 4, "second local P1 score starts from zero"):
		return

	host.free()
	host = null
	config = null
	ordered_rounds.clear()
	first_definition = null
	second_definition = null
	start_result = null
	first_context = null
	second_context = null
	first_result = null
	recap_completion_result = null
	advance_result = null
	second_result = null
	await process_frame
	print("PS15_NEXT_ROUND_RESETS_LOCAL_SCORES_GREEN")
	call_deferred("quit", 0)

func _score_entries(p1_points: int, p2_points: int) -> Array[ScoreEntryType]:
	var entries: Array[ScoreEntryType] = []
	var first_entry := ScoreEntryType.new()
	first_entry.recipient_id = "P1"
	first_entry.points = p1_points
	entries.append(first_entry)
	var second_entry := ScoreEntryType.new()
	second_entry.recipient_id = "P2"
	second_entry.points = p2_points
	entries.append(second_entry)
	return entries

func _build_roster() -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS15_NEXT_ROUND_FAIL: " + message)
		quit(1)
		return false
	return true
