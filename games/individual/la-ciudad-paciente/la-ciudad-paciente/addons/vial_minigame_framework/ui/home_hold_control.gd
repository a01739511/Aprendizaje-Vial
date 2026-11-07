extends Control
class_name HomeHoldControl

const HOME_ICON_TEXTURE = preload("res://addons/vial_minigame_framework/assets/home_action_icon_ado.svg")
const HOME_RING_SHADER = preload("res://addons/vial_minigame_framework/ui/home_hold_ring.gdshader")
const ICON_SHADOW = preload("res://addons/vial_minigame_framework/ui/icon_shadow.gd")
const HOLD_DURATION_SECONDS := 2.0

signal hold_progress_changed(progress: float)
signal hold_completed

var hold_duration: float = HOLD_DURATION_SECONDS
@export var ring_width: float = 6.0
@export var ring_color: Color = Color("#f5ca53")
@export var ring_background_color: Color = Color(1.0, 1.0, 1.0, 0.24)
@export var icon_color: Color = Color("#ffffff")

var _is_holding := false
var _elapsed := 0.0
var _progress := 0.0
var _host: Node
var _cancellation_requested := false
var _ring_material: ShaderMaterial
var _ring_renderer: ColorRect

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_STOP
	set_process(false)
	_ring_renderer = get_node_or_null("RingRenderer") as ColorRect
	if _ring_renderer != null:
		_ring_renderer.mouse_filter = Control.MOUSE_FILTER_IGNORE
		_ring_renderer.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
		_ring_renderer.show_behind_parent = true
		_ring_material = ShaderMaterial.new()
		_ring_material.shader = HOME_RING_SHADER
		_ring_renderer.material = _ring_material
		_sync_ring_style()
	if not resized.is_connected(_on_control_resized):
		resized.connect(_on_control_resized)
	queue_redraw()

func _process(delta: float) -> void:
	if _is_holding:
		advance_hold(delta)

## Connects the completed hold to the Host cancellation boundary.
func bind_to_host(host: Node) -> void:
	_host = host
	_cancellation_requested = false
	_is_holding = false
	_elapsed = 0.0
	set_process(false)
	_set_progress(0.0)

func get_bound_host() -> Node:
	return _host

## Starts a home hold. Progress advances with real time or advance_hold().
func press_home() -> void:
	if _cancellation_requested:
		return
	_is_holding = true
	_elapsed = 0.0
	set_process(true)
	_set_progress(0.0)

## Advances the hold deterministically, useful for input adapters and tests.
func advance_hold(delta: float) -> void:
	if not _is_holding:
		return
	var duration := HOLD_DURATION_SECONDS
	_elapsed = minf(_elapsed + maxf(delta, 0.0), duration)
	_set_progress(_elapsed / duration)
	if _elapsed >= duration:
		_is_holding = false
		set_process(false)
		hold_completed.emit()
		if not _cancellation_requested and is_instance_valid(_host) and _host.has_method("request_home"):
			_cancellation_requested = true
			_host.call("request_home")

## Releases the home hold. An incomplete hold always returns to zero.
func release_home() -> void:
	if not _is_holding:
		return
	_is_holding = false
	_elapsed = 0.0
	set_process(false)
	_set_progress(0.0)

func get_hold_progress() -> float:
	return _progress

func get_progress() -> float:
	return _progress

func is_holding() -> bool:
	return _is_holding

func _gui_input(event: InputEvent) -> void:
	if event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT:
		if event.pressed:
			press_home()
		else:
			release_home()
		accept_event()
	elif event is InputEventScreenTouch:
		if event.pressed:
			press_home()
		else:
			release_home()
		accept_event()

func _set_progress(value: float) -> void:
	_progress = clampf(value, 0.0, 1.0)
	if _ring_material != null:
		_ring_material.set_shader_parameter("progress", _progress)
	hold_progress_changed.emit(_progress)

func _draw() -> void:
	var icon_size := Vector2.ONE * minf(size.x, size.y) * 0.65
	var icon_rect := Rect2((size - icon_size) * 0.5, icon_size)
	ICON_SHADOW.draw_behind(self, HOME_ICON_TEXTURE, icon_rect)
	draw_texture_rect(HOME_ICON_TEXTURE, icon_rect, false, icon_color)

func _sync_ring_style() -> void:
	if _ring_material == null:
		return
	var resolved_size := size
	if resolved_size.x <= 0.0 or resolved_size.y <= 0.0:
		resolved_size = Vector2(72.0, 72.0)
	_ring_material.set_shader_parameter("control_size", resolved_size)
	_ring_material.set_shader_parameter("ring_width", ring_width)
	_ring_material.set_shader_parameter("background_color", ring_background_color)
	_ring_material.set_shader_parameter("progress_color", ring_color)
	_ring_material.set_shader_parameter("progress", _progress)

func _on_control_resized() -> void:
	_sync_ring_style()
	queue_redraw()
