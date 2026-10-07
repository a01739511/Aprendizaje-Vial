extends Resource
class_name ActivityStartResult

enum Code {
	OK = 0,
	INVALID_CONFIG = 1,
	INVALID_ROSTER = 2,
}

@export var success: bool = false
@export var code: int = Code.INVALID_CONFIG
@export var message: String = ""

