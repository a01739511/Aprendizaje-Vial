extends SceneTree

signal activity_completion_wait_finished

const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const RewardAssignmentType = preload("res://addons/vial_minigame_framework/core/models/reward_assignment.gd")

var _activity_completed_count := 0
var _reward_assignments: Array[RewardAssignmentType] = []

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_scene: PackedScene = load("res://scenes/MemoramaHost.tscn")
	if not _require(host_scene != null, "Memorama exposes a shared-framework Host scene"):
		return
	var host_shell = host_scene.instantiate()
	root.add_child(host_shell)
	if not _require(host_shell.has_method("start_game"), "Memorama Host exposes a typed start entry point"):
		return
	var framework_host = host_shell.get_activity_host()
	if not _require(framework_host != null, "Memorama owns an ActivityHost from the package"):
		return
	framework_host.activity_completed.connect(_on_activity_completed)
	var player_names: Array[String] = ["Ana", "Beto", "Caro", "Dani"]
	var start_result = host_shell.start_game(4, true, player_names)
	if not _require(start_result.success, "Memorama starts through ActivityHost"):
		return
	await process_frame
	var connector = framework_host.get_active_connector()
	if not _require(connector != null, "Memorama scene exposes the shared connector"):
		return
	framework_host.reward_points_assigned.connect(_on_reward_points_assigned)
	var context = connector.get_round_context()
	if not _require(context != null and context.uses_turns and context.active_player_id == "P1", "Memorama receives a turn-enabled RoundContext"):
		return
	var game = host_shell.get_active_minigame()
	if not _require(game != null, "Memorama exposes its active scene"):
		return
	if not _require(host_shell.has_method("get_shared_shell") and host_shell.has_method("get_reward_effect_count") and host_shell.has_method("get_result_view"), "Memorama Host exposes the shared visual components"):
		return
	var shell = host_shell.get_shared_shell()
	if not _require(shell != null and shell.get_player_card_ids().size() == 4, "Memorama uses the shared multiplayer shell"):
		return
	var player_one_card = shell.get_player_card("P1")
	if not _require(player_one_card.has_method("get_text_rotation"), "shared player cards expose their seat text orientation"):
		return
	if not _require(
		player_one_card.get_node_or_null("ProfileContent/Points") == null
		and not player_one_card.has_method("set_points")
		and not player_one_card.has_method("get_points")
		and not shell.has_method("set_player_points"),
		"in-round player cards expose no score label or dead score-publishing API"
	):
		return
	if not _require(player_one_card.get_text_rotation() == framework_host.get_seat_rotation(framework_host.get_player_seat("P1")), "shared profiles orient text toward each player's corner"):
		return
	if not _require(framework_host.get_home_hold_control().get_parent() == shell, "shared home control renders inside the shared visual layer"):
		return
	if not _require(host_shell.get_reward_effect_count() == 4, "Memorama uses one shared reward effect per player"):
		return
	if not _require(not game.has_method("get_player_panel_count"), "Memorama does not own profile panels"):
		return
	if not _require(not game.has_method("_highlight_turn_card") and not game.has_method("_play_score_character") and not game.has_method("_show_result"), "Memorama does not own turn, reward animation, or final-result UI"):
		return
	if not _require(game != null and game.get_card_count() == 20, "Memorama keeps its twenty-card board"):
		return
	if not _require(shell.get_player_card("P1").is_lit(), "shared player card reflects the initial turn"):
		return
	if not _require(connector.has_method("notify_points_awarded"), "minigame reports visual points through its connector"):
		return
	if not _require(connector.notify_points_awarded("P1", 3), "connector accepts a valid reward notification"):
		return
	if not _require(not connector.notify_points_awarded("P1", -1), "connector rejects nonpositive reward amounts"):
		return
	connector.notify_points_awarded("UNKNOWN", 1)
	await process_frame
	if not _require(_reward_assignments.size() == 1 and _reward_assignments[0].player_id == "P1" and _reward_assignments[0].points == 3, "Host resolves a typed reward for the selected player"):
		return
	if not _require(_reward_assignments[0].character_texture != null, "Host supplies the configured player texture"):
		return
	var reward_effects: Dictionary = shell.get("_reward_effects")
	var player_one_reward = reward_effects.get("P1")
	if not _require(player_one_reward != null and player_one_reward.is_reward_active(), "notify_points_awarded still starts the player's character celebration"):
		return
	var scores_before_result = framework_host.get_accumulated_scores()
	for recipient_id in scores_before_result.get_recipient_ids():
		var total_before_result = scores_before_result.get_total(str(recipient_id))
		if not _require(total_before_result != null and total_before_result.points == 0, "visual reward notifications do not change Host's official score"):
			return
	if not _require(connector.request_next_turn(), "Memorama requests a turn through the connector"):
		return
	await process_frame
	if not _require(framework_host.get_active_player_id() == "P2" and connector.get_active_player_id() == "P2", "ActivityHost advances the turn"):
		return
	if not _require(not shell.get_player_card("P1").is_lit() and shell.get_player_card("P2").is_lit(), "shared player cards reflect the changed turn"):
		return
	var result := MultiplayerRoundResultType.new()
	result.entries.append(_score("TEAM_RIGHT", 4))
	result.entries.append(_score("TEAM_LEFT", 3))
	var submission_receipt = connector.submit_multiplayer_result(result)
	if not _require(submission_receipt != null and submission_receipt.accepted, "Memorama receives explicit acceptance for its final 4–1 points"):
		return
	if not await _wait_for_activity_completion(10.0):
		_require(false, "ActivityHost emits activity_completed within 10 seconds after Memorama's accepted result")
		return
	await process_frame
	if not _require(framework_host.is_round_complete() and framework_host.is_activity_complete(), "ActivityHost receives Memorama's typed result and closes the activity"):
		return
	if not _require(_activity_completed_count == 1, "ActivityHost emits one completion event"):
		return
	var scores = framework_host.get_accumulated_scores()
	if not _require(scores.get_total("TEAM_RIGHT").points == 4 and scores.get_total("TEAM_LEFT").points == 3, "the package accumulates the minigame's normalized final points"):
		return
	if not _require(
		shell.get_player_card("P1").get_node_or_null("ProfileContent/Points") == null
		and shell.get_player_card("P4").get_node_or_null("ProfileContent/Points") == null,
		"player cards remain score-free after an official result is submitted"
	):
		return
	var result_view = host_shell.get_result_view()
	if not _require(result_view != null and result_view.has_method("get_visible_entry_texts"), "Memorama delegates final podium UI to the shared framework"):
		return
	var podium_entries: Array[String] = result_view.get_visible_entry_texts()
	if not _require(podium_entries.size() == 2, "Shared podium displays both teams"):
		return
	var podium_has_four_points := false
	var podium_has_three_points := false
	for entry_text in podium_entries:
		podium_has_four_points = podium_has_four_points or entry_text.ends_with("4 pts")
		podium_has_three_points = podium_has_three_points or entry_text.ends_with("3 pts")
	if not _require(podium_has_four_points and podium_has_three_points, "shared podium preserves Host's official 4–1 result points"):
		return
	print("PS43_MEMORAMA_FRAMEWORK_INTEGRATION_GREEN")
	quit(0)

func _score(recipient_id: String, points: int) -> ScoreEntryType:
	var entry := ScoreEntryType.new()
	entry.recipient_id = recipient_id
	entry.points = points
	return entry

func _on_activity_completed(_scores) -> void:
	_activity_completed_count += 1
	activity_completion_wait_finished.emit()

func _wait_for_activity_completion(timeout_seconds: float) -> bool:
	if _activity_completed_count > 0:
		return _activity_completed_count == 1
	var timeout_timer := create_timer(timeout_seconds)
	timeout_timer.timeout.connect(_on_activity_completion_timeout)
	await activity_completion_wait_finished
	return _activity_completed_count == 1

func _on_activity_completion_timeout() -> void:
	activity_completion_wait_finished.emit()

func _on_reward_points_assigned(assignment: RewardAssignmentType) -> void:
	_reward_assignments.append(assignment)

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS43_MEMORAMA_FRAMEWORK_INTEGRATION_FAIL: " + message)
		quit(1)
		return false
	return true
