extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	var has_texture_method := host_probe.has_method("get_player_character_texture")
	host_probe.free()
	if not _require(has_texture_method, "Host exposes get_player_character_texture"):
		return

	var shared_texture := _texture(Color("#3d5afe"))
	for count in [2, 3, 4]:
		var shared_host = _start_host(count, _build_shared_roster(count), shared_texture)
		for index in count:
			if not _require(
				shared_host.get_player_character_texture("P%d" % (index + 1)) == shared_texture,
				"P%d receives the shared fallback texture" % (index + 1)
			):
				return

		var individual_textures: Array[Texture2D] = []
		var individual_roster: Array[PlayerInput] = []
		for index in count:
			var player := PlayerInput.new()
			player.player_id = "P%d" % (index + 1)
			player.player_name = "Player %d" % (index + 1)
			player.character_texture = _texture(Color(0.2 + index * 0.1, 0.3, 0.8, 1.0))
			individual_roster.append(player)
			individual_textures.append(player.character_texture)
		var individual_host = _start_host(count, individual_roster, shared_texture)
		for index in count:
			if not _require(
				individual_host.get_player_character_texture("P%d" % (index + 1)) == individual_textures[index],
				"P%d receives its individual texture" % (index + 1)
			):
				return

		var mixed_roster: Array[PlayerInput] = _build_shared_roster(count)
		var mixed_texture := _texture(Color("#ff4081"))
		mixed_roster[0].character_texture = mixed_texture
		var mixed_host = _start_host(count, mixed_roster, shared_texture)
		if not _require(
			mixed_host.get_player_character_texture("P1") == mixed_texture,
			"P1 receives its own texture in a mixed roster"
		):
			return
		if not _require(
			mixed_host.get_player_character_texture("P2") == shared_texture,
			"P2 without a texture receives the shared fallback"
		):
			return

	print("PS08_CHARACTER_TEXTURE_GREEN")
	quit(0)

func _start_host(count: int, roster: Array[PlayerInput], shared_texture: Texture2D):
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps08-activity-%d" % count
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps08-consumer"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	config.player_inputs = roster
	config.shared_character_texture = shared_texture
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the %d-player texture activity" % count):
		return host
	return host

func _build_shared_roster(count: int) -> Array[PlayerInput]:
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
		push_error("PS08_CHARACTER_TEXTURE_FAIL: " + message)
		quit(1)
		return false
	return true
