# ------------------------------------------------------------------------------
# overlay.gd
# Capa de interfaz propia del minijuego (debajo de la interfaz compartida del
# marco): progreso hacia la escuela, mensajes emergentes, consejos de
# seguridad vial y la ayuda inicial de controles. Las vidas, el botón de casa,
# el silencio y la pantalla de resultado los pone el marco.
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends CanvasLayer

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")

const C_DARK := Color("3A2450")
const C_GOAL := Color("2FA35B")
const C_PURPLE := Color("9A5CE6")
const C_CREAM := Color("F7F1FF")

var _progress_label: Label
var _progress_bar: ProgressBar
var _score_label: Label
var _score_panel: PanelContainer
var _score_tween: Tween
var _goal := 0
var _popup_label: Label
var _popup_tween: Tween
var _tip_panel: PanelContainer
var _tip_label: Label
var _hint: Control
var _root: Control


func _ready() -> void:
	# La interfaz del marco usa la capa 3; esta queda por debajo.
	layer = 2
	_root = Control.new()
	_root.set_anchors_preset(Control.PRESET_FULL_RECT)
	_root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var theme := Theme.new()
	theme.default_font = CFG.font()
	theme.default_font_size = 28
	_root.theme = theme
	add_child(_root)
	_build_progress()
	_build_popup()
	_build_tip()
	_build_hint()


func _box(bg: Color, border: Color, radius: int = 24, bottom: int = 6) -> StyleBoxFlat:
	var sb := StyleBoxFlat.new()
	sb.bg_color = bg
	sb.border_color = border
	sb.set_border_width_all(3)
	sb.border_width_bottom = bottom
	sb.set_corner_radius_all(radius)
	sb.shadow_color = Color(0, 0, 0, 0.16)
	sb.shadow_size = 8
	sb.shadow_offset = Vector2(0, 4)
	sb.content_margin_left = 18
	sb.content_margin_right = 18
	sb.content_margin_top = 8
	sb.content_margin_bottom = 10
	sb.anti_aliasing = true
	return sb


func _label(text: String, size: int, color: Color = C_DARK, outline: int = 0) -> Label:
	var l := Label.new()
	l.text = text
	l.add_theme_font_size_override("font_size", size)
	l.add_theme_color_override("font_color", color)
	if outline > 0:
		l.add_theme_constant_override("outline_size", outline)
		l.add_theme_color_override("font_outline_color", C_DARK)
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	return l


# ------------------------------------------------------------------ Progreso

func _build_progress() -> void:
	var bar := HBoxContainer.new()
	bar.position = Vector2(20, 20)
	bar.add_theme_constant_override("separation", 12)
	bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_root.add_child(bar)
	var panel := PanelContainer.new()
	panel.add_theme_stylebox_override("panel", _box(Color(1, 1, 1, 0.9), Color(1, 1, 1, 0.0), 24, 0))
	panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	bar.add_child(panel)
	var h := HBoxContainer.new()
	h.add_theme_constant_override("separation", 10)
	h.mouse_filter = Control.MOUSE_FILTER_IGNORE
	panel.add_child(h)
	var icon := TextureRect.new()
	icon.texture = CFG.tex("school_icon")
	icon.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	icon.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	icon.custom_minimum_size = Vector2(48, 48)
	icon.mouse_filter = Control.MOUSE_FILTER_IGNORE
	h.add_child(icon)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", 2)
	v.mouse_filter = Control.MOUSE_FILTER_IGNORE
	h.add_child(v)
	_progress_label = _label("Rumbo a la escuela", 22)
	_progress_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_LEFT
	_progress_label.autowrap_mode = TextServer.AUTOWRAP_OFF
	v.add_child(_progress_label)
	_progress_bar = ProgressBar.new()
	_progress_bar.custom_minimum_size = Vector2(220, 14)
	_progress_bar.show_percentage = false
	_progress_bar.min_value = 0.0
	_progress_bar.max_value = 1.0
	var bg := StyleBoxFlat.new()
	bg.bg_color = Color("E4D8F3")
	bg.set_corner_radius_all(7)
	var fill := StyleBoxFlat.new()
	fill.bg_color = C_PURPLE
	fill.set_corner_radius_all(7)
	_progress_bar.add_theme_stylebox_override("background", bg)
	_progress_bar.add_theme_stylebox_override("fill", fill)
	_progress_bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	v.add_child(_progress_bar)
	_build_score(bar)


func _build_score(bar: HBoxContainer) -> void:
	_score_panel = PanelContainer.new()
	_score_panel.add_theme_stylebox_override("panel", _box(Color(1, 1, 1, 0.9), Color(1, 1, 1, 0.0), 24, 0))
	_score_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	bar.add_child(_score_panel)
	var content := HBoxContainer.new()
	content.add_theme_constant_override("separation", 8)
	content.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_score_panel.add_child(content)
	var star := TextureRect.new()
	star.texture = CFG.tex("star")
	star.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	star.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	star.custom_minimum_size = Vector2(40, 48)
	star.mouse_filter = Control.MOUSE_FILTER_IGNORE
	content.add_child(star)
	_score_label = _label("0", 30)
	_score_label.autowrap_mode = TextServer.AUTOWRAP_OFF
	_score_label.custom_minimum_size = Vector2(112, 0)
	content.add_child(_score_label)


