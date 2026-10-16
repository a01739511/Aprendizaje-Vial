extends Control
class_name RewardCharacterEffect

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const RewardAssignment = preload("res://addons/vial_minigame_framework/core/models/reward_assignment.gd")
const CHARACTER_FORWARD_SCALE := 1.18
const VIEWPORT_ENTRY_GAP := 4.0

@export var reward_color: Color = Color("#f5ca53")
@export var transition_duration: float = 0.2
@export var character_size: Vector2 = Vector2(172.0, 224.0)
@export var slide_offset: Vector2 = Vector2(-220.0, 0.0)

var _body: ColorRect
var _character: TextureRect
var _is_reward_active := false
var _slide_tween: Tween
var _bound_host: Node
var _bound_player_id := ""
var _seat := -1
var _seat_rotation := 0.0
var _rest_position := Vector2.ZERO
var _hidden_position := Vector2.ZERO

func _ready() -> void:
	_body = get_node_or_null("RewardBody") as ColorRect
	_character = get_node_or_null("Character") as TextureRect
	if _body != null:
		_body.color = reward_color
		_body.visible = false
	if _character != null:
		_character.visible = false
		_character.modulate = Color.WHITE
		_character.position = _hidden_position
		_character.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)

## Binds this effect to the Host assignment stream for one player ID.
func bind_to_host(host: Node, player_id: String) -> void:
	if host == null or not host.has_signal("reward_points_assigned"):
		return
	_bound_host = host
	_bound_player_id = player_id
	var callback := Callable(self, "_on_reward_assignment")
	if not host.is_connected("reward_points_assigned", callback):
		host.connect("reward_points_assigned", callback)
	_configure_player_layout()

## Starts the shared reward effect independently from turn highlighting.
func play_reward(texture: Texture2D = null) -> void:
	_is_reward_active = false
	if _body == null:
		_body = get_node_or_null("RewardBody") as ColorRect
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	if _slide_tween != null:
		_slide_tween.kill()
	_configure_player_layout()
	if _character == null or texture == null:
		if _character != null:
			_character.texture = null
			_character.position = _hidden_position
			_character.visible = false
		if _body != null:
			_body.visible = false
		return
	_is_reward_active = true
	_character.texture = texture
	_character.modulate = Color.WHITE
	_character.position = _hidden_position
	_character.visible = true
	if transition_duration <= 0.0 or not is_inside_tree():
		_character.visible = false
		_is_reward_active = false
		return
	_schedule_reward_exit()

## Stops the shared reward effect.
func stop_reward() -> void:
	_is_reward_active = false
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	if _slide_tween != null:
		_slide_tween.kill()
	if _character == null or not _character.visible or transition_duration <= 0.0 or not is_inside_tree():
		if _character != null:
			_character.position = _hidden_position
			_character.visible = false
		return
	_slide_tween = create_tween()
	_slide_tween.set_trans(Tween.TRANS_CUBIC)
	_slide_tween.set_ease(Tween.EASE_IN)
	_slide_tween.tween_property(_character, "position", _hidden_position, transition_duration)
	_slide_tween.tween_callback(_hide_character)

func is_reward_active() -> bool:
	return _is_reward_active

func get_character_texture() -> Texture2D:
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	if _character == null:
		return null
	return _character.texture

func get_character_position() -> Vector2:
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	if _character == null:
		return _hidden_position
	return _character.position

func get_character_rotation() -> float:
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	if _character == null:
		return 0.0
	return _character.rotation

func get_character_size() -> Vector2:
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	if _character == null:
		return Vector2.ZERO
	return _character.size

func is_character_visible() -> bool:
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	return _character != null and _character.visible

func _hide_character() -> void:
	if _character != null:
		_character.position = _hidden_position
		_character.visible = false

func _on_reward_assignment(assignment: RewardAssignment) -> void:
	if assignment == null or assignment.player_id != _bound_player_id:
		return
	play_reward(assignment.character_texture)

func _on_viewport_size_changed() -> void:
	if not _is_reward_active:
		call_deferred("_configure_player_layout")

