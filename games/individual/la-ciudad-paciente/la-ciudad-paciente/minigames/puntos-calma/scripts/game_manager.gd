extends Node

const MAX_EVENT_BASE_POINTS := 100
const PASSING_SCORE_RATIO := 0.90

var score = 0
var patience_multiplier = 1.0
var calm_streak = 0
var max_multiplier = 2.5
var maximum_available_score := 0

signal score_changed(new_score)
signal multiplier_changed(new_multiplier)
signal target_changed(new_target)

var current_level := 1
var target_score := 90

func configure_level(level: int) -> void:
	current_level = clampi(level, 1, 5)
	reset_score()
	target_changed.emit(target_score)

func add_calm_points(base_points: int):
	_record_scoring_opportunity(base_points)

func _record_scoring_opportunity(base_points: int) -> void:
	var multiplier: float = float(patience_multiplier)
	maximum_available_score += roundi(MAX_EVENT_BASE_POINTS * multiplier)
	target_score = ceili(maximum_available_score * PASSING_SCORE_RATIO)
	target_changed.emit(target_score)

	var points := roundi(clampi(base_points, 0, MAX_EVENT_BASE_POINTS) * multiplier)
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
	_record_scoring_opportunity(0)
	print("Frenado tarde. Multiplicador: ", patience_multiplier)
	break_calm_streak()

func register_missed_crosswalk():
	_record_scoring_opportunity(0)
	break_calm_streak()
	print("Cruce ignorado. Multiplicador: ", patience_multiplier)

func register_ignored_distraction():
	_record_scoring_opportunity(0)
	break_calm_streak()
	print("Distracción ignorada. Multiplicador: ", patience_multiplier)

func register_missed_calm_zone():
	_record_scoring_opportunity(0)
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
	maximum_available_score = 0
	target_score = ceili(MAX_EVENT_BASE_POINTS * PASSING_SCORE_RATIO)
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
