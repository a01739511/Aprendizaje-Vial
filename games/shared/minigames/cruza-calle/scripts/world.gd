# ------------------------------------------------------------------------------
# world.gd
# Genera el recorrido del nivel por segmentos: zonas de pasto, calles
# (banqueta + carriles + banqueta) y carreteras rápidas con cebra y semáforo
# peatonal. El número de calles depende del nivel (1..5) y al final siempre
# está la escuela, que es la meta. Crea filas por delante de la cámara y
# libera las que quedan atrás para mantener pocos nodos (fluidez en Android).
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Node2D

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")
const RowScript = preload("res://minigames/cruza-calle/scripts/row.gd")
const HighwayScript = preload("res://minigames/cruza-calle/scripts/highway_group.gd")
const NpcScript = preload("res://minigames/cruza-calle/scripts/npc.gd")

signal highway_phase_changed(group: Node, phase: int)

const SCHOOL_DOOR_COLS := [5, 6, 7]

var rng := RandomNumberGenerator.new()
var rows := {}                      # índice -> fila
var level := 1
var streets_total := 0              # Calles que hay que cruzar antes de la escuela
var street_tops: Array[int] = []    # Fila de la banqueta final de cada calle
var school_row := -1                # Fila de la puerta de la escuela (meta)
var npcs: Array[NpcScript] = []
var _plan: Array[String] = []       # "street", "light" o "highway" en orden
var _plan_index := 0
var _difficulty_range := Vector2.ZERO
var _school_built := false
var _next_index := -8
var _lowest_index := -8
var _grass_toggle := false
var _path_col := CFG.START_COL      # Columna de un camino garantizado sin obstáculos
var _warm_lanes := true
var _countdown_ls: LabelSettings = null


func _ready() -> void:
	y_sort_enabled = true


## Borra todo y genera el inicio del nivel.
## level_value: nivel 1..5; seed_value: semilla (0 = aleatoria).
## Complejidad: O(filas iniciales).
func reset(level_value: int, seed_value: int = 0) -> void:
	for r in rows.values():
		r.queue_free()
	rows.clear()
	for npc in npcs:
		if is_instance_valid(npc):
			npc.queue_free()
	npcs.clear()
	if seed_value == 0:
		rng.randomize()
	else:
		rng.seed = seed_value
	level = clampi(level_value, 1, 5)
	var data := CFG.level_data(level)
	streets_total = int(data["streets"])
	_difficulty_range = data["difficulty"]
	_build_plan(streets_total, int(data["highways"]), int(data["lights"]))
	street_tops.clear()
	school_row = -1
	_school_built = false
	_plan_index = 0
	_next_index = -8
	_lowest_index = -8
	_path_col = CFG.START_COL
	# Zona de inicio: pasto sin obstáculos cerca del jugador.
	while _next_index < 3:
		_make_grass_row(_next_index, _next_index >= -2)
	generate_until(20)


## Las carreteras rápidas y las calles con semáforo nunca son la primera.
## Complejidad: O(n).
func _build_plan(total: int, highways: int, lights: int) -> void:
	_plan.clear()
	for i in total:
		_plan.append("street")
	var slots: Array[int] = []
	for i in range(1, total):
		slots.append(i)
	for h in mini(highways, slots.size()):
		var pick := rng.randi_range(0, slots.size() - 1)
		_plan[slots[pick]] = "highway"
		slots.remove_at(pick)
	for l in mini(lights, slots.size()):
		var pick := rng.randi_range(0, slots.size() - 1)
		_plan[slots[pick]] = "light"
		slots.remove_at(pick)


## Dificultad (0..1) del segmento actual: avanza dentro del rango del nivel
## conforme el jugador se acerca a la escuela. Complejidad: O(1).
func current_difficulty() -> float:
	var t := 0.0
	if streets_total > 1:
		t = float(_plan_index) / float(streets_total - 1)
	return lerpf(_difficulty_range.x, _difficulty_range.y, clampf(t, 0.0, 1.0))


