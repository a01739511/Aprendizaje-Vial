extends Node2D
class_name GameHost

const GameProtocol = preload("res://scripts/game_protocol.gd")
const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInputType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const MultiplayerShellScene = preload("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")
const MEMORAMA_DEFAULT_CHARACTER_TEXTURE: Texture2D = preload("res://minigames/memorama/assets/art/characters/policia.png")
const TracerScenePath := "res://scenes/Tracer.tscn"
const MINIGAME_CATALOG_PATH := "res://minigames/catalog.json"
const STARTUP_WARMUP_VIEWPORT_SIZE := Vector2i(1280, 800)
const BUILTIN_GAME_REGISTRY := {
	"cruza-calle": {"scene_path": TracerScenePath, "cup_enabled": false, "individual_enabled": true, "min_players": 1, "max_players": 1, "team_mode_enabled": false, "shared_components": []},
	"puntos-calma": {"scene_path": TracerScenePath, "cup_enabled": false, "individual_enabled": true, "min_players": 1, "max_players": 1, "team_mode_enabled": false, "shared_components": []},
	"tracer": {"scene_path": TracerScenePath, "cup_enabled": true, "individual_enabled": true, "min_players": 2, "max_players": 4, "team_mode_enabled": true, "shared_components": []},
}

signal protocol_message(message: Dictionary)

var _activity_host: ActivityHostType
var _visual_layer: CanvasLayer
var _shared_shell: Control
var _result_view: Control
var _active_session_id := ""
var _active_game_id := ""
var _active_flow := ""
var _game_scene_registry: Dictionary = {}
var _round_game_ids: Array[String] = []
var _team_mode := false
var _terminal_emitted := false
var _android_plugin = null
var _android_host_ready_sent := false
var _app_audio_enabled := true
var _last_rendered_frame_report_msec := 0
var _scene_preload_queue: Array[String] = []
var _pending_scene_preload := ""
var _preloaded_scenes: Dictionary = {}
var _scene_preload_errors: Dictionary = {}
var _scene_preloads_complete := false
var _scene_warmups_started := false
var _scene_warmups_complete := false
var _scene_warmups_cancelled := false
var _active_warmup_surface: SubViewportContainer

func _ready() -> void:
	RenderingServer.frame_post_draw.connect(_on_render_frame_post_draw)
	_game_scene_registry = _load_game_scene_registry()
	_queue_catalog_scene_preloads()

func _exit_tree() -> void:
	if RenderingServer.frame_post_draw.is_connected(_on_render_frame_post_draw):
		RenderingServer.frame_post_draw.disconnect(_on_render_frame_post_draw)

func _process(_delta: float) -> void:
	_connect_android_plugin()
	_poll_scene_preloads()
	if _pending_scene_preload.is_empty() and not _scene_preloads_complete:
		_start_next_scene_preload()

func _on_render_frame_post_draw() -> void:
	var now := Time.get_ticks_msec()
	if now - _last_rendered_frame_report_msec < 1000:
		return
	_last_rendered_frame_report_msec = now
	if _android_plugin != null:
		_android_plugin.reportRenderedFrame()

## Receives the complete platform selection once, then delegates every round to ActivityHost.
func start_game(start_message: Dictionary) -> bool:
	if _active_session_id == str(start_message.get("session_id", "")) and _activity_host != null:
		return true
	if not _is_valid_start(start_message):
		_emit_error(
			str(start_message.get("session_id", "unknown")),
			str(start_message.get("game_id", "unknown")),
			"Invalid START message"
		)
		return false
	_refresh_audio_enabled_from_platform()

	_release_activity()
	_active_session_id = str(start_message["session_id"])
	_active_game_id = str(start_message["game_id"])
	_active_flow = str(start_message["flow"])
	_round_game_ids = _read_round_game_ids(start_message)
	_team_mode = _active_flow == "MULTIPLAYER" and str(start_message.get("mode", "")) == "TEAMS"
	_terminal_emitted = false
	_cancel_scene_warmups()
	Engine.max_fps = 60

	var config := _build_activity_config(start_message)
	if config == null:
		_emit_error(_active_session_id, _active_game_id, "START contains an unsupported roster or game selection")
		return false

	_activity_host = ActivityHostType.new()
	_activity_host.name = "ActivityHost"
	add_child(_activity_host)
	_visual_layer = CanvasLayer.new()
	_visual_layer.name = "SharedVisualLayer"
	_visual_layer.layer = 3
	add_child(_visual_layer)
	_shared_shell = MultiplayerShellScene.instantiate() as Control
	_shared_shell.name = "SharedMinigameShell"
	_visual_layer.add_child(_shared_shell)
	_activity_host.set_shared_shell(_shared_shell)
	if _shared_shell.has_signal("audio_enabled_requested"):
		_shared_shell.connect("audio_enabled_requested", Callable(self, "_on_shared_audio_enabled_requested"))
	_activity_host.activity_completed.connect(_on_activity_completed)
	_activity_host.individual_level_completed.connect(_on_individual_level_completed)
	_activity_host.activity_cancelled.connect(_on_activity_cancelled)
	_activity_host.home_requested.connect(_on_home_requested)
	var start_result = _activity_host.start_activity(config)
	if not start_result.success:
		var diagnostic := str(start_result.message)
		_emit_error(_active_session_id, _active_game_id, diagnostic)
		return false
	_shared_shell.bind_to_host(_activity_host)
	_shared_shell.set_audio_enabled(_app_audio_enabled)
	queue_redraw()
	return true

