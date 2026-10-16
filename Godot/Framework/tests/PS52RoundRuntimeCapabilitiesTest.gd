extends SceneTree

const HostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const DefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const IndividualResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const MultiplayerResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const EntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _event_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := _start_host(false)
	await process_frame
	var connector = host.get_active_connector()
	_observe_requests(connector)
	if not _require(not connector.notify_points_awarded("P1"), "undeclared reward component rejects its action"):
		return
	if not _require(not connector.request_next_turn() and not connector.set_shared_component_visible(DefinitionType.SharedComponent.CORNER_ACTIONS, true), "undeclared turns and components reject their actions"):
		return
	if not _require(not connector.show_development_notification("Notice") and not connector.request_status_hud_edge(DefinitionType.StatusHudEdge.TOP), "undeclared notices and status HUD reject their actions"):
		return
	if not _require(not connector.lose_life() and not connector.restore_life() and not connector.pause_timer() and not connector.resume_timer() and not connector.reset_timer(), "undeclared resources reject their actions"):
		return
	if not _require(_event_count == 0, "rejected actions emit no runtime requests or resource events"):
		return
	var full_host := _start_host(true)
	await process_frame
	var full = full_host.get_active_connector()
	_observe_requests(full)
	if not _require(not full.show_development_notification("Notice", 0.0) and not full.show_development_notification("Notice", INF) and not full.show_development_notification("  "), "invalid notice content or duration is rejected"):
		return
	if not _require(not full.request_home_edge(-1) and not full.request_status_hud_edge(-1) and not full.set_shared_component_visible(16, true), "unknown positions and component IDs are rejected"):
		return
	if not _require(not full.notify_points_awarded("UNKNOWN") and not full.notify_points_awarded("P2") and not full.notify_points_awarded("P1", 0), "rewards require a present active player and a positive amount"):
		return
	if not _require(not full.lose_life(0) and not full.restore_life(-1) and _event_count == 0, "invalid resource changes do not emit events"):
		return
	if not _require(full.notify_points_awarded("P1") and full.request_next_turn() and full.get_active_player_id() == "P2", "declared reward and turn actions remain available"):
		return
	if not _require(full.request_home_edge(DefinitionType.HomeEdge.RIGHT) and full.request_status_hud_edge(DefinitionType.StatusHudEdge.TOP), "declared positions can change during the round"):
		return
	if not _require(full.set_shared_component_visible(DefinitionType.SharedComponent.CORNER_ACTIONS, false) and full.show_development_notification("Notice", 2.25), "declared components and notices retain their public controls"):
		return
	if not _require(full.get_lives_maximum() == 2 and full.lose_life() and full.get_lives_remaining() == 1 and full.restore_life() and full.get_lives_remaining() == 2, "lives use the declared shared pool"):
		return
	if not _require(full.pause_timer() and not full.pause_timer() and full.resume_timer() and full.reset_timer(false), "timer actions respect running state"):
		return
	if not _require(is_equal_approx(full.get_timer_remaining_seconds(), 20.0), "reset restores the declared duration"):
		return
	if not _require(full.resume_timer() and full.stop_timer() and not full.stop_timer(), "stop returns whether a running timer was stopped"):
		return
	full_host.cancel_activity()
	var stale_notices: Array[String] = []
	full_host.development_notification_shown.connect(func(message): stale_notices.append(message))
	var notice_shell = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn").instantiate()
	root.add_child(notice_shell)
	full_host.set_shared_shell(notice_shell)
	if not _require(stale_notices.is_empty(), "a delayed presentation cannot show a previous round's pending notice"):
		return
	notice_shell.queue_free()
	var individual_host := _start_host(true, true)
	await process_frame
	var individual = individual_host.get_active_connector()
	_observe_requests(individual)
	if not _require(not individual.is_team_mode() and not individual.get_round_context().team_mode, "individual mode never exposes team capabilities"):
		return
	if not _require(not individual.get_round_context().uses_turns and not individual.request_next_turn() and not individual.notify_points_awarded("P1"), "individual mode suppresses turns and multiplayer rewards"):
		return
	if not _require(not individual.set_shared_component_visible(DefinitionType.SharedComponent.PLAYER_CARDS, true) and not individual.set_shared_component_visible(DefinitionType.SharedComponent.CORNER_ACTIONS, true) and _event_count == 0, "individual mode exposes no player cards or corner actions"):
		return
	if not _require(individual.lose_life() and individual.pause_timer() and individual.set_shared_component_visible(DefinitionType.SharedComponent.STATUS_HUD, false), "individual mode retains declared lives, timer and HUD controls"):
		return
	var replaced_host := _start_host(true)
	await process_frame
	var previous = replaced_host.get_active_connector()
	_observe_requests(previous)
	replaced_host.start_activity(_config(true))
	await process_frame
	if not _require(_event_count == 0, "a replaced connector receives no new round resource events"):
		return
	var current = replaced_host.get_active_connector()
	var current_lives: int = current.get_lives_remaining()
	if not _all_runtime_actions_rejected(previous):
		return
	if not _require(_event_count == 0 and current.get_lives_remaining() == current_lives and current.get_active_player_id() == "P1", "late actions cannot mutate the replacement round or emit requests"):
		return
	_observe_requests(individual)
	var null_receipt = individual.call("submit_individual_result", null)
	if not _require(null_receipt != null and not null_receipt.accepted and _event_count == 0, "invalid individual results are rejected without submission events"):
		return
	individual_host.cancel_activity()
	var individual_result := IndividualResultType.new()
	individual_result.passed = true
	var late_receipt = individual.call("submit_individual_result", individual_result)
	if not _require(late_receipt != null and not late_receipt.accepted and _event_count == 0, "cancelled individual rounds reject late completion without events"):
		return
	if not _all_runtime_actions_rejected(individual):
		return
	var valid_individual_host := _start_host(true, true)
	await process_frame
	var valid_individual = valid_individual_host.get_active_connector()
	var approval_receipt = valid_individual.call("submit_individual_result", individual_result)
	if not _require(approval_receipt != null and approval_receipt.accepted and valid_individual_host.get_individual_result().passed, "individual completion returns acceptance and records approval"):
		return
	_observe_requests(valid_individual)
	var repeated_receipt = valid_individual.call("submit_individual_result", individual_result)
	if not _require(repeated_receipt != null and not repeated_receipt.accepted and _event_count == 0, "repeated individual completion cannot emit a second accepted event"):
		return
	if not _require(current.lose_life(2) and current.get_lives_remaining() == 0, "life exhaustion reaches zero"):
		return
	if not _all_runtime_actions_rejected(current):
		return
	if not _require(current.submit_multiplayer_result(_result()).accepted, "resource exhaustion still permits the minigame's final result"):
		return
	_observe_requests(current)
	if not _all_runtime_actions_rejected(current) or not _require(_event_count == 0, "completed rounds reject runtime actions without events"):
		return
	var timer_host := HostType.new()
	root.add_child(timer_host)
	var timer_config := _config(true)
	timer_config.definition.timer_duration_seconds = 0.02
	timer_host.start_activity(timer_config)
	await process_frame
	var timed = timer_host.get_active_connector()
	var expirations: Array[int] = []
	timed.timer_expired.connect(func(): expirations.append(1))
	await create_timer(0.08).timeout
	if not _require(expirations.size() == 1 and is_zero_approx(timed.get_timer_remaining_seconds()), "timer expiration is reported once at zero"):
		return
	if not _all_runtime_actions_rejected(timed) or not _require(timed.submit_multiplayer_result(_result()).accepted, "expired resources freeze actions while allowing the final result"):
		return
	print("PS52_ROUND_RUNTIME_CAPABILITIES_GREEN")
	quit(0)

