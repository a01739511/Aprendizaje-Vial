extends RefCounted
class_name MiniGameLayoutFrame

const LOGICAL_SIZE := Vector2(2560.0, 1600.0)

var viewport_size: Vector2
var scale: float
var content_rect: Rect2
var safe_rect: Rect2
var logical_viewport_size: Vector2
var horizontal_expansion: float

func _init(
    resolved_viewport_size: Vector2,
    resolved_scale: float,
    resolved_content_rect: Rect2,
    resolved_safe_rect: Rect2,
    resolved_horizontal_expansion: float
) -> void:
    viewport_size = resolved_viewport_size
    scale = resolved_scale
    content_rect = resolved_content_rect
    safe_rect = resolved_safe_rect
    logical_viewport_size = viewport_size / scale
    horizontal_expansion = resolved_horizontal_expansion

func logical_to_viewport(point: Vector2) -> Vector2:
    return point * scale

func viewport_to_logical(point: Vector2) -> Vector2:
    return point / scale

