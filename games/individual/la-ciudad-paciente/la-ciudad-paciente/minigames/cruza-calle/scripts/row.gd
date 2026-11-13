# ------------------------------------------------------------------------------
# row.gd
# Una fila del mundo: pasto, banqueta, calle o carretera. Las filas de calle y
# carretera son carriles con vehículos de un mismo tipo (y por lo tanto de la
# misma velocidad). Los carriles de carretera obedecen al semáforo peatonal:
# los autos frenan antes de la línea de alto cuando el peatón tiene el paso.
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Node2D

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")
const VehicleScript = preload("res://minigames/cruza-calle/scripts/vehicle.gd")

enum Kind { GRASS, SIDEWALK, ROAD, HIGHWAY, SCHOOL }

const WHEEL_Y := 30.0                # Altura local donde ruedan los vehículos

var index := 0
var kind := Kind.GRASS
var blocked := {}                    # col -> true (árboles, vallas, etc.)
var goal_cols := {}                  # col -> true: puerta de la escuela (meta del nivel)
var highway = null                   # Grupo de semáforo (carretera y sus banquetas)
var street = null                    # Datos de la calle a la que pertenece el carril
var keep := {}                       # col -> true: camino garantizado sin obstáculos
var fixed := {}                      # col -> true: semáforo que no se puede quitar
var _obstacles := {}                 # col -> Sprite2D que bloquea el paso

# --- Datos de carril ---
var dir := 1
var vehicle_kind := "carro"
var cruise_speed := 100.0
var interval := Vector2(2.0, 3.0)
var vehicles: Array[VehicleScript] = []
var stop_x := 0.0                    # X donde debe quedar el frente del vehículo
var _spawn_timer := 0.0
var _rng: RandomNumberGenerator


## Inicializa la fila.
## row_index: número de fila; row_kind: tipo; rng: generador compartido.
## Complejidad: O(1).
func setup(row_index: int, row_kind: Kind, rng: RandomNumberGenerator) -> void:
	index = row_index
	kind = row_kind
	_rng = rng
	position = Vector2(0.0, CFG.row_y(row_index))
	y_sort_enabled = true
	name = "Row%d" % row_index


## Indica si la fila es un carril con tráfico.
func is_lane() -> bool:
	return kind == Kind.ROAD or kind == Kind.HIGHWAY


## Indica si es un lugar seguro para esperar (pasto o banqueta).
func is_safe() -> bool:
	return kind == Kind.GRASS or kind == Kind.SIDEWALK or kind == Kind.SCHOOL


## Agrega el suelo de la fila como una sola franja repetida.
## Complejidad: O(1).
func add_ground(texture_name: String) -> void:
	add_child(CFG.make_strip(texture_name, -CFG.TILE * 0.5, CFG.TILE, -10))


## Agrega una marca horizontal (líneas de carril, bordillos) en el borde
## superior (top = true) o inferior de la fila.
## Complejidad: O(1).
func add_edge_mark(texture_name: String, height: float, top: bool, flip: bool = false) -> void:
	var y := -CFG.TILE * 0.5 - height * 0.5
	if not top:
		y = CFG.TILE * 0.5 - height * 0.5
	var s := CFG.make_strip(texture_name, y, height, -9)
	s.flip_v = flip
	add_child(s)


## Coloca un objeto apoyado en la parte baja de la celda (se ordena por Y).
## col: columna; texture_name: textura; blocks: si impide el paso.
## Complejidad: O(1).
func add_obstacle(col: int, texture_name: String, blocks: bool = true) -> Sprite2D:
	var t := CFG.tex(texture_name)
	var anchor := Vector2(t.get_width(), t.get_height()) * CFG.TEX_SCALE * Vector2(0.5, 1.0)
	var foot := Vector2(CFG.col_x(col), CFG.TILE * 0.5)
	var s := CFG.make_sprite(texture_name, foot, anchor)
	add_child(s)
	if blocks:
		blocked[col] = true
		_obstacles[col] = s
	return s


## Quita el obstáculo de una celda, salvo que sea un semáforo fijo.
## Regresa true si la celda queda libre.
func unblock(col: int) -> bool:
	if not blocked.has(col):
		return true
	if fixed.has(col):
		return false
	if _obstacles.has(col):
		var obstacle: Node = _obstacles[col]
		if is_instance_valid(obstacle):
			obstacle.queue_free()
		_obstacles.erase(col)
	blocked.erase(col)
	return true


## Configura la fila como carril.
## lane_dir: 1 hacia la derecha, -1 hacia la izquierda; kind_name: tipo de
## vehículo; speed_mult: multiplicador (carretera/dificultad); interval_mult:
## factor de separación entre vehículos.
## Complejidad: O(1).
func setup_lane(lane_dir: int, kind_name: String, speed_mult: float, interval_mult: float) -> void:
	dir = lane_dir
	vehicle_kind = kind_name
	var data: Dictionary = CFG.VEHICLES[kind_name]
	var sp: Vector2 = data["speed"]
	cruise_speed = _rng.randf_range(sp.x, sp.y) * speed_mult
	var iv: Vector2 = data["interval"]
	interval = iv * interval_mult
	_spawn_timer = 0.0


## Simula lo necesario para que el carril aparezca con tráfico de lado a lado.
## Complejidad: O(pasos * vehículos).
func prewarm_full() -> void:
	prewarm((CFG.SPAWN_RIGHT - CFG.SPAWN_LEFT) / maxf(cruise_speed, 1.0) + 1.0)


