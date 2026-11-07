extends Control
class_name AudioMuteControl

const SPEAKER_TEXTURE = preload("res://addons/vial_minigame_framework/ui/assets/audio/mute_toggle_speaker.svg")
const ICON_SHADOW = preload("res://addons/vial_minigame_framework/ui/icon_shadow.gd")
const MUTE_LINE_COLOR := Color("#DB191B")
const MUTE_LINE_DURATION_SECONDS := 0.3
const ICON_SIZE_RATIO := 0.65
const MUTE_LINE_START := Vector2(0.16, 0.09)
const MUTE_LINE_END := Vector2(0.90, 0.83)
const MUTE_LINE_WIDTH_RATIO := 0.105
const MINIMUM_VOLUME_LINEAR := 0.0001

signal mute_state_changed(muted: bool)
signal mute_toggle_requested(muted: bool)

var _muted := false
var _progress := 0.0
var _target_progress := 0.0
var _start_progress := 0.0
var _elapsed_seconds := 0.0
var _transition_duration_seconds := 0.0
var _master_bus_index := -1
var _original_master_volume_db := 0.0
var _original_master_muted := false
var _master_state_captured := false

func _ready() -> void:
	custom_minimum_size = Vector2(72.0, 72.0)
	size = custom_minimum_size
	mouse_filter = Control.MOUSE_FILTER_STOP
	mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND
	focus_mode = Control.FOCUS_NONE
	set_process(false)
	_master_bus_index = AudioServer.get_bus_index("Master")
	if _master_bus_index >= 0:
		_original_master_volume_db = AudioServer.get_bus_volume_db(_master_bus_index)
		_original_master_muted = AudioServer.is_bus_mute(_master_bus_index)
		_master_state_captured = true
		_muted = _original_master_muted
		_progress = 1.0 if _muted else 0.0
		_target_progress = _progress
	queue_redraw()

func is_muted() -> bool:
	return _muted

func get_mute_progress() -> float:
	return _progress

## Starts or reverses the same 300 ms, distance-scaled line transition as Android.
func set_muted(muted: bool, immediate: bool = false) -> void:
	if muted == _muted and _target_progress == (1.0 if muted else 0.0):
		return
	_muted = muted
	_start_progress = _progress
	_target_progress = 1.0 if muted else 0.0
	_elapsed_seconds = 0.0
	_transition_duration_seconds = MUTE_LINE_DURATION_SECONDS * absf(_target_progress - _start_progress)
	mute_state_changed.emit(_muted)
	if immediate or _transition_duration_seconds <= 0.0:
		_progress = _target_progress
		_transition_duration_seconds = 0.0
		set_process(false)
		_apply_master_volume()
		queue_redraw()
		return
	set_process(true)

## Deterministic advancement point shared by runtime processing and visual contract checks.
func advance_transition(delta_seconds: float) -> void:
	if _transition_duration_seconds <= 0.0:
		return
	_elapsed_seconds = minf(
		_elapsed_seconds + maxf(delta_seconds, 0.0),
		_transition_duration_seconds
	)
	var fraction := _elapsed_seconds / _transition_duration_seconds
	_progress = lerpf(_start_progress, _target_progress, fraction)
	_apply_master_volume()
	queue_redraw()
	if _elapsed_seconds >= _transition_duration_seconds:
		_progress = _target_progress
		_transition_duration_seconds = 0.0
		set_process(false)
		_apply_master_volume()
		queue_redraw()

func _process(delta: float) -> void:
	advance_transition(delta)

func _gui_input(event: InputEvent) -> void:
	if _handle_gui_input_event(event, DisplayServer.is_touchscreen_available()):
		accept_event()

func _handle_gui_input_event(event: InputEvent, touchscreen_available: bool) -> bool:
	if event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT and event.pressed:
		if touchscreen_available:
			return false
		_toggle_mute()
		return true
	if event is InputEventScreenTouch and event.pressed:
		_toggle_mute()
		return true
	if event is InputEventKey and event.pressed and not event.echo and event.keycode in [KEY_ENTER, KEY_SPACE]:
		_toggle_mute()
		return true
	return false

func _draw() -> void:
	if size.x <= 0.0 or size.y <= 0.0:
		return
	var icon_size := minf(size.x, size.y) * ICON_SIZE_RATIO
	var icon_rect := Rect2((size - Vector2.ONE * icon_size) * 0.5, Vector2.ONE * icon_size)
	ICON_SHADOW.draw_behind(self, SPEAKER_TEXTURE, icon_rect)
	draw_texture_rect(SPEAKER_TEXTURE, icon_rect, false, Color.WHITE)
	if _progress <= 0.0:
		return
	var start := icon_rect.position + Vector2(MUTE_LINE_START.x * icon_size, MUTE_LINE_START.y * icon_size)
	var end := icon_rect.position + Vector2(MUTE_LINE_END.x * icon_size, MUTE_LINE_END.y * icon_size)
	var current_end := start.lerp(end, clampf(_progress, 0.0, 1.0))
	var stroke_width := icon_size * MUTE_LINE_WIDTH_RATIO
	draw_line(start, current_end, MUTE_LINE_COLOR, stroke_width, true)
	var cap_radius := stroke_width * 0.5
	draw_circle(start, cap_radius, MUTE_LINE_COLOR, true)
	draw_circle(current_end, cap_radius, MUTE_LINE_COLOR, true)

func _toggle_mute() -> void:
	set_muted(not _muted)
	mute_toggle_requested.emit(_muted)

func _apply_master_volume() -> void:
	if not _master_state_captured:
		return
	if _muted and _progress >= 1.0:
		AudioServer.set_bus_volume_db(_master_bus_index, _original_master_volume_db)
		AudioServer.set_bus_mute(_master_bus_index, true)
		return
	var linear_volume := (1.0 + cos(PI * _progress)) * 0.5
	AudioServer.set_bus_mute(_master_bus_index, false)
	AudioServer.set_bus_volume_db(
		_master_bus_index,
		_original_master_volume_db + linear_to_db(maxf(linear_volume, MINIMUM_VOLUME_LINEAR))
	)

func _exit_tree() -> void:
	if not _master_state_captured or _master_bus_index < 0 or _master_bus_index >= AudioServer.bus_count:
		return
	AudioServer.set_bus_volume_db(_master_bus_index, _original_master_volume_db)
	AudioServer.set_bus_mute(_master_bus_index, _original_master_muted)
