param(
	[Parameter(Mandatory = $true)]
	[string] $ConsumerProjectPath,
	[Parameter(Mandatory = $true)]
	[string] $ConsumerName
)

$ErrorActionPreference = "Stop"

$sourcePackage = Join-Path $PSScriptRoot "addons\vial_minigame_framework"
$consumerProject = (Resolve-Path -LiteralPath $ConsumerProjectPath).Path
$targetPackage = Join-Path $consumerProject "addons\vial_minigame_framework"
$sourcePackageFullPath = [System.IO.Path]::GetFullPath($sourcePackage).TrimEnd([System.IO.Path]::DirectorySeparatorChar)
$consumerProjectFullPath = [System.IO.Path]::GetFullPath($consumerProject).TrimEnd([System.IO.Path]::DirectorySeparatorChar)
$targetPackageFullPath = [System.IO.Path]::GetFullPath($targetPackage).TrimEnd([System.IO.Path]::DirectorySeparatorChar)
$separator = [System.IO.Path]::DirectorySeparatorChar
$sourceOverlap = $targetPackageFullPath -eq $sourcePackageFullPath -or $targetPackageFullPath.StartsWith($sourcePackageFullPath + $separator, [System.StringComparison]::OrdinalIgnoreCase) -or $sourcePackageFullPath.StartsWith($targetPackageFullPath + $separator, [System.StringComparison]::OrdinalIgnoreCase)
if ($sourceOverlap) {
	throw "Consumer destination overlaps the framework source package."
}
if (-not $targetPackageFullPath.StartsWith($consumerProjectFullPath + $separator, [System.StringComparison]::OrdinalIgnoreCase)) {
	throw "Consumer destination falls outside the selected project."
}
$connectorPath = Join-Path $sourcePackage "connector\minigame_connector.gd"
$legacyContractPath = Join-Path $sourcePackage "MinigameContract.gd"
$version = (Get-Content -Raw -LiteralPath (Join-Path $sourcePackage "VERSION")).Trim()
$packageReadme = Get-Content -Raw -LiteralPath (Join-Path $sourcePackage "README.md")
$integrationGuide = Get-Content -Raw -LiteralPath (Join-Path $sourcePackage "docs\INTEGRACION_ES.md")
$changelog = Get-Content -Raw -LiteralPath (Join-Path $sourcePackage "CHANGELOG.md")

if (-not (Test-Path -LiteralPath $connectorPath -PathType Leaf)) {
	throw "Framework source package is missing its MinigameConnector entry point."
}
if (Test-Path -LiteralPath $legacyContractPath) {
	throw "The retired MinigameContract must not be restored to the framework source package."
}
if ($version -notmatch '^\d+\.\d+\.\d+-(alpha|beta|rc)\.\d+$') {
	throw "Framework package version is invalid: '$version'."
}
$packageDocsMismatch = $packageReadme -notmatch [regex]::Escape($version) -or $integrationGuide -notmatch [regex]::Escape($version) -or $changelog -notmatch "(?m)^##\s+$([regex]::Escape($version))\s"
if ($packageDocsMismatch) {
	throw "Framework package version and documentation are out of sync."
}
$connectorText = Get-Content -Raw -LiteralPath $connectorPath
if ($connectorText -notmatch "submit_multiplayer_result" -or $connectorText -notmatch "submit_individual_result") {
	throw "Framework source package does not expose both typed result submissions."
}
if (-not (Test-Path -LiteralPath (Join-Path $consumerProject "project.godot") -PathType Leaf)) {
	throw "$ConsumerName is missing project.godot."
}

$sourceRoot = (Resolve-Path -LiteralPath $sourcePackage).Path
$sourceFiles = @(Get-ChildItem -LiteralPath $sourceRoot -File -Recurse)
$sourcePaths = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::OrdinalIgnoreCase)
foreach ($sourceFile in $sourceFiles) {
	$relativePath = $sourceFile.FullName.Substring($sourceRoot.Length + 1)
	[void] $sourcePaths.Add($relativePath)
	$targetFile = Join-Path $targetPackage $relativePath
	$targetDirectory = Split-Path -Parent $targetFile
	if (-not (Test-Path -LiteralPath $targetDirectory -PathType Container)) {
		New-Item -ItemType Directory -Path $targetDirectory -Force | Out-Null
	}
	Copy-Item -LiteralPath $sourceFile.FullName -Destination $targetFile -Force
}

if (Test-Path -LiteralPath $targetPackage -PathType Container) {
	$targetRoot = (Resolve-Path -LiteralPath $targetPackage).Path
	foreach ($targetFile in @(Get-ChildItem -LiteralPath $targetRoot -File -Recurse)) {
		$relativePath = $targetFile.FullName.Substring($targetRoot.Length + 1)
		if (-not $sourcePaths.Contains($relativePath)) {
			Remove-Item -LiteralPath $targetFile.FullName -Force
		}
	}
	$targetDirectories = @(Get-ChildItem -LiteralPath $targetRoot -Directory -Recurse | Sort-Object { $_.FullName.Length } -Descending)
	foreach ($directory in $targetDirectories) {
		if (@(Get-ChildItem -LiteralPath $directory.FullName -Force).Count -eq 0) {
			Remove-Item -LiteralPath $directory.FullName -Force
		}
	}
}

Write-Output "Synchronized $($sourceFiles.Count) framework files from $version into $ConsumerName."