## Simula unos segundos para que el carril ya tenga tráfico al aparecer.
## Complejidad: O(pasos * vehículos).
func prewarm(seconds: float) -> void:
	var steps := int(seconds / 0.1)
	for i in steps:
		_update_lane(0.1)


func _process(delta: float) -> void:
	if is_lane():
		_update_lane(delta)


## Avanza la simulación del carril: aparición, seguimiento, frenado ante
## la línea de alto y salida de vehículos.
## Complejidad: O(v), v = vehículos en el carril.
func _update_lane(delta: float) -> void:
	var must_stop: bool = highway != null and highway.cars_must_stop()
	var ahead: VehicleScript = null
	for v in vehicles:
		var front := v.position.x + dir * v.length * 0.5
		var limit := INF
		if ahead != null:
			var ahead_back := ahead.position.x - dir * ahead.length * 0.5
			limit = (ahead_back - front) * dir - CFG.QUEUE_GAP
		if must_stop and not v.committed:
			var d := (stop_x - front) * dir
			if d > -4.0:
				limit = minf(limit, d)
		var target := v.cruise
		if limit < INF:
			target = minf(target, sqrt(2.0 * CFG.CAR_DECEL * maxf(limit, 0.0)))
		if v.speed < target:
			v.speed = minf(target, v.speed + CFG.CAR_ACCEL * delta)
		else:
			v.speed = target
		# Nunca avanza más allá del límite (línea de alto o auto de enfrente),
		# aunque haya un fotograma lento con un delta grande.
		var step := v.speed * delta
		if limit < INF and step > maxf(limit, 0.0):
			step = maxf(limit, 0.0)
			v.speed = step / maxf(delta, 0.0001)
		v.position.x += dir * step
		ahead = v
	_despawn_exited()
	_spawn_timer -= delta
	if _spawn_timer <= 0.0 and _entrance_clear():
		_spawn_vehicle()
		_spawn_timer = _rng.randf_range(interval.x, interval.y)


## Elimina los vehículos que ya salieron por el otro extremo.
## Complejidad: O(k), k = vehículos eliminados.
func _despawn_exited() -> void:
	var exit_x := CFG.SPAWN_RIGHT
	if dir < 0:
		exit_x = CFG.SPAWN_LEFT
	var done := false
	while not done and not vehicles.is_empty():
		var v: VehicleScript = vehicles[0]
		var back := v.position.x - dir * v.length * 0.5
		if (back - exit_x) * dir > 0.0:
			vehicles.pop_front()
			v.queue_free()
		else:
			done = true


## Revisa que haya espacio en la entrada del carril para otro vehículo.
## Complejidad: O(1).
func _entrance_clear() -> bool:
	if vehicles.is_empty():
		return true
	var last: VehicleScript = vehicles[vehicles.size() - 1]
	var last_back := last.position.x - dir * last.length * 0.5
	var entry := CFG.SPAWN_LEFT
	if dir < 0:
		entry = CFG.SPAWN_RIGHT
	return (last_back - entry) * dir > 150.0


## Crea un vehículo del tipo del carril en la entrada.
## Complejidad: O(1).
func _spawn_vehicle() -> void:
	var data: Dictionary = CFG.VEHICLES[vehicle_kind]
	var names: Array = data["textures"]
	var v := VehicleScript.new()
	v.setup(vehicle_kind, names[_rng.randi() % names.size()], dir, cruise_speed)
	var x := CFG.SPAWN_LEFT - v.length * 0.5
	if dir < 0:
		x = CFG.SPAWN_RIGHT + v.length * 0.5
	v.position = Vector2(x, WHEEL_Y)
	add_child(v)
	vehicles.append(v)


## Al ponerse el semáforo vehicular en ámbar: los vehículos que ya no
## alcanzan a frenar antes de la línea siguen de largo.
## Complejidad: O(v).
func on_cars_stopping() -> void:
	for v in vehicles:
		var front := v.position.x + dir * v.length * 0.5
		var d := (stop_x - front) * dir
		var brake := v.speed * v.speed / (2.0 * CFG.CAR_DECEL)
		v.committed = d < brake + 6.0


## Al volver el verde para los autos, todos pueden avanzar de nuevo.
## Complejidad: O(v).
func on_cars_go() -> void:
	for v in vehicles:
		v.committed = false


## Devuelve el vehículo en movimiento que ocupa la X dada (o null).
## x: centro del jugador; half: medio ancho del jugador.
## Complejidad: O(v).
func moving_vehicle_at(x: float, half: float) -> VehicleScript:
	var found: VehicleScript = null
	for v in vehicles:
		if found == null and v.speed > 20.0 and absf(v.position.x - x) < v.hit_half_length() + half:
			found = v
	return found


## Indica si un vehículo detenido ocupa la celda (no se puede pasar ahí).
## Complejidad: O(v).
func stopped_vehicle_at(x: float, half: float) -> bool:
	var found := false
	for v in vehicles:
		if v.speed <= 20.0 and absf(v.position.x - x) < v.length * 0.5 + half:
			found = true
	return found


## Tiempo (s) que tarda en llegar el vehículo más próximo que se acerca a x.
## Sirve para tocar el claxon de advertencia. Complejidad: O(v).
func time_to_nearest(x: float) -> float:
	var best := INF
	for v in vehicles:
		var front := v.position.x + dir * v.length * 0.5
		var d := (x - front) * dir
		if d > 0.0 and v.speed > 20.0:
			best = minf(best, d / v.speed)
	return best
