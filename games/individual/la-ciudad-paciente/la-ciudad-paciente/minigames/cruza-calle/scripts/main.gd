# ------------------------------------------------------------------------------
# main.gd
# Escena principal del minijuego "Cruza la Calle" (lugar ESCUELA del modo
# individual de Aprendizaje Vial). Se comunica con el marco
# vial_minigame_framework solo a través de su nodo Connector:
#   - Recibe el contexto de la ronda (nivel 1..5 y semilla) y arranca.
#   - Usa las vidas compartidas del marco (3); al acabarse, el nivel no se
#     aprueba.
#   - Suma puntos por cruzar por la cebra, y más por hacerlo con luz verde.
#   - No hay temporizador: tras cruzar las calles del nivel el jugador llega a
#     la escuela; debe alcanzar la meta de puntos del nivel para aprobar.
#     El marco muestra la pantalla de resultado.
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Node2D

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")
const WorldScript = preload("res://minigames/cruza-calle/scripts/world.gd")
const RowScript = preload("res://minigames/cruza-calle/scripts/row.gd")
const PlayerScript = preload("res://minigames/cruza-calle/scripts/player.gd")
const HighwayScript = preload("res://minigames/cruza-calle/scripts/highway_group.gd")
const OverlayScript = preload("res://minigames/cruza-calle/scripts/overlay.gd")
const SfxScript = preload("res://minigames/cruza-calle/scripts/sfx.gd")
const MinigameConnectorType = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

enum State { IDLE, PLAYING, FINISHED }

const SWIPE_MIN := 36.0
const PLAYER_HALF := 24.0
const CAMERA_LEAD := 0.18        # El jugador queda 18% por debajo del centro
const CAM_STIFFNESS := 60.0
const CAM_DAMPING := 15.5        # 2 * sqrt(CAM_STIFFNESS): amortiguamiento crítico
const FALLBACK_LIVES := 3        # Solo si el marco no administra vidas

var state := State.IDLE
var world: WorldScript
var player: PlayerScript
var camera: Camera2D
var overlay: OverlayScript
var sfx: SfxScript

var max_row := 0
var score := 0
var goal := 0
var _connector: MinigameConnectorType
var _level := 1
var _fallback_lives := FALLBACK_LIVES
var _safe_cell := Vector2i(CFG.START_COL, 0)
var _queued := Vector2i.ZERO
var _has_queued := false
var _touch_start := Vector2.ZERO
var _touch_active := false
var _touch_used := false
var _crossing: Dictionary = {}
var _crossing_active := false
var _cross_from_below := false
var _cross_zebra := false
var _cross_green := true
var _horn_cooldown := 0.0
var _moved_once := false
var _result_submitted := false
var _streets_shown := -1
var _tip_index := 0
var _cam_vel := 0.0


func _ready() -> void:
	world = WorldScript.new()
	world.name = "World"
	add_child(world)
	player = PlayerScript.new()
	player.name = "Player"
	world.add_child(player)
	camera = Camera2D.new()
	camera.name = "Camera"
	add_child(camera)
	camera.make_current()
	_add_edge_shades()
	overlay = OverlayScript.new()
	overlay.name = "Overlay"
	add_child(overlay)
	sfx = SfxScript.new()
	sfx.name = "Sfx"
	add_child(sfx)
	# Durante el precalentamiento del Host la escena se dibuja fuera de pantalla:
	# sin sonidos ni efectos secundarios.
	sfx.enabled = not has_meta("vial_startup_warmup")
	player.hop_finished.connect(_on_hop_finished)
	world.highway_phase_changed.connect(_on_highway_phase)
	_tip_index = randi() % CFG.TIPS.size()
	world.reset(1, 1)
	player.place(CFG.START_COL, 0)
	_snap_camera()
	overlay.set_progress(0, world.streets_total)

	_connector = get_node_or_null("Connector") as MinigameConnectorType
	if _connector == null:
		push_error("Cruza la Calle necesita un MinigameConnector.")
		return
	_connector.round_context_received.connect(_on_round_context_received)
	_connector.lives_depleted.connect(_on_lives_depleted)


func _exit_tree() -> void:
	if sfx != null:
		sfx.stop_all()


