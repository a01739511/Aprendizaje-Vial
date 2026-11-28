extends Control
class_name MultiplayerShell

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const Layout2DType = preload("res://addons/vial_minigame_framework/layout/MiniGameLayout2D.gd")
const PlayerCardType = preload("res://addons/vial_minigame_framework/ui/player_card.gd")
const CornerActionButtonType = preload("res://addons/vial_minigame_framework/ui/corner_action_button.gd")
const ActivityStatusHudType = preload("res://addons/vial_minigame_framework/ui/activity_status_hud.gd")
const AudioMuteControlType = preload("res://addons/vial_minigame_framework/ui/audio_mute_control.gd")
const RewardCharacterEffectType = preload("res://addons/vial_minigame_framework/ui/reward_character_effect.gd")
const PLAYER_CARD_SCENE = preload("res://addons/vial_minigame_framework/ui/player_card.tscn")
const REWARD_CHARACTER_EFFECT_SCENE = preload("res://addons/vial_minigame_framework/ui/reward_character_effect.tscn")
const DEFAULT_CORNER_BUTTON_TEXTURES := {
	ActivityConfigType.Seat.TOP_LEFT: preload("res://addons/vial_minigame_framework/ui/assets/corner_action_top_left.svg"),
	ActivityConfigType.Seat.TOP_RIGHT: preload("res://addons/vial_minigame_framework/ui/assets/corner_action_top_right.svg"),
	ActivityConfigType.Seat.BOTTOM_LEFT: preload("res://addons/vial_minigame_framework/ui/assets/corner_action_bottom_left.svg"),
	ActivityConfigType.Seat.BOTTOM_RIGHT: preload("res://addons/vial_minigame_framework/ui/assets/corner_action_bottom_right.svg"),
}
const CORNER_BUTTON_TINTS := {
	ActivityConfigType.Seat.TOP_LEFT: Color("#ffd4d4"),
	ActivityConfigType.Seat.TOP_RIGHT: Color("#e1c9ed"),
	ActivityConfigType.Seat.BOTTOM_LEFT: Color("#ffd4d4"),
	ActivityConfigType.Seat.BOTTOM_RIGHT: Color("#e1c9ed"),
}

@export var player_card_size: Vector2 = Vector2(220.0, 64.0)
@export var screen_margin: float = 40.0
@export_range(0.12, 0.3, 0.01) var corner_button_viewport_fraction := 0.22
@export_range(0.12, 0.3, 0.01) var mobile_corner_button_viewport_fraction := 0.24
@export_range(64.0, 160.0, 8.0) var corner_button_min_size := 80.0
@export_range(160.0, 320.0, 8.0) var corner_button_max_size := 252.0

signal corner_button_pressed(seat: int, player_id: String)
signal game_region_changed(region: Rect2)
signal audio_enabled_requested(enabled: bool)

const STATUS_HOME_GAP := 12.0
const STATUS_EDGE_MARGIN := 12.0
const HOME_EDGE_MARGIN := STATUS_EDGE_MARGIN
const PLAYER_CARD_MARGIN_WITHOUT_CORNER_ACTIONS := 12.0
const MOBILE_LAYOUT_SHORT_EDGE_THRESHOLD := 600.0
const CORNER_PROFILE_CLEARANCE := 6.0
const REWARD_CHARACTER_Z_INDEX := -1
const CORNER_ACTION_Z_INDEX := 5
const CORNER_ACTION_TRAVEL_FACTOR := 1.20
const CORNER_EASING_X1 := 0.4
const CORNER_EASING_Y1 := 0.0
const CORNER_EASING_X2 := 0.2
const CORNER_EASING_Y2 := 1.0
const SCREEN_TRANSITION_DURATION := 0.28
const RESULT_HOME_ENTRANCE_DURATION := 0.24
const RESULT_HOME_BOTTOM_INSET := 40.0
const SHARED_COMPONENTS := [
	MinigameDefinitionType.SharedComponent.PLAYER_CARDS,
	MinigameDefinitionType.SharedComponent.CORNER_ACTIONS,
	MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS,
	MinigameDefinitionType.SharedComponent.STATUS_HUD,
]

var _host: ActivityHostType
var _home_control: Control
var _audio_toggle_control: AudioMuteControlType
var _cards: Dictionary = {}
var _reward_effects: Dictionary = {}
var _corner_buttons: Dictionary = {}
var _corner_button_rest_positions: Dictionary = {}
var _status_hud: ActivityStatusHudType
var _screen_transition_curtain: ColorRect
var _screen_transition_tween: Tween
var _result_home_bottom_override := false
var _screen_transition_active := false
var _individual_result_transition_active := false
var _home_mouse_filter_before_transition := Control.MOUSE_FILTER_STOP
var _audio_mouse_filter_before_transition := Control.MOUSE_FILTER_STOP
var _home_z_index_before_result_screen := 100
var _home_z_as_relative_before_result_screen := true
var _audio_z_index_before_result_screen := 100
var _audio_z_as_relative_before_result_screen := true
var _result_home_priority_active := false
var _component_visibility: Dictionary = {}
var _component_tweens: Dictionary = {}
var _player_card_tweens: Dictionary = {}
var _player_card_tween_targets: Dictionary = {}
var _edge_layout_tween: Tween
var _edge_layout_fades_home := false
var _edge_layout_fades_status_hud := false
var _edge_layout_fades_audio_toggle := false
var _edge_layout_moves_home := false
var _edge_layout_moves_status_hud := false
var _edge_layout_moves_audio_toggle := false
var _home_mouse_filter_before_edge_motion := Control.MOUSE_FILTER_STOP
var _audio_mouse_filter_before_edge_motion := Control.MOUSE_FILTER_STOP
var _player_order: Array[String] = []
var _active_game_region: Rect2
var _last_emitted_game_region: Rect2
var _has_emitted_game_region := false
var _active_card_size: Vector2
var _layout_frame
var _phone_layout := false
var _layout_enabled := false
var _safe_insets := Rect2()
var _layout := Layout2DType.new()

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	# Keep framework hit targets above every ordinary minigame/control item.
	z_index = 100
	_active_game_region = Rect2(Vector2.ZERO, size)
	_active_card_size = player_card_size
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_create_screen_transition_curtain()
	_on_viewport_size_changed()
	queue_redraw()

## Creates one PlayerCard per player present in the Host roster.
func bind_to_host(host: ActivityHostType) -> void:
	_restore_result_home_priority()
	if _host != host and is_instance_valid(_home_control):
		if _home_control.get_parent() == self:
			remove_child(_home_control)
		_home_control.queue_free()
		_home_control = null
	_kill_component_tweens()
	_host = host
	_result_home_bottom_override = false
	_home_control = _host.get_home_hold_control() if _host != null else null
	_ensure_audio_toggle_control()
	_component_visibility.clear()
	if _host != null:
		for component in SHARED_COMPONENTS:
			_component_visibility[component] = _host.is_shared_component_initially_visible(component)
	_clear_player_cards()
	_clear_reward_effects()
	_clear_corner_buttons()
	if _host == null:
		refresh_activity_status()
		return
	if _layout_enabled and _layout_frame != null and _safe_insets == Rect2() and size != _layout_frame.viewport_size:
		refresh_layout(size, _safe_insets)
	if not _layout_enabled:
		_active_game_region = Rect2(Vector2.ZERO, size)
		_active_card_size = player_card_size
	elif _layout_frame != null:
		_active_card_size = _responsive_card_size(_layout_frame.safe_rect.size)
	_player_order = _host.get_active_player_ids()
	var connector = _host.get_active_connector()
	for player_id in _player_order:
		if not _component_is_selected(MinigameDefinitionType.SharedComponent.PLAYER_CARDS):
			continue
		var card := PLAYER_CARD_SCENE.instantiate() as PlayerCardType
		card.set_anchors_preset(Control.PRESET_TOP_LEFT)
		card.player_id = player_id
		card.set_display_name(_host.get_player_display_name(player_id))
		card.set_text_scale(1.55 if _phone_layout else 1.0)
		var seat := _host.get_player_seat(player_id)
		card.set_accent_color(
			Color("#DB191B")
			if seat == ActivityConfigType.Seat.TOP_LEFT or seat == ActivityConfigType.Seat.BOTTOM_LEFT
			else Color("#9B5AA1")
		)
		card.set_text_rotation(_host.get_seat_rotation(seat))
		card.set_profile_size(_active_card_size)
		card.position = _position_for_seat(seat)
		add_child(card)
		if connector != null:
			card.bind_to_connector(connector)
		_cards[player_id] = card
	_create_reward_effects()
	_create_corner_buttons()
	refresh_activity_status()
	_apply_layout_to_children()
	_apply_initial_shared_component_visibility()
	queue_redraw()