func _result() -> MultiplayerResultType:
	var result := MultiplayerResultType.new()
	for index in 2:
		var entry := EntryType.new()
		entry.recipient_id = "P%d" % (index + 1)
		entry.points = 4 - index
		result.entries.append(entry)
	return result

func _all_runtime_actions_rejected(connector) -> bool:
	var results := [
		connector.request_next_turn(),
		connector.notify_points_awarded("P1"),
		connector.set_shared_component_visible(DefinitionType.SharedComponent.CORNER_ACTIONS, true),
		connector.show_development_notification("Late"),
		connector.request_home_edge(DefinitionType.HomeEdge.LEFT),
		connector.request_status_hud_edge(DefinitionType.StatusHudEdge.TOP),
		connector.lose_life(),
		connector.restore_life(),
		connector.pause_timer(),
		connector.resume_timer(),
		connector.reset_timer(),
		connector.call("stop_timer"),
	]
	for result in results:
		if not _require(result is bool and not result, "all actions on a closed or replaced round return false"):
			return false
	return true

func _start_host(full: bool, individual: bool = false) -> HostType:
	var host := HostType.new()
	root.add_child(host)
	_require(host.start_activity(_config(full, individual)).success, "Host starts declared capabilities")
	return host

func _config(full: bool, individual: bool = false) -> ConfigType:
	var definition := DefinitionType.new()
	definition.game_id = "ps52-capabilities"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.uses_turns = full
	definition.selected_shared_components = DefinitionType.ALL_SHARED_COMPONENTS if full else 0
	definition.uses_development_notifications = full
	definition.uses_lives = full
	definition.starting_lives = 2
	definition.uses_timer = full
	definition.timer_duration_seconds = 20.0
	var config := ConfigType.new()
	config.activity_id = "ps52-activity"
	config.definition = definition
	if individual:
		config.mode = ConfigType.Mode.INDIVIDUAL
		config.team_mode = true
	for index in (1 if individual else 2):
		var player := PlayerType.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _observe_requests(connector) -> void:
	_event_count = 0
	connector.next_turn_requested.connect(func(): _event_count += 1)
	connector.reward_notification_requested.connect(func(_id, _points): _event_count += 1)
	connector.development_notification_requested.connect(func(_message, _duration): _event_count += 1)
	connector.shared_component_visibility_requested.connect(func(_component, _visible): _event_count += 1)
	connector.home_edge_change_requested.connect(func(_edge): _event_count += 1)
	connector.status_hud_edge_change_requested.connect(func(_edge): _event_count += 1)
	connector.lives_changed.connect(func(_remaining, _maximum): _event_count += 1)
	connector.timer_changed.connect(func(_remaining, _duration): _event_count += 1)
	connector.individual_result_submitted.connect(func(_result): _event_count += 1)

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS52_ROUND_RUNTIME_CAPABILITIES_FAIL: " + message)
		quit(1)
		return false
	return true
