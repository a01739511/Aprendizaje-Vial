class_name RoadHazardCatalog
extends RefCounted

const NAMES = ["Semáforo en rojo", "Zona de construcción", "Paso peatonal", "Oficial: alto", "Tronco en la carretera", "Accidente"]
const TEXTURES = [
	preload("res://minigames/carrera-reacciones/assets/generated/obstaculo_semaforo.png"),
	preload("res://minigames/carrera-reacciones/assets/generated/obstaculo_construccion.png"),
	preload("res://minigames/carrera-reacciones/assets/generated/obstaculo_paso_peatonal_transversal.png"),
	preload("res://minigames/carrera-reacciones/assets/generated/obstaculo_oficial_alto.png"),
	preload("res://minigames/carrera-reacciones/assets/generated/obstaculo_tronco_transversal.png"),
	preload("res://minigames/carrera-reacciones/assets/generated/obstaculo_accidente.png")
]
const MAX_SIZE = Vector2(156.0, 88.0)
var regions: Array[Rect2i] = []
var random: RandomNumberGenerator = RandomNumberGenerator.new()

func _init() -> void:
	random.randomize()
	for texture: Texture2D in TEXTURES:
		regions.append(texture.get_image().get_used_rect())

func choose() -> int:
	return random.randi_range(0, TEXTURES.size() - 1)

# Anchor the visible silhouette at left=0, bottom=0, not its transparent padding.
# This keeps the existing stop/contact line fair for every obstacle type.
func configure_visual(sprite: Sprite2D, index: int) -> void:
	var bounds: Rect2i = regions[index]
	var factor: float = minf(MAX_SIZE.x / float(bounds.size.x), MAX_SIZE.y / float(bounds.size.y))
	sprite.texture = TEXTURES[index]
	sprite.centered = false
	sprite.region_enabled = true
	sprite.region_rect = Rect2(bounds)
	sprite.offset = Vector2(0.0, -float(bounds.size.y))
	sprite.scale = Vector2.ONE * factor
