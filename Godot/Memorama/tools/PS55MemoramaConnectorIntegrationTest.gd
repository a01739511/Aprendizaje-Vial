extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MemoramaHostScene: PackedScene = preload("res://scenes/MemoramaHost.tscn")
const MemoramaGameType = preload("res://minigames/memorama/scripts/MemoramaGame.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

func _initialize() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	if not _check_consumer_boundary():
		return
	if not _check_scoring_examples():
		return
	if not await _check_round_result(4, false, {"P1": 12, "P2": 8, "P3": 8, "P4": 1}, {"P1": 4, "P2": 3, "P3": 3, "P4": 1}):
		return
	if not await _check_round_result(4, true, {"TEAM_RIGHT": 9, "TEAM_LEFT": 9}, {"TEAM_RIGHT": 4, "TEAM_LEFT": 4}):
		return
	print("PS55_MEMORAMA_CONNECTOR_INTEGRATION_GREEN")
	quit(0)

func _check_consumer_boundary() -> bool:
	var game_source := FileAccess.get_file_as_string("res://minigames/memorama/scripts/MemoramaGame.gd")
	if not _require(not game_source.contains("ActivityHostType") and not game_source.contains("_activity_host"), "Memorama game code does not access ActivityHost directly"):
		return false
	if not _require(not game_source.contains("get_shared_shell") and not game_source.contains("set_player_points"), "Memorama game code does not access the shared Shell directly"):
		return false
	var receipt_script = load("res://addons/vial_minigame_framework/core/models/result_submission_receipt.gd")
	if not _require(receipt_script != null, "the installed framework exposes the explicit result-submission receipt"):
		return false
	if not _require(not FileAccess.file_exists("res://addons/vial_minigame_framework/MinigameContract.gd"), "the obsolete minigame contract is absent from the installed package"):
		return false
	return _require(not FileAccess.file_exists("res://addons/vial_minigame_framework/core/cup_scoring.gd"), "the shared score converter is absent from the installed package")

func _check_scoring_examples() -> bool:
	var examples := [
		{"ids": ["P1", "P2"], "scores": {"P1": 7, "P2": 3}, "points": {"P1": 4, "P2": 3}},
		{"ids": ["P1", "P2", "P3"], "scores": {"P1": 7, "P2": 5, "P3": 5}, "points": {"P1": 4, "P2": 3, "P3": 3}},
		{"ids": ["P1", "P2", "P3", "P4"], "scores": {"P1": 9, "P2": 9, "P3": 4, "P4": 1}, "points": {"P1": 4, "P2": 4, "P3": 2, "P4": 1}},
		{"ids": ["P1", "P2", "P3", "P4"], "scores": {"P1": 12, "P2": 8, "P3": 8, "P4": 1}, "points": {"P1": 4, "P2": 3, "P3": 3, "P4": 1}},
		{"ids": ["TEAM_RIGHT", "TEAM_LEFT"], "scores": {"TEAM_RIGHT": 6, "TEAM_LEFT": 6}, "points": {"TEAM_RIGHT": 4, "TEAM_LEFT": 4}},
	]
	for example in examples:
		var recipient_ids: Array[String] = []
		for raw_id in example.ids:
			recipient_ids.append(str(raw_id))
		var result = MemoramaGameType.result_from_internal_scores(recipient_ids, example.scores)
		if not _require(result != null and _points_by_recipient(result) == example.points, "Memorama maps 2–4 player/team standings to 4–1 points with competition ties"):
			return false
	var incomplete_ids: Array[String] = ["P1", "P2"]
	return _require(
		MemoramaGameType.result_from_internal_scores(incomplete_ids, {"P1": 1}) == null,
		"Memorama does not submit a local score set missing an expected recipient"
	)

func _check_round_result(
		player_count: int,
		team_mode: bool,
		internal_scores: Dictionary,
		expected_points: Dictionary
) -> bool:
	var host_scene = MemoramaHostScene.instantiate()
	root.add_child(host_scene)
	var player_names: Array[String] = []
	for name in ["Ana", "Beto", "Carla", "Diego"]:
		if player_names.size() >= player_count:
			break
		player_names.append(name)
	var start_result = host_scene.start_game(player_count, team_mode, player_names)
	if not _require(start_result.success, "Memorama starts from its project Host"):
		host_scene.queue_free()
		return false
	await process_frame
	await process_frame
	var host = host_scene.get_activity_host()
	var connector = host.get_active_connector()
	var context = connector.get_round_context()
	if not _require(context != null and context.uses_turns and context.team_mode == team_mode, "Memorama receives its declared round options through the connector"):
		host_scene.queue_free()
		return false
	var shell = host_scene.get_shared_shell()
	if not _require(shell != null and _cards_have_no_score_display(shell), "the installed framework package exposes no in-round card score label or publishing API"):
		host_scene.queue_free()
		return false
	var expected_components: int = MinigameDefinitionType.SharedComponent.PLAYER_CARDS | MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS
	if not _require(context.selected_shared_components == expected_components, "Memorama selects only the shared player cards and point celebration it uses"):
		host_scene.queue_free()
		return false
	var rejected_result := MultiplayerRoundResultType.new()
	for recipient_id in context.score_recipient_ids:
		rejected_result.entries.append(_score(str(recipient_id), 5))
	var rejected_receipt = connector.submit_multiplayer_result(rejected_result)
	if not _require(rejected_receipt != null and rejected_receipt.get("accepted") == false, "the Host rejects out-of-range final points through the connector receipt"):
		host_scene.queue_free()
		return false
	var scores_after_rejection = host.get_accumulated_scores()
	for recipient_id in context.score_recipient_ids:
		var unchanged_total = scores_after_rejection.get_total(str(recipient_id))
		if not _require(unchanged_total != null and unchanged_total.points == 0, "a rejected Memorama result does not mutate the Host score"):
			host_scene.queue_free()
			return false
	var game = connector.get_parent()
	if not _require(game != null and game.has_method("_submit_result"), "Memorama builds and submits its own final placement result"):
		host_scene.queue_free()
		return false
	game.set("_round_points", internal_scores.duplicate())
	var receipt = game.call("_submit_result")
	if not _require(receipt != null and receipt.get("accepted") == true, "the connector returns an accepted receipt for Memorama's final result"):
		host_scene.queue_free()
		return false
	var scoreboard = host.get_accumulated_scores()
	for recipient_id in expected_points:
		var total = scoreboard.get_total(str(recipient_id))
		if not _require(total != null and total.points == int(expected_points[recipient_id]), "the Host accumulates Memorama's locally converted 4–1 points and tie placements"):
			host_scene.queue_free()
			return false
	var repeated_receipt = game.call("_submit_result")
	if not _require(repeated_receipt != null and repeated_receipt.get("accepted") == false, "the connector rejects a duplicate final result"):
		host_scene.queue_free()
		return false
	for recipient_id in expected_points:
		var total = scoreboard.get_total(str(recipient_id))
		if not _require(total != null and total.points == int(expected_points[recipient_id]), "a duplicate result cannot add cup points twice"):
			host_scene.queue_free()
			return false
	if not _require(_cards_have_no_score_display(shell), "official Host results do not reintroduce scores into player cards"):
		host_scene.queue_free()
		return false
	host_scene.queue_free()
	await process_frame
	return true

func _cards_have_no_score_display(shell: Node) -> bool:
	for player_id in shell.get_player_card_ids():
		var card = shell.get_player_card(player_id)
		if card == null or card.get_node_or_null("ProfileContent/Points") != null or card.has_method("get_points") or card.has_method("set_points"):
			return false
	return not shell.has_method("set_player_points")

func _score(recipient_id: String, points: int) -> ScoreEntryType:
	var entry := ScoreEntryType.new()
	entry.recipient_id = recipient_id
	entry.points = points
	return entry

func _points_by_recipient(result: MultiplayerRoundResultType) -> Dictionary:
	var points: Dictionary = {}
	for entry in result.entries:
		points[entry.recipient_id] = entry.points
	return points

func _require(condition: bool, message: String) -> bool:
	if condition:
		return true
	push_error("PS55_MEMORAMA_CONNECTOR_INTEGRATION_FAIL: " + message)
	quit(1)
	return false