## Factor de separación entre vehículos según la dificultad.
## Complejidad: O(1).
func traffic_density(d: float) -> float:
	return lerpf(CFG.DENSITY_START, CFG.DENSITY_END, d)


## Calles ya cruzadas si el jugador llegó a la fila indicada.
## Complejidad: O(calles).
func streets_crossed(max_row: int) -> int:
	var n := 0
	for top in street_tops:
		if max_row >= top:
			n += 1
	return n


## Devuelve la fila con ese índice o null.
func get_row(row_index: int) -> RowScript:
	return rows.get(row_index, null)


## Genera segmentos hasta cubrir la fila indicada.
## Complejidad: O(filas nuevas).
func generate_until(top_row: int) -> void:
	while _next_index <= top_row:
		_generate_segment()


## Libera las filas que quedaron por debajo de la cámara.
## Complejidad: O(filas liberadas).
func free_below(bottom_row: int) -> void:
	while _lowest_index < bottom_row:
		if rows.has(_lowest_index):
			rows[_lowest_index].queue_free()
			rows.erase(_lowest_index)
		_lowest_index += 1


## Indica si la celda está bloqueada (obstáculo, valla, auto detenido).
## Complejidad: O(v) por los vehículos del carril.
func is_blocked(col: int, row_index: int) -> bool:
	var result := false
	var r := get_row(row_index)
	if col < 0 or col >= CFG.COLS or r == null:
		result = true
	elif r.blocked.has(col):
		result = true
	elif r.is_lane():
		result = r.stopped_vehicle_at(CFG.col_x(col), 30.0)
	return result


## Indica si la celda es la puerta de la escuela (meta del nivel).
func is_goal(col: int, row_index: int) -> bool:
	var r := get_row(row_index)
	return r != null and r.goal_cols.has(col)


# ------------------------------------------------------------------ Segmentos

## Construye el siguiente segmento: calles del plan, luego la escuela y,
## después, solo el jardín de fondo. Complejidad: O(filas del segmento).
func _generate_segment() -> void:
	if _plan_index < _plan.size():
		var d := current_difficulty()
		# Pasto entre calles (más descanso en los niveles bajos).
		if _plan_index > 0:
			var grass := rng.randi_range(0, 2 if level <= 2 else 1)
			for i in grass:
				_make_grass_row(_next_index, true, d)
		if _plan[_plan_index] == "highway":
			_make_highway(d)
		else:
			_make_street(d, _plan[_plan_index] == "light")
		street_tops.append(_next_index - 1)
		_plan_index += 1
	elif not _school_built:
		_make_school()
	else:
		_make_backdrop_row()


## Fila de pasto con árboles, arbustos y rocas; garantiza un camino libre.
## Complejidad: O(COLS).
func _make_grass_row(row_index: int, obstacles: bool, difficulty: float = -1.0) -> void:
	var d := difficulty
	if d < 0.0:
		d = current_difficulty()
	var obstacle_chance := lerpf(CFG.GRASS_OBSTACLE_START, CFG.GRASS_OBSTACLE_END, clampf(d, 0.0, 1.0))
	var r := _new_row(row_index, RowScript.Kind.GRASS)
	_grass_toggle = not _grass_toggle
	r.add_ground("grass_a" if _grass_toggle else "grass_b")
	var next_path := _next_path()
	for c in CFG.COLS:
		var wall := row_index < -2
		var on_path := _between(c, _path_col, next_path)
		if on_path:
			r.keep[c] = true
		var put := wall or (obstacles and not on_path and rng.randf() < obstacle_chance and not (row_index <= 1 and absi(c - CFG.START_COL) <= 1))
		if put:
			var roll := rng.randf()
			if roll < 0.55:
				r.add_obstacle(c, "tree")
			elif roll < 0.85:
				r.add_obstacle(c, "bush")
			else:
				r.add_obstacle(c, "rock")
		elif rng.randf() < 0.12:
			r.add_obstacle(c, "flowers", false)
	_decorate_outside(r, ["tree", "tree", "bush", "rock"])
	_path_col = next_path
	_next_index += 1


