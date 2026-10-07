$ErrorActionPreference = "Stop"

$sourcePackage = Join-Path $PSScriptRoot "addons\vial_minigame_framework"
$consumerProject = Join-Path $PSScriptRoot "demo\consumer_example"
$consumerProject = (Resolve-Path -LiteralPath $consumerProject).Path
$targetPackage = Join-Path $consumerProject "addons\vial_minigame_framework"

if (-not (Test-Path -LiteralPath (Join-Path $sourcePackage "MinigameContract.gd") -PathType Leaf)) {
	throw "Framework source package is missing MinigameContract.gd."
}
if (-not (Test-Path -LiteralPath (Join-Path $consumerProject "project.godot") -PathType Leaf)) {
	throw "The clean consumer project is missing project.godot."
}

New-Item -ItemType Directory -Path $targetPackage -Force | Out-Null
Copy-Item -Path (Join-Path $sourcePackage "*") -Destination $targetPackage -Recurse -Force
Write-Output "Installed the shared add-on into the clean consumer project."