## Android cancellation enters the same ActivityHost boundary as the shared Home control.
func cancel_game(session_id: String) -> bool:
	if _terminal_emitted or session_id != _active_session_id or _activity_host == null:
		return false
	if _activity_host.is_activity_complete():
		_release_activity()
		return true
	var cancel_result = _activity_host.cancel_activity()
	if cancel_result.success:
		return true
	return false

func release_scene() -> void:
	_release_activity()

func _build_activity_config(start_message: Dictionary) -> ActivityConfigType:
	var definitions: Array[MinigameDefinitionType] = []
	for selected_game_id in _round_game_ids:
		var registration: Dictionary = _game_scene_registry.get(selected_game_id, {})
		var scene_path := str(registration.get("scene_path", ""))
		if scene_path.is_empty():
			return null
		var scene := _preloaded_scenes.get(scene_path) as PackedScene
		if scene == null:
			return null
		var definition := MinigameDefinitionType.new()
		definition.game_id = selected_game_id
		definition.scene = scene
		definition.uses_turns = bool(registration.get("uses_turns", false))
		definition.home_edge = int(registration.get("home_edge", MinigameDefinitionType.HomeEdge.TOP))
		definition.audio_toggle_edge = int(registration.get("audio_toggle_edge", MinigameDefinitionType.HomeEdge.RIGHT))
		definition.status_hud_edge = int(registration.get("status_hud_edge", MinigameDefinitionType.StatusHudEdge.BOTTOM))
		definition.selected_shared_components = int(registration.get("selected_shared_components", 0))
		definition.uses_development_notifications = bool(registration.get("uses_development_notifications", false))
		definition.uses_lives = bool(registration.get("uses_lives", false))
		definition.starting_lives = int(registration.get("starting_lives", definition.starting_lives))
		definition.uses_timer = bool(registration.get("uses_timer", false))
		definition.timer_duration_seconds = float(registration.get("timer_duration_seconds", definition.timer_duration_seconds))
		definition.development_principle = str(registration.get("development_principle", ""))
		definitions.append(definition)
	if definitions.is_empty():
		return null

	var config := ActivityConfigType.new()
	config.activity_id = _active_session_id
	config.definition = definitions[0]
	config.rounds = definitions
	config.round_index = 0
	config.total_rounds = definitions.size()
	config.level = int(start_message.get("level", 1))
	config.difficulty = str(start_message.get("difficulty", "default"))
	config.activity_seed = int(start_message.get("seed", 0))
	config.place_id = str(start_message.get("place_id", ""))
	if "memorama" in _round_game_ids:
		config.shared_character_texture = MEMORAMA_DEFAULT_CHARACTER_TEXTURE
	config.team_mode = _team_mode
	config.mode = ActivityConfigType.Mode.MULTIPLAYER if _active_flow == "MULTIPLAYER" else ActivityConfigType.Mode.INDIVIDUAL

	var player_inputs: Array[PlayerInputType] = []
	var active_players: Variant = start_message.get("active_players", [])
	if not active_players is Array:
		return null
	for player_index in active_players.size():
		var platform_player: Variant = active_players[player_index]
		if not platform_player is Dictionary:
			return null
		var player := PlayerInputType.new()
		player.player_id = str(platform_player.get("player_id", ""))
		var fallback_player_name := "Jugador %d" % (player_index + 1)
		var requested_player_name := str(platform_player.get("display_name", fallback_player_name)).strip_edges()
		player.player_name = requested_player_name if not requested_player_name.is_empty() else fallback_player_name
		var seat := _framework_seat(str(platform_player.get("corner", "")))
		if _active_flow == "MULTIPLAYER" and seat == ActivityConfigType.Seat.INVALID:
			return null
		player.seat = seat
		if _team_mode:
			player.team = _framework_team(str(platform_player.get("team_id", "")))
			if player.team == ActivityConfigType.Team.NONE:
				return null
		player_inputs.append(player)

	if _active_flow == "MULTIPLAYER":
		if not config.set_player_roster(player_inputs):
			return null
		config.team_mode = _team_mode
		config.mode = ActivityConfigType.Mode.MULTIPLAYER
	else:
		if _round_game_ids.size() != 1 or not config.set_individual_roster(player_inputs):
			return null
		config.mode = ActivityConfigType.Mode.INDIVIDUAL
	return config