func _configure_player_layout() -> void:
	if _character == null:
		_character = get_node_or_null("Character") as TextureRect
	if _character == null or _bound_host == null or _bound_player_id.is_empty():
		return
	if not _bound_host.has_method("get_player_seat") or not _bound_host.has_method("get_seat_rotation"):
		return
	_seat = int(_bound_host.get_player_seat(_bound_player_id))
	_seat_rotation = float(_bound_host.get_seat_rotation(_seat))
	if _seat == ActivityConfigType.Seat.INVALID:
		return
	_character.set_anchors_preset(Control.PRESET_TOP_LEFT)
	_character.size = Vector2(maxf(character_size.x, 1.0), maxf(character_size.y, 1.0))
	_character.pivot_offset = _character.size * 0.5
	_character.rotation = _seat_rotation
	_character.scale = Vector2(1.0, CHARACTER_FORWARD_SCALE)
	_character.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	var toward_center := Vector2.ZERO
	if _bound_host.has_method("get_seat_inward_direction"):
		toward_center = _bound_host.get_seat_inward_direction(_seat)
	else:
		match _seat:
			ActivityConfigType.Seat.TOP_LEFT:
				toward_center = Vector2(1.0, 1.0)
			ActivityConfigType.Seat.TOP_RIGHT:
				toward_center = Vector2(-1.0, 1.0)
			ActivityConfigType.Seat.BOTTOM_LEFT:
				toward_center = Vector2(1.0, -1.0)
			ActivityConfigType.Seat.BOTTOM_RIGHT:
				toward_center = Vector2(-1.0, -1.0)
	if toward_center == Vector2.ZERO:
		return
	toward_center = toward_center.normalized()
	var card_corners := _get_player_card_corners()
	var card_center := _get_player_card_center()
	var card_inward_extent := 0.0
	if not card_corners.is_empty():
		card_center = Vector2.ZERO
		for corner in card_corners:
			card_center += corner
		card_center /= float(card_corners.size())
		card_inward_extent = 0.0
		for corner in card_corners:
			card_inward_extent = maxf(card_inward_extent, (corner - card_center).dot(toward_center))
	var boundary := card_center + toward_center * card_inward_extent
	_character.position = Vector2.ZERO
	var character_transform := _character.get_global_transform_with_canvas()
	var character_center := character_transform * (_character.size * 0.5)
	var character_inward_extent := 0.0
	var character_left_extent := 0.0
	var character_right_extent := 0.0
	var character_top_extent := 0.0
	var character_bottom_extent := 0.0
	for local_corner in [Vector2.ZERO, Vector2(_character.size.x, 0.0), _character.size, Vector2(0.0, _character.size.y)]:
		var relative_corner: Vector2 = character_transform.basis_xform(local_corner - _character.size * 0.5)
		character_inward_extent = maxf(character_inward_extent, relative_corner.dot(toward_center))
		character_left_extent = minf(character_left_extent, relative_corner.x)
		character_right_extent = maxf(character_right_extent, relative_corner.x)
		character_top_extent = minf(character_top_extent, relative_corner.y)
		character_bottom_extent = maxf(character_bottom_extent, relative_corner.y)
	# Keep most of the sprite behind the player card. Only a short section
	# enters the playfield so the celebration stays attached to its corner.
	var rest_center_screen := boundary + toward_center * character_inward_extent * 0.1
	var screen_to_local := get_global_transform_with_canvas().affine_inverse()
	var parent_center_screen := get_global_transform_with_canvas() * (_character.size * 0.5)
	_rest_position = _character.position + screen_to_local * rest_center_screen - screen_to_local * parent_center_screen
	var viewport_rect := get_viewport_rect()
	var hidden_center_screen := Vector2.ZERO
	match _seat:
		ActivityConfigType.Seat.TOP_LEFT:
			hidden_center_screen = Vector2(
				viewport_rect.position.x - character_right_extent - VIEWPORT_ENTRY_GAP,
				viewport_rect.position.y - character_bottom_extent - VIEWPORT_ENTRY_GAP
			)
		ActivityConfigType.Seat.TOP_RIGHT:
			hidden_center_screen = Vector2(
				viewport_rect.end.x - character_left_extent + VIEWPORT_ENTRY_GAP,
				viewport_rect.position.y - character_bottom_extent - VIEWPORT_ENTRY_GAP
			)
		ActivityConfigType.Seat.BOTTOM_LEFT:
			hidden_center_screen = Vector2(
				viewport_rect.position.x - character_right_extent - VIEWPORT_ENTRY_GAP,
				viewport_rect.end.y - character_top_extent + VIEWPORT_ENTRY_GAP
			)
		ActivityConfigType.Seat.BOTTOM_RIGHT:
			hidden_center_screen = Vector2(
				viewport_rect.end.x - character_left_extent + VIEWPORT_ENTRY_GAP,
				viewport_rect.end.y - character_top_extent + VIEWPORT_ENTRY_GAP
			)
	_hidden_position = _character.position + screen_to_local * hidden_center_screen - screen_to_local * parent_center_screen
	slide_offset = _hidden_position
	_character.position = _hidden_position

