extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const VIEWPORT_SIZE := Vector2(1280.0, 800.0)
const SAFE_INSETS := Rect2(32.0, 18.0, 28.0, 12.0)
const CONTROL_SIZE := Vector2(72.0, 72.0)
const EDGE_MARGIN := 12.0
const EDGE_GAP := 12.0
const RESULT_BOTTOM_INSET := 40.0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	for home_edge in _all_edges():
		for audio_edge in _all_edges():
			if not await _run_edge_pair(home_edge, audio_edge):
				return
			if home_edge == MinigameDefinitionType.HomeEdge.TOP and audio_edge == MinigameDefinitionType.HomeEdge.RIGHT:
				if not await _run_result_pair_contract():
					return
	if not await _run_dynamic_hud_reflow_contract():
		return
	print("PS47_HOME_AUDIO_EDGE_LAYOUT_GREEN")
	quit(0)

func _run_edge_pair(home_edge: int, audio_edge: int) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config(home_edge, audio_edge)
	if not _require(host.start_activity(config).success, "Host starts activity for home/audio edges %d/%d" % [home_edge, audio_edge]):
		return false
	if not _require(host.get_home_edge() == home_edge, "Host resolves Home edge %d" % home_edge):
		return false
	if not _require(host.get_audio_toggle_edge() == audio_edge, "Host resolves audio edge %d" % audio_edge):
		return false
	await process_frame
	var shell = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn").instantiate()
	root.add_child(shell)
	shell.bind_to_host(host)
	host.set_shared_shell(shell)
	var frame = shell.refresh_layout(VIEWPORT_SIZE, SAFE_INSETS)
	await process_frame
	var home: Control = host.get_home_hold_control()
	var audio: Control = host.get_audio_toggle_control()
	if not _require(is_instance_valid(home), "Home exists for edges %d/%d" % [home_edge, audio_edge]):
		return false
	if not _require(is_instance_valid(audio), "Audio toggle exists for edges %d/%d" % [home_edge, audio_edge]):
		return false
	if not _require(home.size.is_equal_approx(audio.size), "Home and audio toggle use equal hit targets"):
		return false
	var safe_rect: Rect2 = frame.safe_rect
	if not _require(_rect_near(home.get_global_rect(), _expected_control_rect(home_edge, audio_edge, safe_rect, false, false)), "Home is collision-free on edge pair %d/%d" % [home_edge, audio_edge]):
		return false
	if not _require(_rect_near(audio.get_global_rect(), _expected_control_rect(audio_edge, home_edge, safe_rect, false, true)), "Audio toggle is collision-free on edge pair %d/%d" % [home_edge, audio_edge]):
		return false
	if not _require(not home.get_global_rect().intersects(audio.get_global_rect()), "Home and audio toggle do not overlap on edge pair %d/%d" % [home_edge, audio_edge]):
		return false
	if not _require(_rect_near(shell.get_game_region_rect(), safe_rect), "Playfield stays full-size for edge pair %d/%d" % [home_edge, audio_edge]):
		return false
	if not _require(shell.get_game_region_rect().intersects(home.get_global_rect()), "Home overlays the playfield for edge pair %d/%d" % [home_edge, audio_edge]):
		return false
	shell.queue_free()
	host.queue_free()
	await process_frame
	return true