func _framework_seat(corner: String) -> int:
	match corner:
		"BOTTOM_RIGHT":
			return ActivityConfigType.Seat.BOTTOM_RIGHT
		"BOTTOM_LEFT":
			return ActivityConfigType.Seat.BOTTOM_LEFT
		"TOP_LEFT":
			return ActivityConfigType.Seat.TOP_LEFT
		"TOP_RIGHT":
			return ActivityConfigType.Seat.TOP_RIGHT
	return ActivityConfigType.Seat.INVALID

func _framework_team(team_id: String) -> int:
	match team_id:
		"left":
			return ActivityConfigType.Team.LEFT
		"right":
			return ActivityConfigType.Team.RIGHT
	return ActivityConfigType.Team.NONE

func _read_round_game_ids(start_message: Dictionary) -> Array[String]:
	var ordered_ids: Array[String] = []
	var raw_ids: Variant = start_message.get("round_game_ids", [])
	if _active_flow == "MULTIPLAYER":
		if not raw_ids is Array:
			return ordered_ids
		for item in raw_ids:
			ordered_ids.append(str(item))
	else:
		ordered_ids.append(_active_game_id)
	return ordered_ids

func _on_activity_completed(_final_scores) -> void:
	if _active_flow != "MULTIPLAYER" or _terminal_emitted:
		return
	_result_view = _activity_host.create_podium_view()
	if _result_view == null:
		_emit_error(_active_session_id, _active_game_id, "Framework did not create the final podium")
		return
	_result_view.name = "SharedFinalPodium"
	_visual_layer.add_child(_result_view)

func _on_individual_level_completed(_result) -> void:
	if _active_flow != "INDIVIDUAL" or _terminal_emitted:
		return
	call_deferred("_present_individual_result")

func _present_individual_result() -> void:
	if _active_flow != "INDIVIDUAL" or _terminal_emitted or not is_instance_valid(_activity_host):
		return
	_result_view = _activity_host.create_individual_result_view()
	if _result_view == null:
		_emit_error(_active_session_id, _active_game_id, "Framework did not create the individual result view")
		return
	_result_view.name = "SharedIndividualResult"
	_result_view.z_index = 4096
	_result_view.z_as_relative = false
	_visual_layer.add_child(_result_view)

func _on_activity_cancelled() -> void:
	if _terminal_emitted:
		return
	_emit_terminal(GameProtocol.CANCELLED, {"points": {}})

func _on_home_requested() -> void:
	if _terminal_emitted or _activity_host == null or not _activity_host.is_activity_complete():
		return
	if _active_flow == "INDIVIDUAL":
		var individual_result = _activity_host.get_individual_result()
		if individual_result == null:
			_emit_error(_active_session_id, _active_game_id, "Framework individual result is missing")
			return
		_emit_terminal(GameProtocol.COMPLETED, {"points": {}, "passed": individual_result.passed})
		return

	var scoreboard = _activity_host.get_accumulated_scores()
	var podium = _activity_host.get_podium()
	if scoreboard == null or podium == null or podium.entries.is_empty():
		_emit_error(_active_session_id, _active_game_id, "Framework final scores or podium are missing")
		return
	var points: Dictionary = {}
	for total in scoreboard.totals:
		var recipient_id := _platform_recipient_id(total.recipient_id)
		if recipient_id.is_empty() or points.has(recipient_id):
			_emit_error(_active_session_id, _active_game_id, "Framework returned an invalid score recipient")
			return
		points[recipient_id] = total.points
	var podium_entries: Array[Dictionary] = []
	for entry in podium.entries:
		var recipient_id := _platform_recipient_id(entry.recipient_id)
		if recipient_id.is_empty():
			_emit_error(_active_session_id, _active_game_id, "Framework returned an invalid podium recipient")
			return
		podium_entries.append({
			"recipient_id": recipient_id,
			"display_name": entry.display_name,
			"points": entry.points,
			"rank": entry.rank,
			"is_team": entry.is_team,
			"member_ids": entry.member_ids.duplicate(),
			"member_names": entry.member_names.duplicate(),
		})
	_emit_terminal(GameProtocol.COMPLETED, {
		"points": points,
		"completed_game_ids": _round_game_ids.duplicate(),
		"podium": podium_entries,
	})

