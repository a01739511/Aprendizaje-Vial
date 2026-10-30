param(
    [Parameter(Mandatory = $true)]
    [string]$PackagePath,
    [switch]$UpdateExisting
)

$ErrorActionPreference = "Stop"

$repositoryRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot "..\..\.."))
$projectRoot = Join-Path $repositoryRoot "games\individual\la-ciudad-paciente\la-ciudad-paciente"
$catalogSource = Join-Path $repositoryRoot "games\shared\minigames\catalog.json"
$godotCatalog = Join-Path $projectRoot "minigames\catalog.json"
$androidCatalog = Join-Path $repositoryRoot "android\app\src\main\assets\godot\minigames\catalog.json"
$androidArtworkRoot = Join-Path $repositoryRoot "android\app\src\main\assets\minigames\covers"

$packageRoot = if ([IO.Path]::IsPathRooted($PackagePath)) {
    [IO.Path]::GetFullPath($PackagePath)
} else {
    [IO.Path]::GetFullPath((Join-Path $repositoryRoot $PackagePath))
}
$manifestPath = Join-Path $packageRoot "minigame.json"

if (-not (Test-Path -LiteralPath $manifestPath -PathType Leaf)) {
    throw "The package needs a minigame.json manifest: $manifestPath"
}

$manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json -AsHashtable
if ([int]$manifest.schema_version -ne 1) {
    throw "Unsupported minigame manifest schema version: $($manifest.schema_version)"
}

$gameId = [string]$manifest.id
if ($gameId -notmatch '^[a-z0-9]+(?:-[a-z0-9]+)*$') {
    throw "The game id must use lowercase words separated by hyphens: $gameId"
}
if ([string]::IsNullOrWhiteSpace([string]$manifest.title)) {
    throw "The minigame title cannot be blank."
}
if ([string]$manifest.artwork_key -notmatch '^[a-z0-9_]+$') {
    throw "The artwork_key must use lowercase letters, numbers, or underscores."
}
if ([string]$manifest.accent_argb -notmatch '^(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$') {
    throw "accent_argb must be a six or eight digit hexadecimal color."
}
if (-not [bool]$manifest.cup_enabled -and -not [bool]$manifest.individual_enabled) {
    throw "Enable cup_enabled, individual_enabled, or both."
}
$minimumPlayers = if ($null -ne $manifest.min_players) { [int]$manifest.min_players } else { 2 }
$maximumPlayers = if ($null -ne $manifest.max_players) { [int]$manifest.max_players } else { 4 }
if ($minimumPlayers -lt 1 -or $maximumPlayers -gt 4 -or $minimumPlayers -gt $maximumPlayers) {
    throw "min_players and max_players must define a range within 1..4."
}
if ([bool]$manifest.cup_enabled -and $minimumPlayers -lt 2) {
    throw "Cup minigames need at least two players."
}
$homeEdge = if ($null -ne $manifest.home_edge) { [string]$manifest.home_edge } else { "TOP" }
$homeEdge = $homeEdge.Trim().ToUpperInvariant()
if ($homeEdge -notin @("TOP", "RIGHT", "BOTTOM", "LEFT")) {
    throw "home_edge must be TOP, RIGHT, BOTTOM, or LEFT."
}
$audioToggleEdge = if ($null -ne $manifest.audio_toggle_edge) { [string]$manifest.audio_toggle_edge } else { "RIGHT" }
$audioToggleEdge = $audioToggleEdge.Trim().ToUpperInvariant()
if ($audioToggleEdge -notin @("TOP", "RIGHT", "BOTTOM", "LEFT")) {
    throw "audio_toggle_edge must be TOP, RIGHT, BOTTOM, or LEFT."
}
$statusHudEdge = if ($null -ne $manifest.status_hud_edge) { [string]$manifest.status_hud_edge } else { "BOTTOM" }
$statusHudEdge = $statusHudEdge.Trim().ToUpperInvariant()
if ($statusHudEdge -notin @("TOP", "BOTTOM")) {
    throw "status_hud_edge must be TOP or BOTTOM."
}
$sharedComponents = if ($null -ne $manifest.shared_components) { @($manifest.shared_components) } else { @() }
$allowedSharedComponents = @("player_cards", "corner_actions", "reward_characters", "status_hud")
foreach ($component in $sharedComponents) {
    if ([string]$component -notin $allowedSharedComponents) {
        throw "Unknown shared component '$component'."
    }
}
$usesLives = if ($null -ne $manifest.uses_lives) { [bool]$manifest.uses_lives } else { $false }
$startingLives = if ($null -ne $manifest.starting_lives) { [int]$manifest.starting_lives } else { 3 }
if ($usesLives -and ($startingLives -lt 1 -or $startingLives -gt 99)) {
    throw "starting_lives must be within 1..99 when uses_lives is enabled."
}
$usesTimer = if ($null -ne $manifest.uses_timer) { [bool]$manifest.uses_timer } else { $false }
$timerDurationSeconds = if ($null -ne $manifest.timer_duration_seconds) {
    [double]$manifest.timer_duration_seconds
} else {
    60.0
}
if ($usesTimer -and (
        [double]::IsNaN($timerDurationSeconds) -or
        [double]::IsInfinity($timerDurationSeconds) -or
        $timerDurationSeconds -lt 1.0 -or
        $timerDurationSeconds -gt 3600.0
    )) {
    throw "timer_duration_seconds must be within 1..3600 when uses_timer is enabled."
}

