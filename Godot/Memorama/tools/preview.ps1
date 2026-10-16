param(
	[ValidateSet("screenshot", "video")]
	[string]$Mode = "screenshot",
	[string]$GodotExecutable = $env:GODOT_EXE,
	[string]$OutputDirectory = (Join-Path $PSScriptRoot "..\captures"),
	[ValidateRange(2, 4)]
	[int]$Players = 2,
	[switch]$TeamMode,
	[switch]$Showcase,
	[switch]$StaticShowcase,
	[int]$Frames = 150,
	[int]$Fps = 30,
	[string]$Resolution = "2560x1600"
)

$ErrorActionPreference = "Stop"
$projectDirectory = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
if ([System.IO.Path]::IsPathRooted($OutputDirectory)) {
	$outputPath = [System.IO.Path]::GetFullPath($OutputDirectory)
} else {
	$outputPath = [System.IO.Path]::GetFullPath((Join-Path $projectDirectory $OutputDirectory))
}

if ([string]::IsNullOrWhiteSpace($GodotExecutable)) {
	$godotCommand = Get-Command "godot" -ErrorAction SilentlyContinue
	if ($null -ne $godotCommand) {
		$GodotExecutable = $godotCommand.Source
	} else {
		$localGodot = Join-Path $env:LOCALAPPDATA "Programs\Godot\4.7.2\Godot_v4.7.2-stable_win64_console.exe"
		if (Test-Path -LiteralPath $localGodot) {
			$GodotExecutable = $localGodot
		} else {
			throw "Godot no se encontró. Define GODOT_EXE o indica -GodotExecutable."
		}
	}
}

if (-not (Test-Path -LiteralPath $GodotExecutable -PathType Leaf)) {
	throw "No se encontró el ejecutable Godot: $GodotExecutable"
}

if ($Frames -lt 1 -or $Fps -lt 1) {
	throw "Frames y Fps deben ser mayores que cero."
}
New-Item -ItemType Directory -Path $outputPath -Force | Out-Null
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"

if ($Mode -eq "screenshot") {
	$moviePath = Join-Path $outputPath "memorama-$stamp.png"
	$frameCount = if ($Showcase -and -not $StaticShowcase) { 60 } else { 2 }
} else {
	$rawVideoPath = Join-Path $outputPath "memorama-$stamp.avi"
	$moviePath = $rawVideoPath
	$frameCount = $Frames
}

$godotArguments = @(
	"--path", $projectDirectory,
	"--resolution", $Resolution,
	"--position", "-3000,-3000",
	"--fixed-fps", "$Fps",
	"--disable-vsync",
	"--write-movie", $moviePath,
	"--quit-after", "$frameCount",
	"--",
	"--players=$Players"
)
if ($TeamMode) {
	$godotArguments += "--team-mode"
}
if ($StaticShowcase) {
	$godotArguments += "--showcase-static"
} elseif ($Showcase) {
	$godotArguments += "--showcase"
}

& $GodotExecutable @godotArguments
if ($LASTEXITCODE -ne 0) {
	throw "Godot terminó con código $LASTEXITCODE."
}

if ($Mode -eq "screenshot") {
	$createdFrames = @(Get-ChildItem -LiteralPath $outputPath -Filter "memorama-$stamp*.png" -File | Sort-Object Name)
	$createdFrame = $createdFrames | Select-Object -Last 1
	if ($null -eq $createdFrame) {
		throw "Godot no generó la captura PNG solicitada."
	}
	foreach ($extraFrame in $createdFrames | Where-Object { $_.FullName -ne $createdFrame.FullName }) {
		Remove-Item -LiteralPath $extraFrame.FullName -Force
	}
	$audioPath = [System.IO.Path]::ChangeExtension($moviePath, ".wav")
	if (Test-Path -LiteralPath $audioPath -PathType Leaf) {
		Remove-Item -LiteralPath $audioPath -Force
	}
	Write-Output $createdFrame.FullName
	return
}

$ffmpegCommand = Get-Command "ffmpeg" -ErrorAction SilentlyContinue
if ($null -eq $ffmpegCommand) {
	Write-Output $rawVideoPath
	return
}

$mp4Path = Join-Path $outputPath "memorama-$stamp.mp4"
$audioPath = [System.IO.Path]::ChangeExtension($rawVideoPath, ".wav")
$ffmpegArguments = @("-hide_banner", "-loglevel", "error", "-y", "-i", $rawVideoPath)
if (Test-Path -LiteralPath $audioPath -PathType Leaf) {
	$ffmpegArguments += @("-i", $audioPath, "-map", "0:v:0", "-map", "1:a:0?")
} else {
	$ffmpegArguments += @("-map", "0:v:0")
}
$ffmpegArguments += @("-c:v", "libx264", "-pix_fmt", "yuv420p", "-movflags", "+faststart")
if (Test-Path -LiteralPath $audioPath -PathType Leaf) {
	$ffmpegArguments += @("-c:a", "aac", "-shortest")
}
$ffmpegArguments += $mp4Path
& $ffmpegCommand.Source @ffmpegArguments
if ($LASTEXITCODE -ne 0) {
	throw "FFmpeg no pudo convertir el video a MP4. El AVI original se conservó en $rawVideoPath"
}

Remove-Item -LiteralPath $rawVideoPath -Force
if (Test-Path -LiteralPath $audioPath -PathType Leaf) {
	Remove-Item -LiteralPath $audioPath -Force
}
Write-Output $mp4Path
