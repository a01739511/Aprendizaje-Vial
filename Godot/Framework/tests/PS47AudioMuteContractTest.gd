extends SceneTree

const AudioMuteControlType = preload("res://addons/vial_minigame_framework/ui/audio_mute_control.gd")

var _failed := false

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var master_index := AudioServer.get_bus_index("Master")
	if not _require(master_index >= 0, "Master bus exists"):
		quit(1)
		return
	var original_volume_db := AudioServer.get_bus_volume_db(master_index)
	var original_muted := AudioServer.is_bus_mute(master_index)
	AudioServer.set_bus_mute(master_index, false)
	AudioServer.set_bus_volume_db(master_index, 0.0)
	var control := AudioMuteControlType.new()
	root.add_child(control)
	await process_frame
	control.set_process(false)
	var mouse_press := InputEventMouseButton.new()
	mouse_press.button_index = MOUSE_BUTTON_LEFT
	mouse_press.pressed = true
	var touch_press := InputEventScreenTouch.new()
	touch_press.pressed = true
	_require(not control._handle_gui_input_event(mouse_press, true), "Touch devices ignore the emulated mouse press")
	_require(not control.is_muted(), "The emulated mouse press does not change mute state")
	_require(control._handle_gui_input_event(touch_press, true), "Touch devices toggle from the screen-touch press")
	_require(control.is_muted(), "One Android tap produces one mute toggle")
	control.set_muted(false, true)
	control.set_process(false)
	_require(control._handle_gui_input_event(mouse_press, false), "Desktop mouse input remains supported")
	_require(control.is_muted(), "A desktop mouse press toggles mute")
	control.set_muted(false, true)
	control.set_process(false)
	if _require(not control.is_muted(), "The control starts unmuted"):
		control.set_muted(true)
		control.set_process(false)
		control.advance_transition(0.15)
		_require(is_equal_approx(control.get_mute_progress(), 0.5), "The red mute slash reaches its midpoint at 150 ms")
		_require(not AudioServer.is_bus_mute(master_index), "Audio fades before the bus is muted")
		_require(is_equal_approx(AudioServer.get_bus_volume_db(master_index), linear_to_db(0.5)), "The midpoint volume follows the cosine fade curve")
		control.advance_transition(0.15)
		_require(is_equal_approx(control.get_mute_progress(), 1.0), "The mute slash reaches its endpoint at 300 ms")
		_require(AudioServer.is_bus_mute(master_index), "The Master bus is muted after the fade")
		control.set_muted(false)
		control.set_process(false)
		control.advance_transition(0.15)
		_require(is_equal_approx(control.get_mute_progress(), 0.5), "The unmute slash retracts symmetrically")
		_require(not AudioServer.is_bus_mute(master_index), "The Master bus unmutes during the reverse fade")
		control.set_muted(true)
		control.set_process(false)
		control.advance_transition(0.15)
		_require(is_equal_approx(control.get_mute_progress(), 1.0), "A reversed animation completes from its current position")
		_require(AudioServer.is_bus_mute(master_index), "A reversed animation completes the mute")
		control.set_muted(false, true)
		_require(is_equal_approx(control.get_mute_progress(), 0.0), "Immediate state changes skip the animation")
		_require(not AudioServer.is_bus_mute(master_index), "Immediate unmute restores audio")
	control.queue_free()
	await process_frame
	AudioServer.set_bus_volume_db(master_index, original_volume_db)
	AudioServer.set_bus_mute(master_index, original_muted)
	if _failed:
		quit(1)
		return
	print("PS47_AUDIO_MUTE_CONTRACT_GREEN")
	quit(0)

func _require(condition: bool, message: String) -> bool:
	if not condition:
		_failed = true
		push_error("PS47_AUDIO_MUTE_CONTRACT_FAIL: " + message)
	return condition