func _platform_recipient_id(recipient_id: String) -> String:
	if not _team_mode:
		return recipient_id
	if recipient_id == ActivityConfigType.TEAM_RECIPIENT_LEFT_ID:
		return "left"
	if recipient_id == ActivityConfigType.TEAM_RECIPIENT_RIGHT_ID:
		return "right"
	return ""

func _emit_terminal(message_type: String, result_fields: Dictionary) -> void:
	if _terminal_emitted:
		return
	_terminal_emitted = true
	var message := {
		"protocol_version": GameProtocol.VERSION,
		"type": message_type,
		"session_id": _active_session_id,
		"game_id": _active_game_id,
	}
	for key in result_fields:
		message[key] = result_fields[key]
	protocol_message.emit(message)
	_publish_to_android(message)
	_release_activity()

func _emit_error(session_id: String, game_id: String, message: String) -> void:
	if _terminal_emitted:
		return
	_terminal_emitted = true
	var error_message := {
		"protocol_version": GameProtocol.VERSION,
		"type": GameProtocol.ERROR,
		"session_id": session_id,
		"game_id": game_id,
		"points": {},
		"error_message": message,
	}
	protocol_message.emit(error_message)
	_publish_to_android(error_message)
	_release_activity()

func _release_activity() -> void:
	if is_instance_valid(_activity_host):
		_activity_host.queue_free()
	if is_instance_valid(_visual_layer):
		_visual_layer.queue_free()
	_activity_host = null
	_visual_layer = null
	_shared_shell = null
	_result_view = null
	_active_session_id = ""
	_active_game_id = ""
	_active_flow = ""
	_round_game_ids.clear()
	_team_mode = false
	_terminal_emitted = false
	Engine.max_fps = 5
	queue_redraw()

func _connect_android_plugin() -> void:
	if _android_plugin != null:
		return
	if not Engine.has_singleton("AprendizajeVialProtocol"):
		return
	var candidate = Engine.get_singleton("AprendizajeVialProtocol")
	if candidate == null:
		return
	_android_plugin = candidate
	_android_plugin.connect("start_game", Callable(self, "_on_android_start"))
	_android_plugin.connect("cancel_game", Callable(self, "_on_android_cancel"))
	if _android_plugin.has_signal("audio_enabled_changed"):
		_android_plugin.connect("audio_enabled_changed", Callable(self, "_on_android_audio_enabled_changed"))
	_app_audio_enabled = _android_plugin.getAudioEnabled()
	_notify_android_host_ready_if_prepared()

func _on_android_audio_enabled_changed(enabled: bool) -> void:
	_app_audio_enabled = enabled
	if is_instance_valid(_shared_shell) and _shared_shell.has_method("set_audio_enabled"):
		_shared_shell.set_audio_enabled(enabled)

func _refresh_audio_enabled_from_platform() -> void:
	if _android_plugin != null:
		_on_android_audio_enabled_changed(_android_plugin.getAudioEnabled())

func _on_shared_audio_enabled_requested(enabled: bool) -> void:
	if _android_plugin != null:
		_android_plugin.requestAudioEnabled(enabled)

func _queue_catalog_scene_preloads() -> void:
	var unique_paths: Dictionary = {}
	for registration_value in _game_scene_registry.values():
		if not registration_value is Dictionary:
			continue
		var scene_path := str(registration_value.get("scene_path", ""))
		if scene_path.is_empty() or unique_paths.has(scene_path):
			continue
		unique_paths[scene_path] = true
		_scene_preload_queue.append(scene_path)
	_scene_preloads_complete = _scene_preload_queue.is_empty()
	if _scene_preloads_complete:
		_start_catalog_scene_warmups()
	else:
		_start_next_scene_preload()