## Fila de banqueta. Puede tener hidrantes/bancas y, en carreteras,
## vallas en todas las columnas menos la cebra.
## Complejidad: O(COLS).
func _make_sidewalk(road_above: bool, road_below: bool, group: HighwayScript = null, difficulty: float = -1.0) -> RowScript:
	var r := _new_row(_next_index, RowScript.Kind.SIDEWALK)
	r.add_ground("sidewalk")
	if road_above:
		r.add_edge_mark("curb", 12.0, true, true)
	if road_below:
		r.add_edge_mark("curb", 12.0, false)
	if group != null:
		r.highway = group
		var light_col := group.crosswalk_col - 1
		if light_col < 0:
			light_col = group.crosswalk_col + 2
		for c in CFG.COLS:
			if group.in_crosswalk(c):
				pass
			elif c == light_col:
				_add_light(r, c, group)
			else:
				r.add_obstacle(c, "fence")
		for c in range(-5, 0):
			r.add_obstacle(c, "fence", false)
		for c in range(CFG.COLS, CFG.COLS + 5):
			r.add_obstacle(c, "fence", false)
	else:
		var d := difficulty
		if d < 0.0:
			d = current_difficulty()
		var obstacle_chance := lerpf(CFG.SIDEWALK_OBSTACLE_START, CFG.SIDEWALK_OBSTACLE_END, clampf(d, 0.0, 1.0))
		var next_path := _next_path()
		for c in CFG.COLS:
			if _between(c, _path_col, next_path):
				r.keep[c] = true
			elif rng.randf() < obstacle_chance:
				r.add_obstacle(c, "hydrant" if rng.randf() < 0.6 else "bench")
		_decorate_city(r)
		_path_col = next_path
	_next_index += 1
	return r


## Calle normal: banqueta, 1 a 4 carriles y banqueta con paso peatonal.
## Los carriles de abajo van a la derecha y los de arriba a la izquierda.
## Complejidad: O(carriles).
func _make_street(d: float, with_light: bool = false) -> void:
	var bottom := get_row(_next_index - 1)
	if bottom != null and bottom.kind == RowScript.Kind.SIDEWALK and bottom.highway == null:
		# Reutiliza la banqueta anterior para no duplicar banquetas.
		bottom.add_edge_mark("curb", 12.0, true, true)
	else:
		bottom = _make_sidewalk(true, false, null, d)
	var zebra := _pick_zebra(bottom)
	var lanes := _pick_lane_count(d)
	var right_lanes := lanes / 2
	if lanes % 2 == 1 and rng.randf() < 0.5:
		right_lanes += 1
	var speed_mult := 1.0 + d * 0.40
	var interval_mult := traffic_density(d)
	var group: HighwayScript = null
	if with_light:
		group = HighwayScript.new()
		group.crosswalk_col = zebra
		group.first_lane = _next_index
		group.last_lane = _next_index + lanes - 1
	var street := {
		"first": _next_index,
		"last": _next_index + lanes - 1,
		"zebra": zebra,
		"group": group,
		"scored": false,
	}
	for i in lanes:
		var lane_dir := 1 if i < right_lanes else -1
		var r := _new_row(_next_index, RowScript.Kind.ROAD)
		r.street = street
		r.add_ground("road")
		if i > 0:
			if i == right_lanes:
				r.add_edge_mark("lane_double_yellow", 14.0, false)
			else:
				r.add_edge_mark("lane_dash", 8.0, false)
		_add_zebra(r, zebra, lane_dir, group != null)
		if group != null:
			r.highway = group
			group.lanes.append(r)
		r.setup_lane(lane_dir, _pick_vehicle_kind(d), speed_mult, interval_mult)
		if _warm_lanes:
			r.prewarm_full()
		_next_index += 1
	_path_col = clampi(_path_col, zebra, zebra + 1)
	var top := _make_sidewalk(false, true, null, d)
	if group != null:
		_place_light(bottom, group)
		_place_light(top, group)
		top.add_child(group)
		group.phase_changed.connect(_on_group_phase)
		group.start(rng)
		_spawn_npcs(group, bottom.index, top.index, rng.randi_range(1, 3))


