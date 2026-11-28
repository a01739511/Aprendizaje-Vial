extends SceneTree
const Host = preload("res://scripts/game_host.gd")
func _initialize() -> void:
	call_deferred("_run")
func check(value: bool, message: String) -> bool:
	if not value:
		push_error(message)
		quit(1)
	return value
func _run() -> void:
	var host = Host.new()
	root.add_child(host)
	await process_frame
	var msg := {
		"protocol_version": 1, "type": "START", "session_id": "phone-ui",
		"game_id": "memorama", "flow": "MULTIPLAYER", "mode": "NO_TEAMS",
		"level": 1, "difficulty": "default", "seed": 1,
		"current_round": 1, "total_rounds": 1,
		"round_game_ids": ["memorama"],
		"active_players": [
			{"player_id": "P1", "corner": "BOTTOM_RIGHT"},
			{"player_id": "P2", "corner": "TOP_LEFT"},
			{"player_id": "P3", "corner": "TOP_RIGHT"},
			{"player_id": "P4", "corner": "BOTTOM_LEFT"},
		],
	}
	if not check(await host.start_game(msg), "Multiplayer must start"):
		return
	await process_frame
	var shell = host._shared_shell
	shell.refresh_layout(Vector2(1780, 800))
	var home = host._activity_host.get_home_hold_control()
	var audio = shell.get_audio_toggle_control()
	var tablet_home_size: Vector2 = home.size
	var tablet_card_size: Vector2 = shell._active_card_size
	var tablet_home_position: Vector2 = home.position
	var tablet_audio_position: Vector2 = audio.position
	shell.set_phone_layout(true)
	if not check(home.size.x > tablet_home_size.x * 1.4 and audio.size == home.size, "Phone controls must grow together"):
		return
	if not check(shell._active_card_size.x > tablet_card_size.x and shell._active_card_size.y > tablet_card_size.y, "Phone names must grow"):
		return
	if not check(not home.get_rect().intersects(audio.get_rect()), "Home and audio touch regions must not overlap"):
		return
	await create_timer(0.5).timeout
	for id in shell.get_player_card_ids():
		var rect: Rect2 = shell.get_player_card(id).get_rect()
		if not check(Rect2(Vector2.ZERO, shell.size).encloses(rect), "Player card %s must stay in viewport: %s in %s" % [id, rect, shell.size]):
			return
	shell.set_phone_layout(false)
	if not check(home.size == tablet_home_size and shell._active_card_size == tablet_card_size and home.position == tablet_home_position and audio.position == tablet_audio_position, "Tablet geometry must remain unchanged"):
		return
	host.release_scene()
	await process_frame
	msg.session_id = "phone-hud"
	msg.game_id = "puntos-calma"
	msg.flow = "INDIVIDUAL"
	msg.mode = null
	msg.round_game_ids = []
	msg.active_players = [{"player_id": "P1", "corner": "BOTTOM_RIGHT"}]
	if not check(await host.start_game(msg), "Individual game must start"):
		return
	await process_frame
	shell = host._shared_shell
	shell.refresh_layout(Vector2(1780, 800))
	var tablet_hud_scale: Vector2 = shell._status_hud.scale
	shell.set_phone_layout(true)
	if not check(shell._status_hud.scale.x > tablet_hud_scale.x, "Phone timer must grow"):
		return
	shell.set_phone_layout(false)
	if not check(shell._status_hud.scale == tablet_hud_scale, "Tablet timer scale must not change"):
		return
	host.release_scene()
	host.queue_free()
	await process_frame
	print("PHONE_UI_LAYOUT_PASS")
	quit(0)