func _start_next_scene_preload() -> void:
	if _scene_preloads_complete or not _pending_scene_preload.is_empty():
		return
	if _scene_preload_queue.is_empty():
		_scene_preloads_complete = true
		_start_catalog_scene_warmups()
		return
	_pending_scene_preload = _scene_preload_queue.pop_front()
	var request_error := ResourceLoader.load_threaded_request(
		_pending_scene_preload,
		"PackedScene",
		false
	)
	if request_error != OK and request_error != ERR_BUSY:
		_scene_preload_errors[_pending_scene_preload] = "request error %s" % request_error
		push_error("Could not preload minigame scene %s (error %s)" % [
			_pending_scene_preload,
			request_error
		])
		_pending_scene_preload = ""

func _poll_scene_preloads() -> void:
	if _pending_scene_preload.is_empty():
		return
	var status := ResourceLoader.load_threaded_get_status(_pending_scene_preload)
	if status == ResourceLoader.THREAD_LOAD_IN_PROGRESS:
		return
	if status == ResourceLoader.THREAD_LOAD_LOADED:
		var loaded_resource := ResourceLoader.load_threaded_get(_pending_scene_preload)
		if loaded_resource is PackedScene:
			_preloaded_scenes[_pending_scene_preload] = loaded_resource
		else:
			_scene_preload_errors[_pending_scene_preload] = "resource is not a PackedScene"
			push_error("Preloaded minigame resource is not a PackedScene: %s" % _pending_scene_preload)
	else:
		_scene_preload_errors[_pending_scene_preload] = "threaded load status %s" % status
		push_error("Could not preload minigame scene %s (status %s)" % [
			_pending_scene_preload,
			status
		])
	_pending_scene_preload = ""

## Renders each imported game's initial presentation off-screen before Android
## receives hostReady. No ActivityHost or round context exists during this pass.
func _start_catalog_scene_warmups() -> void:
	if _scene_warmups_started:
		return
	_scene_warmups_started = true
	call_deferred("_warm_catalog_scenes")

func _warm_catalog_scenes() -> void:
	var warmed_paths: Dictionary = {}
	for registration_value in _game_scene_registry.values():
		if _scene_warmups_cancelled:
			break
		if not registration_value is Dictionary:
			continue
		var scene_path := str(registration_value.get("scene_path", ""))
		if scene_path.is_empty() or warmed_paths.has(scene_path):
			continue
		warmed_paths[scene_path] = true
		var packed_scene := _preloaded_scenes.get(scene_path) as PackedScene
		if packed_scene == null:
			continue
		await _warm_catalog_scene(scene_path, packed_scene)
	_scene_warmups_complete = true
	_notify_android_host_ready_if_prepared()

func _warm_catalog_scene(scene_path: String, packed_scene: PackedScene) -> void:
	var surface := SubViewportContainer.new()
	surface.name = "StartupWarmupSurface"
	surface.mouse_filter = Control.MOUSE_FILTER_IGNORE
	surface.stretch = true
	surface.size = Vector2(STARTUP_WARMUP_VIEWPORT_SIZE)
	var viewport := SubViewport.new()
	viewport.name = "StartupWarmupViewport"
	viewport.size = STARTUP_WARMUP_VIEWPORT_SIZE
	viewport.gui_disable_input = true
	viewport.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	surface.add_child(viewport)
	add_child(surface)
	_active_warmup_surface = surface

	var instance := packed_scene.instantiate()
	if instance == null:
		push_warning("Could not instantiate minigame scene for warmup: %s" % scene_path)
		surface.free()
		_active_warmup_surface = null
		return
	instance.name = "StartupWarmup_" + scene_path.get_file().get_basename()
	# Minigames use this to skip side effects such as music during off-screen warmup.
	instance.set_meta("vial_startup_warmup", true)
	viewport.add_child(instance)
	if instance.has_method("warmup"):
		instance.call("warmup")
	await RenderingServer.frame_post_draw
	if not _scene_warmups_cancelled:
		await RenderingServer.frame_post_draw
	if is_instance_valid(surface):
		surface.free()
	_active_warmup_surface = null

func _cancel_scene_warmups() -> void:
	_scene_warmups_cancelled = true
	if is_instance_valid(_active_warmup_surface):
		_active_warmup_surface.free()
	_active_warmup_surface = null

