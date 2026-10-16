extends Resource
class_name PlayerInput

## Minimal typed player input used by ActivityConfig roster validation.

@export var player_id: String = ""
@export var player_name: String = ""
@export var character_texture: Texture2D
## Optional game-owned image used by this player's multiplayer corner button.
@export var corner_action_texture: Texture2D
## Optional symbol shown in the center of this player's multiplayer corner button.
@export var corner_action_icon_texture: Texture2D
## Optional platform-owned seat. -1 retains the framework's roster default.
@export var seat: int = -1
## Optional platform-owned team. -1 retains the framework's seat-based default.
@export var team: int = -1
