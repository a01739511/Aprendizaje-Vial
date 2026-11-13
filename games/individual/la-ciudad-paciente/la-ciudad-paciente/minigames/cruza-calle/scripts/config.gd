# ------------------------------------------------------------------------------
# config.gd
# Constantes de diseño del minijuego "Cruza la Calle" (nivel Escuela del modo
# individual de Aprendizaje Vial): cuadrícula, tipos de vehículo (la velocidad
# depende del tipo), parámetros de los 5 niveles y utilidades para crear
# sprites a partir de las texturas SVG del paquete.
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends RefCounted

const BASE_PATH := "res://minigames/cruza-calle/"

const TILE := 80.0                    # Tamaño de una celda (unidades de mundo)
const COLS := 13                      # Columnas jugables (1040 px, vista horizontal)
const PLAY_WIDTH := TILE * COLS
const START_COL := 6                  # Columna inicial (centro de 13)
const INVULNERABLE_TIME := 2.0        # Parpadeo tras ser atropellado
const HOP_TIME := 0.15                # Duración del salto (más largo = más suave)
const MAX_BACK_ROWS := 4              # Cuántas filas puede retroceder el jugador

# Las texturas SVG se importan al doble de resolución (svg/scale = 2) para
# que se vean nítidas en pantallas de alta densidad; se dibujan a 0.5.
const TEX_SCALE := 0.5

# Límites horizontales del mundo (más allá de lo visible, para tablets).
const GROUND_LEFT := -1200.0
const GROUND_RIGHT := 2240.0
const SPAWN_LEFT := -560.0
const SPAWN_RIGHT := 1600.0

# Densidad de tráfico: factor alto = vehículos más espaciados.
const DENSITY_START := 3.4
const DENSITY_END := 0.65

# La cantidad de obstáculos de piso también progresa con la dificultad.
const GRASS_OBSTACLE_START := 0.18
const GRASS_OBSTACLE_END := 0.36
const SIDEWALK_OBSTACLE_START := 0.08
const SIDEWALK_OBSTACLE_END := 0.22
const HIGHWAY_DENSITY_END := 0.75

# Multiplica por cuatro los segmentos y conserva la proporción de carreteras.
const DISTANCE_MULTIPLIER := 4

# Niveles 1 a 5: calles base antes de llegar a la escuela, carreteras rápidas,
# calles normales con semáforo peatonal, puntaje mínimo y rango de dificultad
# (0..1). level_data() adapta calles, semáforos y meta a la ruta actual, que es
# cuatro veces más larga que la versión antigua entregada por el desarrollador.
# Los objetivos conservan la proporción de esa versión: cada nivel exige más.
const LEVELS := {
	1: {"streets": 4, "highways": 0, "lights": 1, "goal": 25, "difficulty": Vector2(0.00, 0.15)},
	2: {"streets": 6, "highways": 0, "lights": 2, "goal": 40, "difficulty": Vector2(0.10, 0.35)},
	3: {"streets": 7, "highways": 1, "lights": 2, "goal": 55, "difficulty": Vector2(0.30, 0.55)},
	4: {"streets": 9, "highways": 2, "lights": 2, "goal": 75, "difficulty": Vector2(0.50, 0.80)},
	5: {"streets": 10, "highways": 3, "lights": 3, "goal": 95, "difficulty": Vector2(0.70, 1.00)},
}

# Puntos por la forma de cruzar cada calle.
const ZEBRA_POINTS := 10
const LIGHT_POINTS := 15
const JAYWALK_PENALTY := 3

# Peatones que cruzan por la cebra con el semáforo peatonal en verde.
const NPC_KINDS := {
	"elder_m": {"speed": 62.0, "bob": 2.0},
	"elder_f": {"speed": 60.0, "bob": 2.0},
	"blind": {"speed": 68.0, "bob": 2.5},
	"wheelchair": {"speed": 76.0, "bob": 0.0},
}

# Carreteras rápidas
const HIGHWAY_SPEED_MULT := 2.2

# Tiempos del semáforo peatonal (segundos)
const LIGHT_CARS_GO := 6.0
const LIGHT_CARS_STOPPING := 1.6
const LIGHT_WALK := 6.0
const LIGHT_WALK_ENDING := 2.0

# Física simple de los vehículos
const CAR_ACCEL := 520.0
const CAR_DECEL := 1500.0
const QUEUE_GAP := 18.0