## Applies phone-specific sizing without changing the tablet layout.
func set_phone_layout(enabled: bool) -> void:
	_phone_layout = enabled
	if _layout_enabled and _layout_frame != null:
		_active_card_size = _responsive_card_size(_layout_frame.safe_rect.size)
		_apply_layout_to_children()

## Resolves the shared layout helper for a viewport and safe-area insets.
func refresh_layout(viewport_size: Vector2, safe_insets: Rect2 = Rect2()):
	_safe_insets = safe_insets
	_layout_frame = _layout.frame_for(viewport_size, safe_insets)
	_layout_enabled = true
	set_anchors_preset(Control.PRESET_TOP_LEFT)
	position = Vector2.ZERO
	size = viewport_size
	_active_card_size = _responsive_card_size(_layout_frame.safe_rect.size)
	_active_game_region = _responsive_game_region(_layout_frame.safe_rect)
	_apply_layout_to_children()
	queue_redraw()
	return _layout_frame

## Injects platform safe insets; the next viewport update uses them automatically.
func set_safe_insets(safe_insets: Rect2) -> void:
	_safe_insets = safe_insets
	_on_viewport_size_changed()

func get_player_card(player_id: String) -> PlayerCardType:
	return _cards.get(player_id) as PlayerCardType

func get_player_card_ids() -> Array[String]:
	return _player_order.duplicate()

## Returns a shared corner control, or null when the activity is individual.
func get_corner_action_button(seat: int) -> CornerActionButtonType:
	return _corner_buttons.get(seat) as CornerActionButtonType

func get_audio_toggle_control() -> AudioMuteControlType:
	return _audio_toggle_control

func set_audio_enabled(enabled: bool) -> void:
	_ensure_audio_toggle_control()
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.set_muted(not enabled, true)

func _ensure_audio_toggle_control() -> void:
	if is_instance_valid(_audio_toggle_control):
		return
	_audio_toggle_control = AudioMuteControlType.new()
	_audio_toggle_control.name = "AudioMuteControl"
	_audio_toggle_control.custom_minimum_size = Vector2(72.0, 72.0)
	_audio_toggle_control.size = _audio_toggle_control.custom_minimum_size
	_audio_toggle_control.z_index = 101
	add_child(_audio_toggle_control)
	_audio_toggle_control.mute_toggle_requested.connect(_on_audio_toggle_requested)

func _on_audio_toggle_requested(muted: bool) -> void:
	audio_enabled_requested.emit(not muted)

## Consumers can disable corners that are not relevant to the current round.
func set_corner_action_button_enabled(seat: int, enabled: bool) -> void:
	var button := get_corner_action_button(seat)
	if button != null:
		button.disabled = not enabled

## Returns the full safe viewport. Framework components overlay the minigame;
## their positions do not reserve space or change this rectangle.
func get_game_region_rect() -> Rect2:
	return Rect2(global_position + _active_game_region.position, _active_game_region.size)

## Fades the requested control out and in. If its move changes the companion
## control's position, the companion slides to its new slot.
func animate_edge_reposition(
		duration_seconds: float = -1.0,
		fade_home: bool = true,
		fade_status_hud: bool = true,
		fade_audio_toggle: bool = true,
		move_home: bool = false,
		move_status_hud: bool = false,
		move_audio_toggle: bool = false
) -> void:
	if _edge_layout_tween != null and _edge_layout_tween.is_running():
		fade_home = fade_home or _edge_layout_fades_home
		fade_status_hud = fade_status_hud or _edge_layout_fades_status_hud
		fade_audio_toggle = fade_audio_toggle or _edge_layout_fades_audio_toggle
		move_home = move_home or _edge_layout_moves_home
		move_status_hud = move_status_hud or _edge_layout_moves_status_hud
		move_audio_toggle = move_audio_toggle or _edge_layout_moves_audio_toggle
		_edge_layout_tween.kill()
		if is_instance_valid(_home_control):
			_home_control.modulate.a = 1.0
			_home_control.mouse_filter = _home_mouse_filter_before_edge_motion
		if is_instance_valid(_audio_toggle_control):
			_audio_toggle_control.modulate.a = 1.0
			_audio_toggle_control.mouse_filter = _audio_mouse_filter_before_edge_motion
		if is_instance_valid(_status_hud) and _status_hud.visible:
			_status_hud.modulate.a = 1.0
	var home_start_position := _home_control.position if is_instance_valid(_home_control) else Vector2.ZERO
	var status_start_position := _status_hud.position if is_instance_valid(_status_hud) else Vector2.ZERO
	var audio_start_position := _audio_toggle_control.position if is_instance_valid(_audio_toggle_control) else Vector2.ZERO
	var duration := duration_seconds
	if duration < 0.0:
		duration = _host.get_shared_component_transition_duration() if _host != null else 0.3
	var fading_nodes: Array[CanvasItem] = []
	if fade_home and is_instance_valid(_home_control) and _home_control.visible:
		fading_nodes.append(_home_control)
	if fade_status_hud and is_instance_valid(_status_hud) and _status_hud.visible:
		fading_nodes.append(_status_hud)
	if fade_audio_toggle and is_instance_valid(_audio_toggle_control) and _audio_toggle_control.visible:
		fading_nodes.append(_audio_toggle_control)
	if duration <= 0.0 or not is_inside_tree():
		_apply_layout_to_children()
		_finish_edge_reposition()
		return
	if fade_home and is_instance_valid(_home_control) and _home_control.visible:
		_home_mouse_filter_before_edge_motion = _home_control.mouse_filter
		_home_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if fade_audio_toggle and is_instance_valid(_audio_toggle_control) and _audio_toggle_control.visible:
		_audio_mouse_filter_before_edge_motion = _audio_toggle_control.mouse_filter
		_audio_toggle_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var restore_alpha: Dictionary = {}
	for node in fading_nodes:
		restore_alpha[node.get_instance_id()] = node.modulate.a
	var half_duration := duration * 0.5
	_edge_layout_fades_home = fade_home
	_edge_layout_fades_status_hud = fade_status_hud
	_edge_layout_fades_audio_toggle = fade_audio_toggle
	_edge_layout_moves_home = move_home
	_edge_layout_moves_status_hud = move_status_hud
	_edge_layout_moves_audio_toggle = move_audio_toggle
	if fading_nodes.is_empty():
		_apply_layout_to_children()
		_start_edge_reposition_in(
			restore_alpha,
			home_start_position,
			status_start_position,
			audio_start_position,
			move_home,
			move_status_hud,
			move_audio_toggle,
			duration,
			true
		)
		return
	_edge_layout_tween = create_tween()
	_edge_layout_tween.set_trans(Tween.TRANS_CUBIC)
	_edge_layout_tween.set_ease(Tween.EASE_IN_OUT)
	_edge_layout_tween.set_parallel(true)
	for node in fading_nodes:
		_edge_layout_tween.tween_property(node, "modulate:a", 0.0, half_duration)
	_edge_layout_tween.set_parallel(false)
	_edge_layout_tween.tween_callback(
		_start_edge_reposition_in.bind(
			restore_alpha,
			home_start_position,
			status_start_position,
			audio_start_position,
			move_home,
			move_status_hud,
			move_audio_toggle,
			half_duration,
			false
		)
	)

