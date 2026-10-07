extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	if not _require(host_probe.has_signal("reward_points_assigned"), "Host exposes reward assignment signal"):
		host_probe.free()
		return
	host_probe.free()
	var reward_script = load("res://addons/vial_minigame_framework/ui/reward_character_effect.gd")
	if not _require(reward_script != null, "reward effect script exists"):
		return
	var reward_probe = reward_script.new()
	if not _require(reward_probe.has_method("get_character_texture"), "reward effect exposes character texture"):
		reward_probe.free()
		return
	if not _require(reward_probe.has_method("bind_to_host"), "reward effect binds to Host"):
		reward_probe.free()
		return
	reward_probe.free()
	if not await _run_texture_resolution():
		return
	if not await _run_team_assignments():
		return
	if not await _run_no_texture_result():
		return
	print("PS32_REWARD_TEXTURE_RESOLUTION_GREEN")
	quit(0)

func _run_texture_resolution() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var texture_one := _texture(Color("#e85d75"))
	var texture_two := _texture(Color("#54a8e8"))
	var shared_texture := _texture(Color("#57c785"))
	var config := _config("ps32-textures", 3, shared_texture)
	config.player_inputs[0].character_texture = texture_one
	config.player_inputs[1].character_texture = texture_two
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts texture activity"):
		return false
	await process_frame
	if not _require(host.get_player_character_texture("P1") == texture_one, "Host resolves P1 texture"):
		return false
	if not _require(host.get_player_character_texture("P2") == texture_two, "Host resolves P2 texture"):
		return false
	if not _require(host.get_player_character_texture("P3") == shared_texture, "Host resolves shared fallback texture"):
		return false
	var reward_scene = load("res://addons/vial_minigame_framework/ui/reward_character_effect.tscn")
	var reward_one = reward_scene.instantiate()
	var reward_two = reward_scene.instantiate()
	var reward_three = reward_scene.instantiate()
	for reward in [reward_one, reward_two, reward_three]:
		reward.transition_duration = 0.08
		reward.hold_duration = 0.08
		root.add_child(reward)
	reward_one.bind_to_host(host, "P1")
	reward_two.bind_to_host(host, "P2")
	reward_three.bind_to_host(host, "P3")
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2", "P3"], [2, 3, 4]))
	if not _require(reward_one.get_character_texture() == texture_one, "reward effect uses P1 texture"):
		return false
	if not _require(reward_two.get_character_texture() == texture_two, "reward effect uses P2 texture"):
		return false
	if not _require(reward_three.get_character_texture() == shared_texture, "reward effect uses shared fallback texture"):
		return false
	for reward in [reward_one, reward_two, reward_three]:
		if not _require(reward.is_reward_active(), "positive assignment starts reward cycle"):
			return false
		if not _require(reward.is_character_visible(), "assigned character is visible"):
			return false
		if not _require(reward.clip_contents, "reward effect clips slide at card boundary"):
			return false
		if not _require(reward.get_node("Character").modulate.a == 1.0, "reward slide does not fade"):
			return false
		if not _require(reward.get_character_position() == reward.slide_offset, "reward starts outside the clipped card"):
			return false
	var scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 2 and scores.get_total("P2").points == 3 and scores.get_total("P3").points == 4, "Host applies player scores before reward cycle"):
		return false
	await create_timer(0.4).timeout
	for reward in [reward_one, reward_two, reward_three]:
		if not _require(not reward.is_reward_active() and not reward.is_character_visible(), "reward cycle slides out and finishes"):
			return false
		if not _require(reward.get_character_position() == reward.slide_offset, "reward finishes outside the clipped card"):
			return false
	return true

func _run_team_assignments() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var texture_one := _texture(Color("#e85d75"))
	var texture_four := _texture(Color("#54a8e8"))
	var shared_texture := _texture(Color("#57c785"))
	var config := _config("ps32-teams", 4, shared_texture, true)
	config.player_inputs[0].character_texture = texture_one
	config.player_inputs[3].character_texture = texture_four
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts team reward activity"):
		return false
	await process_frame
	var reward_scene = load("res://addons/vial_minigame_framework/ui/reward_character_effect.tscn")
	var rewards = []
	for player_id in ["P1", "P2", "P3", "P4"]:
		var reward = reward_scene.instantiate()
		reward.transition_duration = 0.08
		reward.hold_duration = 0.08
		root.add_child(reward)
		reward.bind_to_host(host, player_id)
		rewards.append(reward)
	host.get_active_connector().submit_multiplayer_result(_result(["TEAM_RIGHT", "TEAM_LEFT"], [5, 0]))
	if not _require(rewards[0].is_reward_active() and rewards[3].is_reward_active(), "positive team points trigger each existing teammate"):
		return false
	if not _require(not rewards[1].is_reward_active() and not rewards[2].is_reward_active(), "zero-point team emits no reward"):
		return false
	if not _require(rewards[0].get_character_texture() == texture_one and rewards[3].get_character_texture() == texture_four, "team rewards resolve each member texture"):
		return false
	var scores = host.get_accumulated_scores()
	if not _require(scores.get_total("TEAM_RIGHT").points == 5 and scores.get_total("TEAM_LEFT").points == 0, "Host applies team score independently of reward"):
		return false
	return true

func _run_no_texture_result() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config("ps32-no-texture", 2, null)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts no-texture activity"):
		return false
	await process_frame
	var reward_scene = load("res://addons/vial_minigame_framework/ui/reward_character_effect.tscn")
	var reward = reward_scene.instantiate()
	root.add_child(reward)
	reward.bind_to_host(host, "P1")
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [3, 4]))
	await process_frame
	if not _require(not reward.is_reward_active() and not reward.is_character_visible(), "missing texture does not activate or draw character"):
		return false
	var scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 3, "Host applies P1 score without texture"):
		return false
	if not _require(scores.get_total("P2").points == 4, "Host applies P2 score without texture"):
		return false
	return true

func _config(activity_id: String, player_count: int, shared_texture: Texture2D, team_mode: bool = false) -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = activity_id
	config.definition = _definition(activity_id + "-game")
	config.player_inputs = _build_roster(player_count)
	config.shared_character_texture = shared_texture
	config.team_mode = team_mode
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _result(recipient_ids: Array[String], points: Array[int]) -> MultiplayerRoundResultType:
	var result := MultiplayerRoundResultType.new()
	for index in recipient_ids.size():
		var entry := ScoreEntryType.new()
		entry.recipient_id = recipient_ids[index]
		entry.points = points[index]
		result.entries.append(entry)
	return result

func _build_roster(count: int) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _texture(color: Color) -> Texture2D:
	var image := Image.create(2, 2, false, Image.FORMAT_RGBA8)
	image.fill(color)
	return ImageTexture.create_from_image(image)

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS32_REWARD_TEXTURE_RESOLUTION_FAIL: " + message)
		quit(1)
		return false
	return true