# Tipos de vehículo. Regla del juego: camión > taxi > carro en velocidad.
# speed: px/s en calle normal; interval: segundos entre vehículos del carril.
const VEHICLES := {
	"carro": {
		"textures": ["car_red", "car_blue", "car_purple", "van"],
		"speed": Vector2(105.0, 130.0),
		"interval": Vector2(1.7, 3.6),
	},
	"taxi": {
		"textures": ["taxi"],
		"speed": Vector2(175.0, 200.0),
		"interval": Vector2(1.6, 3.4),
	},
	"camion": {
		"textures": ["bus", "truck", "truck_purple"],
		"speed": Vector2(250.0, 280.0),
		"interval": Vector2(2.3, 4.4),
	},
}

const TIPS := [
	"Antes de cruzar, mira a la izquierda, a la derecha y otra vez a la izquierda.",
	"En la carretera espera a que el semáforo peatonal esté en verde.",
	"Cruza siempre por la cebra peatonal.",
	"Los camiones van más rápido que los taxis y los carros. ¡Dales espacio!",
	"Si la luz verde parpadea, ya no empieces a cruzar.",
	"Escucha: el claxon es una señal de alerta.",
	"No cruces corriendo: camina, mira y cruza con atención.",
	"Espera siempre sobre la banqueta, nunca en el arroyo vehicular.",
]

static var _textures := {}
static var _font: FontVariation = null


## Parámetros del nivel (1..5). Complejidad: O(1).
static func level_data(level: int) -> Dictionary:
	var base: Dictionary = LEVELS[clampi(level, 1, 5)]
	return {
		"streets": int(base["streets"]) * DISTANCE_MULTIPLIER,
		"highways": int(base["highways"]) * DISTANCE_MULTIPLIER,
		"lights": int(base["lights"]) * DISTANCE_MULTIPLIER,
		"goal": int(base["goal"]) * DISTANCE_MULTIPLIER,
		"difficulty": base["difficulty"],
	}


## Devuelve (y guarda en caché) la textura SVG con el nombre indicado.
## name: nombre del archivo sin extensión dentro de assets/textures.
## Regresa: Texture2D importada.  Complejidad: O(1).
static func tex(name: String) -> Texture2D:
	if not _textures.has(name):
		_textures[name] = load(BASE_PATH + "assets/textures/%s.svg" % name)
	return _textures[name]


## Crea un Sprite2D cuya "base" (anchor, en unidades 1x de la textura)
## queda en la posición foot. Útil para ordenar por Y (y-sort).
## Complejidad: O(1).
static func make_sprite(texture_name: String, foot: Vector2, anchor: Vector2) -> Sprite2D:
	var s := Sprite2D.new()
	s.texture = tex(texture_name)
	s.centered = false
	s.scale = Vector2(TEX_SCALE, TEX_SCALE)
	s.offset = -anchor / TEX_SCALE
	s.position = foot
	return s


## Crea una franja de suelo repetida horizontalmente (un solo nodo por fila).
## top_y: borde superior local; height: alto en unidades de mundo.
## Complejidad: O(1).
static func make_strip(texture_name: String, top_y: float, height: float, z: int) -> Sprite2D:
	var s := Sprite2D.new()
	s.texture = tex(texture_name)
	s.centered = false
	s.texture_repeat = CanvasItem.TEXTURE_REPEAT_ENABLED
	s.region_enabled = true
	s.region_rect = Rect2(0.0, 0.0, (GROUND_RIGHT - GROUND_LEFT) / TEX_SCALE, height / TEX_SCALE)
	s.scale = Vector2(TEX_SCALE, TEX_SCALE)
	s.position = Vector2(GROUND_LEFT, top_y)
	s.z_index = z
	return s


## Fuente redondeada (Fredoka) en peso seminegrita para los textos del juego.
## Complejidad: O(1).
static func font() -> FontVariation:
	if _font == null:
		_font = FontVariation.new()
		_font.base_font = load(BASE_PATH + "assets/fonts/Fredoka.ttf")
		_font.variation_opentype = {"wght": 600}
	return _font


## Convierte una columna de la cuadrícula al centro X en el mundo.
static func col_x(col: int) -> float:
	return col * TILE + TILE * 0.5


## Convierte una fila (0 = inicio, crece hacia arriba) al centro Y.
static func row_y(row: int) -> float:
	return -row * TILE - TILE * 0.5
