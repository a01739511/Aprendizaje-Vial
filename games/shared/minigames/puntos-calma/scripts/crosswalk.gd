extends ColorRect

signal event_finished
@onready var game_root: Node = get_parent().get_parent()
@onready var player = game_root.get_node("Player")
@onready var game_manager = game_root.get_node("GameManager")
@onready var crosswalk_visuals: Control = $Visuals

var warning_distance = 600.0

var warning_active = false
var completed = false
var braking_started = false
var braking_distance = 0.0
var stripe_base_bounds: Dictionary = {}

func configure_difficulty(level: int) -> void:
	match clampi(level, 1, 5):
		1: warning_distance = 600.0
		2: warning_distance = 500.0
		3: warning_distance = 425.0
		4: warning_distance = 350.0
		5: warning_distance = 300.0

func _ready() -> void:
	_cache_stripe_bounds()
	_update_perspective()

func _process(delta: float) -> void:
	# get_parent es Main
	var speed = player.speed * 0.5

	position.y += speed * delta
	_update_perspective()

	check_player()

	if position.y > 720:
		event_finished.emit()
		# elimina de escena
		queue_free()

func _cache_stripe_bounds() -> void:
	for stripe in crosswalk_visuals.get_children():
		if not stripe is Polygon2D or stripe.polygon.size() < 4:
			continue

		var left = stripe.polygon[0].x
		var right = stripe.polygon[0].x
		for point in stripe.polygon:
			left = min(left, point.x)
			right = max(right, point.x)
		stripe_base_bounds[stripe] = Vector2(left, right)

func _update_perspective() -> void:
	var crosswalk_size = crosswalk_visuals.size
	if crosswalk_size.x <= 0.0 or crosswalk_size.y <= 0.0:
		return

	var center_y = position.y + crosswalk_visuals.position.y + crosswalk_size.y * 0.5
	var center_depth = clamp((center_y - 370.0) / 350.0, 0.0, 1.0)
	var dash_scale = 0.50 + (center_depth * 0.60)
	var center_half_width = (90.0 + center_depth * 550.0) * 0.9444

	# La carretera tiene distinto ancho en los dos extremos del cruce.
	var top_y = center_y - (crosswalk_size.y * dash_scale * 0.5)
	var bottom_y = center_y + (crosswalk_size.y * dash_scale * 0.5)
	var top_depth = clamp((top_y - 370.0) / 350.0, 0.0, 1.0)
	var bottom_depth = clamp((bottom_y - 370.0) / 350.0, 0.0, 1.0)
	var top_half_width = (90.0 + top_depth * 550.0) * 0.9444
	var bottom_half_width = (90.0 + bottom_depth * 550.0) * 0.9444
	var top_ratio = top_half_width / center_half_width
	var bottom_ratio = bottom_half_width / center_half_width
	var center_x = crosswalk_size.x * 0.5

	crosswalk_visuals.pivot_offset = crosswalk_size * 0.5
	crosswalk_visuals.scale = Vector2((center_half_width * 2.0) / crosswalk_size.x, dash_scale)

	# Cada franja se proyecta como un trapecio: angosto hacia el horizonte,
	# ancho cerca del jugador. Las separaciones también siguen esa perspectiva.
	for stripe in stripe_base_bounds:
		var bounds: Vector2 = stripe_base_bounds[stripe]
		var left = bounds.x
		var right = bounds.y
		var left_top = center_x + (left - center_x) * top_ratio
		var right_top = center_x + (right - center_x) * top_ratio
		var left_bottom = center_x + (left - center_x) * bottom_ratio
		var right_bottom = center_x + (right - center_x) * bottom_ratio
		stripe.polygon = PackedVector2Array([
			Vector2(left_top, 0.0),
			Vector2(right_top, 0.0),
			Vector2(right_bottom, crosswalk_size.y),
			Vector2(left_bottom, crosswalk_size.y)
		])

	# Mantener oculto el cruce hasta que su borde superior llegue al horizonte.
	crosswalk_visuals.visible = top_y >= 370.0

func check_player():
	if completed:
		return
	var distance = player.position.y - position.y

	# El jugador se acerca al cruce
	if distance <= warning_distance and distance > 0:
		if not warning_active:
			warning_active = true
			player.enter_crosswalk()
			game_root.get_node("CrosswalkHint").visible = true
			game_root.get_node("CrosswalkHint/CrosswalkWarning").visible = true

		# Registrar el primer momento que comienza a frenar
		if player.is_braking and not braking_started:
			braking_started = true
			braking_distance = distance

	# El cruce ya pasó al jugador
	if (position.y > player.position.y): #|| (player.is_braking == true):
		if warning_active:
			game_root.get_node("CrosswalkHint/CrosswalkWarning").visible = false
			game_root.get_node("CrosswalkHint").visible = false
			player.exit_crosswalk()

		evaluate_braking()
		completed = true

func evaluate_braking():
	if not braking_started:
		game_manager.register_missed_crosswalk()
		print("Cruce ignorado")
		return

	if braking_distance > 200:
		game_manager.register_early_braking()
		print("Frenado demasiado temprano")

	elif braking_distance >= 100:
		game_manager.register_correct_braking()
		print("¡Frenado ideal!")

	else:
		game_manager.register_late_braking()
		print("Frenado demasiado tarde")
