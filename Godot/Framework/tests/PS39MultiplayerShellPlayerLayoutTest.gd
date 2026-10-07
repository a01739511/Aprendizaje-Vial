extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const VIEWPORT_SIZE := Vector2(1280.0, 800.0)
const CARD_SIZE := Vector2(220.0, 144.0)
const SCREEN_MARGIN := 40.0
const HOME_CLEARANCE := 160.0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var shell_script = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.gd")
	if not _require(shell_script != null, "multiplayer shell script exists"):
		return
	var shell_probe = shell_script.new()
	if not _require(shell_probe.has_method("bind_to_host"), "shell binds to Host"):
		shell_probe.free()
		return
	if not _require(shell_probe.has_method("get_player_card"), "shell exposes player cards"):
		shell_probe.free()
		return
	if not _require(shell_probe.has_method("get_game_region_rect"), "shell exposes game region"):
		shell_probe.free()
		return
	shell_probe.free()

	for player_count in [2, 3, 4]:
		if not await _run_layout(player_count):
			return
	print("PS39_MULTIPLAYER_SHELL_PLAYER_LAYOUT_GREEN")
	quit(0)

func _run_layout(player_count: int) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config(player_count)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts %d-player activity" % player_count):
		return false
	await process_frame
	var shell_scene = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")
	if not _require(shell_scene != null, "multiplayer shell scene exists"):
		return false
	var shell = shell_scene.instantiate()
	root.add_child(shell)
	shell.set_anchors_preset(Control.PRESET_TOP_LEFT)
	shell.position = Vector2.ZERO
	shell.size = VIEWPORT_SIZE
	shell.bind_to_host(host)
	await process_frame

	var card_ids: Array[String] = shell.get_player_card_ids()
	if not _require(card_ids.size() == player_count, "shell shows only present players"):
		return false
	var region: Rect2 = shell.get_game_region_rect()
	var safe_rect: Rect2 = shell.get_safe_rect()
	var expected_region := Rect2(
		Vector2(safe_rect.position.x, safe_rect.position.y + HOME_CLEARANCE),
		Vector2(safe_rect.size.x, safe_rect.size.y - HOME_CLEARANCE)
	)
	if not _require(region == expected_region, "playfield uses the full safe width below the Home control"):
		return false
	for index in player_count:
		var player_id := "P%d" % (index + 1)
		if not _require(card_ids[index] == player_id, "shell preserves roster order"):
			return false
		var card = shell.get_player_card(player_id)
		if not _require(card != null and card.visible, "%s card is visible" % player_id):
			return false
		var expected_display_name := "Player %d (J%d)" % [index + 1, index + 1]
		if not _require(card.has_method("get_display_name") and card.get_display_name() == expected_display_name, "%s card shows its profile name" % player_id):
			return false
		var display_label = card.get_node_or_null("ProfileContent/DisplayName")
		if not _require(display_label != null and display_label.visible and display_label.text == expected_display_name, "%s profile label is visible inside the card" % player_id):
			return false
		var expected_rect := _expected_card_rect(index, shell.get_safe_rect())
		if not _require(_rect_near(card.get_global_rect(), expected_rect), "%s card uses stable seat (expected %s, got %s)" % [player_id, expected_rect, card.get_global_rect()]):
			return false
		if not _require(card.get_global_rect().intersects(region), "%s player tag overlays the playfield" % player_id):
			return false
	return true

func _expected_card_rect(roster_index: int, safe_rect: Rect2) -> Rect2:
	var seat := ActivityConfigType.PLAYER_SEAT_ORDER[roster_index]
	var diagonal_card_side := (CARD_SIZE.x + CARD_SIZE.y) * sqrt(0.5)
	var visual_size := Vector2(diagonal_card_side, diagonal_card_side)
	if seat == ActivityConfigType.Seat.BOTTOM_RIGHT:
		return Rect2(safe_rect.end - Vector2(SCREEN_MARGIN, SCREEN_MARGIN) - visual_size, visual_size)
	if seat == ActivityConfigType.Seat.BOTTOM_LEFT:
		return Rect2(Vector2(safe_rect.position.x + SCREEN_MARGIN, safe_rect.end.y - SCREEN_MARGIN - visual_size.y), visual_size)
	if seat == ActivityConfigType.Seat.TOP_LEFT:
		return Rect2(safe_rect.position + Vector2(SCREEN_MARGIN, SCREEN_MARGIN), visual_size)
	return Rect2(Vector2(safe_rect.end.x - SCREEN_MARGIN - visual_size.x, safe_rect.position.y + SCREEN_MARGIN), visual_size)

func _config(player_count: int) -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps39-shell-%d" % player_count
	config.definition = _definition("ps39-game-%d" % player_count)
	config.player_inputs = _build_roster(player_count)
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _build_roster(player_count: int) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in player_count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _rect_near(actual: Rect2, expected: Rect2, tolerance: float = 0.01) -> bool:
	return absf(actual.position.x - expected.position.x) <= tolerance and absf(actual.position.y - expected.position.y) <= tolerance and absf(actual.size.x - expected.size.x) <= tolerance and absf(actual.size.y - expected.size.y) <= tolerance

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS39_MULTIPLAYER_SHELL_PLAYER_LAYOUT_FAIL: " + message)
		quit(1)
		return false
	return true
