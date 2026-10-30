# ------------------------------------------------------------------------------
# vehicle.gd
# Vehículo que circula por un carril. Guarda su tipo, largo, velocidad de
# crucero y velocidad actual (el carril calcula frenado/aceleración).
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Sprite2D

const CFG = preload("res://minigames/cruza-calle/scripts/config.gd")

var kind := "carro"
var length := 128.0          # Largo visual en unidades de mundo
var cruise := 100.0          # Velocidad deseada (px/s)
var speed := 100.0           # Velocidad actual (px/s)
var committed := false       # Ya no alcanza a frenar: sigue de largo en ámbar


## Configura el vehículo.
## kind_name: "carro", "taxi" o "camion"; texture_name: textura SVG;
## dir: 1 derecha, -1 izquierda; cruise_speed: velocidad en px/s.
## Complejidad: O(1).
func setup(kind_name: String, texture_name: String, dir: int, cruise_speed: float) -> void:
	kind = kind_name
	texture = CFG.tex(texture_name)
	scale = Vector2(CFG.TEX_SCALE, CFG.TEX_SCALE)
	# Vista de perfil: las ruedas se apoyan en la parte baja del carril.
	centered = false
	offset = Vector2(-texture.get_width() * 0.5, -(texture.get_height() - 8.0))
	flip_h = dir < 0
	# Deja fuera los espejos y la sombra para la colisión.
	length = texture.get_width() * CFG.TEX_SCALE - 10.0
	cruise = cruise_speed
	speed = cruise_speed


## Mitad del largo usada para detectar atropellos (un poco indulgente).
func hit_half_length() -> float:
	return length * 0.5 - 6.0
