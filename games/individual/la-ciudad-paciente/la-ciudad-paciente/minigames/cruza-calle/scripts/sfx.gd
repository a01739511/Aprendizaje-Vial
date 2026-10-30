# ------------------------------------------------------------------------------
# sfx.gd
# Efectos de sonido propios del minijuego. Es un nodo hijo de la escena: el
# minijuego crea y libera sus reproductores (regla del marco). El silencio
# global lo controla el botón compartido del marco sobre el bus Master.
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Node

const BASE := "res://minigames/cruza-calle/assets/sounds/%s.wav"
const CHANNELS := 6
const NAMES := ["hop", "hit", "bonus", "ped_beep", "horn", "start", "win"]

var enabled := true
var _streams := {}
var _players: Array[AudioStreamPlayer] = []
var _next := 0


func _ready() -> void:
	for n in NAMES:
		_streams[n] = load(BASE % n)
	for i in CHANNELS:
		var p := AudioStreamPlayer.new()
		add_child(p)
		_players.append(p)


## Reproduce un efecto.
## sound: nombre; volume_db: volumen; pitch_var: variación aleatoria de tono.
## Complejidad: O(1).
func play(sound: String, volume_db: float = 0.0, pitch_var: float = 0.0) -> void:
	if enabled and _streams.has(sound) and not _players.is_empty():
		var p := _players[_next]
		_next = (_next + 1) % CHANNELS
		p.stream = _streams[sound]
		p.volume_db = volume_db
		p.pitch_scale = 1.0 + randf_range(-pitch_var, pitch_var)
		p.play()


## Detiene todos los sonidos (al terminar o salir de la ronda).
func stop_all() -> void:
	for p in _players:
		p.stop()