func _get_player_card_corners() -> PackedVector2Array:
	if _bound_host.has_method("get_shared_shell"):
		var shell = _bound_host.get_shared_shell()
		if shell != null and shell.has_method("get_player_card"):
			var card = shell.get_player_card(_bound_player_id)
			if card is Control and card.has_method("get_profile_global_corners"):
				return card.get_profile_global_corners()
	return PackedVector2Array()

func _get_player_card_center() -> Vector2:
	if _bound_host.has_method("get_shared_shell"):
		var shell = _bound_host.get_shared_shell()
		if shell != null and shell.has_method("get_player_card"):
			var card = shell.get_player_card(_bound_player_id)
			if card is Control:
				return card.get_global_rect().get_center()
	var safe_rect := Rect2(Vector2.ZERO, get_viewport_rect().size)
	if _bound_host.has_method("get_shared_shell"):
		var shell = _bound_host.get_shared_shell()
		if shell != null and shell.has_method("get_safe_rect"):
			safe_rect = shell.get_safe_rect()
	var tag_size := Vector2(220.0, 144.0)
	var projected_tag_size := _rotated_size(tag_size, _seat_rotation)
	var tag_position := safe_rect.position + Vector2(40.0, 40.0)
	if _seat == ActivityConfigType.Seat.BOTTOM_RIGHT:
		tag_position = safe_rect.end - Vector2(40.0, 40.0) - projected_tag_size
	elif _seat == ActivityConfigType.Seat.BOTTOM_LEFT:
		tag_position = Vector2(safe_rect.position.x + 40.0, safe_rect.end.y - 40.0 - projected_tag_size.y)
	elif _seat == ActivityConfigType.Seat.TOP_RIGHT:
		tag_position = Vector2(safe_rect.end.x - 40.0 - projected_tag_size.x, safe_rect.position.y + 40.0)
	return tag_position + projected_tag_size * 0.5

func _rotated_size(unrotated_size: Vector2, rotation: float) -> Vector2:
	var cosine := absf(cos(rotation))
	var sine := absf(sin(rotation))
	return Vector2(
		cosine * unrotated_size.x + sine * unrotated_size.y,
		sine * unrotated_size.x + cosine * unrotated_size.y
	)

func _schedule_reward_exit() -> void:
	if _character == null:
		return
	if not is_inside_tree():
		return
	if _slide_tween != null:
		_slide_tween.kill()
	_slide_tween = create_tween()
	_slide_tween.set_trans(Tween.TRANS_CUBIC)
	_slide_tween.set_ease(Tween.EASE_OUT)
	_slide_tween.tween_property(_character, "position", _rest_position, transition_duration)
	_slide_tween.set_ease(Tween.EASE_IN)
	_slide_tween.tween_property(_character, "position", _hidden_position, transition_duration)
	_slide_tween.tween_callback(_finish_reward)

func _finish_reward() -> void:
	_is_reward_active = false
	if _character != null:
		_character.position = _hidden_position
		_character.visible = false