## Sombras a los lados del área jugable (visibles en pantallas anchas).
## Complejidad: O(1).
func _add_edge_shades() -> void:
	for side in [-1, 1]:
		var r := ColorRect.new()
		r.color = Color(0.05, 0.1, 0.2, 0.22)
		r.size = Vector2(1200, 4000)
		r.position = Vector2(-CFG.PLAY_WIDTH * 0.5 - 1200.0, -2000.0)
		if side > 0:
			r.position.x = CFG.PLAY_WIDTH * 0.5
		r.z_index = 20
		r.mouse_filter = Control.MOUSE_FILTER_IGNORE
		camera.add_child(r)


# ------------------------------------------------------------------ Ronda del marco

## El marco entrega el nivel (1..5) y la semilla: se arma el recorrido y empieza.
## Complejidad: O(filas iniciales).
func _on_round_context_received(context) -> void:
	_level = clampi(int(context.level), 1, 5)
	_result_submitted = false
	var level_data := CFG.level_data(_level)
	goal = int(level_data["goal"])
	world.reset(_level, int(context.activity_seed))
	player.place(CFG.START_COL, 0)
	player.face(Vector2i(0, 1))
	player.start_blink(0.0)
	player.visible = true
	player.modulate.a = 1.0
	_snap_camera()
	max_row = 0
	_fallback_lives = FALLBACK_LIVES
	score = 0
	overlay.set_goal(goal)
	overlay.set_score(score)
	_safe_cell = Vector2i(CFG.START_COL, 0)
	_has_queued = false
	_crossing.clear()
	_crossing_active = false
	_moved_once = false
	_streets_shown = -1
	_update_progress()
	overlay.show_hint(true)
	state = State.PLAYING
	sfx.start_round()
	sfx.play("start")


## Entrega el resultado individual al marco una sola vez.
## passed: true si llegó a la escuela con los puntos mínimos. Complejidad: O(1).
func _submit_result(passed: bool) -> void:
	if _result_submitted:
		return
	_result_submitted = true
	state = State.FINISHED
	sfx.stop_music()
	overlay.show_hint(false)
	if _connector == null:
		return
	var result := IndividualLevelResultType.new()
	result.passed = passed
	var receipt = _connector.submit_individual_result(result)
	if not receipt.accepted:
		push_error("El marco rechazó el resultado individual: %s" % receipt.message)


func _on_lives_depleted() -> void:
	if state != State.PLAYING:
		return
	state = State.FINISHED
	sfx.stop_music()
	player.start_blink(1.2)
	get_tree().create_timer(1.2).timeout.connect(func(): _submit_result(false))


# ------------------------------------------------------------------ Bucle

func _process(delta: float) -> void:
	_update_camera(delta)
	if state == State.PLAYING:
		_horn_cooldown -= delta
		_check_collision()
		_check_horn()


## Cámara que sigue al jugador con un resorte amortiguado y genera/libera filas.
## Complejidad: O(filas nuevas/liberadas).
func _update_camera(delta: float) -> void:
	var view_h := get_viewport().get_visible_rect().size.y
	var target_y := player.position.y - view_h * CAMERA_LEAD
	var accel: float = CAM_STIFFNESS * (target_y - camera.position.y) - CAM_DAMPING * _cam_vel
	var dt := minf(delta, 0.05)
	_cam_vel += accel * dt
	camera.position.y += _cam_vel * dt
	var top_row := int(-(camera.position.y - view_h * 0.5) / CFG.TILE) + 4
	var bottom_row := int(-(camera.position.y + view_h * 0.5) / CFG.TILE) - 3
	world.generate_until(top_row)
	world.free_below(mini(bottom_row, max_row - CFG.MAX_BACK_ROWS - 2))


func _snap_camera() -> void:
	var view_h := get_viewport().get_visible_rect().size.y
	camera.position = Vector2(CFG.PLAY_WIDTH * 0.5, player.position.y - view_h * CAMERA_LEAD)
	_cam_vel = 0.0


# ------------------------------------------------------------------ Entrada