func _start_edge_reposition_in(
		restore_alpha: Dictionary,
		home_start_position: Vector2,
		status_start_position: Vector2,
		audio_start_position: Vector2,
		move_home: bool,
		move_status_hud: bool,
		move_audio_toggle: bool,
		duration: float,
		layout_already_applied: bool
) -> void:
	if not layout_already_applied:
		_apply_layout_to_children()
	var moving_controls: Array[Dictionary] = []
	if move_home and not _edge_layout_fades_home and is_instance_valid(_home_control) and _home_control.visible:
		var home_target_position := _home_control.position
		if home_start_position.distance_squared_to(home_target_position) > 0.25:
			_home_control.position = home_start_position
			moving_controls.append({"control": _home_control, "target": home_target_position})
	if move_status_hud and not _edge_layout_fades_status_hud and is_instance_valid(_status_hud) and _status_hud.visible:
		var status_target_position := _status_hud.position
		if status_start_position.distance_squared_to(status_target_position) > 0.25:
			_status_hud.position = status_start_position
			moving_controls.append({"control": _status_hud, "target": status_target_position})
	if move_audio_toggle and not _edge_layout_fades_audio_toggle and is_instance_valid(_audio_toggle_control) and _audio_toggle_control.visible:
		var audio_target_position := _audio_toggle_control.position
		if audio_start_position.distance_squared_to(audio_target_position) > 0.25:
			_audio_toggle_control.position = audio_start_position
			moving_controls.append({"control": _audio_toggle_control, "target": audio_target_position})
	var tween := create_tween()
	tween.set_trans(Tween.TRANS_CUBIC)
	tween.set_ease(Tween.EASE_IN_OUT)
	tween.set_parallel(true)
	for node in [_home_control, _status_hud, _audio_toggle_control]:
		if not is_instance_valid(node) or not restore_alpha.has(node.get_instance_id()):
			continue
		tween.tween_property(
			node,
			"modulate:a",
			float(restore_alpha.get(node.get_instance_id(), 1.0)),
			duration
		)
	for movement in moving_controls:
		var control := movement["control"] as Control
		tween.tween_property(control, "position", movement["target"], duration)
	tween.set_parallel(false)
	tween.tween_callback(_finish_edge_reposition)
	_edge_layout_tween = tween

func _finish_edge_reposition() -> void:
	if is_instance_valid(_home_control):
		_home_control.mouse_filter = _home_mouse_filter_before_edge_motion
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.mouse_filter = _audio_mouse_filter_before_edge_motion
	_edge_layout_fades_home = false
	_edge_layout_fades_status_hud = false
	_edge_layout_fades_audio_toggle = false
	_edge_layout_moves_home = false
	_edge_layout_moves_status_hud = false
	_edge_layout_moves_audio_toggle = false

func get_safe_rect() -> Rect2:
	if _layout_frame == null:
		return Rect2(global_position, size)
	return _layout_frame.safe_rect

func get_layout_frame():
	return _layout_frame

## Hides every visible framework element together, then fades to a covered screen.
func transition_out_of_minigame() -> void:
	if _screen_transition_active:
		return
	_screen_transition_active = true
	var duration := _host.get_shared_component_transition_duration() if _host != null else 0.3
	var maximum_duration := duration
	for child in get_children():
		if child == _screen_transition_curtain or child == _home_control or child == _audio_toggle_control:
			continue
		if child.has_method("dismiss_for_screen_transition"):
			maximum_duration = maxf(
				maximum_duration,
				float(child.call("dismiss_for_screen_transition"))
			)
	for component in SHARED_COMPONENTS:
		set_shared_component_visible(component, false, duration)
	for effect in _reward_effects.values():
		if is_instance_valid(effect) and effect.has_method("stop_reward"):
			effect.call("stop_reward")
	if is_instance_valid(_home_control):
		_home_mouse_filter_before_transition = _home_control.mouse_filter
		_home_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
		if _home_control.has_method("release_home"):
			_home_control.call("release_home")
		_home_control.visible = true
		var home_tween := create_tween()
		home_tween.tween_property(_home_control, "modulate:a", 0.0, duration)
	if is_instance_valid(_audio_toggle_control):
		_audio_mouse_filter_before_transition = _audio_toggle_control.mouse_filter
		_audio_toggle_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
		_audio_toggle_control.visible = true
		var audio_tween := create_tween()
		audio_tween.tween_property(_audio_toggle_control, "modulate:a", 0.0, duration)
	if maximum_duration > 0.0 and is_inside_tree():
		await get_tree().create_timer(maximum_duration).timeout
	if is_instance_valid(_home_control):
		_home_control.visible = false
		_home_control.modulate.a = 0.0
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.visible = false
		_audio_toggle_control.modulate.a = 0.0
	await _animate_screen_transition_curtain(1.0, SCREEN_TRANSITION_DURATION)

## Hides the framework chrome while keeping the completed minigame mounted underneath.
func transition_to_individual_result() -> void:
	if _individual_result_transition_active:
		return
	_individual_result_transition_active = true
	var duration := _host.get_shared_component_transition_duration() if _host != null else 0.3
	for component in SHARED_COMPONENTS:
		set_shared_component_visible(component, false, duration)
	for effect in _reward_effects.values():
		if is_instance_valid(effect) and effect.has_method("stop_reward"):
			effect.call("stop_reward")
	_animate_individual_result_control_out(_home_control, duration)
	_animate_individual_result_control_out(_audio_toggle_control, duration)
	if duration <= 0.0 or not is_inside_tree():
		_finish_individual_result_transition()
		return
	var finish_tween := create_tween()
	finish_tween.tween_interval(duration)
	finish_tween.tween_callback(_finish_individual_result_transition)

func _finish_individual_result_transition() -> void:
	_finish_screen_transition()
	_individual_result_transition_active = false

func _animate_individual_result_control_out(control: Control, duration: float) -> void:
	if not is_instance_valid(control):
		return
	if control.has_method("release_home"):
		control.call("release_home")
	control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	control.visible = true
	var start_position := control.position
	if duration <= 0.0 or not is_inside_tree():
		_finish_individual_result_control_out(control, start_position)
		return
	var tween := create_tween()
	tween.set_parallel(true)
	tween.tween_property(control, "modulate:a", 0.0, duration).set_trans(Tween.TRANS_CUBIC).set_ease(Tween.EASE_IN)
	tween.tween_property(control, "position:y", start_position.y - 12.0, duration).set_trans(Tween.TRANS_CUBIC).set_ease(Tween.EASE_IN)
	tween.set_parallel(false)
	tween.tween_callback(_finish_individual_result_control_out.bind(control, start_position))

func _finish_individual_result_control_out(control: Control, start_position: Vector2) -> void:
	if not is_instance_valid(control):
		return
	control.visible = false
	control.modulate.a = 0.0
	control.position = start_position

## Reveals a recap or podium with only the home action, centered on the bottom edge.
func reveal_result_screen() -> void:
	_result_home_bottom_override = true
	_apply_layout_to_children()
	_activate_result_home_priority()
	var home_target := Vector2.ZERO
	if is_instance_valid(_home_control):
		home_target = _home_control.position
		_home_control.position = home_target + Vector2(0.0, _home_control.size.y + 8.0)
		_home_control.modulate.a = 0.0
		_home_control.visible = true
		_home_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var audio_target := Vector2.ZERO
	if is_instance_valid(_audio_toggle_control):
		audio_target = _audio_toggle_control.position
		_audio_toggle_control.position = audio_target + Vector2(0.0, _audio_toggle_control.size.y + 8.0)
		_audio_toggle_control.modulate.a = 0.0
		_audio_toggle_control.visible = true
		_audio_toggle_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var tween := create_tween()
	tween.set_parallel(true)
	if is_instance_valid(_screen_transition_curtain):
		_screen_transition_curtain.mouse_filter = Control.MOUSE_FILTER_STOP
		tween.tween_property(
			_screen_transition_curtain,
			"color:a",
			0.0,
			SCREEN_TRANSITION_DURATION
		)
	if is_instance_valid(_home_control):
		tween.tween_property(_home_control, "position", home_target, RESULT_HOME_ENTRANCE_DURATION)
		tween.tween_property(_home_control, "modulate:a", 1.0, RESULT_HOME_ENTRANCE_DURATION)
	if is_instance_valid(_audio_toggle_control):
		tween.tween_property(_audio_toggle_control, "position", audio_target, RESULT_HOME_ENTRANCE_DURATION)
		tween.tween_property(_audio_toggle_control, "modulate:a", 1.0, RESULT_HOME_ENTRANCE_DURATION)
	await tween.finished
	_finish_screen_transition()
	if is_instance_valid(_home_control):
		_home_control.mouse_filter = Control.MOUSE_FILTER_STOP
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.mouse_filter = Control.MOUSE_FILTER_STOP

