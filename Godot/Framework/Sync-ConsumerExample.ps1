$ErrorActionPreference = "Stop"

$consumerProject = Join-Path $PSScriptRoot "demo\consumer_example"
$syncScript = Join-Path $PSScriptRoot "Sync-FrameworkPackage.ps1"
& $syncScript -ConsumerProjectPath $consumerProject -ConsumerName "consumer example"
