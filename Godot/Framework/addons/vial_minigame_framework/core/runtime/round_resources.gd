extends Node
class_name RoundResources

signal lives_changed(remaining: int, maximum: int)
signal lives_depleted
signal timer_changed(remaining_seconds: float, duration_seconds: float)
signal timer_expired

var lives_enabled := false
var lives_remaining := 0
var lives_maximum := 0
var timer_enabled := false
var timer_duration_seconds := 0.0
var timer_remaining_seconds := 0.0
var timer_running := false

var _round_active := false
var _last_timer_display_second := -1
var _lives_depletion_emitted := false

func _process(delta: float) -> void:
	if not timer_running:
		return
	timer_remaining_seconds = maxf(timer_remaining_seconds - delta, 0.0)
	var display_second := ceili(timer_remaining_seconds)
	if display_second != _last_timer_display_second:
		_last_timer_display_second = display_second
		timer_changed.emit(timer_remaining_seconds, timer_duration_seconds)
	if timer_remaining_seconds <= 0.0:
		timer_running = false
		finish_round()
		timer_expired.emit()
		_refresh_processing()

## Starts fresh round resources. A zero timer duration disables the timer.
func configure(
		uses_lives: bool,
		starting_lives: int,
		uses_timer: bool,
		timer_duration: float
) -> bool:
	if uses_lives and starting_lives <= 0:
		return false
	if uses_timer and timer_duration <= 0.0:
		return false
	_round_active = true
	lives_enabled = uses_lives
	lives_maximum = starting_lives if uses_lives else 0
	lives_remaining = lives_maximum
	_lives_depletion_emitted = false
	timer_enabled = uses_timer
	timer_duration_seconds = timer_duration if uses_timer else 0.0
	timer_remaining_seconds = timer_duration_seconds
	timer_running = uses_timer
	_last_timer_display_second = -1
	if lives_enabled:
		lives_changed.emit(lives_remaining, lives_maximum)
	if timer_enabled:
		timer_changed.emit(timer_remaining_seconds, timer_duration_seconds)
	_refresh_processing()
	return true

## Removes lives from the shared round pool. Reaching zero freezes round
## resources and emits lives_depleted so the minigame can submit its final result.
func lose_life(amount: int = 1) -> bool:
	if not _round_active or not lives_enabled or amount <= 0 or lives_remaining <= 0:
		return false
	lives_remaining = maxi(lives_remaining - amount, 0)
	lives_changed.emit(lives_remaining, lives_maximum)
	if lives_remaining == 0 and not _lives_depletion_emitted:
		_lives_depletion_emitted = true
		finish_round()
		lives_depleted.emit()
	return true

## Restores lives up to the configured starting amount.
func restore_life(amount: int = 1) -> bool:
	if not _round_active or not lives_enabled or amount <= 0 or lives_remaining >= lives_maximum:
		return false
	var previous := lives_remaining
	lives_remaining = mini(lives_remaining + amount, lives_maximum)
	if lives_remaining != previous:
		_lives_depletion_emitted = false
		lives_changed.emit(lives_remaining, lives_maximum)
		return true
	return false

func pause_timer() -> bool:
	if not _round_active or not timer_enabled or not timer_running:
		return false
	timer_running = false
	_refresh_processing()
	return true

func resume_timer() -> bool:
	if not _round_active or not timer_enabled or timer_running or timer_remaining_seconds <= 0.0:
		return false
	timer_running = true
	_refresh_processing()
	return true

func reset_timer(start_immediately: bool = true) -> bool:
	if not _round_active or not timer_enabled:
		return false
	timer_remaining_seconds = timer_duration_seconds
	_last_timer_display_second = -1
	timer_running = start_immediately
	timer_changed.emit(timer_remaining_seconds, timer_duration_seconds)
	_refresh_processing()
	return true

func stop_timer() -> void:
	timer_running = false
	_refresh_processing()

## Freezes shared resources after exhaustion, result submission, or cancellation.
func finish_round() -> void:
	_round_active = false
	stop_timer()

func has_lives() -> bool:
	return lives_enabled

func has_timer() -> bool:
	return timer_enabled

func is_round_active() -> bool:
	return _round_active

func _refresh_processing() -> void:
	set_process(_round_active and timer_running)
