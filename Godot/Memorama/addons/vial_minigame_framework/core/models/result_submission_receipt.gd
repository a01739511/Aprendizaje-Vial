extends RefCounted
class_name ResultSubmissionReceipt

## Synchronous response to a completed round result. Rejection never changes
## the current round or accumulated points.
enum Code {
	ACCEPTED = 0,
	NOT_BOUND,
	ROUND_CLOSED,
	ALREADY_SUBMITTED,
	STALE_ROUND,
	WRONG_MODE,
	INVALID_RESULT,
	INCOMPLETE_RESULT,
	UNKNOWN_RECIPIENT,
	DUPLICATE_RECIPIENT,
	INVALID_POINTS,
}

var accepted: bool
var code: int
var message: String

func _init(is_accepted: bool = false, status_code: int = Code.INVALID_RESULT, detail: String = "") -> void:
	accepted = is_accepted
	code = status_code
	message = detail
