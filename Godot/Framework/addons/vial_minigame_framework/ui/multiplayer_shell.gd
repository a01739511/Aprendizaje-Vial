extends Control
class_name MultiplayerShell

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const Layout2DType = preload("res://addons/vial_minigame_framework/layout/MiniGameLayout2D.gd")
const PlayerCardType = preload("res://addons/vial_minigame_framework/ui/player_card.gd")
const PLAYER_CARD_SCENE = preload("res://addons/vial_minigame_framework/ui/player_card.tscn")

@export var player_card_size: Vector2 = Vector2(220.0, 144.0)
@export var screen_margin: float = 40.0

const HOME_CONTROL_CLEARANCE := 160.0

var _host: ActivityHostType
var _cards: Dictionary = {}
var _player_order: Array[String] = []
var _active_game_region: Rect2
var _active_card_size: Vector2
var _layout_frame
var _layout_enabled := false
var _safe_insets := Rect2()
var _layout := Layout2DType.new()

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	_active_game_region = Rect2(Vector2.ZERO, size)
	_active_card_size = player_card_size
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_on_viewport_size_changed()
	queue_redraw()

## Creates one PlayerCard per player present in the Host roster.
func bind_to_host(host: ActivityHostType) -> void:
	_host = host
	_clear_player_cards()
	if _host == null:
		return
	if _layout_enabled and _layout_frame != null and _safe_insets == Rect2() and size != _layout_frame.viewport_size:
		refresh_layout(size, _safe_insets)
	if not _layout_enabled:
		_active_game_region = Rect2(Vector2.ZERO, size)
		_active_card_size = player_card_size
	_player_order = _host.get_active_player_ids()
	var connector = _host.get_active_connector()
	for player_id in _player_order:
		var card := PLAYER_CARD_SCENE.instantiate() as PlayerCardType
		card.set_anchors_preset(Control.PRESET_TOP_LEFT)
		card.player_id = player_id
		card.set_display_name(_host.get_player_display_name(player_id))
		card.set_text_rotation(_host.get_seat_rotation(_host.get_player_seat(player_id)))
		card.set_profile_size(_active_card_size)
		card.set_points(_initial_player_points(player_id))
		card.position = _position_for_seat(_host.get_player_seat(player_id))
		add_child(card)
		if connector != null:
			card.bind_to_connector(connector)
		_cards[player_id] = card
	_apply_layout_to_children()
	queue_redraw()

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

## Publishes a consumer's current visible score into the shared card.
func set_player_points(player_id: String, points: int) -> void:
	var card := get_player_card(player_id)
	if card != null:
		card.set_points(points)

func _initial_player_points(player_id: String) -> int:
	if _host == null:
		return 0
	var recipient_id := _host.get_score_recipient_id(player_id)
	var scores = _host.get_current_round_scores()
	if scores == null:
		return 0
	var total = scores.get_total(recipient_id)
	return 0 if total == null else total.points

## Returns the clear playfield below the persistent Home control. Player HUD
## elements are drawn above this region and do not form a border around it.
func get_game_region_rect() -> Rect2:
	return Rect2(global_position + _active_game_region.position, _active_game_region.size)

func get_safe_rect() -> Rect2:
	if _layout_frame == null:
		return Rect2(global_position, size)
	return _layout_frame.safe_rect

func get_layout_frame():
	return _layout_frame

func _clear_player_cards() -> void:
	for card in _cards.values():
		if is_instance_valid(card):
			card.queue_free()
	_cards.clear()
	_player_order.clear()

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
		card.set_profile_size(_active_card_size)
		card.position = _position_for_seat(_host.get_player_seat(player_id))

func _layout_home_control() -> void:
	if _host == null or _layout_frame == null:
		return
	var home = _host.get_home_hold_control()
	if home == null:
		return
	if home.get_parent() != self:
		home.reparent(self, false)
	home.set_anchors_preset(Control.PRESET_TOP_LEFT)
	var home_size: Vector2 = home.size
	if home_size.x <= 0.0 or home_size.y <= 0.0:
		home_size = Vector2(144.0, 144.0)
	home.size = home_size
	home.z_index = 10
	var safe_rect: Rect2 = _layout_frame.safe_rect
	match _host.get_home_edge():
		MinigameDefinitionType.HomeEdge.RIGHT:
			home.position = Vector2(safe_rect.end.x - home_size.x, safe_rect.position.y + (safe_rect.size.y - home_size.y) * 0.5)
		MinigameDefinitionType.HomeEdge.BOTTOM:
			home.position = Vector2(safe_rect.position.x + (safe_rect.size.x - home_size.x) * 0.5, safe_rect.end.y - home_size.y)
		MinigameDefinitionType.HomeEdge.LEFT:
			home.position = Vector2(safe_rect.position.x, safe_rect.position.y + (safe_rect.size.y - home_size.y) * 0.5)
		_:
			home.position = Vector2(safe_rect.position.x + (safe_rect.size.x - home_size.x) * 0.5, safe_rect.position.y)

