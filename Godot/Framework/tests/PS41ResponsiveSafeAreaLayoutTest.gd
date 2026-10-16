extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const Layout2DType = preload("res://addons/vial_minigame_framework/layout/MiniGameLayout2D.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const TABLET := Vector2(1280.0, 800.0)
const MOBILE_LANDSCAPE := Vector2(844.0, 390.0)
const TABLET_INSETS := Rect2(32.0, 18.0, 28.0, 12.0)
const MOBILE_INSETS := Rect2(18.0, 24.0, 22.0, 16.0)

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var shell_probe = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.gd").new()
	if not _require(shell_probe.has_method("set_safe_insets") and shell_probe.has_method("get_layout_frame"), "shared shell exposes viewport-safe-area API"):
		shell_probe.free()
		return
	shell_probe.free()
	var layout := Layout2DType.new()
	var tablet_frame = layout.frame_for(TABLET, TABLET_INSETS)
	if not _require(_near(tablet_frame.scale, 0.5), "tablet keeps logical scale"):
		return
	if not _require(_rect_near(tablet_frame.safe_rect, Rect2(32.0, 18.0, 1220.0, 770.0)), "tablet safe rect uses platform insets"):
		return
	var mobile_frame = layout.frame_for(MOBILE_LANDSCAPE, MOBILE_INSETS)
	if not _require(_near(mobile_frame.scale, 0.24375), "mobile keeps aspect-preserving scale"):
		return
	if not _require(_rect_near(mobile_frame.safe_rect, Rect2(18.0, 24.0, 804.0, 350.0)), "mobile safe rect uses platform insets"):
		return
	if not _require(_near(mobile_frame.logical_viewport_size.y, 1600.0), "logical aspect height remains stable"):
		return

	if not await _run_multiplayer_viewport(TABLET, TABLET_INSETS):
		return
	if not await _run_multiplayer_viewport(MOBILE_LANDSCAPE, MOBILE_INSETS):
		return
	if not await _run_individual_viewport(MOBILE_LANDSCAPE, MOBILE_INSETS):
		return
	if not await _run_auto_viewport_response():
		return
	print("PS41_RESPONSIVE_SAFE_AREA_LAYOUT_GREEN")
	quit(0)

func _run_multiplayer_viewport(viewport_size: Vector2, safe_insets: Rect2) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_multiplayer_config()).success, "Host starts multiplayer viewport activity"):
		return false
	await process_frame
	var shell = _create_shell(viewport_size)
	shell.bind_to_host(host)
	var frame = shell.refresh_layout(viewport_size, safe_insets)
	await create_timer(0.5).timeout
	if not _require(shell.get_game_region_rect() == frame.safe_rect, "multiplayer region equals the full safe rect"):
		return false
	var home = host.get_home_hold_control()
	if not _require(is_instance_valid(home), "Host provides the home control after shell layout"):
		return false
	if not _require(_rect_contains(frame.safe_rect, home.get_global_rect()), "home stays within safe rect"):
		return false
	if not _require(shell.get_game_region_rect().intersects(home.get_global_rect()), "home overlays multiplayer region"):
		return false
	for player_id in shell.get_player_card_ids():
		var card = shell.get_player_card(player_id)
		if not _require(is_instance_valid(card), "%s card is instantiated when selected" % player_id):
			return false
		if not _require(_rect_contains(frame.safe_rect, card.get_global_rect()), "%s card stays within safe rect: card=%s safe=%s" % [player_id, card.get_global_rect(), frame.safe_rect]):
			return false
		if not _require(shell.get_game_region_rect().intersects(card.get_global_rect()), "%s player HUD overlays multiplayer playfield" % player_id):
			return false
	if not _require(shell.get_game_region_rect().size.x > 0.0 and shell.get_game_region_rect().size.y > 0.0, "multiplayer region remains useful"):
		return false
	if viewport_size == MOBILE_LANDSCAPE and not _require(shell.get_game_region_rect().size.x >= 240.0 and shell.get_game_region_rect().size.y >= 150.0, "mobile multiplayer region keeps a useful minimum area"):
		return false
	return true

