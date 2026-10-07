$ErrorActionPreference = "Stop"

$godotNames = @("godot4", "godot")
if (-not [string]::IsNullOrWhiteSpace($env:GODOT_BIN)) {
	$godotNames = @($env:GODOT_BIN) + $godotNames
}

$godotCommand = $null
foreach ($godotName in $godotNames) {
	$godotCommand = Get-Command -Name $godotName -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
	if ($null -ne $godotCommand) {
		break
	}
}

if ($null -eq $godotCommand) {
	throw "Godot CLI was not found. Add Godot 4.7 to PATH or set GODOT_BIN to its executable."
}

& (Join-Path $PSScriptRoot "Sync-ConsumerExample.ps1")
& $godotCommand.Source --headless --path $PSScriptRoot --script "res://tests/PS44CleanConsumerProjectTest.gd"
if ($LASTEXITCODE -ne 0) {
	exit $LASTEXITCODE
}