func _responsive_card_size(safe_size: Vector2) -> Vector2:
	# On a short landscape viewport, compact profiles preserve usable screen space.
	if safe_size.y < 500.0:
		return Vector2(
			minf(player_card_size.x, maxf(1.0, safe_size.x * 0.16)),
			minf(player_card_size.y, maxf(1.0, safe_size.y * 0.20))
		)
	return Vector2(
		minf(player_card_size.x, maxf(1.0, safe_size.x * 0.24)),
		minf(player_card_size.y, maxf(1.0, safe_size.y * 0.28))
	)

func _responsive_game_region(safe_rect: Rect2) -> Rect2:
	# Reserve the shared Home control's edge with the same clearance regardless
	# of its selected side. Player cards remain HUD overlays above the playfield.
	var horizontal_clearance := minf(HOME_CONTROL_CLEARANCE, maxf(0.0, safe_rect.size.x))
	var vertical_clearance := minf(HOME_CONTROL_CLEARANCE, maxf(0.0, safe_rect.size.y))
	match _host.get_home_edge() if _host != null else MinigameDefinitionType.HomeEdge.TOP:
		MinigameDefinitionType.HomeEdge.RIGHT:
			return Rect2(safe_rect.position, Vector2(maxf(0.0, safe_rect.size.x - horizontal_clearance), safe_rect.size.y))
		MinigameDefinitionType.HomeEdge.BOTTOM:
			return Rect2(safe_rect.position, Vector2(safe_rect.size.x, maxf(0.0, safe_rect.size.y - vertical_clearance)))
		MinigameDefinitionType.HomeEdge.LEFT:
			return Rect2(safe_rect.position + Vector2(horizontal_clearance, 0.0), Vector2(maxf(0.0, safe_rect.size.x - horizontal_clearance), safe_rect.size.y))
		_:
			return Rect2(
				Vector2(safe_rect.position.x, safe_rect.position.y + vertical_clearance),
				Vector2(safe_rect.size.x, maxf(0.0, safe_rect.size.y - vertical_clearance))
			)

func _position_for_seat(seat: int) -> Vector2:
	var rotation := _host.get_seat_rotation(seat) if _host != null else 0.0
	var visual_size := _rotated_card_size(rotation, _active_card_size)
	if _layout_enabled and _layout_frame != null:
		var safe_rect: Rect2 = _layout_frame.safe_rect
		if seat == ActivityConfigType.Seat.BOTTOM_RIGHT:
			return safe_rect.end - Vector2(screen_margin, screen_margin) - visual_size
		if seat == ActivityConfigType.Seat.BOTTOM_LEFT:
			return Vector2(safe_rect.position.x + screen_margin, safe_rect.end.y - screen_margin - visual_size.y)
		if seat == ActivityConfigType.Seat.TOP_LEFT:
			return safe_rect.position + Vector2(screen_margin, screen_margin)
		if seat == ActivityConfigType.Seat.TOP_RIGHT:
			return Vector2(safe_rect.end.x - screen_margin - visual_size.x, safe_rect.position.y + screen_margin)
		return Vector2(-_active_card_size.x, -_active_card_size.y)
	var shell_size := size
	if shell_size.x <= 0.0 or shell_size.y <= 0.0:
		shell_size = Vector2(1280.0, 800.0)
	if seat == ActivityConfigType.Seat.BOTTOM_RIGHT:
		return shell_size - Vector2(screen_margin, screen_margin) - visual_size
	if seat == ActivityConfigType.Seat.BOTTOM_LEFT:
		return Vector2(screen_margin, shell_size.y - screen_margin - visual_size.y)
	if seat == ActivityConfigType.Seat.TOP_LEFT:
		return Vector2(screen_margin, screen_margin)
	if seat == ActivityConfigType.Seat.TOP_RIGHT:
		return Vector2(shell_size.x - screen_margin - visual_size.x, screen_margin)
	return Vector2(-_active_card_size.x, -_active_card_size.y)

func _rotated_card_size(rotation: float, card_size: Vector2) -> Vector2:
	var cosine := absf(cos(rotation))
	var sine := absf(sin(rotation))
	return Vector2(
		cosine * card_size.x + sine * card_size.y,
		sine * card_size.x + cosine * card_size.y
	)