## Elige una zona de cebra cercana al camino garantizado y despeja solo el
## tramo necesario de la banqueta. Complejidad: O(COLS).
func _pick_zebra(bottom: RowScript) -> int:
	var zebra := clampi(_path_col + rng.randi_range(-4, 3), 0, CFG.COLS - 2)
	var reachable := true
	for col in range(mini(_path_col, zebra), maxi(_path_col, zebra + 1) + 1):
		if not bottom.unblock(col):
			reachable = false
	if not reachable:
		zebra = clampi(_path_col, 0, CFG.COLS - 2)
		var other := clampi(_path_col - 1, 0, CFG.COLS - 2)
		if bottom.fixed.has(zebra) or bottom.fixed.has(zebra + 1):
			zebra = other
		bottom.unblock(zebra)
		bottom.unblock(zebra + 1)
	return zebra


## Dibuja la cebra y fija la línea de alto según el sentido del carril.
func _add_zebra(r: RowScript, zebra: int, lane_dir: int, with_stop_line: bool) -> void:
	var crosswalk := CFG.make_sprite("crosswalk", Vector2(zebra * CFG.TILE, -CFG.TILE * 0.5), Vector2.ZERO)
	crosswalk.z_index = -9
	r.add_child(crosswalk)
	var zebra_left := zebra * CFG.TILE
	var zebra_right := zebra_left + CFG.TILE * 2.0
	if lane_dir > 0:
		r.stop_x = zebra_left - 16.0
	else:
		r.stop_x = zebra_right + 16.0
	if with_stop_line:
		var line := CFG.make_sprite("stop_line", Vector2(r.stop_x + lane_dir * 6.0 - 4.0, -CFG.TILE * 0.5), Vector2.ZERO)
		line.z_index = -9
		r.add_child(line)


## Coloca el semáforo a un lado de la cebra sin bloquear el camino.
func _place_light(r: RowScript, group: HighwayScript) -> void:
	var left := group.crosswalk_col - 1
	var right := group.crosswalk_col + 2
	var col := left
	if right < CFG.COLS and (left < 0 or r.keep.has(left)):
		col = right
	_add_light(r, col, group, false)


## Añade peatones que esperan el verde, cruzan despacio y mantienen los autos
## detenidos hasta que llegan a la otra banqueta.
func _spawn_npcs(group: HighwayScript, bottom_row: int, top_row: int, count: int) -> void:
	var kinds: Array = CFG.NPC_KINDS.keys()
	for i in range(kinds.size() - 1, 0, -1):
		var j := rng.randi_range(0, i)
		var temp = kinds[i]
		kinds[i] = kinds[j]
		kinds[j] = temp
	var slots := [80.0, 24.0, 136.0]
	for i in mini(count, slots.size()):
		var npc := NpcScript.new()
		var x: float = float(group.crosswalk_col * CFG.TILE) + float(slots[i])
		npc.setup(kinds[i], group, x, bottom_row, top_row, rng.randf() < 0.5)
		add_child(npc)
		npcs.append(npc)


