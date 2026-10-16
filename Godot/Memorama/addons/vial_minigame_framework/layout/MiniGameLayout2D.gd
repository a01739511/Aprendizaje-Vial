extends RefCounted
class_name MiniGameLayout2D

const LayoutFrame = preload("res://addons/vial_minigame_framework/layout/MiniGameLayoutFrame.gd")
const LOGICAL_SIZE := Vector2(2560.0, 1600.0)
const DEFAULT_SAFE_HORIZONTAL_MARGIN := 0.0

func frame_for(
    viewport_size: Vector2,
    safe_insets: Rect2 = Rect2()
):
    var resolved_width: float = max(viewport_size.x, 0.0)
    var resolved_height: float = max(viewport_size.y, 0.0)
    var resolved_viewport := Vector2(resolved_width, resolved_height)
    var resolved_scale: float = min(
        resolved_width / LOGICAL_SIZE.x,
        resolved_height / LOGICAL_SIZE.y
    )
    resolved_scale = max(resolved_scale, 0.0001)

    var logical_width: float = resolved_width / resolved_scale
    var horizontal_expansion: float = max(logical_width - LOGICAL_SIZE.x, 0.0)
    var horizontal_margin: float = DEFAULT_SAFE_HORIZONTAL_MARGIN * resolved_scale
    var left_inset: float = max(horizontal_margin, safe_insets.position.x)
    var top_inset: float = max(0.0, safe_insets.position.y)
    var right_inset: float = max(horizontal_margin, safe_insets.size.x)
    var bottom_inset: float = max(0.0, safe_insets.size.y)
    var safe_rect := Rect2(
        Vector2(left_inset, top_inset),
        Vector2(
            max(resolved_width - left_inset - right_inset, 0.0),
            max(resolved_height - top_inset - bottom_inset, 0.0)
        )
    )

    return LayoutFrame.new(
        resolved_viewport,
        resolved_scale,
        Rect2(Vector2.ZERO, resolved_viewport),
        safe_rect,
        horizontal_expansion
    )