func _unhandled_input(event: InputEvent) -> void:
	if state != State.PLAYING:
		return
	if event is InputEventScreenTouch:
		if event.pressed:
			_touch_start = event.position
			_touch_active = true
			_touch_used = false
		elif _touch_active:
			_touch_active = false
			if not _touch_used:
				request_move(Vector2i(0, 1))
	elif event is InputEventScreenDrag and _touch_active and not _touch_used:
		var d: Vector2 = event.position - _touch_start
		if d.length() >= SWIPE_MIN:
			_touch_used = true
			if absf(d.x) > absf(d.y):
				request_move(Vector2i(1 if d.x > 0.0 else -1, 0))
			else:
				request_move(Vector2i(0, 1 if d.y < 0.0 else -1))
	elif event is InputEventKey and event.pressed and not event.echo:
		match event.keycode:
			KEY_UP, KEY_W, KEY_SPACE:
				request_move(Vector2i(0, 1))
			KEY_DOWN, KEY_S:
				request_move(Vector2i(0, -1))
			KEY_LEFT, KEY_A:
				request_move(Vector2i(-1, 0))
			KEY_RIGHT, KEY_D:
				request_move(Vector2i(1, 0))


## Solicita un movimiento; si el jugador está saltando se guarda uno.
## dir: dirección en la cuadrícula. Complejidad: O(v).
func request_move(dir: Vector2i) -> void:
	if state != State.PLAYING:
		return
	if player.hopping:
		_queued = dir
		_has_queued = true
	else:
		_do_move(dir)


func _on_hop_finished() -> void:
	if _has_queued and state == State.PLAYING:
		_has_queued = false
		_do_move(_queued)


## Ejecuta el movimiento validando límites y obstáculos, y actualiza el
## progreso, la celda segura, el cruce de carretera y la llegada a la escuela.
## Complejidad: O(v).
func _do_move(dir: Vector2i) -> void:
	var c := player.col + dir.x
	var r := player.row + dir.y
	player.face(dir)
	var min_row := maxi(max_row - CFG.MAX_BACK_ROWS, -2)
	if r < min_row or world.is_blocked(c, r):
		player.bump()
		return
	if not _moved_once:
		_moved_once = true
		overlay.show_hint(false)
	var prev_row := player.row
	player.hop_to(c, r)
	sfx.play("hop", -6.0, 0.08)
	if r > max_row:
		max_row = r
		_update_progress()
	var row := world.get_row(r)
	if row.is_safe():
		_safe_cell = Vector2i(c, r)
	_track_crossing(row, c, prev_row)
	if world.is_goal(c, r):
		_reach_school()


func _update_progress() -> void:
	var crossed := world.streets_crossed(max_row)
	if crossed != _streets_shown:
		if _streets_shown >= 0 and crossed > _streets_shown and crossed < world.streets_total:
			overlay.popup("¡Calle cruzada!", Color("FFFFFF"))
		_streets_shown = crossed
		overlay.set_progress(crossed, world.streets_total)


## Llegada a la puerta de la escuela: pequeña animación de entrada y se
## entrega el resultado según los puntos mínimos del nivel. Complejidad: O(1).
func _reach_school() -> void:
	state = State.FINISHED
	_has_queued = false
	sfx.stop_music()
	overlay.set_progress(world.streets_total, world.streets_total)
	var t := create_tween()
	if score < goal:
		overlay.popup("Te faltaron %d puntos. ¡Cruza por la cebra!" % (goal - score), Color("FF5A6A"))
		t.tween_interval(1.8)
		t.tween_callback(func(): _submit_result(false))
		return
	overlay.popup("¡Llegaste a la escuela!", Color("FFD23F"))
	sfx.play("win")
	t.tween_interval(CFG.HOP_TIME + 0.15)
	t.tween_callback(func(): player.face(Vector2i(0, 1)))
	t.tween_property(player, "position:y", player.position.y - 46.0, 0.45).set_trans(Tween.TRANS_SINE)
	t.parallel().tween_property(player, "modulate:a", 0.0, 0.45).set_delay(0.15)
	t.tween_interval(0.6)
	t.tween_callback(func(): _submit_result(true))


