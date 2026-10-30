# ------------------------------------------------------------------------------
# player.gd
# Personaje del jugador: movimiento por cuadrícula con salto corto,
# orientación (arriba, abajo, lados) y parpadeo clásico de invulnerabilidad
# después de ser alcanzado por un vehículo (sin animaciones violentas).
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Node2D

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")

signal hop_finished

var col := CFG.START_COL
var row := 0
var hopping := false
var _body: Sprite2D
var _shadow: Sprite2D
var _tween: Tween
var _land_tween: Tween
var _hop_start := Vector2.ZERO
var _hop_target := Vector2.ZERO
var _carry := 0.0
var _blink_left := 0.0
var _blink_clock := 0.0

const FOOT_Y := 34.0        # Altura local de los pies (base del sprite)
const HOP_HEIGHT := 18.0    # Altura máxima del salto
const CHAIN_AT := 0.85      # Fracción del salto a partir de la cual se encadena el siguiente


func _ready() -> void:
	# La sombra es un sprite aparte: se queda en el suelo y se encoge al saltar.
	_shadow = CFG.make_sprite("shadow", Vector2(0.0, FOOT_Y), Vector2(24.0, 7.0))
	add_child(_shadow)
	_body = CFG.make_sprite("player_up", Vector2(0.0, FOOT_Y), Vector2(40.0, 74.0))
	add_child(_body)


## Coloca al jugador directamente en una celda (sin animación).
## Complejidad: O(1).
func place(c: int, r: int) -> void:
	_kill_tweens()
	hopping = false
	col = c
	row = r
	position = Vector2(CFG.col_x(c), CFG.row_y(r))
	_carry = 0.0
	_hop_pose(0.0)


## Orienta el sprite según la dirección del movimiento.
## dir: vector de la cuadrícula (x: columnas, y: filas hacia arriba).
## Complejidad: O(1).
func face(dir: Vector2i) -> void:
	if dir.y > 0:
		_body.texture = CFG.tex("player_up")
		_body.flip_h = false
	elif dir.y < 0:
		_body.texture = CFG.tex("player_down")
		_body.flip_h = false
	else:
		_body.texture = CFG.tex("player_side")
		_body.flip_h = dir.x < 0


## Salta a la celda indicada. Un solo tween calcula posición, arco, estiramiento
## y sombra en cada fotograma (curvas continuas = movimiento fluido). Al 85 %
## del salto ya acepta el siguiente movimiento para encadenar saltos sin pausas.
## Complejidad: O(1).
func hop_to(c: int, r: int) -> void:
	col = c
	row = r
	hopping = true
	# Si se encadena con un salto anterior, se continúa desde la altura actual
	# y con velocidad (sin tirones).
	_carry = clampf((FOOT_Y - _body.position.y) / HOP_HEIGHT, 0.0, 1.0)
	_kill_tweens()
	_hop_start = position
	_hop_target = Vector2(CFG.col_x(c), CFG.row_y(r))
	_tween = create_tween()
	_tween.tween_method(_hop_step, 0.0, 1.0, CFG.HOP_TIME)
	_tween.tween_callback(_land_squash)


## Paso del salto para t en [0, 1]: avance con aceleración y frenado suaves
## (smoothstep) y, al 85 %, se permite encadenar el siguiente salto.
## Complejidad: O(1).
func _hop_step(t: float) -> void:
	var k := t * t * (3.0 - 2.0 * t)
	if _carry > 0.0:
		k = 1.0 - (1.0 - t) * (1.0 - t)
	position = _hop_start.lerp(_hop_target, k)
	_hop_pose(t)
	if t >= CHAIN_AT and hopping:
		_on_landed()


## Pose del salto para t en [0, 1]: arco senoidal, estiramiento en el aire
## y sombra que se encoge. Complejidad: O(1).
func _hop_pose(t: float) -> void:
	var s := CFG.TEX_SCALE
	var air := minf(sin(t * PI) + _carry * (1.0 - t) * (1.0 - t), 1.0)
	_body.position = Vector2(0.0, FOOT_Y - air * HOP_HEIGHT)
	_body.scale = Vector2(s * (1.0 - 0.08 * air), s * (1.0 + 0.10 * air))
	var sh := 1.0 - 0.35 * air
	_shadow.scale = Vector2(s * sh, s * sh)
	_shadow.modulate.a = 1.0 - 0.4 * air


## Pequeño aplastamiento al aterrizar que regresa con rebote suave.
## Complejidad: O(1).
func _land_squash() -> void:
	var s := CFG.TEX_SCALE
	_body.scale = Vector2(s * 1.10, s * 0.90)
	_land_tween = create_tween()
	_land_tween.tween_property(_body, "scale", Vector2(s, s), 0.12).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)


## Pequeño "rebote" cuando la celda está bloqueada.
## Complejidad: O(1).
func bump() -> void:
	var s := CFG.TEX_SCALE
	var t := create_tween()
	t.tween_property(_body, "scale", Vector2(s * 1.1, s * 0.9), 0.05)
	t.tween_property(_body, "scale", Vector2(s, s), 0.1).set_trans(Tween.TRANS_BACK)


func _kill_tweens() -> void:
	if _tween != null:
		_tween.kill()
	if _land_tween != null:
		_land_tween.kill()


func _on_landed() -> void:
	if hopping:
		hopping = false
		hop_finished.emit()


## Inicia el parpadeo de invulnerabilidad.
## seconds: duración. Complejidad: O(1).
func start_blink(seconds: float) -> void:
	_blink_left = seconds
	_blink_clock = 0.0


func is_invulnerable() -> bool:
	return _blink_left > 0.0


func _process(delta: float) -> void:
	if _blink_left > 0.0:
		_blink_left -= delta
		_blink_clock += delta
		visible = int(_blink_clock / 0.1) % 2 == 0 or _blink_left <= 0.0
