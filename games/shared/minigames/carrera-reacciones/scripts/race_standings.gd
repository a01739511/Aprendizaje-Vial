class_name RaceStandings
extends RefCounted

# Pure results model. Player IDs are 1-based; internal indexes are 0-based.
var _player_count: int = 4
var _reaction_total_us: Array[int] = [0, 0, 0, 0]
var _eliminated_round: Array[int] = [0, 0, 0, 0]
var _last_committed_round: int = 0
var _winner_player: int = 0
var _final_results: Array[Dictionary] = []

func reset(count: int) -> void:
	_player_count = clampi(count, 2, 4)
	_last_committed_round = 0
	_winner_player = 0
	_final_results.clear()
	for i: int in range(4):
		_reaction_total_us[i] = 0
		_eliminated_round[i] = 0

# Call once after EVERY active player has resolved the round.
# Failed/repeated rounds add neither a deadline nor a fictitious reaction time.
func commit_round(round_number: int, reaction_us: Array[int], crashed: Array[bool]) -> void:
	if round_number <= _last_committed_round or not _final_results.is_empty():
		return
	assert(reaction_us.size() >= _player_count and crashed.size() >= _player_count)
	var survivors: int = 0
	for i: int in range(_player_count):
		if _eliminated_round[i] == 0 and not crashed[i]:
			survivors += 1
	if survivors == 0:
		return # All failed: repeat this round without changing standings.
	_last_committed_round = round_number
	for i: int in range(_player_count):
		if _eliminated_round[i] != 0:
			continue
		if crashed[i]:
			_eliminated_round[i] = round_number
		else:
			assert(reaction_us[i] >= 0)
			_reaction_total_us[i] += reaction_us[i]

func finalize(winner_player: int) -> void:
	if not _final_results.is_empty():
		return
	assert(winner_player >= 1 and winner_player <= _player_count)
	assert(_eliminated_round[winner_player - 1] == 0)
	_winner_player = winner_player
	var order: Array[int] = []
	for i: int in range(_player_count):
		assert(i == winner_player - 1 or _eliminated_round[i] > 0)
		order.append(i)
	order.sort_custom(_ranks_before)
	var place: int = 1
	for position: int in range(order.size()):
		var player_index: int = order[position]
		if position > 0:
			var previous_index: int = order[position - 1]
			if not _same_rank(player_index, previous_index):
				place = position + 1
		_final_results.append({
			"player_id": player_index + 1,
			"place": place,
			"eliminated_round": _eliminated_round[player_index],
			"reaction_total_ms": float(_reaction_total_us[player_index]) / 1000.0
		})

func _ranks_before(first: int, second: int) -> bool:
	if first == second:
		return false
	if first == _winner_player - 1:
		return true
	if second == _winner_player - 1:
		return false
	if _eliminated_round[first] != _eliminated_round[second]:
		return _eliminated_round[first] > _eliminated_round[second]
	if _reaction_total_us[first] != _reaction_total_us[second]:
		return _reaction_total_us[first] < _reaction_total_us[second]
	return first < second # Stable list order only; equal performance shares a place.

func _same_rank(first: int, second: int) -> bool:
	return _eliminated_round[first] == _eliminated_round[second] and _reaction_total_us[first] == _reaction_total_us[second]

# Empty until finalize(). Deep copies protect nested records from host changes.
# place is competition ranking (e.g. 1, 2, 2, 4); eliminated_round=0 is the winner.
func get_standings() -> Array[Dictionary]:
	return _final_results.duplicate(true)