## Covers the current result view before loading the next minigame scene.
func cover_result_screen_transition() -> void:
	if is_instance_valid(_home_control) and _home_control.visible:
		_home_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if is_instance_valid(_audio_toggle_control) and _audio_toggle_control.visible:
		_audio_toggle_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var tween := create_tween()
	tween.set_parallel(true)
	if is_instance_valid(_screen_transition_curtain):
		_screen_transition_curtain.mouse_filter = Control.MOUSE_FILTER_STOP
		tween.tween_property(
			_screen_transition_curtain,
			"color:a",
			1.0,
			SCREEN_TRANSITION_DURATION
		)
	if is_instance_valid(_home_control) and _home_control.visible:
		tween.tween_property(_home_control, "modulate:a", 0.0, SCREEN_TRANSITION_DURATION)
		tween.tween_property(
			_home_control,
			"position:y",
			_home_control.position.y + _home_control.size.y + 8.0,
			SCREEN_TRANSITION_DURATION
		)
	if is_instance_valid(_audio_toggle_control) and _audio_toggle_control.visible:
		tween.tween_property(_audio_toggle_control, "modulate:a", 0.0, SCREEN_TRANSITION_DURATION)
		tween.tween_property(
			_audio_toggle_control,
			"position:y",
			_audio_toggle_control.position.y + _audio_toggle_control.size.y + 8.0,
			SCREEN_TRANSITION_DURATION
		)
	await tween.finished
	if is_instance_valid(_home_control):
		_home_control.visible = false
		_home_control.modulate.a = 0.0
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.visible = false
		_audio_toggle_control.modulate.a = 0.0

## Restores gameplay controls after the next round has been bound under the fade.
func reveal_gameplay_transition() -> void:
	_restore_result_home_priority()
	_result_home_bottom_override = false
	_apply_layout_to_children()
	if is_instance_valid(_home_control):
		_home_control.modulate.a = 0.0
		_home_control.visible = true
		_home_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.modulate.a = 0.0
		_audio_toggle_control.visible = true
		_audio_toggle_control.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var tween := create_tween()
	tween.set_parallel(true)
	if is_instance_valid(_screen_transition_curtain):
		_screen_transition_curtain.mouse_filter = Control.MOUSE_FILTER_STOP
		tween.tween_property(
			_screen_transition_curtain,
			"color:a",
			0.0,
			SCREEN_TRANSITION_DURATION
		)
	if is_instance_valid(_home_control):
		tween.tween_property(_home_control, "modulate:a", 1.0, SCREEN_TRANSITION_DURATION)
	if is_instance_valid(_audio_toggle_control):
		tween.tween_property(_audio_toggle_control, "modulate:a", 1.0, SCREEN_TRANSITION_DURATION)
	await tween.finished
	_finish_screen_transition()
	if is_instance_valid(_home_control):
		_home_control.mouse_filter = _home_mouse_filter_before_transition
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.mouse_filter = _audio_mouse_filter_before_transition

func _create_screen_transition_curtain() -> void:
	_screen_transition_curtain = ColorRect.new()
	_screen_transition_curtain.name = "ScreenTransitionCurtain"
	_screen_transition_curtain.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	var curtain_color := Color("#100d1d")
	curtain_color.a = 0.0
	_screen_transition_curtain.color = curtain_color
	_screen_transition_curtain.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_screen_transition_curtain.z_index = 1000
	_screen_transition_curtain.show_behind_parent = false
	add_child(_screen_transition_curtain)

func _animate_screen_transition_curtain(target_alpha: float, duration: float) -> void:
	if not is_instance_valid(_screen_transition_curtain):
		return
	if _screen_transition_tween != null and _screen_transition_tween.is_running():
		_screen_transition_tween.kill()
	_screen_transition_curtain.visible = true
	_screen_transition_curtain.mouse_filter = Control.MOUSE_FILTER_STOP
	_screen_transition_tween = create_tween()
	_screen_transition_tween.set_trans(Tween.TRANS_CUBIC)
	_screen_transition_tween.set_ease(Tween.EASE_IN_OUT)
	_screen_transition_tween.tween_property(
		_screen_transition_curtain,
		"color:a",
		target_alpha,
		duration
	)
	await _screen_transition_tween.finished
	if is_zero_approx(target_alpha):
		_screen_transition_curtain.mouse_filter = Control.MOUSE_FILTER_IGNORE

func _finish_screen_transition() -> void:
	if is_instance_valid(_screen_transition_curtain):
		_screen_transition_curtain.color.a = 0.0
		_screen_transition_curtain.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_screen_transition_active = false

## Refreshes the shared lives/timer HUD for the Host's current round.
func refresh_activity_status() -> void:
	if not _component_is_selected(MinigameDefinitionType.SharedComponent.STATUS_HUD):
		if is_instance_valid(_status_hud):
			_status_hud.visible = false
		return
	if _host == null:
		if is_instance_valid(_status_hud):
			_status_hud.visible = false
		return
	if not is_instance_valid(_status_hud):
		_status_hud = ActivityStatusHudType.new()
		_status_hud.name = "ActivityStatusHud"
		_status_hud.z_index = 20
		add_child(_status_hud)
	_status_hud.bind_to_resources(_host.get_round_resources())
	var requested_visible := bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.STATUS_HUD, true))
	_status_hud.set_component_visibility_requested(requested_visible)
	if not requested_visible:
		_status_hud.visible = false
		_status_hud.modulate.a = 0.0
	_update_activity_status_layout()

## Animates an enabled shared component in or out during the current round.
func set_shared_component_visible(component: int, visible: bool, duration_seconds: float = -1.0) -> bool:
	if not _component_is_selected(component):
		return false
	_component_visibility[component] = visible
	if component == MinigameDefinitionType.SharedComponent.STATUS_HUD and is_instance_valid(_status_hud):
		_status_hud.set_component_visibility_requested(visible)
	var duration := duration_seconds
	if duration < 0.0:
		duration = _host.get_shared_component_transition_duration()
	if component == MinigameDefinitionType.SharedComponent.CORNER_ACTIONS:
		_animate_player_card_positions(duration)
	for node in _get_component_nodes(component):
		var target_visible := visible
		if component == MinigameDefinitionType.SharedComponent.STATUS_HUD and visible and not _status_hud_has_content():
			target_visible = false
		_animate_component_node(node, component, target_visible, duration)
	return true

func is_shared_component_visible(component: int) -> bool:
	return bool(_component_visibility.get(component, false))

func _component_is_selected(component: int) -> bool:
	return _host != null and _host.is_shared_component_selected(component)

func _get_component_nodes(component: int) -> Array[CanvasItem]:
	var nodes: Array[CanvasItem] = []
	match component:
		MinigameDefinitionType.SharedComponent.PLAYER_CARDS:
			for card in _cards.values():
				if is_instance_valid(card):
					nodes.append(card as CanvasItem)
		MinigameDefinitionType.SharedComponent.CORNER_ACTIONS:
			for button in _corner_buttons.values():
				if is_instance_valid(button):
					nodes.append(button as CanvasItem)
		MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS:
			for effect in _reward_effects.values():
				if is_instance_valid(effect):
					nodes.append(effect as CanvasItem)
		MinigameDefinitionType.SharedComponent.STATUS_HUD:
			if is_instance_valid(_status_hud):
				nodes.append(_status_hud)
	return nodes

