extends Node2D
class_name MiniGameSurface2D

const Layout2D = preload("res://addons/vial_minigame_framework/layout/MiniGameLayout2D.gd")

signal layout_changed(frame)

var frame
var _layout = Layout2D.new()

func _ready() -> void:
    get_viewport().size_changed.connect(_refresh_from_viewport)
    _refresh_from_viewport()

func refresh(viewport_size: Vector2, safe_insets: Rect2 = Rect2()):
    frame = _layout.frame_for(viewport_size, safe_insets)
    layout_changed.emit(frame)
    return frame

func logical_to_viewport(point: Vector2) -> Vector2:
    if frame == null:
        return point
    return frame.logical_to_viewport(point)

func _refresh_from_viewport() -> void:
    refresh(get_viewport_rect().size)

