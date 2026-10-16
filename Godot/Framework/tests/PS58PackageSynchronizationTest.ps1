$ErrorActionPreference = "Stop"

$frameworkRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path
$godotRoot = Split-Path -Parent $frameworkRoot
$sourcePackage = Join-Path $frameworkRoot "addons\vial_minigame_framework"
$expectedVersion = "1.4.0-alpha.35"
$memoramaRoot = Join-Path $godotRoot "Memorama"
$demoPackage = Join-Path $frameworkRoot "demo\consumer_example\addons\vial_minigame_framework"
$memoramaPackage = Join-Path $memoramaRoot "addons\vial_minigame_framework"

function Get-TreeSnapshot([string] $root, [string] $excludedRelativePrefix = "") {
	$resolvedRoot = (Resolve-Path -LiteralPath $root).Path
	$snapshot = [System.Collections.Generic.SortedDictionary[string, string]]::new([System.StringComparer]::OrdinalIgnoreCase)
	Get-ChildItem -LiteralPath $resolvedRoot -File -Recurse | ForEach-Object {
		$relativePath = $_.FullName.Substring($resolvedRoot.Length + 1)
		if (-not [string]::IsNullOrEmpty($excludedRelativePrefix) -and $relativePath.StartsWith($excludedRelativePrefix, [System.StringComparison]::OrdinalIgnoreCase)) {
			return
		}
		$snapshot[$relativePath] = (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash
	}
	return $snapshot
}

function Assert-Equal([string] $expected, [string] $actual, [string] $message) {
	if ($expected -cne $actual) {
		throw "$message Expected '$expected', got '$actual'."
	}
}

function Assert-PackageMirror([string] $label, [string] $source, [string] $target) {
	$sourceSnapshot = Get-TreeSnapshot $source
	$targetSnapshot = Get-TreeSnapshot $target
	$sourcePaths = @($sourceSnapshot.Keys)
	$targetPaths = @($targetSnapshot.Keys)
	$pathDifference = @(Compare-Object $sourcePaths $targetPaths)
	if ($pathDifference.Count -gt 0) {
		$summary = $pathDifference | ForEach-Object { "$($_.SideIndicator) $($_.InputObject)" }
		throw "$label package file list differs from the framework source: $($summary -join ', ')"
	}
	foreach ($relativePath in $sourcePaths) {
		if ($sourceSnapshot[$relativePath] -ne $targetSnapshot[$relativePath]) {
			throw "$label package file differs from the framework source: $relativePath"
		}
	}
}

function Assert-SnapshotsEqual([string] $label, $before, $after) {
	if ($before.Count -ne $after.Count) {
		throw "$label changed its file count during package synchronization."
	}
	foreach ($relativePath in $before.Keys) {
		if (-not $after.ContainsKey($relativePath) -or $before[$relativePath] -ne $after[$relativePath]) {
			throw "$label changed during package synchronization: $relativePath"
		}
	}
}

if (-not (Test-Path -LiteralPath (Join-Path $sourcePackage "connector\minigame_connector.gd") -PathType Leaf)) {
	throw "Framework source package must expose the single MinigameConnector entry point."
}
if (Test-Path -LiteralPath (Join-Path $sourcePackage "MinigameContract.gd")) {
	throw "The retired MinigameContract must not be restored to the source package."
}
Assert-Equal $expectedVersion (Get-Content -Raw -LiteralPath (Join-Path $sourcePackage "VERSION")).Trim() "Source package version mismatch."
Assert-PackageMirror "Reference consumer example" $sourcePackage $demoPackage
Assert-PackageMirror "Memorama consumer" $sourcePackage $memoramaPackage

$sourceReadme = Get-Content -Raw -LiteralPath (Join-Path $frameworkRoot "README.md")
$sourceGuide = Get-Content -Raw -LiteralPath (Join-Path $sourcePackage "docs\INTEGRACION_ES.md")
$versionGuide = Get-Content -Raw -LiteralPath (Join-Path $sourcePackage "docs\VERSIONADO.md")
$decisionRecord = Get-Content -Raw -LiteralPath (Join-Path $godotRoot "..\dev-resources\minijuegos\marco-comun\DEFINICION_MARCO_COMUN.md")
$docsMismatch = $sourceReadme -notmatch [regex]::Escape($expectedVersion) -or $sourceGuide -notmatch [regex]::Escape($expectedVersion) -or $sourceGuide -notmatch "submit_multiplayer_result"
if ($docsMismatch) {
	throw "Framework documentation does not identify the current version and public result API."
}
if ($sourceGuide -match "submit_cup_result_from_(scores|places)" -or $sourceReadme -match "submit_cup_result_from_(scores|places)") {
	throw "Consumer documentation still describes the retired score-conversion API."
}
if ($versionGuide -notmatch [regex]::Escape($expectedVersion) -or $versionGuide -match "versión inicial para compartir es.*1\.0\.0-alpha\.1") {
	throw "Versioning documentation does not describe the current alpha as the release baseline."
}
foreach ($requiredDecision in @("4 puntos", "3 puntos", "2 puntos", "1 punto", "tarjetas", "recapitulación y podio")) {
	if ($decisionRecord -notmatch [regex]::Escape($requiredDecision)) {
		throw "Decision documentation is missing the current result contract: $requiredDecision"
	}
}
$demoReadme = Get-Content -Raw -LiteralPath (Join-Path $frameworkRoot "demo\consumer_example\README.md")
$memoramaReadme = Get-Content -Raw -LiteralPath (Join-Path $memoramaRoot "README.md")
if ($demoReadme -notmatch "4, 3, 2 o 1 puntos" -or $demoReadme -match "5, 4, 3, 2") {
	throw "Controller documentation does not match the current 4-to-1 scoring contract."
}
if ($memoramaReadme -notmatch [regex]::Escape($expectedVersion) -or $memoramaReadme -match "ActivityScoreboard") {
	throw "Memorama documentation does not match the current framework contract."
}

$protectedPaths = @(
	@("Godot/Memorama/minigames/memorama", (Join-Path $memoramaRoot "minigames\memorama")),
	@("Godot/Memorama/assets", (Join-Path $memoramaRoot "assets"))
)
$protectedSnapshots = @{}
foreach ($protectedPath in $protectedPaths) {
	$protectedSnapshots[$protectedPath[0]] = Get-TreeSnapshot $protectedPath[1]
}
$protectedFiles = @(
	@("Godot/Memorama/project.godot", (Join-Path $memoramaRoot "project.godot")),
	@("Godot/Memorama/README.md", (Join-Path $memoramaRoot "README.md"))
)
$protectedFileHashes = @{}
foreach ($protectedFile in $protectedFiles) {
	$protectedFileHashes[$protectedFile[0]] = (Get-FileHash -LiteralPath $protectedFile[1] -Algorithm SHA256).Hash
}

$tempBase = [System.IO.Path]::GetFullPath([System.IO.Path]::GetTempPath())
$tempRoot = Join-Path $tempBase ("vial-framework-sync-" + [guid]::NewGuid().ToString("N"))
try {
	$tempGodot = Join-Path $tempRoot "Godot"
	$tempFramework = Join-Path $tempGodot "Framework"
	$tempConsumer = Join-Path $tempFramework "demo\consumer_example"
	$tempMemorama = Join-Path $tempGodot "Memorama"
	$tempSourcePackage = Join-Path $tempFramework "addons\vial_minigame_framework"
	$tempDemoPackage = Join-Path $tempConsumer "addons\vial_minigame_framework"
	$tempMemoramaPackage = Join-Path $tempMemorama "addons\vial_minigame_framework"
	New-Item -ItemType Directory -Path $tempSourcePackage, $tempConsumer, $tempMemorama -Force | Out-Null
	Copy-Item -Path (Join-Path $sourcePackage "*") -Destination $tempSourcePackage -Recurse -Force
	Copy-Item -LiteralPath (Join-Path $frameworkRoot "Sync-FrameworkPackage.ps1") -Destination $tempFramework
	Copy-Item -LiteralPath (Join-Path $frameworkRoot "Sync-ConsumerExample.ps1") -Destination $tempFramework
	Copy-Item -LiteralPath (Join-Path $frameworkRoot "Sync-Memorama.ps1") -Destination $tempFramework
	Set-Content -LiteralPath (Join-Path $tempConsumer "project.godot") -Value "consumer fixture"
	Set-Content -LiteralPath (Join-Path $tempMemorama "project.godot") -Value "Memorama fixture"
	Set-Content -LiteralPath (Join-Path $tempMemorama "README.md") -Value "Memorama-owned project documentation."
	New-Item -ItemType Directory -Path (Join-Path $tempMemorama "assets"), (Join-Path $tempMemorama "minigames\memorama") -Force | Out-Null
	Set-Content -LiteralPath (Join-Path $tempMemorama "assets\owned-art.marker") -Value "Preserve game assets."
	Set-Content -LiteralPath (Join-Path $tempMemorama "minigames\memorama\owned-game.marker") -Value "Preserve game scene and logic."
	New-Item -ItemType Directory -Path $tempDemoPackage, $tempMemoramaPackage -Force | Out-Null
	Set-Content -LiteralPath (Join-Path $tempDemoPackage "MinigameContract.gd") -Value "stale fixture file"
	Set-Content -LiteralPath (Join-Path $tempMemoramaPackage "MinigameContract.gd") -Value "stale fixture file"

	$fixtureMemoramaBefore = Get-TreeSnapshot $tempMemorama "addons\vial_minigame_framework\"
	$demoPackageBeforeRejectedSync = Get-TreeSnapshot $tempDemoPackage
	$fixtureProjectHashesBefore = @{}
	foreach ($relativePath in @("project.godot", "README.md")) {
		$fixtureProjectHashesBefore[$relativePath] = (Get-FileHash -LiteralPath (Join-Path $tempMemorama $relativePath) -Algorithm SHA256).Hash
	}

	$tempVersionPath = Join-Path $tempSourcePackage "VERSION"
	$validVersion = (Get-Content -Raw -LiteralPath $tempVersionPath).Trim()
	Set-Content -LiteralPath $tempVersionPath -Value "invalid-version"
	$invalidVersionRejected = $false
	try {
		& (Join-Path $tempFramework "Sync-FrameworkPackage.ps1") -ConsumerProjectPath $tempConsumer -ConsumerName "version guard fixture"
	}
	catch {
		if ($_.Exception.Message -match "version") {
			$invalidVersionRejected = $true
		} else {
			throw
		}
	}
	finally {
		Set-Content -LiteralPath $tempVersionPath -Value $validVersion
	}
	if (-not $invalidVersionRejected) {
		throw "Package synchronization accepted an invalid source version."
	}
	Assert-SnapshotsEqual "Rejected demo package" $demoPackageBeforeRejectedSync (Get-TreeSnapshot $tempDemoPackage)

	Set-Content -LiteralPath (Join-Path $tempFramework "project.godot") -Value "unsafe fixture"
	$sourceBeforeOverlap = Get-TreeSnapshot $tempSourcePackage
	$overlappingDestinationRejected = $false
	$overlapError = ""
	try {
		& (Join-Path $tempFramework "Sync-FrameworkPackage.ps1") -ConsumerProjectPath $tempFramework -ConsumerName "overlap fixture"
	}
	catch {
		$overlapError = $_.Exception.Message
		$overlappingDestinationRejected = $overlapError -match "overlap"
	}
	if (-not $overlappingDestinationRejected) {
		throw "Package synchronization did not reject source overlap explicitly: $overlapError"
	}
	Assert-SnapshotsEqual "Rejected overlapping source package" $sourceBeforeOverlap (Get-TreeSnapshot $tempSourcePackage)

	& (Join-Path $tempFramework "Sync-ConsumerExample.ps1")
	& (Join-Path $tempFramework "Sync-Memorama.ps1")
	Assert-PackageMirror "Consumer example" $tempSourcePackage $tempDemoPackage
	Assert-PackageMirror "Memorama" $tempSourcePackage $tempMemoramaPackage
	Assert-SnapshotsEqual "Memorama-owned project files" $fixtureMemoramaBefore (Get-TreeSnapshot $tempMemorama "addons\vial_minigame_framework\")
	foreach ($relativePath in $fixtureProjectHashesBefore.Keys) {
		$actualHash = (Get-FileHash -LiteralPath (Join-Path $tempMemorama $relativePath) -Algorithm SHA256).Hash
		Assert-Equal $fixtureProjectHashesBefore[$relativePath] $actualHash "Memorama project file $relativePath was overwritten."
	}
	if (Test-Path -LiteralPath (Join-Path $tempMemoramaPackage "MinigameContract.gd")) {
		throw "Memorama package retained the retired framework contract."
	}
}
finally {
	$resolvedTempRoot = [System.IO.Path]::GetFullPath($tempRoot)
	if (-not $resolvedTempRoot.StartsWith($tempBase, [System.StringComparison]::OrdinalIgnoreCase)) {
		throw "Refusing to remove test directory outside the system temp folder."
	}
	if (Test-Path -LiteralPath $resolvedTempRoot) {
		Remove-Item -LiteralPath $resolvedTempRoot -Recurse -Force
	}
}

foreach ($protectedPath in $protectedPaths) {
	Assert-SnapshotsEqual $protectedPath[0] $protectedSnapshots[$protectedPath[0]] (Get-TreeSnapshot $protectedPath[1])
}
foreach ($protectedFile in $protectedFiles) {
	$actualHash = (Get-FileHash -LiteralPath $protectedFile[1] -Algorithm SHA256).Hash
	Assert-Equal $protectedFileHashes[$protectedFile[0]] $actualHash "$($protectedFile[0]) changed during synchronization."
}

Write-Output "PS58_PACKAGE_SYNC_GREEN"
