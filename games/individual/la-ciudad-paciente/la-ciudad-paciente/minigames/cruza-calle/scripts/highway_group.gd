# ------------------------------------------------------------------------------
# highway_group.gd
# Controla el semáforo peatonal de una carretera rápida: ciclo de fases,
# sprites de los semáforos (rojo / verde / verde parpadeando), cuenta
# regresiva y aviso a los carriles para que los autos frenen o avancen.
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Node

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")
const RowScript = preload("res://minigames/cruza-calle/scripts/row.gd")

enum Phase { CARS_GO, CARS_STOPPING, WALK, WALK_ENDING }

signal phase_changed(group: Node, phase: int)

var phase := Phase.CARS_GO
var crosswalk_col := 3            # Primera de las dos columnas de la cebra
var first_lane := 0               # Índice de fila del primer carril
var last_lane := 0                # Índice de fila del último carril
var lanes: Array[RowScript] = []
var lights: Array[Sprite2D] = []
var labels: Array[Label] = []
var walkers := 0                  # Peatones que siguen dentro de la calle
var _time_left := CFG.LIGHT_CARS_GO
var _blink := 0.0


## Inicia el ciclo en un punto aleatorio para que no todos los semáforos
## cambien al mismo tiempo. Complejidad: O(1).
func start(rng: RandomNumberGenerator) -> void:
	phase = Phase.CARS_GO
	_time_left = rng.randf_range(2.0, CFG.LIGHT_CARS_GO)
	_refresh_lights()


## Los autos deben detenerse antes de la línea de alto.
func cars_must_stop() -> bool:
	return phase != Phase.CARS_GO or walkers > 0


## El peatón tiene el paso (verde fijo o parpadeando).
func is_walk() -> bool:
	return phase == Phase.WALK or phase == Phase.WALK_ENDING


## Indica si la columna forma parte del paso de cebra.
func in_crosswalk(col: int) -> bool:
	return col == crosswalk_col or col == crosswalk_col + 1


## Segundos restantes de verde peatonal (0 si está en rojo).
func walk_seconds_left() -> float:
	var left := 0.0
	if phase == Phase.WALK:
		left = _time_left + CFG.LIGHT_WALK_ENDING
	elif phase == Phase.WALK_ENDING:
		left = _time_left
	return left


func _process(delta: float) -> void:
	_prune()
	_time_left -= delta
	if _time_left <= 0.0:
		_next_phase()
	if phase == Phase.WALK_ENDING:
		_blink += delta
		var on := int(_blink / 0.25) % 2 == 0
		for l in lights:
			l.modulate.a = 1.0 if on else 0.45
	_update_labels()


## Quita referencias a filas/semáforos que ya se liberaron (quedaron atrás
## de la cámara) mientras la banqueta superior sigue viva.
## Complejidad: O(carriles + semáforos).
func _prune() -> void:
	lanes = lanes.filter(func(x): return is_instance_valid(x))
	lights = lights.filter(func(x): return is_instance_valid(x))
	labels = labels.filter(func(x): return is_instance_valid(x))


## Avanza a la siguiente fase del ciclo y avisa a los carriles.
## Complejidad: O(carriles * vehículos).
func _next_phase() -> void:
	match phase:
		Phase.CARS_GO:
			phase = Phase.CARS_STOPPING
			_time_left = CFG.LIGHT_CARS_STOPPING
			for lane in lanes:
				lane.on_cars_stopping()
		Phase.CARS_STOPPING:
			phase = Phase.WALK
			_time_left = CFG.LIGHT_WALK
		Phase.WALK:
			phase = Phase.WALK_ENDING
			_time_left = CFG.LIGHT_WALK_ENDING
			_blink = 0.0
		Phase.WALK_ENDING:
			phase = Phase.CARS_GO
			_time_left = CFG.LIGHT_CARS_GO
			for lane in lanes:
				lane.on_cars_go()
	_refresh_lights()
	phase_changed.emit(self, phase)


## Cambia la textura de los semáforos según la fase.
## Complejidad: O(semáforos).
func _refresh_lights() -> void:
	var tex := CFG.tex("ped_light_green" if is_walk() else "ped_light_red")
	for l in lights:
		l.texture = tex
		l.modulate.a = 1.0
	_update_labels()


## Muestra la cuenta regresiva del verde peatonal sobre cada semáforo.
## Complejidad: O(semáforos).
func _update_labels() -> void:
	var secs := ceili(walk_seconds_left())
	for lb in labels:
		lb.visible = is_walk()
		lb.text = str(secs)