func _run_result_pair_contract() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_config(MinigameDefinitionType.HomeEdge.TOP, MinigameDefinitionType.HomeEdge.RIGHT)).success, "Host starts result-layout contract"):
		return false
	await process_frame
	var shell = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn").instantiate()
	root.add_child(shell)
	shell.bind_to_host(host)
	host.set_shared_shell(shell)
	var frame = shell.refresh_layout(VIEWPORT_SIZE, SAFE_INSETS)
	await process_frame
	shell.set("_result_home_bottom_override", true)
	shell.call("_update_activity_status_layout")
	await process_frame
	var safe_rect: Rect2 = frame.safe_rect
	var home: Control = host.get_home_hold_control()
	var audio: Control = host.get_audio_toggle_control()
	var group_width := CONTROL_SIZE.x * 2.0 + EDGE_GAP
	var group_x := safe_rect.position.x + (safe_rect.size.x - group_width) * 0.5
	var bottom_y := safe_rect.end.y - CONTROL_SIZE.y - RESULT_BOTTOM_INSET
	var expected_home := Rect2(Vector2(group_x, bottom_y), CONTROL_SIZE)
	var expected_audio := Rect2(Vector2(group_x + CONTROL_SIZE.x + EDGE_GAP, bottom_y), CONTROL_SIZE)
	if not _require(_rect_near(home.get_global_rect(), expected_home), "Recap/podium Home is visible in the bottom pair"):
		return false
	if not _require(_rect_near(audio.get_global_rect(), expected_audio), "Recap/podium audio toggle is next to Home"):
		return false
	if not _require(not home.get_global_rect().intersects(audio.get_global_rect()), "Recap/podium controls do not overlap"):
		return false
	shell.queue_free()
	host.queue_free()
	await process_frame
	return true

func _run_dynamic_hud_reflow_contract() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config(MinigameDefinitionType.HomeEdge.TOP, MinigameDefinitionType.HomeEdge.RIGHT)
	config.definition.selected_shared_components = MinigameDefinitionType.SharedComponent.STATUS_HUD
	config.definition.uses_timer = true
	config.definition.timer_duration_seconds = 30.0
	config.definition.status_hud_edge = MinigameDefinitionType.StatusHudEdge.TOP
	config.definition.shared_component_transition_duration_seconds = 0.2
	if not _require(host.start_activity(config).success, "Host starts the dynamic HUD layout contract"):
		return false
	await process_frame
	var connector = host.get_active_connector()
	var shell = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn").instantiate()
	root.add_child(shell)
	host.set_shared_shell(shell)
	shell.bind_to_host(host)
	shell.refresh_layout(VIEWPORT_SIZE, SAFE_INSETS)
	await process_frame
	var hud: Control = shell.get_node("ActivityStatusHud")
	var home: Control = host.get_home_hold_control()
	var audio: Control = host.get_audio_toggle_control()
	if not _require(is_instance_valid(hud) and hud.visible, "Selected timer HUD is visible for layout checks"):
		return false
	if not _require(_controls_separated(home, audio, hud), "Initial Home/audio/HUD controls do not overlap"):
		return false
	if not _require(connector.request_audio_toggle_edge(MinigameDefinitionType.HomeEdge.TOP), "Audio edge request is accepted"):
		return false
	await create_timer(0.45).timeout
	if not _require(_controls_separated(home, audio, hud), "HUD, Home and audio reflow when audio joins their edge"):
		return false
	if not _require(connector.request_audio_toggle_edge(MinigameDefinitionType.HomeEdge.BOTTOM), "Audio edge can move away from the top HUD"):
		return false
	await create_timer(0.45).timeout
	if not _require(_controls_separated(home, audio, hud), "HUD and Home reflow when audio leaves their edge"):
		return false
	if not _require(connector.request_home_edge(MinigameDefinitionType.HomeEdge.BOTTOM), "Home edge request is accepted"):
		return false
	await create_timer(0.45).timeout
	if not _require(_controls_separated(home, audio, hud), "Home and audio reflow together on the bottom edge"):
		return false
	if not _require(connector.request_status_hud_edge(MinigameDefinitionType.StatusHudEdge.BOTTOM), "HUD edge request is accepted"):
		return false
	await create_timer(0.45).timeout
	if not _require(_controls_separated(home, audio, hud), "Bottom HUD separates and reflows beside Home and audio"):
		return false
	shell.queue_free()
	host.queue_free()
	await process_frame
	return true

