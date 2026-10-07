extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

var _cancel_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var home_script = load("res://addons/vial_minigame_framework/ui/home_hold_control.gd")
	if not _require(home_script != null, "home hold control script exists"):
		return
	var home = home_script.new()
	if not _require(home.has_method("bind_to_host"), "home control exposes explicit Host binding"):
		home.free()
		return

	var host := ActivityHostType.new()
	root.add_child(host)
	var start_result = host.start_activity(_config())
	if not _require(start_result.success, "Host starts activity for completed home hold"):
		home.free()
		return
	host.activity_cancelled.connect(_on_activity_cancelled)
	root.add_child(home)
	home.bind_to_host(host)
	if not _require(is_equal_approx(home.hold_duration, 2.0), "Home hold duration is two seconds"):
		return
	home.press_home()
	home.advance_hold(1.99)
	if not _require(not host.is_activity_cancelled(), "hold does not cancel before two seconds"):
		return
	home.advance_hold(0.01)
	if not _require(home.get_hold_progress() == 1.0, "completed hold fills the ring"):
		return
	if not _require(not home.is_holding(), "completed hold ends holding state"):
		return
	if not _require(host.is_activity_cancelled(), "completed hold cancels the activity"):
		return
	if not _require(_cancel_count == 1, "completed hold emits cancellation exactly once"):
		return
	var confirmation_nodes := root.find_children("*", "ConfirmationDialog", true, false)
	var accept_nodes := root.find_children("*", "AcceptDialog", true, false)
	if not _require(confirmation_nodes.is_empty() and accept_nodes.is_empty(), "active tree has no confirmation dialog"):
		return

	home.advance_hold(2.0)
	home.press_home()
	home.advance_hold(2.0)
	if not _require(_cancel_count == 1, "later hold calls do not repeat cancellation"):
		return
	print("PS34_HOME_HOLD_COMPLETES_CANCELLATION_GREEN")
	quit(0)

func _on_activity_cancelled() -> void:
	_cancel_count += 1

func _config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps34-home-complete"
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps34-home-game"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS34_HOME_HOLD_COMPLETES_CANCELLATION_FAIL: " + message)
		quit(1)
		return false
	return true
