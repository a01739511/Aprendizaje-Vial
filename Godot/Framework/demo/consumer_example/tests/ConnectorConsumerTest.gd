extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInputType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const DemoRoundEvaluatorType = preload("res://scripts/demo_round_evaluator.gd")

func _initialize() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	if not _check_evaluation_examples():
		return
	if not await _check_hosted_multiplayer(4, false, {"P1": 10, "P2": 7, "P3": 4, "P4": 1}, {"P1": 4, "P2": 3, "P3": 2, "P4": 1}):
		return
	if not await _check_hosted_multiplayer(4, true, {"TEAM_RIGHT": 9, "TEAM_LEFT": 2}, {"TEAM_RIGHT": 4, "TEAM_LEFT": 3}):
		return
	if not await _check_individual_consumer():
		return
	print("DEMO_CONNECTOR_CONSUMER_GREEN")
	quit(0)

func _check_evaluation_examples() -> bool:
	var expected_cases := [
		{"ids": ["P1", "P2"], "scores": {"P1": 9, "P2": 3}, "points": {"P1": 4, "P2": 3}},
		{"ids": ["P1", "P2", "P3"], "scores": {"P1": 9, "P2": 9, "P3": 2}, "points": {"P1": 4, "P2": 4, "P3": 2}},
		{"ids": ["P1", "P2", "P3", "P4"], "scores": {"P1": 10, "P2": 10, "P3": 4, "P4": 1}, "points": {"P1": 4, "P2": 4, "P3": 2, "P4": 1}},
		{"ids": ["TEAM_RIGHT", "TEAM_LEFT"], "scores": {"TEAM_RIGHT": 6, "TEAM_LEFT": 6}, "points": {"TEAM_RIGHT": 4, "TEAM_LEFT": 4}},
	]
	for example in expected_cases:
		var recipient_ids: Array[String] = []
		for raw_id in example.ids:
			recipient_ids.append(str(raw_id))
		var result: MultiplayerRoundResultType = DemoRoundEvaluatorType.result_from_internal_scores(recipient_ids, example.scores)
		if not _require(result != null and _points_by_recipient(result) == example.points, "the demo evaluator maps ranks and competition ties to 4–1 points"):
			return false
	if not _require(DemoRoundEvaluatorType.result_from_internal_scores(["P1", "P2"], {"P1": 1}) == null, "incomplete local scores cannot produce an incomplete submission"):
		return false
	return true

func _check_hosted_multiplayer(player_count: int, team_mode: bool, internal_scores: Dictionary, expected_points: Dictionary) -> bool:
	var config := ActivityConfigType.new()
	config.activity_id = "connector-consumer-%d-%s" % [player_count, "teams" if team_mode else "players"]
	config.team_mode = team_mode
	var players: Array[PlayerInputType] = []
	for index in player_count:
		var player := PlayerInputType.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Jugador %d" % (index + 1)
		players.append(player)
	if not _require(config.set_player_roster(players), "the Host accepts the demo player roster"):
		return false
	var definition := MinigameDefinitionType.new()
	definition.game_id = "demo-temporal"
	definition.display_name = "Minijuego temporal"
	definition.scene = load("res://scenes/minigames/TemporaryMemorama.tscn") as PackedScene
	definition.uses_turns = true
	definition.selected_shared_components = MinigameDefinitionType.SharedComponent.PLAYER_CARDS | MinigameDefinitionType.SharedComponent.CORNER_ACTIONS
	config.definition = definition
	var definitions: Array[MinigameDefinitionType] = [definition]
	config.rounds = definitions
	config.total_rounds = 1

	var host := ActivityHostType.new()
	root.add_child(host)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "the Host starts a configured consumer scene"):
		host.queue_free()
		return false
	await process_frame
	await process_frame
	var connector = host.get_active_connector()
	var context = connector.get_round_context() if connector != null else null
	if not _require(context != null and context.uses_turns and context.selected_shared_components == definition.selected_shared_components, "the minigame receives its preconfigured round options through the connector"):
		host.queue_free()
		return false
	var consumer = connector.get_parent()
	var receipt = consumer.submit_internal_scores(internal_scores)
	if not _require(receipt != null and receipt.accepted, "the consumer submits final points and receives an accepted result receipt"):
		host.queue_free()
		return false
	var scoreboard = host.get_accumulated_scores()
	for recipient_id in expected_points:
		var total = scoreboard.get_total(str(recipient_id))
		if not _require(total != null and total.points == int(expected_points[recipient_id]), "the Host accumulates the consumer's final point result"):
			host.queue_free()
			return false
	host.queue_free()
	await process_frame
	return true

func _check_individual_consumer() -> bool:
	var config := ActivityConfigType.new()
	config.activity_id = "connector-consumer-individual"
	var player := PlayerInputType.new()
	player.player_id = "SOLO"
	var players: Array[PlayerInputType] = [player]
	if not _require(config.set_individual_roster(players), "the Host accepts the individual roster"):
		return false
	var definition := MinigameDefinitionType.new()
	definition.game_id = "nivel-temporal"
	definition.display_name = "Nivel temporal"
	definition.scene = load("res://scenes/IndividualRound.tscn") as PackedScene
	config.definition = definition
	config.total_rounds = 1
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(config).success, "the Host starts an individual consumer scene"):
		host.queue_free()
		return false
	await process_frame
	await process_frame
	var connector = host.get_active_connector()
	var receipt = connector.get_parent().submit_result(false)
	if not _require(receipt != null and receipt.accepted and host.is_activity_complete(), "individual approval state is reported through the connector receipt"):
		host.queue_free()
		return false
	if not _require(host.get_individual_result() != null and not host.get_individual_result().passed and host.get_accumulated_scores() == null, "the individual result stays pass/fail without a multiplayer scoreboard"):
		host.queue_free()
		return false
	host.queue_free()
	await process_frame
	return true

func _points_by_recipient(result: MultiplayerRoundResultType) -> Dictionary:
	var points: Dictionary = {}
	for entry in result.entries:
		points[entry.recipient_id] = entry.points
	return points

func _require(condition: bool, message: String) -> bool:
	if condition:
		return true
	push_error("DEMO_CONNECTOR_CONSUMER_FAIL: " + message)
	quit(1)
	return false