func _apply_initial_shared_component_visibility() -> void:
	for component in SHARED_COMPONENTS:
		var show_component := bool(_component_visibility.get(component, false))
		if component == MinigameDefinitionType.SharedComponent.STATUS_HUD and show_component and not _status_hud_has_content():
			show_component = false
		for node in _get_component_nodes(component):
			if component == MinigameDefinitionType.SharedComponent.CORNER_ACTIONS:
				var button := node as CornerActionButtonType
				var rest_position: Vector2 = _corner_button_rest_positions.get(button.seat, button.position)
				button.position = _corner_button_hidden_position(button, rest_position)
				button.modulate = Color.WHITE
				button.visible = false
			else:
				node.visible = false
				node.modulate.a = 0.0
			if show_component:
				_animate_component_node(
					node,
					component,
					true,
					_host.get_shared_component_transition_duration()
				)
		if component == MinigameDefinitionType.SharedComponent.STATUS_HUD and is_instance_valid(_status_hud):
			_status_hud.set_component_visibility_requested(bool(_component_visibility.get(component, false)))

func _animate_component_node(node: CanvasItem, component: int, visible: bool, duration: float) -> void:
	if not is_instance_valid(node):
		return
	if component == MinigameDefinitionType.SharedComponent.PLAYER_CARDS:
		var card := node as PlayerCardType
		if card == null or _host == null:
			return
		var target_position := _position_for_seat(_host.get_player_seat(card.player_id))
		_animate_player_card_state(card.player_id, card, target_position, visible, duration, true)
		return
	var instance_id := node.get_instance_id()
	var previous_tween: Tween = _component_tweens.get(instance_id) as Tween
	if previous_tween != null and previous_tween.is_running():
		previous_tween.kill()
	_component_tweens.erase(instance_id)
	if component == MinigameDefinitionType.SharedComponent.CORNER_ACTIONS:
		var button := node as CornerActionButtonType
		var rest_position: Vector2 = _corner_button_rest_positions.get(button.seat, button.position)
		var target_position := rest_position if visible else _corner_button_hidden_position(button, rest_position)
		button.modulate = Color.WHITE
		if visible:
			button.visible = true
		if duration <= 0.0 or not is_inside_tree():
			button.position = target_position
			button.modulate = Color.WHITE
			button.visible = visible
			_component_tweens.erase(instance_id)
			return
		var start_position := button.position
		var tween := create_tween()
		var position_tweener := tween.tween_method(
			_set_corner_button_position.bind(button, start_position, target_position),
			0.0,
			1.0,
			duration
		)
		position_tweener.set_trans(Tween.TRANS_LINEAR)
		if not visible:
			tween.tween_callback(_finish_component_hide.bind(button, component, instance_id))
		_component_tweens[instance_id] = tween
		return
	if visible:
		node.visible = true
	if duration <= 0.0 or not is_inside_tree():
		node.modulate.a = 1.0 if visible else 0.0
		node.visible = visible
		_component_tweens.erase(instance_id)
		return
	var tween := create_tween()
	tween.set_trans(Tween.TRANS_CUBIC)
	tween.set_ease(Tween.EASE_OUT if visible else Tween.EASE_IN)
	tween.tween_property(node, "modulate:a", 1.0 if visible else 0.0, duration)
	if not visible:
		tween.tween_callback(_finish_component_hide.bind(node, component, instance_id))
	_component_tweens[instance_id] = tween

func _finish_component_hide(node: CanvasItem, component: int, instance_id: int) -> void:
	if is_instance_valid(node) and not bool(_component_visibility.get(component, false)):
		node.visible = false
		if component == MinigameDefinitionType.SharedComponent.CORNER_ACTIONS:
			node.modulate = Color.WHITE
		else:
			node.modulate.a = 0.0
	_component_tweens.erase(instance_id)

func _kill_component_tweens() -> void:
	for tween in _component_tweens.values():
		if tween is Tween and tween.is_running():
			tween.kill()
	_component_tweens.clear()
	for tween in _player_card_tweens.values():
		if tween is Tween and tween.is_running():
			tween.kill()
	_player_card_tweens.clear()
	_player_card_tween_targets.clear()

func _set_corner_button_position(progress: float, button: CornerActionButtonType, start_position: Vector2, target_position: Vector2) -> void:
	if not is_instance_valid(button):
		return
	button.position = start_position.lerp(target_position, _fast_out_slow_in(progress))

func _status_hud_has_content() -> bool:
	if _host == null:
		return false
	var resources = _host.get_round_resources()
	return resources != null and (resources.has_lives() or resources.has_timer())

func _clear_player_cards() -> void:
	for tween in _player_card_tweens.values():
		if tween is Tween and tween.is_running():
			tween.kill()
	_player_card_tweens.clear()
	_player_card_tween_targets.clear()
	for card in _cards.values():
		if is_instance_valid(card):
			card.queue_free()
	_cards.clear()
	_player_order.clear()

func _clear_corner_buttons() -> void:
	for button in _corner_buttons.values():
		if is_instance_valid(button):
			button.queue_free()
	_corner_buttons.clear()
	_corner_button_rest_positions.clear()

func _clear_reward_effects() -> void:
	for effect in _reward_effects.values():
		if is_instance_valid(effect):
			effect.stop_reward()
			effect.queue_free()
	_reward_effects.clear()

func _create_reward_effects() -> void:
	if _host == null or _host.is_individual_activity() or not _component_is_selected(MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS):
		return
	for player_id in _player_order:
		var effect := REWARD_CHARACTER_EFFECT_SCENE.instantiate() as RewardCharacterEffectType
		effect.z_index = REWARD_CHARACTER_Z_INDEX
		add_child(effect)
		effect.bind_to_host(_host, player_id)
		_reward_effects[player_id] = effect

func _create_corner_buttons() -> void:
	if _host == null or _host.is_individual_activity() or not _component_is_selected(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS):
		return
	var player_by_seat: Dictionary = {}
	for player_id in _player_order:
		var seat: int = _host.get_player_seat(player_id)
		if DEFAULT_CORNER_BUTTON_TEXTURES.has(seat):
			player_by_seat[seat] = player_id
	for seat in [
		ActivityConfigType.Seat.TOP_LEFT,
		ActivityConfigType.Seat.TOP_RIGHT,
		ActivityConfigType.Seat.BOTTOM_LEFT,
		ActivityConfigType.Seat.BOTTOM_RIGHT,
	]:
		if not player_by_seat.has(seat):
			continue
		var button := CornerActionButtonType.new()
		button.seat = seat
		var player_id: String = player_by_seat[seat]
		var player_texture: Texture2D = _host.get_player_corner_action_texture(player_id)
		button.texture_normal = CornerActionButtonType.create_corner_texture(player_texture, seat)
		if button.texture_normal == null:
			button.texture_normal = DEFAULT_CORNER_BUTTON_TEXTURES[seat]
		button.set_center_icon(_host.get_player_corner_action_icon_texture(player_id))
		button.set_center_icon_rotation(_host.get_seat_rotation(seat))
		button.feedback_tint = CORNER_BUTTON_TINTS[seat]
		button.custom_minimum_size = Vector2.ONE * corner_button_min_size
		button.z_index = CORNER_ACTION_Z_INDEX
		button.corner_pressed.connect(_on_corner_action_pressed)
		add_child(button)
		_corner_buttons[seat] = button

func _on_corner_action_pressed(seat: int) -> void:
	var player_id := ""
	if _host != null:
		for candidate_id in _player_order:
			if _host.get_player_seat(candidate_id) == seat:
				player_id = candidate_id
				break
	corner_button_pressed.emit(seat, player_id)

