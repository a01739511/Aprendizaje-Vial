# ------------------------------------------------------------------------------
# npc.gd
# Peatón (NPC) que cruza en los semáforos junto al jugador: persona mayor con
# bastón, persona con bastón blanco o persona en silla de ruedas. Espera en la
# banqueta, cruza despacio por la cebra cuando el semáforo peatonal se pone en
# verde y espera del otro lado para regresar en el siguiente verde. Mientras
# cruza, los autos siguen detenidos (lo controla el grupo del semáforo).
# Autor: Javier Sebastián Hernández García
# Fecha: 10/11/2026
# ------------------------------------------------------------------------------
extends Node2D

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")
const HighwayScript = preload("res://minigames/cruza-calle/scripts/highway_group.gd")

enum State { WAITING, STARTING, CROSSING }

const FOOT_Y := 30.0              # Los pies quedan en la parte baja de la celda
const MIN_WALK_LEFT := 5.0        # No empieza a cruzar si queda poco verde

var kind := "elder_m"
var state := State.WAITING
var at_top := false               # true: está (o termina) en la banqueta de arriba
var _group: HighwayScript
var _body: Sprite2D
var _speed := 60.0
var _bob := 2.0
var _y_bottom := 0.0
var _y_top := 0.0
var _delay := 0.0
var _clock := 0.0
var _counted := false


## Configura al peatón.
## kind_name: clave de CFG.NPC_KINDS; group: semáforo que obedece; x: posición
## horizontal dentro de la cebra; bottom_row/top_row: filas de las banquetas;
## start_top: si empieza en la banqueta de arriba. Complejidad: O(1).
func setup(kind_name: String, group: HighwayScript, x: float, bottom_row: int, top_row: int, start_top: bool) -> void:
	kind = kind_name
	_group = group
	var data: Dictionary = CFG.NPC_KINDS[kind_name]
	_speed = data["speed"]
	_bob = data["bob"]
	_y_bottom = CFG.row_y(bottom_row) + FOOT_Y
	_y_top = CFG.row_y(top_row) + FOOT_Y
	at_top = start_top
	position = Vector2(x, _y_top if start_top else _y_bottom)
	_body = CFG.make_sprite(_texture_name(), Vector2.ZERO, Vector2(40.0, 74.0))
	add_child(_body)


## Textura según hacia dónde mira: quien está abajo mira (y camina) hacia
## arriba, y quien está arriba, hacia abajo. Complejidad: O(1).
func _texture_name() -> String:
	return "npc_%s_%s" % [kind, "down" if at_top else "up"]


func is_crossing() -> bool:
	return state == State.CROSSING


func _process(delta: float) -> void:
	if not is_instance_valid(_group):
		queue_free()
		return
	match state:
		State.WAITING:
			if _group.phase == HighwayScript.Phase.WALK and _group.walk_seconds_left() >= MIN_WALK_LEFT:
				state = State.STARTING
				_delay = randf_range(0.15, 0.8)
		State.STARTING:
			_delay -= delta
			if _delay <= 0.0:
				state = State.CROSSING
				_clock = 0.0
				_set_counted(true)
		State.CROSSING:
			var target := _y_bottom if at_top else _y_top
			position.y = move_toward(position.y, target, _speed * delta)
			_clock += delta
			_body.position.y = -absf(sin(_clock * 7.0)) * _bob
			if is_equal_approx(position.y, target):
				at_top = not at_top
				state = State.WAITING
				_body.position.y = 0.0
				_body.texture = CFG.tex(_texture_name())
				_set_counted(false)


## Avisa al semáforo que hay (o ya no hay) un peatón en la calle.
## Complejidad: O(1).
func _set_counted(on: bool) -> void:
	if on != _counted and is_instance_valid(_group):
		_counted = on
		_group.walkers += 1 if on else -1


func _exit_tree() -> void:
	_set_counted(false)