func _controls_separated(home: Control, audio: Control, hud: Control) -> bool:
	if not is_instance_valid(home) or not is_instance_valid(audio) or not is_instance_valid(hud):
		return false
	var home_rect := home.get_global_rect()
	var audio_rect := audio.get_global_rect()
	var hud_rect := hud.get_global_rect()
	return not home_rect.intersects(audio_rect) and not home_rect.intersects(hud_rect) and not audio_rect.intersects(hud_rect)

func _expected_control_rect(edge: int, other_edge: int, safe_rect: Rect2, result_layout: bool, is_audio: bool) -> Rect2:
	var shared_edge := edge == other_edge
	var axis_span := CONTROL_SIZE.x * 2.0 + EDGE_GAP if shared_edge and edge in [MinigameDefinitionType.HomeEdge.TOP, MinigameDefinitionType.HomeEdge.BOTTOM] else CONTROL_SIZE.y * 2.0 + EDGE_GAP if shared_edge else 0.0
	match edge:
		MinigameDefinitionType.HomeEdge.RIGHT:
			var x := safe_rect.end.x - CONTROL_SIZE.x - EDGE_MARGIN
			var y := safe_rect.position.y + (safe_rect.size.y - (axis_span if shared_edge else CONTROL_SIZE.y)) * 0.5
			if shared_edge and is_audio:
				y += CONTROL_SIZE.y + EDGE_GAP
			return Rect2(Vector2(x, y), CONTROL_SIZE)
		MinigameDefinitionType.HomeEdge.BOTTOM:
			var inset := RESULT_BOTTOM_INSET if result_layout else EDGE_MARGIN
			var x := safe_rect.position.x + (safe_rect.size.x - (axis_span if shared_edge else CONTROL_SIZE.x)) * 0.5
			if shared_edge and is_audio:
				x += CONTROL_SIZE.x + EDGE_GAP
			return Rect2(Vector2(x, safe_rect.end.y - CONTROL_SIZE.y - inset), CONTROL_SIZE)
		MinigameDefinitionType.HomeEdge.LEFT:
			var x := safe_rect.position.x + EDGE_MARGIN
			var y := safe_rect.position.y + (safe_rect.size.y - (axis_span if shared_edge else CONTROL_SIZE.y)) * 0.5
			if shared_edge and is_audio:
				y += CONTROL_SIZE.y + EDGE_GAP
			return Rect2(Vector2(x, y), CONTROL_SIZE)
		_:
			var inset := RESULT_BOTTOM_INSET if result_layout else EDGE_MARGIN
			var x := safe_rect.position.x + (safe_rect.size.x - (axis_span if shared_edge else CONTROL_SIZE.x)) * 0.5
			if shared_edge and is_audio:
				x += CONTROL_SIZE.x + EDGE_GAP
			return Rect2(Vector2(x, safe_rect.position.y + inset), CONTROL_SIZE)

func _all_edges() -> Array[int]:
	return [
		MinigameDefinitionType.HomeEdge.TOP,
		MinigameDefinitionType.HomeEdge.RIGHT,
		MinigameDefinitionType.HomeEdge.BOTTOM,
		MinigameDefinitionType.HomeEdge.LEFT,
	]

func _config(home_edge: int, audio_edge: int) -> ActivityConfigType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps47-home-audio-edge-%d-%d" % [home_edge, audio_edge]
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.home_edge = home_edge
	definition.audio_toggle_edge = audio_edge
	var config := ActivityConfigType.new()
	config.activity_id = definition.game_id
	config.definition = definition
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _rect_near(actual: Rect2, expected: Rect2, tolerance: float = 0.01) -> bool:
	return absf(actual.position.x - expected.position.x) <= tolerance and absf(actual.position.y - expected.position.y) <= tolerance and absf(actual.size.x - expected.size.x) <= tolerance and absf(actual.size.y - expected.size.y) <= tolerance

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS47_HOME_AUDIO_EDGE_LAYOUT_FAIL: " + message)
		quit(1)
		return false
	return true