func _update_corner_button_layout() -> void:
	if _corner_buttons.is_empty():
		return
	var safe_rect: Rect2 = _layout_frame.safe_rect if _layout_frame != null else Rect2(Vector2.ZERO, size)
	var button_size := _responsive_corner_button_size(safe_rect)
	for seat in _corner_buttons:
		var button := get_corner_action_button(seat)
		if button == null:
			continue
		button.set_anchors_preset(Control.PRESET_TOP_LEFT)
		button.size = Vector2.ONE * button_size
		var rest_position: Vector2
		match seat:
			ActivityConfigType.Seat.TOP_RIGHT:
				rest_position = Vector2(safe_rect.end.x - button_size, safe_rect.position.y)
			ActivityConfigType.Seat.BOTTOM_LEFT:
				rest_position = Vector2(safe_rect.position.x, safe_rect.end.y - button_size)
			ActivityConfigType.Seat.BOTTOM_RIGHT:
				rest_position = safe_rect.end - Vector2.ONE * button_size
			_:
				rest_position = safe_rect.position
		_corner_button_rest_positions[seat] = rest_position
		var instance_id := button.get_instance_id()
		var transition_tween: Tween = _component_tweens.get(instance_id) as Tween
		if transition_tween != null and transition_tween.is_running():
			transition_tween.kill()
			_component_tweens.erase(instance_id)
			_animate_component_node(
				button,
				MinigameDefinitionType.SharedComponent.CORNER_ACTIONS,
				bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS, true)),
				_host.get_shared_component_transition_duration()
			)
		else:
			var requested_visible := bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS, true))
			button.position = rest_position if requested_visible else _corner_button_hidden_position(button, rest_position)
			button.visible = requested_visible

func _corner_button_hidden_position(button: CornerActionButtonType, rest_position: Vector2) -> Vector2:
	var outward_direction := Vector2.ZERO
	match button.seat:
		ActivityConfigType.Seat.TOP_LEFT:
			outward_direction = Vector2(-1.0, -1.0)
		ActivityConfigType.Seat.TOP_RIGHT:
			outward_direction = Vector2(1.0, -1.0)
		ActivityConfigType.Seat.BOTTOM_LEFT:
			outward_direction = Vector2(-1.0, 1.0)
		ActivityConfigType.Seat.BOTTOM_RIGHT:
			outward_direction = Vector2(1.0, 1.0)
	return rest_position + Vector2(
		outward_direction.x * button.size.x * CORNER_ACTION_TRAVEL_FACTOR,
		outward_direction.y * button.size.y * CORNER_ACTION_TRAVEL_FACTOR
	)

## Matches the cubic Bezier easing used by Android Compose FastOutSlowInEasing.
func _fast_out_slow_in(progress: float) -> float:
	var target_x := clampf(progress, 0.0, 1.0)
	var low := 0.0
	var high := 1.0
	for _iteration in range(12):
		var parameter := (low + high) * 0.5
		if _cubic_bezier_component(parameter, CORNER_EASING_X1, CORNER_EASING_X2) < target_x:
			low = parameter
		else:
			high = parameter
	return _cubic_bezier_component(
		(low + high) * 0.5,
		CORNER_EASING_Y1,
		CORNER_EASING_Y2
	)

func _cubic_bezier_component(parameter: float, first_control: float, second_control: float) -> float:
	var inverse := 1.0 - parameter
	return (
		3.0 * inverse * inverse * parameter * first_control
		+ 3.0 * inverse * parameter * parameter * second_control
		+ parameter * parameter * parameter
	)

func _on_viewport_size_changed() -> void:
	if not is_inside_tree():
		return
	refresh_layout(get_viewport_rect().size, _safe_insets)

func _apply_layout_to_children() -> void:
	if _layout_enabled and _layout_frame != null:
		_active_game_region = _responsive_game_region(_layout_frame.safe_rect)
		_layout_home_control()
	for player_id in _player_order:
		var card = get_player_card(player_id)
		if card == null:
			continue
		card.set_text_scale(1.55 if _phone_layout else 1.0)
		card.set_profile_size(_active_card_size)
		var target_position := _position_for_seat(_host.get_player_seat(player_id))
		var position_tween: Tween = _player_card_tweens.get(player_id) as Tween
		if position_tween != null and position_tween.is_running():
			_animate_player_card_state(
				player_id,
				card,
				target_position,
				bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.PLAYER_CARDS, false)),
				_host.get_shared_component_transition_duration(),
				true
			)
		else:
			card.position = target_position
	_update_corner_button_layout()
	_update_activity_status_layout()
	_emit_game_region_if_changed()

func _emit_game_region_if_changed() -> void:
	var region := get_game_region_rect()
	if _has_emitted_game_region and region == _last_emitted_game_region:
		return
	_has_emitted_game_region = true
	_last_emitted_game_region = region
	game_region_changed.emit(region)

func _update_activity_status_layout() -> void:
	var safe_rect: Rect2 = (
		_layout_frame.safe_rect
		if _layout_frame != null
		else Rect2(Vector2.ZERO, size)
	)
	_layout_home_control()
	_layout_audio_toggle_control()
	if _result_home_bottom_override and is_instance_valid(_status_hud):
		_status_hud.visible = false
		_status_hud.modulate.a = 0.0
	var groups: Dictionary = {
		MinigameDefinitionType.HomeEdge.TOP: [],
		MinigameDefinitionType.HomeEdge.RIGHT: [],
		MinigameDefinitionType.HomeEdge.BOTTOM: [],
		MinigameDefinitionType.HomeEdge.LEFT: [],
	}
	var home_edge := (
		MinigameDefinitionType.HomeEdge.BOTTOM
		if _result_home_bottom_override
		else (_host.get_home_edge() if _host != null else MinigameDefinitionType.HomeEdge.TOP)
	)
	var audio_edge := (
		MinigameDefinitionType.HomeEdge.BOTTOM
		if _result_home_bottom_override
		else (_host.get_audio_toggle_edge() if _host != null else MinigameDefinitionType.HomeEdge.RIGHT)
	)
	_add_edge_control(groups, home_edge, _home_control)
	_add_edge_control(groups, audio_edge, _audio_toggle_control)
	var status_edge := MinigameDefinitionType.StatusHudEdge.BOTTOM
	if _host != null:
		status_edge = _host.get_status_hud_edge()
	var status_visible := (
		not _result_home_bottom_override
		and is_instance_valid(_status_hud)
		and _status_hud_has_content()
		and bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.STATUS_HUD, true))
	)
	if status_visible:
		_status_hud.pivot_offset = Vector2.ZERO
		_status_hud.scale = Vector2.ONE
		_status_hud.size = Vector2(_status_hud.get_preferred_width(), _status_hud.get_hud_height())
		var hud_home_edge := (
			MinigameDefinitionType.HomeEdge.TOP
			if status_edge == MinigameDefinitionType.StatusHudEdge.TOP
			else MinigameDefinitionType.HomeEdge.BOTTOM
		)
		_add_edge_control(groups, hud_home_edge, _status_hud)
	for edge in [
		MinigameDefinitionType.HomeEdge.TOP,
		MinigameDefinitionType.HomeEdge.RIGHT,
		MinigameDefinitionType.HomeEdge.BOTTOM,
		MinigameDefinitionType.HomeEdge.LEFT,
	]:
		_layout_edge_group(safe_rect, edge, groups[edge])

func _add_edge_control(groups: Dictionary, edge: int, control: Control) -> void:
	if not is_instance_valid(control) or not groups.has(edge):
		return
	control.set_anchors_preset(Control.PRESET_TOP_LEFT)
	groups[edge].append(control)