func _notify_android_host_ready_if_prepared() -> void:
	if _android_plugin == null or _android_host_ready_sent:
		return
	if not _scene_preloads_complete or not _scene_warmups_complete:
		return
	_android_host_ready_sent = true
	_android_plugin.hostReady()

func _on_android_start(start_message: Dictionary) -> void:
	start_game(start_message)

func _on_android_cancel(session_id: String) -> void:
	cancel_game(session_id)

func _publish_to_android(message: Dictionary) -> void:
	# Godot Android runtime plugin methods are callable even when has_method() returns false.
	if _android_plugin != null:
		_android_plugin.publishResult(message)

func _is_valid_start(message: Dictionary) -> bool:
	if int(message.get("protocol_version", -1)) != GameProtocol.VERSION:
		return false
	if str(message.get("type", "")) != GameProtocol.START:
		return false
	if str(message.get("session_id", "")).is_empty():
		return false
	var game_id := str(message.get("game_id", ""))
	var flow := str(message.get("flow", ""))
	if flow not in ["INDIVIDUAL", "MULTIPLAYER"]:
		return false
	var active_players: Variant = message.get("active_players", [])
	if not active_players is Array:
		return false
	var player_count: int = active_players.size()
	var raw_mode: Variant = message.get("mode", null)
	var team_mode := flow == "MULTIPLAYER" and str(raw_mode) == "TEAMS"
	if flow == "INDIVIDUAL":
		if raw_mode != null or player_count != 1:
			return false
	else:
		if not (str(raw_mode) in ["NO_TEAMS", "TEAMS"]) or not (player_count in range(2, 5)):
			return false
	if not _is_game_enabled_for_flow(game_id, flow, player_count, team_mode):
		return false
	var round_ids := _read_round_game_ids_for_validation(message, flow, game_id)
	if round_ids.is_empty() or round_ids.size() != int(message.get("total_rounds", 0)):
		return false
	if round_ids[0] != game_id:
		return false
	var seen_ids: Dictionary = {}
	for round_id in round_ids:
		if not _is_game_enabled_for_flow(round_id, flow, player_count, team_mode) or seen_ids.has(round_id):
			return false
		seen_ids[round_id] = true
	if flow == "INDIVIDUAL":
		return round_ids.size() == 1 and message.get("mode") == null and int(message.get("current_round", 0)) == 1
	if int(message.get("current_round", 0)) != 1:
		return false
	return true

func _is_game_enabled_for_flow(game_id: String, flow: String, player_count: int, team_mode: bool) -> bool:
	var registration: Dictionary = _game_scene_registry.get(game_id, {})
	if registration.is_empty():
		return false
	if flow == "MULTIPLAYER":
		var minimum_players := int(registration.get("min_players", 2))
		var maximum_players := int(registration.get("max_players", 4))
		var supports_player_count := player_count >= minimum_players and player_count <= maximum_players
		var supports_team_mode := not team_mode or bool(registration.get("team_mode_enabled", true))
		return bool(registration.get("cup_enabled", false)) and supports_player_count and supports_team_mode
	return bool(registration.get("individual_enabled", false)) and player_count == 1

