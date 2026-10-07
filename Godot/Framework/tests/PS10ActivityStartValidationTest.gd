extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ActivityStartResultType = preload("res://addons/vial_minigame_framework/core/models/activity_start_result.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var initial_child_count := host.get_child_count()

	var null_result = host.start_activity(null)
	if not _require(
		null_result is ActivityStartResultType,
		"null config returns typed ActivityStartResult"
	):
		return
	if not _require(not null_result.success, "null config fails"):
		return
	if not _require(null_result.code == ActivityStartResultType.Code.INVALID_CONFIG, "null config has invalid config code"):
		return
	if not _require(not null_result.message.is_empty(), "null config has readable error message"):
		return
	if not _require(host.get_child_count() == initial_child_count, "null config adds no scene"):
		return
	if not _require(host.get_active_connector() == null, "null config leaves no active connector"):
		return

	var incomplete_config = ActivityConfigType.new()
	var incomplete_result = host.start_activity(incomplete_config)
	if not _require(incomplete_result is ActivityStartResultType, "incomplete config returns typed result"):
		return
	if not _require(not incomplete_result.success, "incomplete config fails"):
		return
	if not _require(incomplete_result.code == ActivityStartResultType.Code.INVALID_CONFIG, "incomplete config has invalid config code"):
		return
	if not _require(host.get_child_count() == initial_child_count, "incomplete config adds no scene"):
		return

	var invalid_roster_config = _new_config()
	invalid_roster_config.player_inputs = _build_roster(0)
	var invalid_roster_result = host.start_activity(invalid_roster_config)
	if not _require(invalid_roster_result is ActivityStartResultType, "invalid roster returns typed result"):
		return
	if not _require(not invalid_roster_result.success, "invalid multiplayer roster fails"):
		return
	if not _require(invalid_roster_result.code == ActivityStartResultType.Code.INVALID_ROSTER, "invalid roster has invalid roster code"):
		return
	if not _require(host.get_child_count() == initial_child_count, "invalid roster adds no scene"):
		return

	var null_player_config = _new_config()
	var null_player_roster: Array[PlayerInput] = _build_roster(2)
	null_player_roster[1] = null
	null_player_config.player_inputs = null_player_roster
	var null_player_result = host.start_activity(null_player_config)
	if not _require(null_player_result is ActivityStartResultType, "null player returns typed result"):
		return
	if not _require(not null_player_result.success, "null player fails"):
		return
	if not _require(null_player_result.code == ActivityStartResultType.Code.INVALID_ROSTER, "null player has invalid roster code"):
		return
	if not _require(not null_player_result.message.is_empty(), "null player has readable error message"):
		return
	if not _require(host.get_child_count() == initial_child_count, "null player adds no scene"):
		return
	if not _require(host.get_active_connector() == null, "null player leaves no active connector"):
		return

	var empty_id_config = _new_config()
	var empty_id_roster: Array[PlayerInput] = _build_roster(2)
	empty_id_roster[0].player_id = ""
	empty_id_config.player_inputs = empty_id_roster
	var empty_id_result = host.start_activity(empty_id_config)
	if not _require(not empty_id_result.success, "empty player_id fails"):
		return
	if not _require(empty_id_result.code == ActivityStartResultType.Code.INVALID_ROSTER, "empty player_id has invalid roster code"):
		return
	if not _require(host.get_child_count() == initial_child_count, "empty player_id adds no scene"):
		return

	var duplicate_id_config = _new_config()
	var duplicate_id_roster: Array[PlayerInput] = _build_roster(2)
	duplicate_id_roster[1].player_id = duplicate_id_roster[0].player_id
	duplicate_id_config.player_inputs = duplicate_id_roster
	var duplicate_id_result = host.start_activity(duplicate_id_config)
	if not _require(not duplicate_id_result.success, "duplicate player_id fails"):
		return
	if not _require(duplicate_id_result.code == ActivityStartResultType.Code.INVALID_ROSTER, "duplicate player_id has invalid roster code"):
		return
	if not _require(host.get_child_count() == initial_child_count, "duplicate player_id adds no scene"):
		return

	var no_connector_config = _new_config("res://demo/PS10NoConnector.tscn")
	no_connector_config.player_inputs = _build_roster(2)
	var no_connector_result = host.start_activity(no_connector_config)
	if not _require(not no_connector_result.success, "scene without connector fails"):
		return
	if not _require(no_connector_result.code == ActivityStartResultType.Code.INVALID_CONFIG, "scene without connector has invalid config code"):
		return
	if not _require(host.get_child_count() == initial_child_count, "scene without connector is not added"):
		return
	if not _require(host.get_active_connector() == null, "scene without connector leaves no active connector"):
		return

	var valid_config = _new_config()
	valid_config.player_inputs = _build_roster(2)
	var valid_result = host.start_activity(valid_config)
	if not _require(valid_result is ActivityStartResultType, "valid config returns typed result"):
		return
	if not _require(valid_result.success, "valid config succeeds"):
		return
	if not _require(valid_result.code == ActivityStartResultType.Code.OK, "valid config has OK code"):
		return
	var active_connector = host.get_active_connector()
	if not _require(active_connector != null, "valid config leaves active connector"):
		return
	if not _require(active_connector.get_parent().get_parent() == host, "valid config instantiates one active scene under the Host"):
		return
	if not _require(host.get_home_hold_control() != null, "valid activity also creates its persistent home control"):
		return

	print("PS10_ACTIVITY_START_VALIDATION_GREEN")
	quit(0)

func _new_config(scene_path: String = "res://demo/PS01Consumer.tscn"):
	var config = ActivityConfigType.new()
	config.activity_id = "ps10-activity"
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps10-consumer"
	definition.scene = load(scene_path)
	config.definition = definition
	return config

func _build_roster(count: int) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS10_ACTIVITY_START_VALIDATION_FAIL: " + message)
		quit(1)
		return false
	return true