## Sigue el cruce de cada calle y registra si se respetaron la cebra y la luz.
## Al llegar a la siguiente banqueta suma puntos una sola vez.
func _track_crossing(row: RowScript, col: int, prev_row: int) -> void:
	if row.is_lane() and row.street != null:
		var street: Dictionary = row.street
		var on_zebra := col == int(street["zebra"]) or col == int(street["zebra"]) + 1
		if not _crossing_active or not is_same(_crossing, street):
			_crossing = street
			_crossing_active = true
			_cross_from_below = prev_row < int(street["first"])
			_cross_zebra = on_zebra
			_cross_green = true
			var group = street["group"]
			if group != null and is_instance_valid(group):
				_cross_green = group.phase == HighwayScript.Phase.WALK
				if not group.is_walk():
					overlay.popup("¡Espera la luz verde!", Color("FF5A6A"))
				elif group.phase == HighwayScript.Phase.WALK_ENDING:
					overlay.popup("¡Si parpadea, no cruces!", Color("FF9F43"))
		elif not on_zebra:
			_cross_zebra = false
	elif _crossing_active and row.is_safe():
		var street := _crossing
		if row.index > int(street["last"]):
			if _cross_from_below and not bool(street["scored"]):
				street["scored"] = true
				_score_crossing(street)
			_crossing_active = false
		elif row.index < int(street["first"]):
			_crossing_active = false


func _score_crossing(street: Dictionary) -> void:
	var group = street["group"]
	var has_light := group != null and is_instance_valid(group)
	if not _cross_zebra:
		_add_score(-CFG.JAYWALK_PENALTY)
		overlay.popup("Cruza por la cebra  -%d" % CFG.JAYWALK_PENALTY, Color("FF5A6A"))
	elif has_light and not _cross_green:
		overlay.popup("¡Espera siempre la luz verde!", Color("FF9F43"))
	elif has_light:
		_add_score(CFG.LIGHT_POINTS)
		overlay.popup("¡Cruce seguro! +%d" % CFG.LIGHT_POINTS, Color("FFD23F"))
		sfx.play("bonus")
	else:
		_add_score(CFG.ZEBRA_POINTS)
		overlay.popup("¡Cruzaste por la cebra! +%d" % CFG.ZEBRA_POINTS, Color("FFD23F"))
		sfx.play("bonus")


func _add_score(delta: int) -> void:
	score = maxi(score + delta, 0)
	overlay.set_score(score, delta)


# ------------------------------------------------------------------ Colisiones

## Revisa si un vehículo en movimiento alcanzó al jugador.
## Complejidad: O(v) del carril del jugador.
func _check_collision() -> void:
	if player.is_invulnerable():
		return
	var row := world.get_row(player.row)
	if row != null and row.is_lane():
		var x := CFG.col_x(player.col)
		if row.moving_vehicle_at(x, PLAYER_HALF) != null:
			_on_hit()


## Pierde una vida (vidas compartidas del marco) con parpadeo clásico y
## regresa a la última zona segura. Complejidad: O(1).
func _on_hit() -> void:
	sfx.play("hit")
	_has_queued = false
	_crossing.clear()
	_crossing_active = false
	var depleted := false
	if _connector != null and _connector.lose_life(1):
		depleted = _connector.get_lives_remaining() <= 0
	else:
		_fallback_lives -= 1
		depleted = _fallback_lives <= 0
	if depleted:
		if state == State.PLAYING:
			_on_lives_depleted()
		return
	player.place(_safe_cell.x, _safe_cell.y)
	player.face(Vector2i(0, 1))
	player.start_blink(CFG.INVULNERABLE_TIME)
	overlay.popup("¡Cuidado!", Color("FF5A6A"))
	overlay.show_tip(_next_tip())


## Toca el claxon si un vehículo está por llegar al jugador (alerta).
## Complejidad: O(v).
func _check_horn() -> void:
	if _horn_cooldown > 0.0 or player.is_invulnerable():
		return
	var row := world.get_row(player.row)
	if row != null and row.is_lane():
		var t := row.time_to_nearest(CFG.col_x(player.col))
		if t < 0.9:
			sfx.play("horn", -3.0, 0.05)
			_horn_cooldown = 2.5


func _on_highway_phase(group: Node, phase: int) -> void:
	if state != State.PLAYING:
		return
	var g: HighwayScript = group
	var near := player.row >= g.first_lane - 3 and player.row <= g.last_lane + 1
	if near and phase == HighwayScript.Phase.WALK:
		sfx.play("ped_beep")


func _next_tip() -> String:
	_tip_index = (_tip_index + 1) % CFG.TIPS.size()
	return CFG.TIPS[_tip_index]
