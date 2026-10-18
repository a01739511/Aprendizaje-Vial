extends Node2D

@onready var roadside_trees = [$TreeLeft, $TreeRight, $TreeLeft2, $TreeRight2, $TreeLeft3, $TreeRight3]
@onready var roadside_buildings = [$BuildingLeft, $BuildingRight, $BuildingLeft2, $BuildingRight2, $BuildingLeft3, $BuildingRight3]

# Called every frame. 
#'delta' is the elapsed time since the previous frame. 
func _process(delta: float) -> void: 
	# Obtiene velocidad actual de jugador
	var speed = $Player.speed * 0.7
	
	for laneLine in $PerspectiveMarkings.get_children():
		# Las marcas se acercan más rápido visualmente al llegar al primer plano.
		laneLine.position.y += speed * delta
		if laneLine.position.y > 730.0:
			laneLine.position.y -= 360.0
		
		var depth = clamp((laneLine.position.y - 370.0) / 350.0, 0.0, 1.0)
		var line_scale = 0.50 + (depth * 0.60)
		laneLine.scale = Vector2(line_scale, line_scale)

	# Los árboles se repiten a los lados y crecen al acercarse al primer plano.
	for tree in roadside_trees:
		tree.position.y += speed * 0.7 * delta
		if tree.position.y > 730.0:
			tree.position.y -= 360.0
		var tree_depth = clamp((tree.position.y - 370.0) / 350.0, 0.0, 1.0)
		var side = -1.0 if tree.name.begins_with("TreeLeft") else 1.0
		var tree_scale = 0.10 + tree_depth * 0.13
		var road_half_width = (90.0 + tree_depth * 550.0) * 0.9444
		var sidewalk_width = 8.0 + tree_depth * 20.0
		var tree_radius = 627.0 * tree_scale
		var sidewalk_tree_gap = 12.0
		tree.position.x = 640.0 + side * (road_half_width + sidewalk_width + sidewalk_tree_gap + tree_radius)
		tree.scale = Vector2.ONE * tree_scale
		tree.offset = Vector2(0.0, -627.0)


	# Los edificios repiten el mismo recorrido en profundidad y lateral que los árboles.
	for building in roadside_buildings:
		building.position.y += speed * 0.7 * delta
		if building.position.y > 730.0:
			building.position.y -= 360.0
		var building_depth = clamp((building.position.y - 370.0) / 350.0, 0.0, 1.0)
		var side = -1.0 if building.name.begins_with("BuildingLeft") else 1.0
		# Empiezan pequeños en el horizonte y aumentan de tamaño al acercarse.
		var building_scale = 0.12 + building_depth * 0.26
		var road_half_width = (90.0 + building_depth * 550.0) * 0.9444
		var sidewalk_width = 8.0 + building_depth * 20.0
		var building_half_width = building.texture.get_width() * building_scale * 0.5
		var road_clearance = 20.0
		building.position.x = 640.0 + side * (road_half_width + sidewalk_width + building_half_width + road_clearance)
		building.scale = Vector2(building_scale, building_scale * 1.2)
		building.offset = Vector2(0.0, -building.texture.get_height() * 0.5)
