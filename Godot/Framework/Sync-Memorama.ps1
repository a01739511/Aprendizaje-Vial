$ErrorActionPreference = "Stop"

$godotRoot = Split-Path -Parent $PSScriptRoot
$projectDirectory = Join-Path $godotRoot "Memorama"
$syncScript = Join-Path $PSScriptRoot "Sync-FrameworkPackage.ps1"
& $syncScript -ConsumerProjectPath $projectDirectory -ConsumerName "Memorama"