func set_goal(goal: int) -> void:
	_goal = maxi(goal, 0)


func set_score(points: int, delta: int = 0) -> void:
	_score_label.text = "%d/%d" % [points, _goal] if _goal > 0 else str(points)
	var settled_color: Color = C_GOAL if _goal > 0 and points >= _goal else C_DARK
	if delta == 0:
		_score_label.add_theme_color_override("font_color", settled_color)
		return
	_score_label.add_theme_color_override("font_color", C_GOAL if delta > 0 else Color("E23D5A"))
	if _score_tween != null and _score_tween.is_running():
		_score_tween.kill()
	_score_panel.pivot_offset = _score_panel.size * 0.5
	_score_panel.scale = Vector2(1.18, 1.18)
	_score_tween = create_tween()
	_score_tween.tween_property(_score_panel, "scale", Vector2.ONE, 0.3).set_trans(Tween.TRANS_BACK)
	_score_tween.tween_callback(func(): _score_label.add_theme_color_override("font_color", settled_color))


## Actualiza el avance hacia la escuela.
## crossed: calles cruzadas; total: calles del nivel. Complejidad: O(1).
func set_progress(crossed: int, total: int) -> void:
	if crossed >= total:
		_progress_label.text = "¡La escuela está enfrente!"
	else:
		_progress_label.text = "Calles: %d de %d" % [crossed, total]
	var target := float(crossed) / float(maxi(total, 1))
	var t := create_tween()
	t.tween_property(_progress_bar, "value", target, 0.35).set_trans(Tween.TRANS_SINE)


# ------------------------------------------------------------------ Mensajes

func _build_popup() -> void:
	_popup_label = _label("", 52, Color.WHITE, 14)
	_popup_label.anchor_left = 0.5
	_popup_label.anchor_right = 0.5
	_popup_label.anchor_top = 0.5
	_popup_label.anchor_bottom = 0.5
	_popup_label.offset_left = -360
	_popup_label.offset_right = 360
	_popup_label.offset_top = -250
	_popup_label.offset_bottom = -150
	_popup_label.modulate.a = 0.0
	_root.add_child(_popup_label)


## Mensaje grande que aparece y se desvanece.
## text: mensaje; color: color del texto. Complejidad: O(1).
func popup(text: String, color: Color = Color.WHITE) -> void:
	if _popup_tween != null and _popup_tween.is_running():
		_popup_tween.kill()
	_popup_label.text = text
	_popup_label.add_theme_color_override("font_color", color)
	_popup_label.modulate.a = 1.0
	_popup_label.scale = Vector2(0.6, 0.6)
	_popup_label.pivot_offset = Vector2(360, 50)
	_popup_tween = create_tween()
	_popup_tween.tween_property(_popup_label, "scale", Vector2.ONE, 0.25).set_trans(Tween.TRANS_BACK)
	_popup_tween.tween_interval(0.9)
	_popup_tween.tween_property(_popup_label, "modulate:a", 0.0, 0.35)


func _build_tip() -> void:
	_tip_panel = PanelContainer.new()
	_tip_panel.add_theme_stylebox_override("panel", _box(C_CREAM, C_PURPLE, 24, 6))
	_tip_panel.anchor_left = 0.5
	_tip_panel.anchor_right = 0.5
	_tip_panel.anchor_top = 1.0
	_tip_panel.anchor_bottom = 1.0
	_tip_panel.offset_left = -440
	_tip_panel.offset_right = 440
	_tip_panel.offset_top = -150
	_tip_panel.offset_bottom = -28
	_tip_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_tip_panel.modulate.a = 0.0
	_tip_label = _label("", 26)
	_tip_panel.add_child(_tip_label)
	_root.add_child(_tip_panel)


## Muestra un consejo de seguridad vial por unos segundos.
## Complejidad: O(1).
func show_tip(text: String, seconds: float = 3.0) -> void:
	_tip_label.text = text
	var t := create_tween()
	t.tween_property(_tip_panel, "modulate:a", 1.0, 0.2)
	t.tween_interval(seconds)
	t.tween_property(_tip_panel, "modulate:a", 0.0, 0.4)


func _build_hint() -> void:
	var v := VBoxContainer.new()
	# Esquina inferior izquierda para no tapar al personaje.
	v.anchor_left = 0.0
	v.anchor_right = 0.0
	v.anchor_top = 1.0
	v.anchor_bottom = 1.0
	v.offset_left = 24
	v.offset_right = 404
	v.offset_top = -240
	v.offset_bottom = -30
	v.alignment = BoxContainer.ALIGNMENT_CENTER
	v.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var hand := TextureRect.new()
	hand.texture = CFG.tex("hand_tap")
	hand.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	hand.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	hand.custom_minimum_size = Vector2(90, 90)
	hand.mouse_filter = Control.MOUSE_FILTER_IGNORE
	v.add_child(hand)
	v.add_child(_label("Toca para avanzar\nDesliza para moverte", 30, Color.WHITE, 12))
	_hint = v
	_hint.visible = false
	_root.add_child(v)
	var t := create_tween().set_loops()
	t.tween_property(hand, "position:y", -14.0, 0.4).as_relative().set_trans(Tween.TRANS_SINE)
	t.tween_property(hand, "position:y", 14.0, 0.4).as_relative().set_trans(Tween.TRANS_SINE)


func show_hint(on: bool) -> void:
	_hint.visible = on
