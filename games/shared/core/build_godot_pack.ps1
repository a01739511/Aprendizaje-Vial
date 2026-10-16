param(
    [string]$GodotExecutable = "C:\Users\Giorgio\AppData\Local\Programs\Godot\4.7.2\Godot_v4.7.2-stable_win64_console.exe"
)

$ErrorActionPreference = "Stop"
$project = Join-Path $PSScriptRoot "..\..\individual\la-ciudad-paciente\la-ciudad-paciente"
$project = [IO.Path]::GetFullPath($project)
$outputDirectory = Join-Path $PSScriptRoot "..\..\..\android\app\src\main\assets\godot"
$outputDirectory = [IO.Path]::GetFullPath($outputDirectory)
$output = Join-Path $outputDirectory "la-ciudad-paciente.pck"
$canonicalCatalog = Join-Path $PSScriptRoot "..\minigames\catalog.json"
$godotCatalog = Join-Path $project "minigames\catalog.json"
$androidCatalog = Join-Path $outputDirectory "minigames\catalog.json"
$stagingDirectory = Join-Path $project ".godot\export-staging"
$stagingDirectory = [IO.Path]::GetFullPath($stagingDirectory)
$stagingOutput = Join-Path $stagingDirectory "la-ciudad-paciente.pck"

if (-not (Test-Path -LiteralPath $GodotExecutable)) {
    throw "Godot 4.7.2 console executable not found: $GodotExecutable"
}

foreach ($catalogPath in @($canonicalCatalog, $godotCatalog, $androidCatalog)) {
    if (-not (Test-Path -LiteralPath $catalogPath -PathType Leaf)) {
        throw "Minigame catalog copy is missing: $catalogPath. Import the package first."
    }
}
$catalogHashes = @($canonicalCatalog, $godotCatalog, $androidCatalog) |
    ForEach-Object { (Get-FileHash -LiteralPath $_ -Algorithm SHA256).Hash }
if (($catalogHashes | Select-Object -Unique).Count -ne 1) {
    throw "The canonical, Godot, and Android minigame catalogs do not match. Run import_godot_minigame.ps1."
}
$catalog = Get-Content -LiteralPath $godotCatalog -Raw | ConvertFrom-Json
if ([int]$catalog.schema_version -ne 1 -or $catalog.games -isnot [array] -or $catalog.games.Count -eq 0) {
    throw "The Godot minigame catalog is invalid or empty: $godotCatalog"
}
$seenGameIds = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
foreach ($game in $catalog.games) {
    $gameId = [string]$game.id
    if ($gameId -notmatch '^[a-z0-9]+(?:-[a-z0-9]+)*$' -or -not $seenGameIds.Add($gameId)) {
        throw "The Godot minigame catalog contains an invalid or duplicated id: $gameId"
    }
    $cupEnabled = [bool]$game.cup_enabled
    $individualEnabled = [bool]$game.individual_enabled
    $minimumPlayers = [int]$game.min_players
    $maximumPlayers = [int]$game.max_players
    if (-not $cupEnabled -and -not $individualEnabled) {
        throw "Minigame $gameId is not enabled for any flow."
    }
    if ($minimumPlayers -lt 1 -or $maximumPlayers -gt 4 -or $minimumPlayers -gt $maximumPlayers) {
        throw "Minigame $gameId has an invalid player range."
    }
    if ($cupEnabled -and $minimumPlayers -lt 2) {
        throw "Cup minigame $gameId must support at least two players."
    }
    $scenePath = [string]$game.scene_path
    if (-not $scenePath.StartsWith("res://") -or -not $scenePath.EndsWith(".tscn")) {
        throw "Invalid Godot scene path for minigame ${gameId}: $scenePath"
    }
    $sceneFile = Join-Path $project ($scenePath.Substring(6).Replace('/', [IO.Path]::DirectorySeparatorChar))
    if (-not (Test-Path -LiteralPath $sceneFile -PathType Leaf)) {
        throw "Scene for minigame ${gameId} is not installed: $scenePath"
    }
}

New-Item -ItemType Directory -Path $stagingDirectory -Force | Out-Null
& $GodotExecutable --headless --path $project --export-pack "Android Library" $stagingOutput
if ($LASTEXITCODE -ne 0) {
    throw "Godot pack export failed with exit code $LASTEXITCODE"
}

$artifact = Get-Item -LiteralPath $stagingOutput
if ($artifact.Length -le 0) {
    throw "Godot pack export produced an empty artifact: $stagingOutput"
}

$stream = [IO.File]::OpenRead($stagingOutput)
try {
    $header = New-Object byte[] 4
    if ($stream.Read($header, 0, $header.Length) -ne 4 -or [Text.Encoding]::ASCII.GetString($header) -ne "GDPC") {
        throw "Godot pack export did not produce a valid GDPC header: $stagingOutput"
    }
} finally {
    $stream.Dispose()
}

New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
Move-Item -LiteralPath $stagingOutput -Destination $output -Force
$artifact = Get-Item -LiteralPath $output
$hash = (Get-FileHash -LiteralPath $output -Algorithm SHA256).Hash
Write-Output "Godot 4.7.2 pack: $($artifact.FullName) ($($artifact.Length) bytes, SHA-256 $hash)"