function Resolve-PackageFile([string]$RelativePath, [string]$FieldName) {
    if ([string]::IsNullOrWhiteSpace($RelativePath) -or
        [IO.Path]::IsPathRooted($RelativePath) -or
        $RelativePath.Contains(":") -or
        $RelativePath -match '(^|[\\/])\.\.([\\/]|$)') {
        throw "$FieldName must be a safe package-relative path."
    }
    $resolved = [IO.Path]::GetFullPath((Join-Path $packageRoot $RelativePath))
    $packagePrefix = $packageRoot.TrimEnd([IO.Path]::DirectorySeparatorChar, [IO.Path]::AltDirectorySeparatorChar) + [IO.Path]::DirectorySeparatorChar
    if (-not $resolved.StartsWith($packagePrefix, [StringComparison]::OrdinalIgnoreCase)) {
        throw "$FieldName resolves outside the package directory."
    }
    if (-not (Test-Path -LiteralPath $resolved -PathType Leaf)) {
        throw "$FieldName does not exist: $RelativePath"
    }
    return $resolved
}

$sceneRelativePath = [string]$manifest.scene
if (-not $sceneRelativePath.EndsWith(".tscn", [StringComparison]::OrdinalIgnoreCase)) {
    throw "The minigame scene must be a .tscn file."
}
$sceneSource = Resolve-PackageFile $sceneRelativePath "scene"
$coverSource = Resolve-PackageFile ([string]$manifest.cover_art) "cover_art"
if ([IO.Path]::GetExtension($coverSource) -ne ".png") {
    throw "cover_art must point to a PNG file."
}

$coverBytes = [IO.File]::ReadAllBytes($coverSource)
$pngHeader = [byte[]](0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
if ($coverBytes.Length -lt $pngHeader.Length) {
    throw "cover_art is not a valid PNG file."
}
for ($index = 0; $index -lt $pngHeader.Length; $index++) {
    if ($coverBytes[$index] -ne $pngHeader[$index]) {
        throw "cover_art is not a valid PNG file."
    }
}

$destinationRoot = Join-Path $projectRoot "minigames\$gameId"
if ((Test-Path -LiteralPath $destinationRoot -PathType Container) -and -not $UpdateExisting) {
    throw "The minigame is already imported. Pass -UpdateExisting to replace its package files: $destinationRoot"
}
if (Test-Path -LiteralPath $destinationRoot -PathType Leaf) {
    throw "The minigame destination exists as a file: $destinationRoot"
}

$catalog = if (Test-Path -LiteralPath $catalogSource -PathType Leaf) {
    Get-Content -LiteralPath $catalogSource -Raw | ConvertFrom-Json -AsHashtable
} else {
    [ordered]@{ schema_version = 1; games = @() }
}
if ([int]$catalog.schema_version -ne 1) {
    throw "Unsupported minigame catalog schema version: $($catalog.schema_version)"
}

$entry = [ordered]@{
    id = $gameId
    title = [string]$manifest.title
    accent_argb = ([string]$manifest.accent_argb).ToUpperInvariant()
    artwork_key = [string]$manifest.artwork_key
    artwork_resource_name = $gameId
    artwork_asset_path = "minigames/covers/$gameId.png"
    scene_path = "res://minigames/$gameId/$sceneRelativePath"
    cup_enabled = [bool]$manifest.cup_enabled
    individual_enabled = [bool]$manifest.individual_enabled
    uses_turns = [bool]$manifest.uses_turns
    home_edge = $homeEdge
    audio_toggle_edge = $audioToggleEdge
    status_hud_edge = $statusHudEdge
    shared_components = [object[]]$sharedComponents
    uses_development_notifications = if ($null -ne $manifest.uses_development_notifications) { [bool]$manifest.uses_development_notifications } else { $false }
    uses_lives = $usesLives
    starting_lives = $startingLives
    uses_timer = $usesTimer
    timer_duration_seconds = $timerDurationSeconds
    min_players = $minimumPlayers
    max_players = $maximumPlayers
    team_mode_enabled = if ($null -ne $manifest.team_mode_enabled) { [bool]$manifest.team_mode_enabled } else { $true }
}

$games = [Collections.Generic.List[object]]::new()
$replacedExistingEntry = $false
$seenCatalogIds = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
foreach ($existingEntry in @($catalog.games)) {
    $existingId = [string]$existingEntry.id
    if ($existingId -eq $gameId) {
        if (-not $replacedExistingEntry) {
            $games.Add($entry)
            $replacedExistingEntry = $true
        }
        continue
    }
    if (-not $seenCatalogIds.Add($existingId)) {
        throw "The shared catalog already contains a duplicated game id: $existingId"
    }
    $games.Add($existingEntry)
}
if (-not $replacedExistingEntry) {
    $games.Add($entry)
}
$catalog.games = @($games)
$catalogJson = ConvertTo-Json -InputObject $catalog -Depth 8

New-Item -ItemType Directory -Path $destinationRoot -Force | Out-Null
Get-ChildItem -LiteralPath $packageRoot -Force | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $destinationRoot -Recurse -Force
}

New-Item -ItemType Directory -Path $androidArtworkRoot -Force | Out-Null
$androidArtworkPath = Join-Path $androidArtworkRoot "$gameId.png"
Copy-Item -LiteralPath $coverSource -Destination $androidArtworkPath -Force

foreach ($targetPath in @($catalogSource, $godotCatalog, $androidCatalog)) {
    $targetDirectory = Split-Path -Parent $targetPath
    New-Item -ItemType Directory -Path $targetDirectory -Force | Out-Null
    $temporaryPath = "$targetPath.importing"
    [IO.File]::WriteAllText($temporaryPath, $catalogJson, [Text.UTF8Encoding]::new($false))
    Move-Item -LiteralPath $temporaryPath -Destination $targetPath -Force
}

Write-Output "Imported '$gameId' into the Godot project, Android catalog, and Android artwork assets."