func _load_game_scene_registry() -> Dictionary:
	var registry: Dictionary = BUILTIN_GAME_REGISTRY.duplicate(true)
	if not FileAccess.file_exists(MINIGAME_CATALOG_PATH):
		push_error("Minigame catalog is missing: %s" % MINIGAME_CATALOG_PATH)
		return registry
	var catalog_value: Variant = JSON.parse_string(FileAccess.get_file_as_string(MINIGAME_CATALOG_PATH))
	if not catalog_value is Dictionary or not catalog_value.get("games", []) is Array:
		push_error("Minigame catalog has an invalid structure: %s" % MINIGAME_CATALOG_PATH)
		return registry
	var seen_ids: Dictionary = {}
	for entry_value in catalog_value.get("games", []):
		if not entry_value is Dictionary:
			push_error("Minigame catalog contains a non-object entry")
			continue
		var game_id := str(entry_value.get("id", ""))
		var scene_path := str(entry_value.get("scene_path", ""))
		if game_id.is_empty() or not scene_path.begins_with("res://") or not scene_path.ends_with(".tscn"):
			push_error("Minigame catalog contains an invalid ID or scene path: %s" % game_id)
			continue
		if seen_ids.has(game_id):
			push_error("Minigame catalog contains a duplicated ID: %s" % game_id)
			continue
		seen_ids[game_id] = true
		var cup_enabled := bool(entry_value.get("cup_enabled", false))
		var individual_enabled := bool(entry_value.get("individual_enabled", false))
		if not cup_enabled and not individual_enabled:
			continue
		var minimum_players := int(entry_value.get("min_players", 2))
		var maximum_players := int(entry_value.get("max_players", 4))
		if minimum_players < 1 or maximum_players > 4 or minimum_players > maximum_players:
			push_error("Minigame catalog contains an invalid player range for: %s" % game_id)
			continue
		if cup_enabled and minimum_players < 2:
			push_error("Cup minigames require at least two players: %s" % game_id)
			continue
		registry[game_id] = {
			"scene_path": scene_path,
			"cup_enabled": cup_enabled,
			"individual_enabled": individual_enabled,
			"uses_turns": bool(entry_value.get("uses_turns", false)),
			"home_edge": _home_edge_value(entry_value.get("home_edge", "TOP"), game_id),
			"audio_toggle_edge": _home_edge_value(entry_value.get("audio_toggle_edge", "RIGHT"), game_id),
			"status_hud_edge": _status_hud_edge_value(entry_value.get("status_hud_edge", "BOTTOM"), game_id),
			"selected_shared_components": _shared_component_mask(entry_value.get("shared_components", []), game_id),
			"uses_development_notifications": bool(entry_value.get("uses_development_notifications", false)),
			"uses_lives": bool(entry_value.get("uses_lives", false)),
			"starting_lives": int(entry_value.get("starting_lives", 3)),
			"uses_timer": bool(entry_value.get("uses_timer", false)),
			"timer_duration_seconds": float(entry_value.get("timer_duration_seconds", 60.0)),
			"development_principle": str(entry_value.get("development_principle", "")),
			"min_players": minimum_players,
			"max_players": maximum_players,
			"team_mode_enabled": bool(entry_value.get("team_mode_enabled", true)),
		}
	return registry

func _home_edge_value(edge_value: Variant, game_id: String) -> int:
	match str(edge_value).strip_edges().to_upper():
		"TOP":
			return MinigameDefinitionType.HomeEdge.TOP
		"RIGHT":
			return MinigameDefinitionType.HomeEdge.RIGHT
		"BOTTOM":
			return MinigameDefinitionType.HomeEdge.BOTTOM
		"LEFT":
			return MinigameDefinitionType.HomeEdge.LEFT
		_:
			push_error("Minigame catalog contains an invalid home_edge for %s: %s" % [game_id, edge_value])
			return MinigameDefinitionType.HomeEdge.TOP

func _status_hud_edge_value(edge_value: Variant, game_id: String) -> int:
	match str(edge_value).strip_edges().to_upper():
		"TOP":
			return MinigameDefinitionType.StatusHudEdge.TOP
		"BOTTOM":
			return MinigameDefinitionType.StatusHudEdge.BOTTOM
		_:
			push_error("Minigame catalog contains an invalid status_hud_edge for %s: %s" % [game_id, edge_value])
			return MinigameDefinitionType.StatusHudEdge.BOTTOM

func _shared_component_mask(component_names: Variant, game_id: String) -> int:
	if not component_names is Array:
		push_error("Minigame shared_components must be an array: %s" % game_id)
		return 0
	var component_flags := {
		"player_cards": MinigameDefinitionType.SharedComponent.PLAYER_CARDS,
		"corner_actions": MinigameDefinitionType.SharedComponent.CORNER_ACTIONS,
		"reward_characters": MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS,
		"status_hud": MinigameDefinitionType.SharedComponent.STATUS_HUD,
	}
	var mask := 0
	for component_name in component_names:
		var key := str(component_name).strip_edges().to_lower()
		if not component_flags.has(key):
			push_error("Minigame catalog declares an unknown shared component '%s': %s" % [key, game_id])
			continue
		mask |= int(component_flags[key])
	return mask

func _read_round_game_ids_for_validation(message: Dictionary, flow: String, game_id: String) -> Array[String]:
	var ids: Array[String] = []
	if flow == "INDIVIDUAL":
		ids.append(game_id)
		return ids
	var raw_ids: Variant = message.get("round_game_ids", [])
	if not raw_ids is Array:
		return ids
	for item in raw_ids:
		ids.append(str(item))
	return ids