## Carretera rápida con cebra y semáforo peatonal: banqueta con vallas,
## 4 carriles (2 por sentido) y banqueta con vallas.
## Complejidad: O(carriles).
func _make_highway(d: float) -> void:
	var group := HighwayScript.new()
	# La cebra (2 columnas) incluye la columna del camino garantizado.
	group.crosswalk_col = clampi(_path_col - rng.randi_range(0, 1), 0, CFG.COLS - 2)
	_path_col = clampi(_path_col, group.crosswalk_col, group.crosswalk_col + 1)
	_make_sidewalk(true, false, group, d)
	group.first_lane = _next_index
	var lane_count := 4
	var street := {
		"first": _next_index,
		"last": _next_index + lane_count - 1,
		"zebra": group.crosswalk_col,
		"group": group,
		"scored": false,
	}
	for i in lane_count:
		var lane_dir := 1 if i < lane_count / 2 else -1
		var r := _new_row(_next_index, RowScript.Kind.HIGHWAY)
		r.highway = group
		r.street = street
		r.add_ground("highway")
		if i == 0:
			r.add_edge_mark("highway_edge", 6.0, false)
		elif i == lane_count / 2:
			r.add_edge_mark("lane_double_yellow", 14.0, false)
		else:
			r.add_edge_mark("lane_dash", 8.0, false)
		if i == lane_count - 1:
			r.add_edge_mark("highway_edge", 6.0, true)
		var cw := CFG.make_sprite("crosswalk", Vector2(group.crosswalk_col * CFG.TILE, -CFG.TILE * 0.5), Vector2.ZERO)
		cw.z_index = -9
		r.add_child(cw)
		var cw_left := group.crosswalk_col * CFG.TILE
		var cw_right := cw_left + CFG.TILE * 2.0
		if lane_dir > 0:
			r.stop_x = cw_left - 16.0
		else:
			r.stop_x = cw_right + 16.0
		var line := CFG.make_sprite("stop_line", Vector2(r.stop_x + lane_dir * 6.0 - 4.0, -CFG.TILE * 0.5), Vector2.ZERO)
		line.z_index = -9
		r.add_child(line)
		r.setup_lane(lane_dir, _pick_vehicle_kind(d), CFG.HIGHWAY_SPEED_MULT * (1.0 + d * 0.25), 0.85 * lerpf(1.7, CFG.HIGHWAY_DENSITY_END, d))
		group.lanes.append(r)
		_next_index += 1
	group.last_lane = _next_index - 1
	var top := _make_sidewalk(false, true, group, d)
	top.add_child(group)
	group.phase_changed.connect(_on_group_phase)
	group.start(rng)
	if _warm_lanes:
		for lane in group.lanes:
			lane.prewarm_full()
	_spawn_npcs(group, group.first_lane - 1, top.index, rng.randi_range(1, 2))


## La escuela: explanada libre, fila de entrada con la puerta (meta) y el
## edificio encima. Complejidad: O(COLS).
func _make_school() -> void:
	_school_built = true
	# Explanada frente a la escuela (sin obstáculos).
	var plaza := _new_row(_next_index, RowScript.Kind.SIDEWALK)
	plaza.add_ground("school_yard")
	for c in [-2, CFG.COLS + 1]:
		plaza.add_obstacle(c, "streetlamp", false)
	_next_index += 1
	# Fila de la entrada: jardineras a los lados y la puerta en el centro.
	var entrance := _new_row(_next_index, RowScript.Kind.SCHOOL)
	entrance.add_ground("school_yard")
	for c in CFG.COLS:
		if c in SCHOOL_DOOR_COLS:
			entrance.goal_cols[c] = true
		else:
			entrance.add_obstacle(c, "bush" if c % 2 == 0 else "flowers", true)
	school_row = _next_index
	# El edificio se apoya en el borde superior de la fila de entrada para que
	# el personaje se vea frente a la puerta al llegar.
	var building := CFG.make_sprite("school", Vector2(CFG.PLAY_WIDTH * 0.5, -CFG.TILE * 0.5), Vector2(520.0, 340.0))
	building.z_index = 0
	entrance.add_child(building)
	var sign := Label.new()
	sign.label_settings = _school_sign_settings()
	sign.text = "ESCUELA"
	sign.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	sign.size = Vector2(320.0, 60.0)
	sign.scale = Vector2(2.0, 2.0)
	# Coordenadas locales del sprite (escala 0.5, origen en la base del edificio):
	# letrero sobre la puerta.
	sign.position = Vector2(-320.0, -300.0)
	building.add_child(sign)
	_next_index += 1


## Jardín detrás de la escuela (solo fondo, no transitable).
## Complejidad: O(1).
func _make_backdrop_row() -> void:
	var r := _new_row(_next_index, RowScript.Kind.GRASS)
	_grass_toggle = not _grass_toggle
	r.add_ground("grass_a" if _grass_toggle else "grass_b")
	for c in CFG.COLS:
		r.blocked[c] = true
	if _next_index > school_row + 4:
		for c in range(-4, CFG.COLS + 4):
			if rng.randf() < 0.35:
				r.add_obstacle(c, "tree", false)
	_next_index += 1


