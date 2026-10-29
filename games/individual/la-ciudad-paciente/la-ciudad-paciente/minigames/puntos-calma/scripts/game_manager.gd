extends Node

const MAX_EVENT_BASE_POINTS := 100
const PASSING_SCORE_RATIO := 0.85
const EXPECTED_DISTRACTION_POINTS_PER_SUCCESS := 75

var score = 0
var patience_multiplier = 1.0
var calm_streak = 0
var max_multiplier = 2.5

signal score_changed(new_score)
signal multiplier_changed(new_multiplier)
signal target_changed(new_target)

var current_level := 1
var target_score := 0

func configure_level(level: int, expected_opportunities: Dictionary) -> void:
	current_level = clampi(level, 1, 5)
	reset_score()
	var expected_distractions := int(expected_opportunities.get("distractions", 0))
	var expected_crosswalks := int(expected_opportunities.get("crosswalks", 0))
	var expected_calm_zones := int(expected_opportunities.get("calm_zones", 0))
	# El objetivo aproxima los puntos de una partida con 85 % de aciertos:
	# una distracción atendida en 1.5 s suele dar 75 puntos; cruce y zona dan 100.
	var expected_points_at_full_accuracy := (
		expected_distractions * EXPECTED_DISTRACTION_POINTS_PER_SUCCESS
		+ (expected_crosswalks + expected_calm_zones) * MAX_EVENT_BASE_POINTS
	)
	target_score = maxi(1, ceili(expected_points_at_full_accuracy * PASSING_SCORE_RATIO))
	target_changed.emit(target_score)

func add_calm_points(base_points: int):
	var points := roundi(clampi(base_points, 0, MAX_EVENT_BASE_POINTS) * float(patience_multiplier))
	score += points
	score_changed.emit(score)

func register_early_braking():
	add_calm_points(50)
	print("Frenado temprano. Puntos: ", score)

func register_correct_braking():
	add_calm_points(100)
	print("Frenado correcto. Puntos: ", score)
	register_ideal_behavior()

func register_late_braking():
	print("Frenado tarde. Multiplicador: ", patience_multiplier)
	break_calm_streak()

func register_missed_crosswalk():
	break_calm_streak()
	print("Cruce ignorado. Multiplicador: ", patience_multiplier)

func register_ignored_distraction():
	break_calm_streak()
	print("Distracción ignorada. Multiplicador: ", patience_multiplier)

func register_missed_calm_zone():
	print("Zona de calma no respetada")

func register_distraction(time_taken: float):
	var base_points = 10

	if time_taken < 1.0:
		base_points = 100
	elif time_taken < 2.0:
		base_points = 75
	elif time_taken < 3.0:
		base_points = 50
	elif time_taken < 4.0:
		base_points = 25

	add_calm_points(base_points)

	print("Distracción eliminada en ", time_taken, " segundos")
	print("Puntos base: ", base_points)

func register_calm_zone():
	add_calm_points(100)
	print("Zona de calma: +100 puntos")

func register_ideal_behavior():
	calm_streak += 1

	if calm_streak % 2 == 0:
		patience_multiplier = min(
			max_multiplier,
			patience_multiplier + 0.5
		)

		multiplier_changed.emit(patience_multiplier)

func break_calm_streak():
	calm_streak = 0
	patience_multiplier = 1.0
	multiplier_changed.emit(patience_multiplier)

func reset_score():
	score = 0
	calm_streak = 0
	patience_multiplier = 1.0
	score_changed.emit(score)
	multiplier_changed.emit(patience_multiplier)


# Called when the node enters the scene tree for the first time.
func _ready() -> void:
	pass # Replace with function body.


# Called every frame. 'delta' is the elapsed time since the previous frame.
func _process(delta: float) -> void:
	pass # Replace with function body.