func _run_individual_viewport(viewport_size: Vector2, safe_insets: Rect2) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_individual_config()).success, "Host starts individual viewport activity"):
		return false
	await process_frame
	var shell = _create_shell(viewport_size)
	shell.bind_to_host(host)
	var frame = shell.refresh_layout(viewport_size, safe_insets)
	await process_frame
	if not _require(shell.get_player_card_ids().is_empty(), "individual viewport has no profile cards"):
		return false
	var home = host.get_home_hold_control()
	var region: Rect2 = shell.get_game_region_rect()
	if not _require(_rect_contains(frame.safe_rect, region), "individual region stays within safe rect"):
		return false
	if not _require(_rect_contains(frame.safe_rect, home.get_global_rect()), "individual home stays within safe rect"):
		return false
	if not _require(region.intersects(home.get_global_rect()), "individual home overlays the game region"):
		return false
	if not _require(region.size.x > 0.0 and region.size.y > 0.0, "individual region remains useful"):
		return false
	return true

func _run_auto_viewport_response() -> bool:
	var shell = _create_shell(TABLET)
	await process_frame
	if not _require(shell.get_layout_frame() != null, "shell calculates layout on tree entry"):
		return false
	shell.set_safe_insets(MOBILE_INSETS)
	root.size = MOBILE_LANDSCAPE
	await process_frame
	var mobile_frame = shell.get_layout_frame()
	if not _require(_near(mobile_frame.viewport_size.x, MOBILE_LANDSCAPE.x) and _near(mobile_frame.viewport_size.y, MOBILE_LANDSCAPE.y), "shell reacts to viewport size change"):
		return false
	if not _require(_rect_near(mobile_frame.safe_rect, Rect2(18.0, 24.0, 804.0, 350.0)), "automatic viewport update keeps injected safe insets"):
		return false
	root.size = TABLET
	await process_frame
	var tablet_frame = shell.get_layout_frame()
	if not _require(_near(tablet_frame.viewport_size.x, TABLET.x) and _near(tablet_frame.viewport_size.y, TABLET.y), "shell reacts when viewport returns to tablet"):
		return false
	return true

func _create_shell(viewport_size: Vector2):
	var shell_scene = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")
	var shell = shell_scene.instantiate()
	root.add_child(shell)
	shell.set_anchors_preset(Control.PRESET_TOP_LEFT)
	shell.position = Vector2.ZERO
	shell.size = viewport_size
	return shell

func _multiplayer_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps41-multiplayer"
	var definition := _definition("ps41-multiplayer-game")
	definition.selected_shared_components = MinigameDefinitionType.SharedComponent.PLAYER_CARDS
	config.definition = definition
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _individual_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps41-individual"
	var player := PlayerInput.new()
	player.player_id = "SOLO"
	player.player_name = ""
	config.set_individual_roster([player])
	config.definition = _definition("ps41-individual-game")
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _rect_contains(container: Rect2, content: Rect2) -> bool:
	return container.position.x <= content.position.x and container.position.y <= content.position.y and container.end.x >= content.end.x and container.end.y >= content.end.y

func _rect_near(actual: Rect2, expected: Rect2, tolerance: float = 0.01) -> bool:
	return _near(actual.position.x, expected.position.x, tolerance) and _near(actual.position.y, expected.position.y, tolerance) and _near(actual.size.x, expected.size.x, tolerance) and _near(actual.size.y, expected.size.y, tolerance)

func _near(actual: float, expected: float, tolerance: float = 0.0001) -> bool:
	return absf(actual - expected) <= tolerance

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS41_RESPONSIVE_SAFE_AREA_LAYOUT_FAIL: " + message)
		quit(1)
		return false
	return true