func _on_group_phase(group: Node, phase: int) -> void:
	highway_phase_changed.emit(group, phase)


## Coloca un semáforo peatonal con su cuenta regresiva.
## Complejidad: O(1).
func _add_light(r: RowScript, col: int, group: HighwayScript, blocks: bool = true) -> void:
	var s := r.add_obstacle(col, "ped_light_red", blocks)
	if blocks:
		r.fixed[col] = true
		s.position.y -= 2.0
	else:
		s.position.y -= 62.0
	group.lights.append(s)
	# Cuenta regresiva sobre la cabeza del semáforo (coordenadas locales
	# del sprite, que está escalado a 0.5; la etiqueta compensa con 2x).
	var lb := Label.new()
	lb.label_settings = _countdown_settings()
	lb.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	lb.size = Vector2(80.0, 40.0)
	lb.scale = Vector2(2.0, 2.0)
	lb.position = Vector2(-80.0, -400.0)
	lb.visible = false
	s.add_child(lb)
	group.labels.append(lb)


func _countdown_settings() -> LabelSettings:
	if _countdown_ls == null:
		_countdown_ls = LabelSettings.new()
		_countdown_ls.font = CFG.font()
		_countdown_ls.font_size = 30
		_countdown_ls.font_color = Color("3CE07A")
		_countdown_ls.outline_size = 10
		_countdown_ls.outline_color = Color("1E2129")
	return _countdown_ls


func _school_sign_settings() -> LabelSettings:
	var ls := LabelSettings.new()
	ls.font = CFG.font()
	ls.font_size = 40
	ls.font_color = Color("FFF8EC")
	ls.outline_size = 10
	ls.outline_color = Color("8A2B1F")
	return ls


## Mobiliario urbano a los lados de la banqueta (visible en pantallas anchas).
## Complejidad: O(1).
func _decorate_city(r: RowScript) -> void:
	var names := ["streetlamp", "bench", "hydrant", "streetlamp"]
	for c in [-2, CFG.COLS + 1]:
		if rng.randf() < 0.8:
			r.add_obstacle(c, names[rng.randi() % names.size()], false)


## Decoración fuera del área jugable (visible en pantallas anchas).
## Complejidad: O(1).
func _decorate_outside(r: RowScript, options: Array) -> void:
	for c in [-4, -3, -2, -1, CFG.COLS, CFG.COLS + 1, CFG.COLS + 2, CFG.COLS + 3]:
		if rng.randf() < 0.45:
			r.add_obstacle(c, options[rng.randi() % options.size()], false)


func _new_row(row_index: int, kind: int) -> RowScript:
	var r := RowScript.new()
	r.setup(row_index, kind, rng)
	rows[row_index] = r
	add_child(r)
	return r


func _pick_lane_count(d: float) -> int:
	# Las primeras calles tienen 1 o 2 carriles; después aparecen calles más anchas.
	var max_lanes := 2 + int(d * 4.0)
	var roll := rng.randf() + d * 0.25
	var n := 4
	if roll < 0.28:
		n = 1
	elif roll < 0.62:
		n = 2
	elif roll < 0.88:
		n = 3
	return mini(n, mini(max_lanes, 4))


## Elige el tipo de vehículo del carril; con más dificultad aparecen más
## taxis y camiones (más rápidos). Complejidad: O(1).
func _pick_vehicle_kind(d: float) -> String:
	var roll := rng.randf()
	var kind := "carro"
	var truck_limit := 0.20 + d * 0.15
	var taxi_limit := 0.50 + d * 0.30
	if roll < truck_limit:
		kind = "camion"
	elif roll < taxi_limit:
		kind = "taxi"
	return kind


## Siguiente columna del camino garantizado (se mueve a lo más 1 columna).
func _next_path() -> int:
	return clampi(_path_col + rng.randi_range(-1, 1), 0, CFG.COLS - 1)


## Indica si c está entre a y b (inclusive).
func _between(c: int, a: int, b: int) -> bool:
	return c >= mini(a, b) and c <= maxi(a, b)
