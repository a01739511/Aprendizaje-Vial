extends SceneTree

const Host = preload("res://scripts/game_host.gd")
const RoundResult = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntry = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

func _initialize() -> void:
	call_deferred("_run")

func _check(condition: bool, message: String) -> bool:
	if not condition:
		push_error(message)
		quit(1)
	return condition

func _run() -> void:
	var host = Host.new()
	root.add_child(host)
	await process_frame
	var payload := {
		"protocol_version": 1, "type": "START", "session_id": "lazy-test",
		"game_id": "memorama", "flow": "MULTIPLAYER", "mode": "NO_TEAMS",
		"level": 1, "difficulty": "default", "seed": 1,
		"current_round": 1, "total_rounds": 2,
		"round_game_ids": ["memorama", "carrera-reacciones"],
		"active_players": [
			{"player_id": "P1", "corner": "BOTTOM_RIGHT"},
			{"player_id": "P2", "corner": "TOP_LEFT"},
		],
	}
	if not _check(await host.start_game(payload), "First game must start"):
		return
	await process_frame
	await process_frame
	var activity = host._activity_host
	var config = activity._session.config
	if not _check(config.rounds[0].scene != null, "Current scene must be loaded"):
		return
	if not _check(config.rounds[1].scene == null, "Later scene must not load at start"):
		return
	var result := RoundResult.new()
	for id in ["P1", "P2"]:
		var entry := ScoreEntry.new()
		entry.recipient_id = id
		entry.points = 2
		result.entries.append(entry)
	var receipt = activity.get_active_connector().submit_multiplayer_result(result)
	if not _check(receipt.accepted, "First round result must be accepted"):
		return
	var deadline := Time.get_ticks_msec() + 20000
	while activity._session.round_index == 0 and Time.get_ticks_msec() < deadline:
		await process_frame
	if not _check(activity._session.round_index == 1, "Recap must advance to the next game"):
		return
	if not _check(config.rounds[0].scene == null and config.rounds[1].scene != null, "Previous scene must be released"):
		return
	var last_scene_ref = weakref(config.rounds[1].scene)
	config = null
	host.release_scene()
	await process_frame
	await process_frame
	if not _check(last_scene_ref.get_ref() == null, "Released scene must not be retained by the host"):
		return
	if not _check(host._activity_host == null and host._active_session_id.is_empty(), "Release must clear session"):
		return
	payload.session_id = "cancelled-load"
	host.start_game(payload)
	if not _check(host.cancel_game("cancelled-load"), "Loading session must be cancellable"):
		return
	payload.session_id = "replacement-load"
	if not _check(await host.start_game(payload), "A replacement session must start after cancellation"):
		return
	await create_timer(1.0).timeout
	if not _check(host._active_session_id == "replacement-load" and host._activity_host != null, "Cancelled load must not replace the new session"):
		return
	host.release_scene()
	host.queue_free()
	await process_frame
	await create_timer(1.0).timeout
	print("Deferred round loading and release: PASS")
	quit(0)