func _layout_edge_group(safe_rect: Rect2, edge: int, controls: Array) -> void:
	if controls.is_empty():
		return
	var horizontal := edge == MinigameDefinitionType.HomeEdge.TOP or edge == MinigameDefinitionType.HomeEdge.BOTTOM
	var gap := STATUS_HOME_GAP
	var margin := RESULT_HOME_BOTTOM_INSET if _result_home_bottom_override and edge == MinigameDefinitionType.HomeEdge.BOTTOM else HOME_EDGE_MARGIN
	var hud_index := controls.find(_status_hud)
	if horizontal and hud_index >= 0:
		var button_width := 0.0
		for index in controls.size():
			if index == hud_index:
				continue
			button_width += (controls[index] as Control).size.x
		var total_gaps := gap * maxf(float(controls.size() - 1), 0.0)
		var maximum_hud_width := maxf(safe_rect.size.x - margin * 2.0 - button_width - total_gaps, 1.0)
		var scale_by_width := maximum_hud_width / maxf(_status_hud.size.x, 1.0)
		var desired_scale := 1.8 if _phone_layout else 1.0
		var scale_by_density := desired_scale if _phone_layout else clampf(safe_rect.size.y / 800.0, 0.88, 1.0)
		_status_hud.scale = Vector2.ONE * minf(desired_scale, minf(scale_by_width, scale_by_density))
	var visual_sizes: Array[Vector2] = []
	var total_axis := 0.0
	var cross_axis := 0.0
	for control_value in controls:
		var control := control_value as Control
		control.pivot_offset = Vector2.ZERO
		var visual_size := control.size * control.scale
		visual_sizes.append(visual_size)
		total_axis += visual_size.x if horizontal else visual_size.y
		cross_axis = maxf(cross_axis, visual_size.y if horizontal else visual_size.x)
	if controls.size() > 1:
		total_axis += gap * float(controls.size() - 1)
	var axis_limit := safe_rect.size.x if horizontal else safe_rect.size.y
	if total_axis > axis_limit - margin * 2.0:
		var shrink := maxf((axis_limit - margin * 2.0) / total_axis, 0.5)
		for index in controls.size():
			if controls[index] == _status_hud:
				_status_hud.scale *= shrink
				visual_sizes[index] = _status_hud.size * _status_hud.scale
		total_axis = gap * float(maxi(controls.size() - 1, 0))
		for visual_size in visual_sizes:
			total_axis += visual_size.x if horizontal else visual_size.y
	var cursor := (
		safe_rect.position.x + (safe_rect.size.x - total_axis) * 0.5
		if horizontal
		else safe_rect.position.y + (safe_rect.size.y - total_axis) * 0.5
	)
	for index in controls.size():
		var control := controls[index] as Control
		var visual_size := visual_sizes[index]
		if horizontal:
			var row_top := safe_rect.position.y + margin if edge == MinigameDefinitionType.HomeEdge.TOP else safe_rect.end.y - cross_axis - margin
			control.position = Vector2(cursor, row_top + (cross_axis - visual_size.y) * 0.5)
			cursor += visual_size.x + gap
		else:
			var edge_x := safe_rect.position.x + margin if edge == MinigameDefinitionType.HomeEdge.LEFT else safe_rect.end.x - visual_size.x - margin
			control.position = Vector2(edge_x, cursor)
			cursor += visual_size.y + gap

func _layout_home_control() -> void:
	if _host == null or _layout_frame == null:
		return
	var home = _host.get_home_hold_control()
	_home_control = home
	if home == null:
		return
	if home.get_parent() != self:
		home.reparent(self, false)
	home.set_anchors_preset(Control.PRESET_TOP_LEFT)
	var safe_rect: Rect2 = _layout_frame.safe_rect
	var home_diameter := clampf(minf(safe_rect.size.x, safe_rect.size.y) * 0.10, 60.0, 72.0)
	if _phone_layout:
		home_diameter = minf(home_diameter * 1.55, minf(safe_rect.size.x, safe_rect.size.y) * 0.18)
	var home_size := Vector2.ONE * home_diameter
	home.custom_minimum_size = home_size
	home.size = home_size
	if _result_home_priority_active:
		home.z_as_relative = false
		home.z_index = 4096
	else:
		home.z_index = 100
	var home_edge := MinigameDefinitionType.HomeEdge.BOTTOM if _result_home_bottom_override else _host.get_home_edge()
	match home_edge:
		MinigameDefinitionType.HomeEdge.RIGHT:
			home.position = Vector2(
				safe_rect.end.x - home_size.x - HOME_EDGE_MARGIN,
				safe_rect.position.y + (safe_rect.size.y - home_size.y) * 0.5
			)
		MinigameDefinitionType.HomeEdge.BOTTOM:
			var result_inset := RESULT_HOME_BOTTOM_INSET if _result_home_bottom_override else HOME_EDGE_MARGIN
			home.position = Vector2(
				safe_rect.position.x + (safe_rect.size.x - home_size.x) * 0.5,
				safe_rect.end.y - home_size.y - result_inset
			)
		MinigameDefinitionType.HomeEdge.LEFT:
			home.position = Vector2(
				safe_rect.position.x + HOME_EDGE_MARGIN,
				safe_rect.position.y + (safe_rect.size.y - home_size.y) * 0.5
			)
		_:
			home.position = Vector2(
				safe_rect.position.x + (safe_rect.size.x - home_size.x) * 0.5,
				safe_rect.position.y + HOME_EDGE_MARGIN
			)

func _layout_audio_toggle_control() -> void:
	if _host == null or _layout_frame == null or not is_instance_valid(_audio_toggle_control):
		return
	var safe_rect: Rect2 = _layout_frame.safe_rect
	var control_size := _home_control.size if is_instance_valid(_home_control) else Vector2.ONE * 72.0
	_audio_toggle_control.custom_minimum_size = control_size
	_audio_toggle_control.size = control_size
	_audio_toggle_control.pivot_offset = Vector2.ZERO
	if _result_home_priority_active:
		_audio_toggle_control.z_as_relative = false
		_audio_toggle_control.z_index = 4096
	else:
		_audio_toggle_control.z_index = 101
	var audio_edge := (
		MinigameDefinitionType.HomeEdge.BOTTOM
		if _result_home_bottom_override
		else _host.get_audio_toggle_edge()
	)
	match audio_edge:
		MinigameDefinitionType.HomeEdge.RIGHT:
			_audio_toggle_control.position = Vector2(
				safe_rect.end.x - control_size.x - HOME_EDGE_MARGIN,
				safe_rect.position.y + (safe_rect.size.y - control_size.y) * 0.5
			)
		MinigameDefinitionType.HomeEdge.BOTTOM:
			var result_inset := RESULT_HOME_BOTTOM_INSET if _result_home_bottom_override else HOME_EDGE_MARGIN
			_audio_toggle_control.position = Vector2(
				safe_rect.position.x + (safe_rect.size.x - control_size.x) * 0.5,
				safe_rect.end.y - control_size.y - result_inset
			)
		MinigameDefinitionType.HomeEdge.LEFT:
			_audio_toggle_control.position = Vector2(
				safe_rect.position.x + HOME_EDGE_MARGIN,
				safe_rect.position.y + (safe_rect.size.y - control_size.y) * 0.5
			)
		_:
			_audio_toggle_control.position = Vector2(
				safe_rect.position.x + (safe_rect.size.x - control_size.x) * 0.5,
				safe_rect.position.y + HOME_EDGE_MARGIN
			)

func _activate_result_home_priority() -> void:
	if not _result_home_priority_active:
		if is_instance_valid(_home_control):
			_home_z_index_before_result_screen = _home_control.z_index
			_home_z_as_relative_before_result_screen = _home_control.z_as_relative
		if is_instance_valid(_audio_toggle_control):
			_audio_z_index_before_result_screen = _audio_toggle_control.z_index
			_audio_z_as_relative_before_result_screen = _audio_toggle_control.z_as_relative
	_result_home_priority_active = true
	if is_instance_valid(_home_control):
		_home_control.z_as_relative = false
		_home_control.z_index = 4096
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.z_as_relative = false
		_audio_toggle_control.z_index = 4096

func _restore_result_home_priority() -> void:
	if not _result_home_priority_active:
		return
	if is_instance_valid(_home_control):
		_home_control.z_index = _home_z_index_before_result_screen
		_home_control.z_as_relative = _home_z_as_relative_before_result_screen
	if is_instance_valid(_audio_toggle_control):
		_audio_toggle_control.z_index = _audio_z_index_before_result_screen
		_audio_toggle_control.z_as_relative = _audio_z_as_relative_before_result_screen
	_result_home_priority_active = false

