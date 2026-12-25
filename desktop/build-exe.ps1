# Construit target\dist\CafeManager\CafeManager.exe (Java inclus). Nécessite un JDK 17+ et Maven.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# jpackage crée le .exe en lecture seule, ce qui bloque « mvn clean »
if (Test-Path target\dist) { Remove-Item target\dist -Recurse -Force }

mvn -q clean package dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=target/app"
if ($LASTEXITCODE -ne 0) { throw 'La compilation Maven a échoué.' }
Copy-Item target\cafe-desktop-0.1.0.jar target\app

# Icône .ico à partir des PNG du logo
Add-Type -AssemblyName System.IO.Compression
$sizes = 16, 32, 48, 64, 128, 256
$images = $sizes | ForEach-Object { , [IO.File]::ReadAllBytes("$PSScriptRoot\src\main\resources\icons\logo-$_.png") }
$stream = [IO.File]::Create("$PSScriptRoot\target\logo.ico")
$writer = [IO.BinaryWriter]::new($stream)
$writer.Write([uint16]0); $writer.Write([uint16]1); $writer.Write([uint16]$sizes.Count)
$offset = 6 + 16 * $sizes.Count
for ($i = 0; $i -lt $sizes.Count; $i++) {
    $side = [byte]($sizes[$i] % 256)
    $writer.Write($side); $writer.Write($side); $writer.Write([byte]0); $writer.Write([byte]0)
    $writer.Write([uint16]1); $writer.Write([uint16]32)
    $writer.Write([uint32]$images[$i].Length); $writer.Write([uint32]$offset)
    $offset += $images[$i].Length
}
foreach ($image in $images) { $writer.Write([byte[]]$image) }
$writer.Close()

jpackage --type app-image --name CafeManager --app-version 0.1.0 `
    --input target\app --main-jar cafe-desktop-0.1.0.jar --main-class com.cafe.desktop.Launcher `
    --icon target\logo.ico --dest target\dist
if ($LASTEXITCODE -ne 0) { throw 'jpackage a échoué.' }

Compress-Archive -Path target\dist\CafeManager -DestinationPath target\dist\CafeManager-0.1.0-windows.zip -Force
Write-Host "Prêt : $PSScriptRoot\target\dist\CafeManager\CafeManager.exe"