func _responsive_card_size(safe_size: Vector2) -> Vector2:
	if _phone_layout:
		var phone_height := minf(player_card_size.y * 1.55, safe_size.y * 0.16)
		var phone_width := minf(player_card_size.x * 1.55, safe_size.x * 0.27)
		var extent_limit := maxf(1.0, (safe_size.y - 2.0 * screen_margin - 12.0) * 0.5)
		phone_width = minf(phone_width, maxf(1.0, extent_limit * 1.41421356 - phone_height))
		return Vector2(phone_width, phone_height)
	# Compact profiles leave room for top and bottom players on short landscape screens.
	if safe_size.y < 680.0:
		var profile_height := minf(player_card_size.y, clampf(safe_size.y * 0.103, 36.0, 48.0))
		var profile_margin := minf(screen_margin, PLAYER_CARD_MARGIN_WITHOUT_CORNER_ACTIONS)
		var desired_width := minf(player_card_size.x, safe_size.x * 0.16)
		if (
			_component_is_selected(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS)
			and bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS, true))
		):
			var preview_rect := Rect2(Vector2.ZERO, safe_size)
			profile_margin = _responsive_player_card_edge_margin(
				preview_rect,
				desired_width
			)
		var max_rotated_extent := maxf(36.0, (safe_size.y - profile_margin * 2.0 - 12.0) * 0.5)
		var max_profile_width := maxf(1.0, max_rotated_extent * 1.41421356 - profile_height)
		return Vector2(minf(desired_width, max_profile_width), profile_height)
	return Vector2(
		minf(player_card_size.x, maxf(1.0, safe_size.x * 0.24)),
		minf(player_card_size.y, maxf(48.0, safe_size.y * 0.12))
	)

func _responsive_corner_button_size(safe_rect: Rect2) -> float:
	var basis := minf(safe_rect.size.x, safe_rect.size.y)
	var fraction := corner_button_viewport_fraction
	if basis < MOBILE_LAYOUT_SHORT_EDGE_THRESHOLD:
		fraction = mobile_corner_button_viewport_fraction
	return clampf(basis * fraction, corner_button_min_size, corner_button_max_size)

func _responsive_game_region(safe_rect: Rect2) -> Rect2:
	# The framework is a transparent overlay, never a layout container around the game.
	return safe_rect

func _position_for_seat(seat: int) -> Vector2:
	var rotation := _host.get_seat_rotation(seat) if _host != null else 0.0
	var visual_size := _rotated_card_size(rotation, _active_card_size)
	var card_margin := _player_card_edge_margin()
	if _layout_enabled and _layout_frame != null:
		var safe_rect: Rect2 = _layout_frame.safe_rect
		if seat == ActivityConfigType.Seat.BOTTOM_RIGHT:
			return safe_rect.end - Vector2(card_margin, card_margin) - visual_size
		if seat == ActivityConfigType.Seat.BOTTOM_LEFT:
			return Vector2(safe_rect.position.x + card_margin, safe_rect.end.y - card_margin - visual_size.y)
		if seat == ActivityConfigType.Seat.TOP_LEFT:
			return safe_rect.position + Vector2(card_margin, card_margin)
		if seat == ActivityConfigType.Seat.TOP_RIGHT:
			return Vector2(safe_rect.end.x - card_margin - visual_size.x, safe_rect.position.y + card_margin)
		return Vector2(-_active_card_size.x, -_active_card_size.y)
	var shell_size := size
	if shell_size.x <= 0.0 or shell_size.y <= 0.0:
		shell_size = Vector2(1280.0, 800.0)
	if seat == ActivityConfigType.Seat.BOTTOM_RIGHT:
		return shell_size - Vector2(card_margin, card_margin) - visual_size
	if seat == ActivityConfigType.Seat.BOTTOM_LEFT:
		return Vector2(card_margin, shell_size.y - card_margin - visual_size.y)
	if seat == ActivityConfigType.Seat.TOP_LEFT:
		return Vector2(card_margin, card_margin)
	if seat == ActivityConfigType.Seat.TOP_RIGHT:
		return Vector2(shell_size.x - card_margin - visual_size.x, card_margin)
	return Vector2(-_active_card_size.x, -_active_card_size.y)

func _player_card_edge_margin() -> float:
	if _host == null or _host.is_individual_activity():
		return screen_margin
	var corner_actions_selected := _component_is_selected(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS)
	var corner_actions_visible := bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.CORNER_ACTIONS, false))
	if corner_actions_selected and corner_actions_visible:
		var safe_rect: Rect2 = _layout_frame.safe_rect if _layout_frame != null else Rect2(Vector2.ZERO, size)
		return _responsive_player_card_edge_margin(safe_rect, _active_card_size.x)
	return minf(screen_margin, PLAYER_CARD_MARGIN_WITHOUT_CORNER_ACTIONS)

func _responsive_player_card_edge_margin(safe_rect: Rect2, profile_width: float) -> float:
	# The card's long edge runs tangent to the circle, so its radial half-width is profile_width / 2.
	var button_radius := _responsive_corner_button_size(safe_rect)
	var radial_margin := button_radius + CORNER_PROFILE_CLEARANCE - profile_width * 0.5
	return maxf(0.0, radial_margin * 0.70710678)

func _animate_player_card_positions(duration: float) -> void:
	for player_id in _player_order:
		var card := get_player_card(player_id)
		if card == null:
			continue
		var target_position := _position_for_seat(_host.get_player_seat(player_id))
		_animate_player_card_state(
			player_id,
			card,
			target_position,
			bool(_component_visibility.get(MinigameDefinitionType.SharedComponent.PLAYER_CARDS, false)),
			duration,
			true
		)

## Position and visibility share one parallel tween so a card can move and enter
## (or leave) at the same time without either animation cancelling the other.
func _animate_player_card_state(
		player_id: String,
		card: PlayerCardType,
		target_position: Vector2,
		visible_after: bool,
		duration: float,
		animate_position: bool
) -> void:
	if not is_instance_valid(card):
		return
	var target_alpha := 1.0 if visible_after else 0.0
	var resolved_position := target_position if animate_position else card.position
	var previous_tween: Tween = _player_card_tweens.get(player_id) as Tween
	var previous_target: Dictionary = _player_card_tween_targets.get(player_id, {})
	if previous_tween != null and previous_tween.is_running():
		var same_position := Vector2(previous_target.get("position", resolved_position)).distance_squared_to(resolved_position) <= 0.25
		var same_alpha := is_equal_approx(float(previous_target.get("alpha", target_alpha)), target_alpha)
		if same_position and same_alpha:
			return
		previous_tween.kill()
	_player_card_tweens.erase(player_id)
	_player_card_tween_targets.erase(player_id)
	if visible_after:
		card.visible = true
	if duration <= 0.0 or not is_inside_tree():
		card.position = resolved_position
		card.modulate.a = target_alpha
		card.visible = visible_after
		return
	var tween := create_tween()
	tween.set_parallel(true)
	if card.position.distance_squared_to(resolved_position) > 0.25:
		var position_tweener := tween.tween_method(
			_set_player_card_position.bind(card, card.position, resolved_position),
			0.0,
			1.0,
			duration
		)
		position_tweener.set_trans(Tween.TRANS_LINEAR)
	if not is_equal_approx(card.modulate.a, target_alpha):
		var visibility_tweener := tween.tween_property(card, "modulate:a", target_alpha, duration)
		visibility_tweener.set_trans(Tween.TRANS_CUBIC)
		visibility_tweener.set_ease(Tween.EASE_OUT if visible_after else Tween.EASE_IN)
	tween.set_parallel(false)
	tween.tween_callback(_finish_player_card_state.bind(player_id, card, resolved_position, visible_after, tween))
	_player_card_tweens[player_id] = tween
	_player_card_tween_targets[player_id] = {"position": resolved_position, "alpha": target_alpha}

func _set_player_card_position(progress: float, card: PlayerCardType, start_position: Vector2, target_position: Vector2) -> void:
	if is_instance_valid(card):
		card.position = start_position.lerp(target_position, _fast_out_slow_in(progress))

func _finish_player_card_state(
		player_id: String,
		card: PlayerCardType,
		target_position: Vector2,
		visible_after: bool,
		tween: Tween
) -> void:
	if _player_card_tweens.get(player_id) != tween:
		return
	if is_instance_valid(card):
		card.position = target_position
		card.modulate.a = 1.0 if visible_after else 0.0
		card.visible = visible_after
	_player_card_tweens.erase(player_id)
	_player_card_tween_targets.erase(player_id)

func _rotated_card_size(rotation: float, card_size: Vector2) -> Vector2:
	var cosine := absf(cos(rotation))
	var sine := absf(sin(rotation))
	return Vector2(
		cosine * card_size.x + sine * card_size.y,
		sine * card_size.x + cosine * card_size.y
	)
